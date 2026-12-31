import type { Gender } from '@/types/employee'

const WEIGHTS = [7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2]
const CHECK_CODES = ['1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2']

export interface IdCardInfo {
  valid: boolean
  birthDate?: string
  gender?: Gender
  error?: string
}

/** Validates an 18-digit PRC resident ID (format, birth date and ISO 7064 checksum) and extracts birth date/gender. */
export function parseIdCard(raw: string | null | undefined): IdCardInfo {
  const id = (raw || '').trim().toUpperCase()
  if (!/^\d{17}[\dX]$/.test(id)) return { valid: false, error: '身份证号应为 18 位' }
  const y = Number(id.slice(6, 10))
  const m = Number(id.slice(10, 12))
  const d = Number(id.slice(12, 14))
  const date = new Date(y, m - 1, d)
  if (date.getFullYear() !== y || date.getMonth() !== m - 1 || date.getDate() !== d || y < 1900 || date > new Date()) {
    return { valid: false, error: '身份证号中的出生日期无效' }
  }
  let sum = 0
  for (let i = 0; i < 17; i++) sum += Number(id[i]) * WEIGHTS[i]
  if (CHECK_CODES[sum % 11] !== id[17]) return { valid: false, error: '身份证号校验码错误' }
  return {
    valid: true,
    birthDate: `${id.slice(6, 10)}-${id.slice(10, 12)}-${id.slice(12, 14)}`,
    gender: Number(id[16]) % 2 === 1 ? 'MALE' : 'FEMALE'
  }
}

export const MOBILE_RE = /^1[3-9]\d{9}$/
export const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
export const PASSWORD_RE = /^(?=.*[A-Za-z])(?=.*\d).{8,}$/
