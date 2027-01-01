import { tokenStorage } from './token'

type Handler = (payload: any) => void

let source: EventSource | null = null
const listeners = new Map<string, Set<Handler>>()

const API_BASE = ((import.meta.env.VITE_API_BASE as string | undefined) || '/api').replace(/\/+$/, '')

export function connectSse() {
  if (source) return
  const token = tokenStorage.getAccess()
  if (!token) return
  source = new EventSource(`${API_BASE}/sse/subscribe?token=${encodeURIComponent(token)}`)
  for (const [event, set] of listeners.entries()) {
    source.addEventListener(event, (e) => {
      try {
        const data = JSON.parse((e as MessageEvent).data)
        set.forEach((fn) => fn(data))
      } catch {
        /* ignore malformed event */
      }
    })
  }
  source.onerror = () => {
    disconnectSse()
    setTimeout(() => {
      if (tokenStorage.getAccess()) connectSse()
    }, 5000)
  }
}

export function disconnectSse() {
  if (source) {
    source.close()
    source = null
  }
}

export function onSseEvent(event: string, fn: Handler): () => void {
  let set = listeners.get(event)
  if (!set) {
    set = new Set()
    listeners.set(event, set)
    if (source) {
      source.addEventListener(event, (e) => {
        try {
          const data = JSON.parse((e as MessageEvent).data)
          listeners.get(event)?.forEach((h) => h(data))
        } catch {
          /* ignore */
        }
      })
    }
  }
  set.add(fn)
  return () => {
    listeners.get(event)?.delete(fn)
  }
}
