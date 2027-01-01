import axios from 'axios'

const API_BASE = ((import.meta.env.VITE_API_BASE as string | undefined) || '/api').replace(/\/+$/, '')

const http = axios.create({ baseURL: API_BASE, timeout: 15000 })

http.interceptors.request.use((cfg) => {
  const token = localStorage.getItem('ph-h5-token')
  if (token) cfg.headers.Authorization = `Bearer ${token}`
  return cfg
})

http.interceptors.response.use(
  (r) => {
    if (r.data?.code !== 0) return Promise.reject(new Error(r.data?.message || '请求失败'))
    return r.data.data
  },
  (err) => {
    const msg = err.response?.data?.message || err.message || '网络异常'
    return Promise.reject(new Error(msg))
  }
)

export const api = {
  login: (username: string, password: string) => http.post('/auth/login', { username, password }) as Promise<any>,
  me: () => http.get('/auth/me') as Promise<any>,
  myBalances: (empId: number) => http.get('/leave/balances', { params: { employeeId: empId } }) as Promise<any[]>,
  leaveTypes: () => http.get('/leave/types') as Promise<any[]>,
  myLeaves: (empId: number) => http.get('/leave/requests', { params: { employeeId: empId } }) as Promise<any[]>,
  applyLeave: (data: any) => http.post('/leave/requests', data) as Promise<any>,
  punch: (punchType: 'IN' | 'OUT') => http.post('/attendance/punches', { punchType }) as Promise<void>,
  todoTasks: () => http.get('/workflow/tasks', { params: { mode: 'todo' } }) as Promise<any[]>,
  approveTask: (id: number) => http.post(`/workflow/tasks/${id}/approve`, { comment: 'H5同意' }) as Promise<any>,
  rejectTask: (id: number) => http.post(`/workflow/tasks/${id}/reject`, { comment: 'H5驳回' }) as Promise<any>,
  mySlips: (password: string) => http.post('/payroll/my-slips', { password }) as Promise<any[]>
}
