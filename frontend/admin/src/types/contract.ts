export type ContractType = 'FIXED_TERM' | 'OPEN_ENDED' | 'PROJECT_BASED' | 'INTERNSHIP' | 'LABOR_SERVICE'
export type ContractStatus = 'ACTIVE' | 'EXPIRED' | 'RENEWED' | 'TERMINATED'

export interface Contract {
  id: number
  employeeId: number
  empNo: string
  employeeName: string
  deptName: string
  companyId: number
  companyName: string
  contractNo: string
  type: ContractType
  status: ContractStatus
  startDate: string
  endDate: string | null
  signDate: string
  signSeq: number
  daysToExpire: number | null
  suggestOpenEnded: boolean
  terminateDate: string | null
  terminateReason: string | null
  remark: string | null
  previousId: number | null
}

export interface ContractQuery {
  keyword?: string
  employeeId?: number | null
  companyId?: number | null
  type?: ContractType | null
  status?: ContractStatus | null
  expiringWithinDays?: number | null
}

export interface ContractForm {
  employeeId: number | null
  companyId: number | null
  contractNo: string
  type: ContractType
  startDate: string | null
  endDate: string | null
  signDate: string | null
  remark: string
}

export interface ContractRenewForm {
  type: ContractType
  startDate: string | null
  endDate: string | null
  signDate: string | null
  contractNo: string
}

export interface ContractTerminateForm {
  terminateDate: string | null
  reason: string
}
