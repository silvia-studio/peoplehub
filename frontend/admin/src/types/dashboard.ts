import type { NameCount } from './common'
import type { ChangeType } from './change'

export interface TrendPoint {
  month: string
  onboard: number
  resign: number
  headcount: number
}

export interface DashboardSummary {
  activeCount: number
  probationCount: number
  pendingOnboardCount: number
  monthOnboard: number
  monthResign: number
  monthTurnoverRate: number
  byCompany: NameCount[]
  byDept: NameCount[]
  byEmploymentType: NameCount[]
  trend: TrendPoint[]
}

export interface TodoItem {
  employeeId: number
  name: string
  deptName?: string
  date: string
  days: number
  contractId?: number
  changeId?: number
  type?: ChangeType
}

export interface DashboardTodos {
  probationDue: TodoItem[]
  contractExpiring: TodoItem[]
  pendingChanges: TodoItem[]
  pendingOnboard: TodoItem[]
}
