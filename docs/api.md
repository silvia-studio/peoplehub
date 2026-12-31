# PeopleHub V1 API 约定

- 基础路径：`/api`；除 `/api/auth/login`、`/api/auth/refresh` 外均需 `Authorization: Bearer <accessToken>`。
- 在线文档：启动后端后访问 `/swagger-ui.html`。
- 时间格式：日期 `yyyy-MM-dd`，时间 `yyyy-MM-dd HH:mm:ss`（Asia/Shanghai）。

## 统一返回

```json
{ "code": 0, "message": "ok", "data": {} }
```

| HTTP | code | 说明 |
|---|---|---|
| 200 | 0 | 成功 |
| 400 | 400 | 参数校验 / 业务规则失败，`message` 可直接展示 |
| 401 | 401 | 未登录或令牌过期（前端应先尝试 refresh，失败再跳登录页） |
| 403 | 403 | 无权限 |
| 404 | 404 | 资源不存在 |
| 500 | 500 | 服务器错误 |

分页结构：`{ "records": [], "total": 0, "page": 1, "size": 20 }`，分页参数 `page`（从 1 开始）、`size`。

## 枚举

| 枚举 | 值 |
|---|---|
| 员工状态 `EmployeeStatus` | `PENDING` 待入职 · `PROBATION` 试用期 · `REGULAR` 正式 · `RESIGNED` 已离职 |
| 用工类型 `EmploymentType` | `FULL_TIME` 全职 · `PART_TIME` 兼职 · `INTERN` 实习 · `OUTSOURCED` 劳务派遣 · `REHIRED_RETIREE` 退休返聘 |
| 性别 `Gender` | `MALE` · `FEMALE` |
| 证件类型 `IdType` | `ID_CARD` 居民身份证 · `PASSPORT` 护照 · `HK_MACAO_PASS` 港澳居民来往内地通行证 · `TAIWAN_PASS` 台湾居民来往大陆通行证 · `FOREIGNER_PR` 外国人永久居留身份证 |
| 异动类型 `ChangeType` | `ONBOARD` 入职 · `REGULARIZE` 转正 · `TRANSFER` 调岗 · `PROMOTE` 晋升/调级 · `RESIGN` 离职 · `REHIRE` 再入职 |
| 异动状态 `ChangeStatus` | `PENDING` 待生效 · `EFFECTIVE` 已生效 · `CANCELLED` 已撤销 |
| 离职类型 `ResignType` | `VOLUNTARY` 主动离职 · `DISMISSAL` 公司辞退 · `CONTRACT_EXPIRED` 合同到期不续签 · `RETIREMENT` 退休 · `OTHER` 其他 |
| 合同类型 `ContractType` | `FIXED_TERM` 固定期限 · `OPEN_ENDED` 无固定期限 · `PROJECT_BASED` 以完成一定工作任务为期限 · `INTERNSHIP` 实习协议 · `LABOR_SERVICE` 劳务协议 |
| 合同状态 `ContractStatus` | `ACTIVE` 生效中 · `EXPIRED` 已到期 · `RENEWED` 已续签 · `TERMINATED` 已解除 |
| 岗位序列 `PositionCategory` | `M` 管理 · `P` 专业 · `T` 技术 · `S` 销售 · `O` 操作 |
| 数据范围 `DataScope` | `ALL` 全部 · `COMPANY` 本法人主体 · `DEPT_AND_CHILDREN` 本部门及下级 · `DEPT` 仅本部门 · `SELF` 仅本人 · `CUSTOM` 自定义部门 |
| 学历 `Education` | `JUNIOR_HIGH` 初中及以下 · `HIGH_SCHOOL` 高中/中专 · `ASSOCIATE` 大专 · `BACHELOR` 本科 · `MASTER` 硕士 · `DOCTOR` 博士 |

## 权限码

| 分组 | 权限码 |
|---|---|
| 首页 | `dashboard:view` |
| 组织 | `org:view`、`org:edit` |
| 员工 | `employee:view`、`employee:create`（办理入职）、`employee:edit`、`employee:export`、`employee:import`、`employee:sensitive`（查看敏感字段明文） |
| 异动 | `change:view`、`change:create`、`change:cancel` |
| 合同 | `contract:view`、`contract:edit` |
| 系统 | `system:user`、`system:role`、`system:audit` |

`GET /api/system/permissions` 返回 `[{ "group": "员工", "items": [{ "code": "employee:view", "name": "查看员工" }] }]`。

---

## 1. 认证 `/api/auth`

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| POST | `/login` | `{ username, password }` | `{ accessToken, refreshToken, expiresIn }`（秒）；连续 5 次失败锁定 15 分钟 |
| POST | `/refresh` | `{ refreshToken }` | 同上（旧 refreshToken 作废） |
| POST | `/logout` | `{ refreshToken }` | `null` |
| GET | `/me` | - | `{ userId, username, displayName, employeeId, roles: [code], permissions: [code], superAdmin }` |
| PUT | `/password` | `{ oldPassword, newPassword }` | `null`（新密码 ≥ 8 位，含字母和数字） |

## 2. 组织 `/api/org`

### 法人主体 companies
字段：`id, code, name, shortName, creditCode（统一社会信用代码）, legalPerson, address, status(1 启用/0 停用), sort, employeeCount`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/companies` | 全部列表（按 sort） |
| POST | `/companies` | 新建 |
| PUT | `/companies/{id}` | 修改 |
| DELETE | `/companies/{id}` | 有部门或员工时拒绝 |

### 部门 departments
树节点：`id, companyId, parentId(顶级为 0), code, name, managerId, managerName, headcountBudget（编制）, employeeCount（含下级在职人数）, status, sort, children[]`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/departments/tree?companyId=` | 不传 companyId 时返回以法人主体为根的森林：根节点为 `{ id: -companyId, type: "COMPANY", name, children }`，部门节点 `type: "DEPT"` |
| GET | `/departments/{id}` | 详情 |
| POST | `/departments` | `{ companyId, parentId, code, name, managerId?, headcountBudget?, sort? }` |
| PUT | `/departments/{id}` | 同上（不可修改 companyId） |
| PUT | `/departments/{id}/move` | `{ parentId, sort }`，不能移动到自身下级 |
| DELETE | `/departments/{id}` | 有下级部门或在职员工时拒绝 |

### 岗位 positions
字段：`id, code, name, category, deptId?, deptName, description, status, sort`

`GET /positions?keyword=&category=&deptId=`（列表）· `POST /positions` · `PUT /positions/{id}` · `DELETE /positions/{id}`（有员工使用时拒绝）

### 职级 grades
字段：`id, code（如 P5）, name（如 高级工程师）, sequence（序列，同 PositionCategory）, level（数字）, sort`

`GET /grades` · `POST /grades` · `PUT /grades/{id}` · `DELETE /grades/{id}`

## 3. 员工 `/api/employees`

### 花名册
`GET /employees?page&size&keyword（姓名/工号/手机号）&companyId&deptId（含下级）&status（可逗号分隔多个）&employmentType&hireDateFrom&hireDateTo`

记录：`id, empNo, name, gender, mobile（脱敏 138****8000）, workEmail, companyId, companyName, deptId, deptName, positionId, positionName, gradeId, gradeName, managerId, managerName, status, employmentType, hireDate, probationEndDate, regularDate, resignDate, workLocation`

默认（不传 status）只返回 `PENDING, PROBATION, REGULAR`。

### 详情
`GET /employees/{id}` 返回上述字段 +
`idType, idNumber（脱敏）, birthDate, age, nationality, ethnicity, maritalStatus(UNMARRIED/MARRIED/DIVORCED/WIDOWED), politicalStatus, highestEducation, householdType(URBAN/RURAL), householdAddress, currentAddress, personalEmail, bankName, bankAccount（脱敏）, firstWorkDate, companySeniority（司龄，年，1 位小数）, probationMonths, remark`
以及：
- `educations: [{ id, school, major, degree(Education), startDate, endDate, fullTime }]`
- `experiences: [{ id, company, position, startDate, endDate, leaveReason }]`
- `contacts: [{ id, name, relation, mobile }]`
- `assignments`（任职历史，按生效日期倒序）`: [{ id, companyName, deptName, positionName, gradeName, managerName, employmentType, effectiveFrom, effectiveTo, changeType }]`
- `changes`（异动时间线）同异动列表记录结构

### 办理入职
`POST /employees`

```json
{
  "name": "张三", "gender": "MALE", "mobile": "13800138000", "workEmail": "zs@corp.com",
  "idType": "ID_CARD", "idNumber": "110101199003077777", "birthDate": "1990-03-07",
  "companyId": 1, "deptId": 3, "positionId": 2, "gradeId": 5, "managerId": 10,
  "employmentType": "FULL_TIME", "hireDate": "2027-01-04", "probationMonths": 3,
  "workLocation": "上海", "highestEducation": "BACHELOR", "remark": ""
}
```
- 身份证会校验 18 位格式与校验码，并自动带出出生日期、性别；证件号/手机号在全公司唯一（在职员工）。
- 工号自动生成（`PH` + 6 位流水）。
- `hireDate` 晚于今天 → 状态 `PENDING`，到期自动生效；否则立即生效为 `PROBATION`（试用期 0 个月则为 `REGULAR`）。
- 同时生成一条 `ONBOARD` 异动记录与首条任职记录。返回员工详情。

### 其它
| 方法 | 路径 | 说明 |
|---|---|---|
| PUT | `/employees/{id}` | 修改个人信息（不含组织/岗位/状态，这些只能走异动）。字段同详情中的个人信息部分；`idNumber`、`bankAccount` 传空或含 `*` 时视为不修改 |
| PUT | `/employees/{id}/educations` | 整体替换 `[{ school, major, degree, startDate, endDate, fullTime }]` |
| PUT | `/employees/{id}/experiences` | 整体替换 |
| PUT | `/employees/{id}/contacts` | 整体替换 |
| GET | `/employees/{id}/sensitive?field=idNumber\|bankAccount\|mobile` | 返回明文字符串；需 `employee:sensitive`，每次调用写审计日志 |
| GET | `/employees/options?keyword=&limit=20` | 选择器：`[{ id, empNo, name, deptName, positionName, status }]`（仅在职） |
| GET | `/employees/{id}/attachments` | `[{ id, category(ID_CARD_COPY/DIPLOMA/RESIGNATION_CERT/PHOTO/OTHER), fileName, size, uploadedByName, createdAt }]` |
| POST | `/employees/{id}/attachments` | multipart：`file`、`category`；≤ 10MB |
| GET | `/attachments/{id}/download` | 文件流 |
| DELETE | `/attachments/{id}` | 删除 |
| GET | `/employees/export` | 参数同花名册，返回 xlsx（需 `employee:export`，写审计日志） |
| GET | `/employees/import/template` | 下载导入模板 xlsx |
| POST | `/employees/import/preview` | multipart `file` → `{ token, total, validCount, invalidCount, rows: [{ rowNo, name, empNo?, mobile, deptName, errors: [string] }] }` |
| POST | `/employees/import/commit` | `{ token }` → `{ imported }`；仅导入校验通过的行，token 30 分钟有效 |

## 4. 人事异动 `/api/changes`

列表记录：`id, employeeId, empNo, employeeName, deptName, type, status, effectiveDate, reason, summary（如 "研发部/后端工程师 → 产品部/产品经理"）, before, after（对象，见下）, createdByName, createdAt, effectiveAt, cancelledAt`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/changes?page&size&keyword&employeeId&type&status&effectiveFrom&effectiveTo` | 分页 |
| GET | `/changes/{id}` | 详情 |
| POST | `/changes` | 创建（见下） |
| POST | `/changes/{id}/cancel` | `{ reason }`，仅 `PENDING` 可撤销 |

`POST /changes`：

```json
{ "employeeId": 1, "type": "TRANSFER", "effectiveDate": "2027-02-01", "reason": "业务调整", "payload": { } }
```

| type | payload | 规则 |
|---|---|---|
| `REGULARIZE` | `{ "evaluation": "表现优秀" }` | 仅 `PROBATION`；生效后状态 `REGULAR`，写入 `regularDate` |
| `TRANSFER` | `{ "companyId", "deptId", "positionId", "gradeId?", "managerId?", "workLocation?" }` | 在职（试用/正式）；跨法人主体调动会提示需重签合同 |
| `PROMOTE` | `{ "gradeId", "positionId?" }` | 在职 |
| `RESIGN` | `{ "resignType", "resignReason", "handoverTo?" }` | 在职或待入职；`effectiveDate` 为最后工作日；生效后状态 `RESIGNED`，关闭生效中的合同 |
| `REHIRE` | `{ "companyId", "deptId", "positionId", "gradeId?", "managerId?", "employmentType", "probationMonths" }` | 仅 `RESIGNED`；沿用原工号 |

- `effectiveDate` ≤ 今天 → 立即生效（`EFFECTIVE`）；否则 `PENDING`，每天 00:05 由定时任务执行到期异动（幂等）。
- 同一员工同时只能有一条 `PENDING` 异动（需先撤销或等待生效）。
- 生效时关闭当前任职记录（`effectiveTo = effectiveDate - 1`）并新增一条任职记录。
- `before` / `after`：`{ companyName, deptName, positionName, gradeName, managerName, status, employmentType, workLocation }` 中与本次相关的字段。

## 5. 劳动合同 `/api/contracts`

记录：`id, employeeId, empNo, employeeName, deptName, companyId, companyName（签约主体）, contractNo, type, status, startDate, endDate（无固定期限为 null）, signDate, signSeq（第几次签订）, daysToExpire, suggestOpenEnded（已连续签订两次固定期限，按《劳动合同法》第十四条续签时应订立无固定期限合同）, terminateDate, terminateReason, remark, previousId`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/contracts?page&size&keyword&employeeId&companyId&type&status&expiringWithinDays` | `expiringWithinDays` 仅返回 ACTIVE 且将在 N 天内到期的 |
| GET | `/contracts/{id}` | 详情 |
| POST | `/contracts` | `{ employeeId, companyId, contractNo?, type, startDate, endDate?, signDate, remark? }`；同一员工只能有一份 `ACTIVE` 合同；`FIXED_TERM` 必须有 endDate；`contractNo` 为空自动生成 |
| PUT | `/contracts/{id}` | 修改（仅 ACTIVE） |
| POST | `/contracts/{id}/renew` | `{ type, startDate, endDate?, signDate, contractNo? }` → 新合同（`signSeq + 1`），原合同 `RENEWED` |
| POST | `/contracts/{id}/terminate` | `{ terminateDate, reason }` |

到期的 ACTIVE 合同由每日定时任务置为 `EXPIRED`。

## 6. 首页 `/api/dashboard`

- `GET /summary` →
```json
{
  "activeCount": 120, "probationCount": 12, "pendingOnboardCount": 3,
  "monthOnboard": 5, "monthResign": 2, "monthTurnoverRate": 1.65,
  "byCompany": [{ "name": "星河科技（上海）", "count": 80 }],
  "byDept": [{ "name": "研发中心", "count": 40 }],
  "byEmploymentType": [{ "name": "FULL_TIME", "count": 100 }],
  "trend": [{ "month": "2026-01", "onboard": 3, "resign": 1, "headcount": 110 }]
}
```
  - 月离职率 = 本月离职人数 ÷ ((月初在职 + 月末在职) ÷ 2) × 100，保留 2 位
  - `trend` 为近 12 个月
- `GET /todos` →
```json
{
  "probationDue":   [{ "employeeId", "name", "deptName", "date", "days" }],
  "contractExpiring": [{ "contractId", "employeeId", "name", "deptName", "date", "days" }],
  "pendingChanges": [{ "changeId", "employeeId", "name", "type", "date", "days" }],
  "pendingOnboard": [{ "employeeId", "name", "deptName", "date", "days" }]
}
```
  试用期 30 天内到期、合同 60 天内到期、30 天内待生效异动、待入职。均受数据范围限制。

## 7. 系统 `/api/system`

### 用户 users
记录：`id, username, displayName, employeeId, employeeName, status(1/0), roles: [{ id, name }], lastLoginAt, lockedUntil, createdAt`

`GET /users?page&size&keyword` · `POST /users { username, displayName, password, employeeId?, roleIds, status }` · `PUT /users/{id} { displayName, employeeId?, roleIds, status }` · `PUT /users/{id}/reset-password { password }` · `DELETE /users/{id}`（不能删除自己 / 内置 admin）

### 角色 roles
记录：`id, code, name, description, builtin, dataScope, customDeptIds: [], permissions: [code], userCount`

`GET /roles` · `GET /roles/{id}` · `POST /roles` · `PUT /roles/{id}` · `DELETE /roles/{id}`（内置或仍有用户时拒绝）· `GET /permissions`

### 审计日志 audit-logs
`GET /audit-logs?page&size&username&module&action&success&from&to` →
`{ id, userId, username, module, action, target, method, uri, ip, userAgent, success, errorMessage, durationMs, createdAt }`

## 8. 数据范围说明

所有员工、异动、合同、首页统计接口都按当前用户角色的数据范围过滤（多个角色取并集）：

| 范围 | 可见员工 |
|---|---|
| `ALL` | 全部 |
| `COMPANY` | 与本人同一法人主体 |
| `DEPT_AND_CHILDREN` | 本人所在部门及全部下级部门 |
| `DEPT` | 本人所在部门 |
| `SELF` | 仅本人 |
| `CUSTOM` | 角色上配置的部门（含下级） |

用户未绑定员工时，`COMPANY / DEPT* / SELF` 范围视为看不到任何员工。
