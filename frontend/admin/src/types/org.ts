export type PositionCategory = 'M' | 'P' | 'T' | 'S' | 'O'

export interface Company {
  id: number
  code: string
  name: string
  shortName: string
  creditCode: string
  legalPerson: string
  address: string
  status: number
  sort: number
  employeeCount: number
}

export type CompanyForm = Omit<Company, 'id' | 'employeeCount'>

export interface DeptNode {
  id: number
  type?: 'COMPANY' | 'DEPT'
  companyId: number
  parentId: number
  code: string
  name: string
  managerId: number | null
  managerName: string | null
  headcountBudget: number | null
  employeeCount: number
  status: number
  sort: number
  children?: DeptNode[]
}

export type Department = Omit<DeptNode, 'children' | 'type'>

export interface DeptForm {
  companyId: number | null
  parentId: number
  code: string
  name: string
  managerId: number | null
  headcountBudget: number | null
  sort: number | null
}

export interface DeptMoveForm {
  parentId: number
  sort: number
}

export interface Position {
  id: number
  code: string
  name: string
  category: PositionCategory
  deptId: number | null
  deptName: string | null
  description: string
  status: number
  sort: number
}

export type PositionForm = Omit<Position, 'id' | 'deptName'>

export interface PositionQuery {
  keyword?: string
  category?: PositionCategory | null
  deptId?: number | null
}

export interface Grade {
  id: number
  code: string
  name: string
  sequence: PositionCategory
  level: number
  sort: number
}

export type GradeForm = Omit<Grade, 'id'>
