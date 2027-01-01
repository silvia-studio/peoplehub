import { del, download, get, post, put, upload } from '@/utils/request'
import type { PageResult } from '@/types/common'
import type { ChangePasswordForm, CurrentUser, LoginForm, TokenPair } from '@/types/auth'
import type { Company, CompanyForm, DeptForm, DeptNode, Grade, Position } from '@/types/org'
import type {
  Attachment,
  EmployeeDetail,
  EmployeeOption,
  EmployeeRecord,
  ImportPreview,
  SensitiveField
} from '@/types/employee'
import type { ChangeRecord } from '@/types/change'
import type { Contract } from '@/types/contract'
import type { DashboardSummary, DashboardTodos } from '@/types/dashboard'
import type { AuditLog, PermissionGroup, Role, SysUser } from '@/types/system'

export const authApi = {
  login: (data: LoginForm) => post<TokenPair>('/auth/login', data),
  logout: (refreshToken: string | null) => post<void>('/auth/logout', { refreshToken }),
  me: () => get<CurrentUser>('/auth/me'),
  changePassword: (data: ChangePasswordForm) => put<void>('/auth/password', data)
}

export const dashboardApi = {
  summary: () => get<DashboardSummary>('/dashboard/summary'),
  todos: () => get<DashboardTodos>('/dashboard/todos')
}

export const orgApi = {
  listCompanies: () => get<Company[]>('/org/companies'),
  createCompany: (data: CompanyForm) => post<Company>('/org/companies', data),
  updateCompany: (id: number, data: CompanyForm) => put<Company>(`/org/companies/${id}`, data),
  deleteCompany: (id: number) => del<void>(`/org/companies/${id}`),

  deptTree: (companyId?: number) => get<DeptNode[]>('/org/departments/tree', { companyId }),
  createDept: (data: DeptForm) => post<DeptNode>('/org/departments', data),
  updateDept: (id: number, data: DeptForm) => put<DeptNode>(`/org/departments/${id}`, data),
  moveDept: (id: number, parentId: number, sort?: number) => put<DeptNode>(`/org/departments/${id}/move`, { parentId, sort }),
  deleteDept: (id: number) => del<void>(`/org/departments/${id}`),

  listPositions: (params?: { keyword?: string; category?: string; deptId?: number }) =>
    get<Position[]>('/org/positions', params),
  createPosition: (data: Partial<Position>) => post<Position>('/org/positions', data),
  updatePosition: (id: number, data: Partial<Position>) => put<Position>(`/org/positions/${id}`, data),
  deletePosition: (id: number) => del<void>(`/org/positions/${id}`),

  listGrades: () => get<Grade[]>('/org/grades'),
  createGrade: (data: Partial<Grade>) => post<Grade>('/org/grades', data),
  updateGrade: (id: number, data: Partial<Grade>) => put<Grade>(`/org/grades/${id}`, data),
  deleteGrade: (id: number) => del<void>(`/org/grades/${id}`)
}

export const employeeApi = {
  list: (params?: Record<string, unknown>) => get<PageResult<EmployeeRecord>>('/employees', params),
  detail: (id: number) => get<EmployeeDetail>(`/employees/${id}`),
  onboard: (data: Record<string, unknown>) => post<EmployeeDetail>('/employees', data),
  update: (id: number, data: Record<string, unknown>) => put<EmployeeDetail>(`/employees/${id}`, data),
  options: (keyword?: string, limit = 20) => get<EmployeeOption[]>('/employees/options', { keyword, limit }),
  sensitive: (id: number, field: SensitiveField) => get<string>(`/employees/${id}/sensitive`, { field }),
  saveEducations: (id: number, items: unknown[]) => put<void>(`/employees/${id}/educations`, items),
  saveExperiences: (id: number, items: unknown[]) => put<void>(`/employees/${id}/experiences`, items),
  saveContacts: (id: number, items: unknown[]) => put<void>(`/employees/${id}/contacts`, items),
  listAttachments: (id: number) => get<Attachment[]>(`/employees/${id}/attachments`),
  uploadAttachment: (id: number, file: File, category: string) => {
    const fd = new FormData()
    fd.append('file', file)
    fd.append('category', category)
    return upload<Attachment>(`/employees/${id}/attachments`, fd)
  },
  downloadAttachment: (id: number, fileName: string) => download(`/attachments/${id}/download`, undefined, fileName),
  deleteAttachment: (id: number) => del<void>(`/attachments/${id}`),
  exportExcel: (params?: Record<string, unknown>) => download('/employees/export', params, 'employees.xlsx'),
  importTemplate: () => download('/employees/import/template', undefined, 'employee-import-template.xlsx'),
  importPreview: (file: File) => {
    const fd = new FormData()
    fd.append('file', file)
    return upload<ImportPreview>('/employees/import/preview', fd)
  },
  importCommit: (token: string) => post<{ imported: number }>('/employees/import/commit', { token })
}

export const changeApi = {
  list: (params?: Record<string, unknown>) => get<PageResult<ChangeRecord>>('/changes', params),
  get: (id: number) => get<ChangeRecord>(`/changes/${id}`),
  create: (data: Record<string, unknown>) => post<ChangeRecord>('/changes', data),
  cancel: (id: number, reason: string) => post<ChangeRecord>(`/changes/${id}/cancel`, { reason })
}

export const contractApi = {
  list: (params?: Record<string, unknown>) => get<PageResult<Contract>>('/contracts', params),
  get: (id: number) => get<Contract>(`/contracts/${id}`),
  create: (data: Record<string, unknown>) => post<Contract>('/contracts', data),
  update: (id: number, data: Record<string, unknown>) => put<Contract>(`/contracts/${id}`, data),
  renew: (id: number, data: Record<string, unknown>) => post<Contract>(`/contracts/${id}/renew`, data),
  terminate: (id: number, data: Record<string, unknown>) => post<Contract>(`/contracts/${id}/terminate`, data)
}

export const systemApi = {
  permissions: () => get<PermissionGroup[]>('/system/permissions'),
  listUsers: (params?: Record<string, unknown>) => get<PageResult<SysUser>>('/system/users', params),
  createUser: (data: Record<string, unknown>) => post<SysUser>('/system/users', data),
  updateUser: (id: number, data: Record<string, unknown>) => put<SysUser>(`/system/users/${id}`, data),
  resetPassword: (id: number, password: string) => put<void>(`/system/users/${id}/reset-password`, { password }),
  deleteUser: (id: number) => del<void>(`/system/users/${id}`),

  listRoles: () => get<Role[]>('/system/roles'),
  createRole: (data: Record<string, unknown>) => post<Role>('/system/roles', data),
  updateRole: (id: number, data: Record<string, unknown>) => put<Role>(`/system/roles/${id}`, data),
  deleteRole: (id: number) => del<void>(`/system/roles/${id}`),

  listAuditLogs: (params?: Record<string, unknown>) => get<PageResult<AuditLog>>('/system/audit-logs', params)
}

export const workflowApi = {
  templates: () => get<any[]>('/workflow/templates'),
  updateTemplate: (id: number, data: Record<string, unknown>) => put<any>(`/workflow/templates/${id}`, data),
  tasks: (mode: 'todo' | 'done' = 'todo') => get<any[]>('/workflow/tasks', { mode }),
  approve: (id: number, comment?: string) => post<any>(`/workflow/tasks/${id}/approve`, { comment }),
  reject: (id: number, comment?: string) => post<any>(`/workflow/tasks/${id}/reject`, { comment }),
  transfer: (id: number, transferToUserId: number, comment?: string) =>
    post<any>(`/workflow/tasks/${id}/transfer`, { transferToUserId, comment }),
  myInstances: () => get<any[]>('/workflow/instances/mine'),
  instanceDetail: (id: number) => get<any>(`/workflow/instances/${id}`),
  withdraw: (id: number) => post<any>(`/workflow/instances/${id}/withdraw`)
}

export const leaveApi = {
  types: () => get<any[]>('/leave/types'),
  balances: (params?: { year?: number; employeeId?: number; leaveTypeCode?: string }) => get<any[]>('/leave/balances', params),
  grantAnnual: (year?: number) => post<{ granted: number }>(`/leave/balances/grant-annual${year ? '?year=' + year : ''}`),
  adjust: (data: Record<string, unknown>) => post<void>('/leave/balances/adjust', data),
  requests: (params?: { status?: string; employeeId?: number }) => get<any[]>('/leave/requests', params),
  apply: (data: Record<string, unknown>) => post<any>('/leave/requests', data)
}

export const attendanceApi = {
  shifts: () => get<any[]>('/attendance/shifts'),
  holidays: (year?: number) => get<any[]>('/attendance/holidays', { year }),
  saveHoliday: (data: Record<string, unknown>) => post<void>('/attendance/holidays', data),
  deleteHoliday: (date: string) => del<void>(`/attendance/holidays/${date}`),
  punch: (data: Record<string, unknown>) => post<void>('/attendance/punches', data),
  overtimes: (status?: string) => get<any[]>('/attendance/overtimes', { status }),
  applyOvertime: (data: Record<string, unknown>) => post<any>('/attendance/overtimes', data),
  recalculate: (month: string) => post<{ processed: number }>(`/attendance/recalculate?month=${month}`),
  daily: (month: string, employeeId?: number) => get<any[]>('/attendance/daily', { month, employeeId }),
  monthly: (month: string) => get<any[]>('/attendance/monthly', { month }),
  lockMonthly: (month: string, locked: boolean) => post<void>(`/attendance/monthly/lock?month=${month}&locked=${locked}`)
}

export const payrollApi = {
  schemes: () => get<any[]>('/payroll/schemes'),
  saveScheme: (data: Record<string, unknown>) => post<any>('/payroll/schemes', data),
  profiles: () => get<any[]>('/payroll/profiles'),
  saveProfile: (data: Record<string, unknown>) => post<any>('/payroll/profiles', data),
  batches: () => get<any[]>('/payroll/batches'),
  runBatch: (month: string) => post<any>(`/payroll/batches/run?month=${month}`),
  lockBatch: (id: number) => post<any>(`/payroll/batches/${id}/lock`),
  payBatch: (id: number) => post<any>(`/payroll/batches/${id}/pay`),
  slips: (batchId: number) => get<any[]>(`/payroll/batches/${batchId}/slips`),
  mySlips: (password: string) => post<any[]>('/payroll/my-slips', { password })
}

export const tenantApi = {
  list: () => get<any[]>('/tenants'),
  create: (data: Record<string, unknown>) => post<void>('/tenants', data),
  update: (id: number, data: Record<string, unknown>) => put<void>(`/tenants/${id}`, data)
}

export const recruitApi = {
  jobs: () => get<any[]>('/recruit/jobs'),
  createJob: (data: Record<string, unknown>) => post<void>('/recruit/jobs', data),
  candidates: (jobId?: number) => get<any[]>('/recruit/candidates', { jobId }),
  createCandidate: (data: Record<string, unknown>) => post<void>('/recruit/candidates', data),
  moveStage: (id: number, stage: string) => put<void>(`/recruit/candidates/${id}/stage`, { stage }),
  convertOnboard: (id: number, data: Record<string, unknown>) => post<any>(`/recruit/candidates/${id}/convert-onboard`, data)
}

export const perfApi = {
  cycles: () => get<any[]>('/perf/cycles'),
  createCycle: (data: Record<string, unknown>) => post<void>('/perf/cycles', data),
  reviews: (cycleId?: number) => get<any[]>('/perf/reviews', { cycleId }),
  selfEval: (id: number, data: Record<string, unknown>) => put<void>(`/perf/reviews/${id}/self`, data),
  managerEval: (id: number, data: Record<string, unknown>) => put<void>(`/perf/reviews/${id}/manager`, data)
}

export const integrationApi = {
  list: () => get<any[]>('/integrations'),
  create: (data: Record<string, unknown>) => post<void>('/integrations', data),
  remove: (id: number) => del<void>(`/integrations/${id}`),
  test: (id: number) => post<{ success: boolean; message: string }>(`/integrations/${id}/test`),
  logs: () => get<any[]>('/integrations/logs')
}

export const notificationApi = {
  list: (unreadOnly = false) => get<any[]>('/notifications', { unreadOnly, limit: 30 }),
  unreadCount: () => get<{ count: number }>('/notifications/unread-count'),
  markRead: (id: number) => post<void>(`/notifications/${id}/read`),
  markAllRead: () => post<void>('/notifications/read-all')
}

export const fileTaskApi = {
  modules: () => get<Array<{ module: string; label: string }>>('/file-tasks/modules'),
  list: () => get<any[]>('/file-tasks'),
  errors: (id: number) => get<any[]>(`/file-tasks/${id}/errors`),
  downloadTemplate: (module: string) => download(`/file-tasks/templates/${module}`, undefined, `${module.toLowerCase()}-template.xlsx`),
  downloadErrorFile: (id: number) => download(`/file-tasks/${id}/error-file`, undefined, `task-${id}-errors.xlsx`),
  submitImport: (module: string, file: File) => {
    const fd = new FormData()
    fd.append('module', module)
    fd.append('file', file)
    return upload<any>('/file-tasks/import', fd)
  }
}
