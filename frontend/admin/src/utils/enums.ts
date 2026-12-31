/** Enum label maps (Chinese) and tag types, aligned with docs/api.md. */
export type TagType = 'default' | 'primary' | 'info' | 'success' | 'warning' | 'error'

export interface EnumItem {
  label: string
  type?: TagType
}

export type EnumMap = Record<string, EnumItem>

export const EmployeeStatusMap: EnumMap = {
  PENDING: { label: '待入职', type: 'info' },
  PROBATION: { label: '试用期', type: 'warning' },
  REGULAR: { label: '正式', type: 'success' },
  RESIGNED: { label: '已离职', type: 'default' }
}

export const EmploymentTypeMap: EnumMap = {
  FULL_TIME: { label: '全职', type: 'primary' },
  PART_TIME: { label: '兼职', type: 'info' },
  INTERN: { label: '实习', type: 'warning' },
  OUTSOURCED: { label: '劳务派遣', type: 'default' },
  REHIRED_RETIREE: { label: '退休返聘', type: 'default' }
}

export const GenderMap: EnumMap = {
  MALE: { label: '男' },
  FEMALE: { label: '女' }
}

export const IdTypeMap: EnumMap = {
  ID_CARD: { label: '居民身份证' },
  PASSPORT: { label: '护照' },
  HK_MACAO_PASS: { label: '港澳居民来往内地通行证' },
  TAIWAN_PASS: { label: '台湾居民来往大陆通行证' },
  FOREIGNER_PR: { label: '外国人永久居留身份证' }
}

export const ChangeTypeMap: EnumMap = {
  ONBOARD: { label: '入职', type: 'success' },
  REGULARIZE: { label: '转正', type: 'primary' },
  TRANSFER: { label: '调岗', type: 'info' },
  PROMOTE: { label: '晋升/调级', type: 'warning' },
  RESIGN: { label: '离职', type: 'error' },
  REHIRE: { label: '再入职', type: 'success' }
}

export const ChangeStatusMap: EnumMap = {
  PENDING: { label: '待生效', type: 'warning' },
  EFFECTIVE: { label: '已生效', type: 'success' },
  CANCELLED: { label: '已撤销', type: 'default' }
}

export const ResignTypeMap: EnumMap = {
  VOLUNTARY: { label: '主动离职' },
  DISMISSAL: { label: '公司辞退' },
  CONTRACT_EXPIRED: { label: '合同到期不续签' },
  RETIREMENT: { label: '退休' },
  OTHER: { label: '其他' }
}

export const ContractTypeMap: EnumMap = {
  FIXED_TERM: { label: '固定期限', type: 'primary' },
  OPEN_ENDED: { label: '无固定期限', type: 'success' },
  PROJECT_BASED: { label: '以完成一定工作任务为期限', type: 'info' },
  INTERNSHIP: { label: '实习协议', type: 'warning' },
  LABOR_SERVICE: { label: '劳务协议', type: 'default' }
}

export const ContractStatusMap: EnumMap = {
  ACTIVE: { label: '生效中', type: 'success' },
  EXPIRED: { label: '已到期', type: 'error' },
  RENEWED: { label: '已续签', type: 'info' },
  TERMINATED: { label: '已解除', type: 'default' }
}

export const PositionCategoryMap: EnumMap = {
  M: { label: '管理', type: 'primary' },
  P: { label: '专业', type: 'info' },
  T: { label: '技术', type: 'success' },
  S: { label: '销售', type: 'warning' },
  O: { label: '操作', type: 'default' }
}

export const DataScopeMap: EnumMap = {
  ALL: { label: '全部' },
  COMPANY: { label: '本法人主体' },
  DEPT_AND_CHILDREN: { label: '本部门及下级' },
  DEPT: { label: '仅本部门' },
  SELF: { label: '仅本人' },
  CUSTOM: { label: '自定义部门' }
}

export const EducationMap: EnumMap = {
  JUNIOR_HIGH: { label: '初中及以下' },
  HIGH_SCHOOL: { label: '高中/中专' },
  ASSOCIATE: { label: '大专' },
  BACHELOR: { label: '本科' },
  MASTER: { label: '硕士' },
  DOCTOR: { label: '博士' }
}

export const MaritalStatusMap: EnumMap = {
  UNMARRIED: { label: '未婚' },
  MARRIED: { label: '已婚' },
  DIVORCED: { label: '离异' },
  WIDOWED: { label: '丧偶' }
}

export const HouseholdTypeMap: EnumMap = {
  URBAN: { label: '城镇' },
  RURAL: { label: '农村' }
}

export const AttachmentCategoryMap: EnumMap = {
  ID_CARD_COPY: { label: '身份证复印件', type: 'info' },
  DIPLOMA: { label: '学历证书', type: 'primary' },
  RESIGNATION_CERT: { label: '离职证明', type: 'warning' },
  PHOTO: { label: '照片', type: 'success' },
  OTHER: { label: '其他', type: 'default' }
}

export const EnableStatusMap: EnumMap = {
  '1': { label: '启用', type: 'success' },
  '0': { label: '停用', type: 'default' }
}

export function enumLabel(map: EnumMap, value: string | number | null | undefined, fallback = '-'): string {
  if (value === null || value === undefined || value === '') return fallback
  return map[String(value)]?.label ?? String(value)
}

export function enumOptions(map: EnumMap): { label: string; value: string }[] {
  return Object.entries(map).map(([value, item]) => ({ label: item.label, value }))
}

export const enableStatusOptions = [
  { label: '启用', value: 1 },
  { label: '停用', value: 0 }
]
