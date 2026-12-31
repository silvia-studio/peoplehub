/** Date helpers. All dates are handled as local `yyyy-MM-dd` strings to avoid timezone drift. */

const pad = (n: number) => String(n).padStart(2, '0')

export function toDateStr(d: Date | number | null | undefined): string | null {
  if (d === null || d === undefined) return null
  const date = typeof d === 'number' ? new Date(d) : d
  if (Number.isNaN(date.getTime())) return null
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function today(): string {
  return toDateStr(new Date())!
}

/** Parses `yyyy-MM-dd` into a local-midnight timestamp (for NDatePicker value). */
export function parseDate(s: string | null | undefined): number | null {
  if (!s) return null
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(s)
  if (!m) return null
  return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])).getTime()
}

export function addDays(s: string, days: number): string {
  const t = parseDate(s)
  if (t === null) return s
  const d = new Date(t)
  d.setDate(d.getDate() + days)
  return toDateStr(d)!
}

export function addMonths(s: string, months: number): string {
  const t = parseDate(s)
  if (t === null) return s
  const d = new Date(t)
  const day = d.getDate()
  d.setDate(1)
  d.setMonth(d.getMonth() + months)
  const last = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
  d.setDate(Math.min(day, last))
  return toDateStr(d)!
}

export function fmtDate(s: string | null | undefined): string {
  if (!s) return '-'
  return s.slice(0, 10)
}

export function fmtDateTime(s: string | null | undefined): string {
  if (!s) return '-'
  return s.replace('T', ' ').slice(0, 19)
}

export function fmtText(s: string | number | null | undefined): string {
  if (s === null || s === undefined || s === '') return '-'
  return String(s)
}

export function fmtFileSize(bytes: number | null | undefined): string {
  if (bytes === null || bytes === undefined) return '-'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/** Seniority in years computed client-side (fallback when backend value missing). */
export function yearsBetween(from: string | null | undefined, to?: string | null): number | null {
  const a = parseDate(from)
  if (a === null) return null
  const b = parseDate(to || today())!
  if (b < a) return 0
  return Math.round(((b - a) / (365.25 * 86400000)) * 10) / 10
}

export function initials(name: string | null | undefined): string {
  if (!name) return '?'
  const s = name.trim()
  if (/^[\u4e00-\u9fa5]+$/.test(s)) return s.length > 2 ? s.slice(-2) : s
  return s
    .split(/\s+/)
    .map((p) => p[0])
    .join('')
    .slice(0, 2)
    .toUpperCase()
}

/** Stable avatar color for a name. */
export function avatarColor(name: string | null | undefined): string {
  const palette = ['#0e7c86', '#2f6fed', '#7a5af8', '#d9822b', '#1f9d55', '#c2417a', '#3b8ea5', '#5b6b7f']
  let h = 0
  for (const ch of name || '') h = (h * 31 + ch.charCodeAt(0)) >>> 0
  return palette[h % palette.length]
}
