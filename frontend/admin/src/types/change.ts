import type { EmployeeStatus, EmploymentType } from './employee'

export type ChangeType = 'ONBOARD' | 'REGULARIZE' | 'TRANSFER' | 'PROMOTE' | 'RESIGN' | 'REHIRE'
export type ChangeStatus = 'PENDING' | 'EFFECTIVE' | 'CANCELLED'
export type ResignType = 'VOLUNTARY' | 'DISMISSAL' | 'CONTRACT_EXPIRED' | 'RETIREMENT' | 'OTHER'

export interface ChangeSnapshot {
  companyName?: string | null
  deptName?: string | null
  positionName?: string | null
  gradeName?: string | null
  managerName?: string | null
  status?: EmployeeStatus | null
  employmentType?: EmploymentType | null
  workLocation?: string | null
}

export interface ChangeRecord {
  id: number
  employeeId: number
  empNo: string
  employeeName: string
  deptName: string
  type: ChangeType
  status: ChangeStatus
  effectiveDate: string
  reason: string | null
  summary: string | null
  before: ChangeSnapshot | null
  after: ChangeSnapshot | null
  createdByName: string | null
  createdAt: string
  effectiveAt: string | null
  cancelledAt: string | null
}

export interface ChangeQuery {
  keyword?: string
  employeeId?: number | null
  type?: ChangeType | null
  status?: ChangeStatus | null
  effectiveFrom?: string | null
  effectiveTo?: string | null
}

export interface ChangePayload {
  evaluation?: string
  companyId?: number | null
  deptId?: number | null
  positionId?: number | null
  gradeId?: number | null
  managerId?: number | null
  workLocation?: string | null
  resignType?: ResignType | null
  resignReason?: string
  handoverTo?: number | null
  employmentType?: EmploymentType | null
  probationMonths?: number | null
}

export interface ChangeCreateForm {
  employeeId: number | null
  type: Exclude<ChangeType, 'ONBOARD'> | null
  effectiveDate: string | null
  reason: string
  payload: ChangePayload
}
