import axios, {
  AxiosError,
  type AxiosInstance,
  type AxiosRequestConfig,
  type AxiosResponse,
  type InternalAxiosRequestConfig
} from 'axios'
import type { ApiResult } from '@/types/common'
import type { TokenPair } from '@/types/auth'
import { tokenStorage } from './token'
import { message } from './discrete'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** Do not toast backend error messages for this request. */
    silent?: boolean
    /** Internal flag: request has already been retried after refresh. */
    _retry?: boolean
  }
}

export class ApiError extends Error {
  code: number
  status?: number
  constructor(code: number, msg: string, status?: number) {
    super(msg)
    this.code = code
    this.status = status
  }
}

const AUTH_FREE = ['/auth/login', '/auth/refresh']

let unauthorizedHandler: () => void = () => {
  window.location.href = '/login'
}
export function setUnauthorizedHandler(fn: () => void) {
  unauthorizedHandler = fn
}

const API_BASE = ((import.meta.env.VITE_API_BASE as string | undefined) || '/api').replace(/\/+$/, '')

const http: AxiosInstance = axios.create({
  baseURL: API_BASE,
  timeout: 30000
})

/** Drops empty values and serializes arrays as comma-separated strings (e.g. status=A,B). */
export function cleanParams(params?: object): Record<string, unknown> | undefined {
  if (!params) return undefined
  const out: Record<string, unknown> = {}
  for (const [k, v] of Object.entries(params)) {
    if (v === null || v === undefined || v === '') continue
    if (Array.isArray(v)) {
      if (v.length === 0) continue
      out[k] = v.join(',')
    } else {
      out[k] = v
    }
  }
  return out
}

http.interceptors.request.use((config) => {
  const token = tokenStorage.getAccess()
  if (token && !AUTH_FREE.some((p) => config.url?.startsWith(p))) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// ---- refresh handling (single flight + queue) ----
let refreshing: Promise<string> | null = null

async function doRefresh(): Promise<string> {
  const refreshToken = tokenStorage.getRefresh()
  if (!refreshToken) throw new ApiError(401, '登录已过期，请重新登录', 401)
  const res = await axios.post<ApiResult<TokenPair>>(`${API_BASE}/auth/refresh`, { refreshToken })
  if (res.data?.code !== 0 || !res.data.data) {
    throw new ApiError(401, res.data?.message || '登录已过期，请重新登录', 401)
  }
  tokenStorage.set(res.data.data.accessToken, res.data.data.refreshToken)
  return res.data.data.accessToken
}

function refreshOnce(): Promise<string> {
  if (!refreshing) {
    refreshing = doRefresh().finally(() => {
      refreshing = null
    })
  }
  return refreshing
}

async function readBlobError(data: Blob): Promise<{ code?: number; message?: string } | null> {
  try {
    const text = await data.text()
    return JSON.parse(text)
  } catch {
    return null
  }
}

let sessionExpiredNotified = false
function handleSessionExpired() {
  tokenStorage.clear()
  if (!sessionExpiredNotified) {
    sessionExpiredNotified = true
    message.warning('登录已过期，请重新登录')
    setTimeout(() => (sessionExpiredNotified = false), 3000)
  }
  unauthorizedHandler()
}

http.interceptors.response.use(
  async (response: AxiosResponse) => {
    const config = response.config
    if (config.responseType === 'blob') {
      const data = response.data as Blob
      if (data.type && data.type.includes('application/json')) {
        const body = await readBlobError(data)
        if (body && body.code !== 0) {
          const err = new ApiError(body.code ?? 500, body.message || '下载失败', response.status)
          if (!config.silent) message.error(err.message)
          throw err
        }
      }
      return response
    }
    const body = response.data as ApiResult<unknown>
    if (body && typeof body === 'object' && 'code' in body && body.code !== 0) {
      const err = new ApiError(body.code, body.message || '请求失败', response.status)
      if (!config.silent) message.error(err.message)
      throw err
    }
    return response
  },
  async (error: AxiosError) => {
    const config = error.config as (InternalAxiosRequestConfig & AxiosRequestConfig) | undefined
    const status = error.response?.status
    let body = error.response?.data as Partial<ApiResult<unknown>> | Blob | undefined
    if (body instanceof Blob) body = (await readBlobError(body)) ?? undefined

    const isAuthFree = AUTH_FREE.some((p) => config?.url?.startsWith(p))

    if (status === 401 && config && !isAuthFree) {
      if (config._retry || !tokenStorage.getRefresh()) {
        handleSessionExpired()
        throw new ApiError(401, '登录已过期', 401)
      }
      config._retry = true
      try {
        const token = await refreshOnce()
        config.headers.Authorization = `Bearer ${token}`
        return http(config)
      } catch {
        handleSessionExpired()
        throw new ApiError(401, '登录已过期', 401)
      }
    }

    let msg = (body as Partial<ApiResult<unknown>> | undefined)?.message
    if (!msg) {
      if (!error.response) msg = error.code === 'ECONNABORTED' ? '请求超时，请稍后重试' : '网络异常，无法连接服务器'
      else if (status === 403) msg = '没有权限执行该操作'
      else if (status === 404) msg = '请求的资源不存在'
      else if (status && status >= 500) msg = '服务器开小差了，请稍后重试'
      else msg = '请求失败'
    }
    const code = (body as Partial<ApiResult<unknown>> | undefined)?.code ?? status ?? -1
    if (!config?.silent) message.error(msg)
    throw new ApiError(code, msg, status)
  }
)

export async function get<T>(url: string, params?: object, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.get<ApiResult<T>>(url, { ...config, params: cleanParams(params) })
  return res.data.data
}

export async function post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.post<ApiResult<T>>(url, data, config)
  return res.data.data
}

export async function put<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.put<ApiResult<T>>(url, data, config)
  return res.data.data
}

export async function del<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.delete<ApiResult<T>>(url, config)
  return res.data.data
}

export async function upload<T>(
  url: string,
  form: FormData,
  onProgress?: (percent: number) => void
): Promise<T> {
  const res = await http.post<ApiResult<T>>(url, form, {
    timeout: 120000,
    onUploadProgress: (e) => {
      if (onProgress && e.total) onProgress(Math.round((e.loaded / e.total) * 100))
    }
  })
  return res.data.data
}

function parseFileName(disposition: string | undefined): string | null {
  if (!disposition) return null
  const star = /filename\*\s*=\s*(?:UTF-8'')?([^;]+)/i.exec(disposition)
  if (star) {
    try {
      return decodeURIComponent(star[1].trim().replace(/^"|"$/g, ''))
    } catch {
      /* fall through */
    }
  }
  const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(disposition)
  if (plain) {
    try {
      return decodeURIComponent(plain[1].trim())
    } catch {
      return plain[1].trim()
    }
  }
  return null
}

/** Downloads a file stream with the Authorization header and saves it via a temporary object URL. */
export async function download(url: string, params?: object, fallbackName = 'download'): Promise<void> {
  const res = await http.get<Blob>(url, {
    params: cleanParams(params),
    responseType: 'blob',
    timeout: 120000
  })
  const name = parseFileName(res.headers['content-disposition'] as string | undefined) || fallbackName
  const href = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = href
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(href), 1000)
}

export default http
