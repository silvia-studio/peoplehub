# PeopleHub

PeopleHub 是一套开源的企业级人事管理系统（eHR），覆盖多法人组织架构、员工全生命周期档案、可配置审批流、考勤假期、中国大陆薪资核算（五险一金与个税累计预扣）、招聘看板、绩效考核、员工自助端 H5 及飞书/钉钉/企业微信 Webhook 消息集成，并支持多租户 SaaS 管理。

- **后端**：Java 21 · Spring Boot 3.3 · MyBatis-Plus · Flyway · Spring Security (JWT) · Apache POI · H2 / MySQL 8
- **管理端**：Vue 3.5 · Vite · TypeScript · Naive UI 2
- **员工自助端 H5**：Vue 3.5 · Vite · TypeScript
- **部署**：Docker Compose · Nginx · GitHub Actions CI

---

## 界面预览

### 登录页
![登录页](./docs/screenshots/01-login.png)

### 工作台
![工作台](./docs/screenshots/02-dashboard.png)

### 组织架构
![组织架构](./docs/screenshots/03-org.png)

### 员工花名册
![员工花名册](./docs/screenshots/04-employees.png)

### 薪资核算
![薪资核算](./docs/screenshots/05-payroll.png)

### 招聘看板
![招聘看板](./docs/screenshots/06-recruit.png)

### 员工自助端 H5
<p>
  <img src="./docs/screenshots/07-h5-home.png" width="260" alt="H5 首页" />
  <img src="./docs/screenshots/08-h5-payslip.png" width="260" alt="H5 电子工资条" />
</p>

---

## 功能模块

| 模块 | 说明 |
|---|---|
| **工作台** | 在职 / 试用期 / 待入职 / 本月入离职 / 月离职率统计，近 12 个月趋势图，人员分布，试用期/合同到期与待生效异动提醒 |
| **组织架构** | 多法人主体管理、物化路径部门树（防环移动、负责人与编制统计）、岗位管理、职级体系 |
| **员工档案** | 花名册多维筛选与 Excel 批量导入导出、入职办理（18 位身份证校验与信息解析）、档案详情与附件管理、敏感字段加密存储与默认脱敏（查看明文留痕审计） |
| **人事异动** | 入职、转正、调岗、晋升、离职、再入职统一由异动单驱动，支持未来日期预约生效（定时任务幂等执行）与撤销，完整保留任职历史 |
| **劳动合同** | 合同签订/续签/解除、60 天内到期预警、连续两次固定期限合同续签提醒 |
| **审批中心** | 可配置流程模板（支持条件节点与直属上级/部门负责人/指定角色解析），支持同意、驳回、转交、撤回 |
| **假期管理** | 内置 7 类假期，支持法定年假按工龄自动发放、半天粒度请假、自动跳过周末与节假日、审批冻结与余额流水 |
| **考勤管理** | 班次与节假日日历、打卡、加班申请（调休自动折算余额）、每日明细重算、月度汇总与锁定 |
| **薪资核算** | 城市社保公积金方案（含基数上下限）、薪资档案与专项附加扣除、个税年度累计预扣法、联动考勤缺勤与加班、批次试算 → 锁定 → 发放 |
| **员工自助 H5** | 移动端上下班打卡、假期余额与请假申请、待办审批、二次密码校验查看电子工资条 |
| **招聘看板** | 在招职位管理、5 列候选人看板流转、Offer 候选人一键转入职 |
| **绩效考核** | 考核周期自动生成全员评审单、员工自评、上级评分与等级评定（S/A/B/C/D） |
| **通知与任务中心** | 站内通知中心 + SSE 实时推送（审批终态与任务完成自动触达），通用异步 Excel 导入任务引擎（SPI 扩展、CAS 防重、实时进度、失败明细与错误文件下载） |
| **系统与平台** | 用户管理、RBAC + 6 档数据范围权限、全量操作审计日志、多租户席位配额管理、飞书/钉钉/企业微信 Webhook 集成与投递日志 |

---

## 快速开始

### 1. 后端（默认 H2 本地文件库）

```bash
cd backend
mvn spring-boot:run
```

- 接口地址：`http://localhost:8080/api`
- OpenAPI 文档：`http://localhost:8080/swagger-ui.html`
- 运行测试：`mvn test`

### 2. 管理端前端

```bash
cd frontend/admin
npm install
npm run dev
```

访问 `http://localhost:5173`（Vite 已代理 `/api` 至 `http://localhost:8080`）。

### 3. 员工自助端 H5

```bash
cd frontend/h5
npm install
npm run dev
```

访问 `http://localhost:5174`。

### 4. Docker Compose 部署（MySQL 8）

```bash
cp .env.example .env
# 修改 .env 中的数据库密码、JWT 密钥与加密密钥
docker compose up -d --build
```

访问 `http://localhost:8088`。

---

## 默认演示账号

当 `PEOPLEHUB_DEMO_DATA=true` 时自动初始化：

| 角色 | 用户名 | 密码 | 数据范围 |
|---|---|---|---|
| 超级管理员 | `admin` | `Admin1234` | 全部 |
| 人事经理 | `hr` | `Hr123456` | 全部 |
| 研发总监 | `rd_mgr` | `Mgr12345` | 仅研发中心及下级部门 |

---

## 安全设计

- **认证**：BCrypt 密码哈希、JWT Access Token + 一次性轮换 Refresh Token、连续 5 次登录失败自动锁定 15 分钟
- **权限**：RBAC 功能权限 + 数据范围隔离（`ALL` / `COMPANY` / `DEPT_AND_CHILDREN` / `DEPT` / `SELF` / `CUSTOM`）
- **隐私与审计**：手机号、身份证号、银行卡号采用 `AES-256-GCM` 加密存储并结合 HMAC 摘要检索；接口默认脱敏返回，查看敏感明文及电子工资条均需校验并写入审计日志

## 项目结构

```text
peoplehub/
├── backend/                  # Spring Boot 3 后端（Flyway 迁移、模块化单体）
├── frontend/
│   ├── admin/                # Vue 3 + Naive UI 管理端
│   └── h5/                   # Vue 3 员工自助端 H5
├── docs/
│   ├── api.md                # API 接口约定
│   └── screenshots/          # 界面截图
├── docker-compose.yml        # MySQL 8 + 后端 + Nginx 部署编排
└── .github/workflows/ci.yml  # GitHub Actions CI
```

## 文档

- 接口约定：[docs/api.md](./docs/api.md)
