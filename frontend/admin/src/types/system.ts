export type DataScope = 'ALL' | 'COMPANY' | 'DEPT_AND_CHILDREN' | 'DEPT' | 'SELF' | 'CUSTOM'

export interface SysUser {
  id: number
  username: string
  displayName: string
  employeeId: number | null
  employeeName: string | null
  status: number
  roles: { id: number; name: string }[]
  lastLoginAt: string | null
  lockedUntil: string | null
  createdAt: string
}

export interface UserForm {
  username: string
  displayName: string
  password: string
  employeeId: number | null
  roleIds: number[]
  status: number
}

export interface Role {
  id: number
  code: string
  name: string
  description: string | null
  builtin: boolean
  dataScope: DataScope
  customDeptIds: number[]
  permissions: string[]
  userCount: number
}

export interface RoleForm {
  code: string
  name: string
  description: string
  dataScope: DataScope
  customDeptIds: number[]
  permissions: string[]
}

export interface PermissionGroup {
  group: string
  items: { code: string; name: string }[]
}

export interface AuditLog {
  id: number
  userId: number | null
  username: string | null
  module: string | null
  action: string | null
  target: string | null
  method: string | null
  uri: string | null
  ip: string | null
  userAgent: string | null
  success: boolean
  errorMessage: string | null
  durationMs: number | null
  createdAt: string
}

export interface AuditQuery {
  username?: string
  module?: string
  action?: string
  success?: boolean | null
  from?: string | null
  to?: string | null
}
