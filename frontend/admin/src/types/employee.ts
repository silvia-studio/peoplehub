import type { ChangeRecord, ChangeType } from './change'

export type EmployeeStatus = 'PENDING' | 'PROBATION' | 'REGULAR' | 'RESIGNED'
export type EmploymentType = 'FULL_TIME' | 'PART_TIME' | 'INTERN' | 'OUTSOURCED' | 'REHIRED_RETIREE'
export type Gender = 'MALE' | 'FEMALE'
export type IdType = 'ID_CARD' | 'PASSPORT' | 'HK_MACAO_PASS' | 'TAIWAN_PASS' | 'FOREIGNER_PR'
export type Education = 'JUNIOR_HIGH' | 'HIGH_SCHOOL' | 'ASSOCIATE' | 'BACHELOR' | 'MASTER' | 'DOCTOR'
export type MaritalStatus = 'UNMARRIED' | 'MARRIED' | 'DIVORCED' | 'WIDOWED'
export type HouseholdType = 'URBAN' | 'RURAL'
export type AttachmentCategory = 'ID_CARD_COPY' | 'DIPLOMA' | 'RESIGNATION_CERT' | 'PHOTO' | 'OTHER'
export type SensitiveField = 'idNumber' | 'bankAccount' | 'mobile'

export interface EmployeeRecord {
  id: number
  empNo: string
  name: string
  gender: Gender
  mobile: string
  workEmail: string | null
  companyId: number
  companyName: string
  deptId: number
  deptName: string
  positionId: number | null
  positionName: string | null
  gradeId: number | null
  gradeName: string | null
  managerId: number | null
  managerName: string | null
  status: EmployeeStatus
  employmentType: EmploymentType
  hireDate: string
  probationEndDate: string | null
  regularDate: string | null
  resignDate: string | null
  workLocation: string | null
}

export interface EducationRecord {
  id?: number
  school: string
  major: string
  degree: Education | null
  startDate: string | null
  endDate: string | null
  fullTime: boolean
}

export interface Experience {
  id?: number
  company: string
  position: string
  startDate: string | null
  endDate: string | null
  leaveReason: string
}

export interface EmergencyContact {
  id?: number
  name: string
  relation: string
  mobile: string
}

export interface Assignment {
  id: number
  companyName: string
  deptName: string
  positionName: string | null
  gradeName: string | null
  managerName: string | null
  employmentType: EmploymentType
  effectiveFrom: string
  effectiveTo: string | null
  changeType: ChangeType
}

export interface PersonalInfo {
  name: string
  gender: Gender | null
  mobile: string
  workEmail: string | null
  idType: IdType | null
  idNumber: string | null
  birthDate: string | null
  nationality: string | null
  ethnicity: string | null
  maritalStatus: MaritalStatus | null
  politicalStatus: string | null
  highestEducation: Education | null
  householdType: HouseholdType | null
  householdAddress: string | null
  currentAddress: string | null
  personalEmail: string | null
  bankName: string | null
  bankAccount: string | null
  firstWorkDate: string | null
  remark: string | null
}

export interface EmployeeDetail extends EmployeeRecord, Omit<PersonalInfo, keyof EmployeeRecord> {
  age: number | null
  companySeniority: number | null
  probationMonths: number | null
  educations: EducationRecord[]
  experiences: Experience[]
  contacts: EmergencyContact[]
  assignments: Assignment[]
  changes: ChangeRecord[]
}

export interface EmployeeQuery {
  keyword?: string
  companyId?: number | null
  deptId?: number | null
  status?: EmployeeStatus[]
  employmentType?: EmploymentType | null
  hireDateFrom?: string | null
  hireDateTo?: string | null
}

export interface OnboardForm {
  name: string
  gender: Gender | null
  mobile: string
  workEmail: string
  idType: IdType
  idNumber: string
  birthDate: string | null
  companyId: number | null
  deptId: number | null
  positionId: number | null
  gradeId: number | null
  managerId: number | null
  employmentType: EmploymentType
  hireDate: string | null
  probationMonths: number
  workLocation: string
  highestEducation: Education | null
  remark: string
}

export interface EmployeeOption {
  id: number
  empNo: string
  name: string
  deptName: string
  positionName: string | null
  status: EmployeeStatus
}

export interface Attachment {
  id: number
  category: AttachmentCategory
  fileName: string
  size: number
  uploadedByName: string
  createdAt: string
}

export interface ImportRow {
  rowNo: number
  name: string
  empNo?: string
  mobile: string
  deptName: string
  errors: string[]
}

export interface ImportPreview {
  token: string
  total: number
  validCount: number
  invalidCount: number
  rows: ImportRow[]
}
