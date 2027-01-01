# Java 前后端分离项目免费/低成本云端部署指南

这是一份面向 **Java（Spring Boot）+ 前端（Vue / React + Vite）** 前后端分离项目的通用开源部署教程。无论你采用 Monorepo（前后端在同一仓库）还是多仓库结构，都可以按本指南以 **\$0 或极低成本** 完成从数据库、后端容器到多端静态前端的完整上线、联调、域名绑定与暂停控费。

> 提示：文中示例使用 `your-app`、`backend/`、`frontend/admin/`、`frontend/h5/`、`example.com` 等占位符，请替换为你的实际项目名、目录和域名。  
> 平台免费额度与界面文字会随时间微调（本文基于 2026 年底～2027 年初实测经验整理），操作时请以各平台官方控制台为准。

---

## 目录

1. [架构总览与典型目录结构](#1-架构总览与典型目录结构)
2. [平台选型对比矩阵](#2-平台选型对比矩阵)
3. [部署前代码适配清单](#3-部署前代码适配清单)
4. [Step 1：部署数据库（TiDB Cloud Starter）](#4-step-1部署数据库tidb-cloud-starter)
5. [Step 2：部署后端 — Railway 详细步骤](#5-step-2部署后端--railway-详细步骤)
6. [Step 3：部署后端 — Render 详细步骤](#6-step-3部署后端--render-详细步骤)
7. [Step 4：部署前端 — Cloudflare Pages 详细步骤](#7-step-4部署前端--cloudflare-pages-详细步骤)
8. [Step 5：部署前端 — Vercel 详细步骤](#8-step-5部署前端--vercel-详细步骤)
9. [联调验证与常见报错速查](#9-联调验证与常见报错速查)
10. [域名规划、安全习惯与成本控制（含暂停不删）](#10-域名规划安全习惯与成本控制含暂停不删)
11. [附录：可直接复制的配置模板](#11-附录可直接复制的配置模板)

---

## 1. 架构总览与典型目录结构

核心原则：**前后端解耦 + 无状态后端 + 敏感配置全部走环境变量 + 严控 JVM 内存以适配 512MB 免费/低配容器**。

```mermaid
flowchart LR
  User["浏览器 / 手机端"] --> Admin["管理端 SPA (Cloudflare Pages / Vercel)"]
  User --> H5["移动端 / H5 SPA (Vercel / Cloudflare Pages)"]
  Admin -- "HTTPS + CORS (VITE_API_BASE)" --> API["Spring Boot API 容器 (Railway / Render)"]
  H5 -- "HTTPS + CORS (VITE_API_BASE)" --> API
  API -- "JDBC + TLS (4000 / 3306)" --> DB["云数据库 (TiDB Cloud Starter / MySQL)"]
```

常见 Monorepo 目录结构示例：

```text
your-app/
├── backend/                  # Spring Boot + Maven/Gradle + Dockerfile
│   ├── Dockerfile
│   └── src/main/resources/
│       ├── application.yml
│       └── application-prod.yml
├── frontend/
│   ├── admin/                # 管理后台 (Vue/React + Vite)
│   │   ├── public/_redirects # Cloudflare Pages SPA 回退
│   │   └── vercel.json       # Vercel History 模式 SPA 回退（按需）
│   └── h5/                   # 员工端 / 移动端 (Vue/React + Vite)
└── docker-compose.yml        # 本地开发环境（可选）
```

---

## 2. 平台选型对比矩阵

### 2.1 数据库层（最重要：先确认 SQL 方言）

> **核心避坑**：如果你的项目使用的是 **MySQL 8** 驱动与 SQL 语法（如 `AUTO_INCREMENT`、反引号 `` ` ``、`flyway-mysql`），**不能直接切换到 Neon 或 Supabase**（两者都是 PostgreSQL），否则需要重写迁移脚本并替换驱动。

| 方案 | 协议/方言 | 免费额度特点 | 优点 | 注意事项 |
| --- | --- | --- | --- | --- |
| **TiDB Cloud Starter**（推荐 MySQL 系） | MySQL 兼容 | Serverless 免费额度，空闲自动缩容到 0 | 无需改 SQL，自带 SQL Editor，按量计费零闲置成本 | 端口 `4000`，**强制 TLS**（需 `sslMode=VERIFY_IDENTITY`） |
| **Railway 内置 MySQL** | MySQL 8 | 共用每月免费/试用额度 | 与同项目后端走内网，延迟极低 | 容器常驻会持续消耗额度 |
| **Neon / Supabase**（仅 PostgreSQL 系） | PostgreSQL | 免费层友好、生态完善 | Postgres 项目的首选 | 不兼容 MySQL 驱动与 SQL |
| **H2 文件/内存库** | 嵌入式（可选 `MODE=MySQL`） | 无外部依赖 | 最快跑通演示 | 容器重启/重部署会丢数据（除非挂 Volume），仅限演示 |

### 2.2 后端层（Spring Boot 容器）

Java Spring Boot 常规启动占用 250～450MB 内存，选平台时重点关注 **内存上限（至少 512MB）**、**是否休眠** 和 **计费方式**。

| 平台 | 内存上限 | 计费模式 | 休眠与冷启动 | 适合场景 |
| --- | --- | --- | --- | --- |
| **Railway** | 免费/试用通常 512MB 起 | 按量扣费（含月度试用/免费额度） | 启动和唤醒较快，可按需开启 Serverless 休眠 | **日常联调 / 主演示后端** |
| **Render Free** | 512MB | 长期免费（有月度免费小时数） | 空闲 **15 分钟**休眠；Spring Boot 冷启动较慢（首次启动约 1.5～3 分钟，唤醒通常 30～90 秒） | **备用后端 / 长期免费挂着演示** |
| **Oracle Cloud Always Free ARM**（进阶） | 最高 12GB+（ARM 实例） | 长期免费 | 不休眠 | 愿意折腾 Linux/Nginx/Docker 自建的进阶用户 |

> 其他平台常见避坑提示：
> - 不少 PaaS 的 256MB 免费容器（例如部分轻量免费层）跑 Spring Boot 极易 OOM；
> - 一些曾经免费跑 Docker 的平台已收紧免费层（如转向付费订阅或需要绑卡）；
> - Google Colab 等 Notebook 环境会定时回收、无固定公网域名，**不适合**长期托管后端服务。

### 2.3 前端层（纯静态托管）

| 平台 | 商用条款 | 静态流量 | SPA 回退 | 域名绑定体验 |
| --- | --- | --- | --- | --- |
| **Cloudflare Pages** | 商用友好 | 不限流量 | 自动识别 `public/_redirects` | 域名托管在 Cloudflare 时一键自动配 DNS + HTTPS |
| **Vercel** | Hobby 免费版偏向个人/非商业项目 | 有月度额度限制 | History 路由需在目录放 `vercel.json` | 导入 Git 体验极佳；外部域名加 `CNAME` 即可 |

#### Cloudflare 上 Workers 和 Pages 有什么区别？

Cloudflare 目前把新建静态站的主入口收敛到了 **Workers（Workers Static Assets）**，很多新手在控制台点 **Create** 时会以为“没有 Pages 了”。

| 对比维度 | Cloudflare Pages | Cloudflare Workers（含 Static Assets） |
| --- | --- | --- |
| 定位 | 专注前端静态站点 / JAMstack | 通用边缘计算平台，也可托管静态资源和 SSR 全栈 |
| SPA 回退 | 直接识别 `public/_redirects` | 需在 `wrangler.jsonc` / `wrangler.toml` 配置 `not_found_handling` |
| 仓库侵入 | 纯网页配置，无需新增配置文件 | 通常需要维护 Wrangler 配置文件 |
| 进阶能力 | 仅 Pages Functions | Durable Objects、Queues、Cron、Workflows、完整可观测性 |

- **选型建议**：纯前后端分离的 Vite SPA（后端在 Railway / Render 上），**优先选 Pages**，省心且不用加 Wrangler 配置。
- **如何找到 Pages 入口**：`Workers & Pages` → `Create application` → **滑到页面最底部** → 点击 **`Get started` / `Continue to Pages`** 小字链接。

---

## 3. 部署前代码适配清单

在点开云平台之前，先完成这 6 项小改动，能避开 90% 的上线报错。

### 3.1 后端（Spring Boot）

1. **编写多阶段 `Dockerfile` 并限制 JVM 内存**  
   512MB 容器下如果不加 `-Xmx`，JVM 可能直接按宿主机/容器上限申请内存，触发 OOM Kill（退出码 `137`）。推荐：
   ```dockerfile
   ENV JAVA_OPTS="-XX:+UseSerialGC -Xms128m -Xmx320m -XX:MaxMetaspaceSize=128m"
   ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
   ```
   完整文件见[附录 11.1](#111-后端-dockerfile512mb-内存友好)。

2. **动态读取 `PORT` 环境变量**  
   Railway 默认 `8080`，Render 默认 `10000`。不要写死端口：
   ```yaml
   server:
     port: ${PORT:8080}
   ```

3. **暴露健康检查端点**  
   引入 `spring-boot-starter-actuator`，并在 `application.yml` 中暴露 `health`（`/actuator/health`），方便 Railway / Render 自动探测服务是否就绪。

4. **生产配置全部环境变量化**  
   在 `application-prod.yml` 中使用 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD`、`JWT_SECRET`、加密密钥等环境变量。  
   注意：**不要让 `spring.datasource.url` 在缺失变量时悄悄指向不存在的 `mysql` 主机**——或者在文档中明确提醒部署时必填。

5. **正确配置 CORS（特别是多前端域名）**  
   如果同时有管理端和移动端两个域名，**注意不要把 `https://a.com,https://b.com` 当成单个 YAML 列表项传进去**。
   - 演示期可暂时放行 `*`（使用 `setAllowedOriginPatterns`）；
   - 正式上线时，使用 Spring Boot 数组索引环境变量（如 `APP_CORS_ALLOWED_ORIGINS_0`、`APP_CORS_ALLOWED_ORIGINS_1`），或者在代码里按逗号 `split(",")` 解析。

6. **避免多实例重复执行初始化/定时任务**  
   - 演示数据初始化建议做成显式开关（如 `APP_DEMO_DATA=true/false`），连向已有数据的库时设为 `false`。
   - 如果同时开着两个后端连同一个数据库，留意 `@Scheduled` 定时任务会被执行两次。

### 3.2 前端（Vue / React + Vite）

1. **所有接口请求统一读取 `VITE_API_BASE`**  
   开发环境走 Vite proxy（默认值 `/api`），生产环境在云平台注入 `VITE_API_BASE=https://<后端公网域名>/api`：
   - axios / fetch 的 `baseURL`
   - 刷新 Token 等绕过拦截器的独立请求
   - SSE（`EventSource`）或 WebSocket 拼接地址

2. **准备 SPA 路由回退文件（使用 History 路由模式时必做）**
   - **Cloudflare Pages**：在 `public/_redirects` 写入 `/* /index.html 200`。
   - **Vercel**：在对应前端根目录放 `vercel.json`（见[附录 11.4](#114-vercel-spa-回退配置verceljson)），因为 Vercel **不会读取 `_redirects`**。

3. **确认 Node 版本**  
   Vite 7 要求 Node.js `>= 20.19` 或 `>= 22.12`，在构建平台显式设置 `NODE_VERSION=22`。

---

## 4. Step 1：部署数据库（TiDB Cloud Starter）

以下以 **MySQL 兼容项目** 接入 **TiDB Cloud Starter** 为例。

1. **注册并创建实例**
   - 登录 TiDB Cloud 控制台，点击 **Create Resource**。
   - 套餐选择 **Starter**，Compatibility Mode 保持默认 **MySQL Compatible**。
   - 选择离你后端区域较近的 Cloud Provider / Region（例如后端选 Singapore，数据库也尽量选新加坡或亚太区域），点击 **Create**。

2. **生成密码并获取连接参数**
   - 实例就绪后，点击右上角 **Connect**。
   - 连接方式选择 **JDBC**（或 MySQL Client），点击 **Generate Password** 并立刻保存密码（只完整显示一次）。
   - 记录下三项信息：`Host`（形如 `gateway01.ap-southeast-1.prod.aws.tidbcloud.com`）、`Port`（固定 `4000`）、`User`（带前缀，如 `xxxxx.root`）。

3. **创建业务数据库**
   - 在实例左侧打开 **SQL Editor**，执行：
     ```sql
     CREATE DATABASE your_app
       CHARACTER SET utf8mb4
       COLLATE utf8mb4_unicode_ci;
     ```

4. **拼接 Spring Boot JDBC URL（重点）**
   ```text
   jdbc:mysql://<Host>:4000/your_app?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&sslMode=VERIFY_IDENTITY
   ```
   > **关键**：TiDB Cloud Starter 强制 TLS 加密连接，**必须加上 `sslMode=VERIFY_IDENTITY`**（不要照抄本地常见的 `useSSL=false`），否则会连库失败。

5. **验证方式**
   - 不需要手动跑表结构 SQL，下一步启动后端时交给 **Flyway** 自动迁移即可。

---

## 5. Step 2：部署后端 — Railway 详细步骤

### 5.1 创建服务并绑定仓库
1. 登录 [Railway](https://railway.com/)，点击 **New Project → Deploy from GitHub Repo**。
2. 授权并选择你的代码仓库（如果是 GitHub 组织仓库，记得在授权页勾选该组织）。
3. 服务卡片创建后，先**不要急着看它自动构建**（Monorepo 下默认分析根目录多半会失败）。

### 5.2 配置 Monorepo 目录与 Dockerfile（关键）
点开后端服务卡片 → **Settings**：
- **Source → Root Directory**：填写 **`/backend`**（单仓库只有后端时留空）。
- **Build → Builder**：明确选择 **`Dockerfile`**（避免 Railpack 自动探测语言失败）。
- **Build → Dockerfile Path**：通常默认 `Dockerfile` 即可（相对 `Root Directory`）。

### 5.3 配置环境变量（Variables）
切到 **Variables** 标签页，逐项添加（或用 **RAW Editor** 批量粘贴）：

| 变量名 | 示例值 / 说明 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `SPRING_DATASOURCE_URL` | 上一步拼接的 `jdbc:mysql://<Host>:4000/your_app?...&sslMode=VERIFY_IDENTITY` |
| `SPRING_DATASOURCE_USERNAME` | TiDB 用户名（含前缀） |
| `SPRING_DATASOURCE_PASSWORD` | TiDB 密码 |
| `APP_ALLOWED_ORIGIN` | 先填 `*`，前端部署完成后可收紧为具体域名 |
| `APP_DEMO_DATA` | `true`（首次演示想写入测试数据时开启；之后建议改回 `false`） |
| `JWT_SECRET` / 加密密钥 / 盐值 | 按你项目变量名填写，使用[附录 11.5](#115-随机密钥生成命令)生成的强随机值 |

> **常见踩坑**：Railway 可能会从仓库的 `.env.example` 自动弹出 **Suggested Variables**（例如 `MYSQL_PASSWORD`、`MYSQL_ROOT_PASSWORD`）。这些是给本地 `docker-compose.yml` 用的，Spring Boot 后端不读取，**点右侧 `×` 删掉即可**。

保存后点击 **Deploy / Redeploy**，打开 **Deploy Logs** 等待出现：
- Flyway 迁移完成日志；
- `Started <YourApplication>`；
- 没有 `UnknownHostException`、`Communications link failure` 或 `Exit code 137 (OOM)`。

### 5.4 生成公网域名并验证
1. 切到 **Settings → Networking → Public Networking**。
2. 点击 **Generate Domain**，端口确认填 **`8080`**（与 `application.yml` 中 `${PORT:8080}` 一致）。
3. 得到类似 `https://<service>.up.railway.app` 的地址。
4. 浏览器访问 `https://<service>.up.railway.app/actuator/health`，返回 `{"status":"UP"}` 即部署成功。

*(可选：若要绑定自定义域名，点 **Custom Domain** 填入子域名如 `api.example.com`，按弹窗提示去 DNS 添加 `CNAME` 和 `_railway-verify` 的 `TXT` 记录；若 DNS 在 Cloudflare，**`CNAME` 请设为 `DNS only` 灰色云朵**，避免影响证书签发。)*

### 5.5 零外部数据库快速体验（H2 模式，可选）
如果只是临时演示且暂不建 TiDB：
- 将 `SPRING_PROFILES_ACTIVE` 改为 `default`（或清空以使用默认 H2 配置）；
- 确保 `application.yml` 中的 CORS 允许了前端公网域名（或配置对应索引环境变量 `*_ALLOWED_ORIGINS_0=*`）；
- 容器重启后 H2 数据会重置。

---

## 6. Step 3：部署后端 — Render 详细步骤

Render Free 免费层提供 **512MB RAM + 长期免费运行额度（空闲 15 分钟休眠）**，非常适合不想消耗 Railway 额度、或作为备用演示环境。

### 6.1 创建 Web Service
1. 登录 [Render Dashboard](https://dashboard.render.com/)，点击 **New + → Web Service**。
2. 连接 GitHub 并选择你的仓库（组织仓库同样需先授权）。

### 6.2 核心构建参数配置（重点防坑）

| 配置项 | 填写值 | 说明 |
| --- | --- | --- |
| **Name** | `your-app-backend` | 会影响默认域名 `*.onrender.com` |
| **Language / Runtime** | **`Docker`** | 不要选 Native（Java 官方原生支持有限） |
| **Branch** | `main` | 按实际默认分支 |
| **Region** | `Singapore`（或离数据库最近的区） | 降低跨区 JDBC 延迟 |
| **Root Directory** | **`backend`** | 单仓库后端项目留空 |
| **Dockerfile Path** | **`./Dockerfile`** | **相对 `Root Directory` 写**，不要写成 `./backend/Dockerfile`，否则会双拼路径报错 |
| **Docker Build Context** | **`.`** | 同上，相对 `Root Directory` |
| **Instance Type** | **`Free`** | 512MB RAM，适合加了 `JAVA_OPTS` 的精简镜像 |
| **Health Check Path** | **`/actuator/health`** | 确保服务完全启动后再切流量 |

### 6.3 环境变量配置
在 **Environment Variables** 中添加与 Railway 相同的变量（注意**若连向已有数据的同一个 TiDB Cloud 库**）：
- `SPRING_PROFILES_ACTIVE` = `prod`
- `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` = 与 TiDB 一致
- `JWT_SECRET` / 加密密钥 / 盐值 = 若要与 Railway 互通/共用数据，**必须填完全一致的值**
- `APP_DEMO_DATA` = **`false`**（库里已有数据时设为 `false`，避免重复初始化）
- `APP_ALLOWED_ORIGIN` = `*`
- *说明*：Render 会自动注入 `PORT=10000`，因为应用监听 `${PORT:8080}`，无需手动修改端口。

### 6.4 首次部署与预期耗时
点击 **Create Web Service** 开始构建：
- Docker 镜像构建（Maven 拉依赖 + 打包）：通常约 **1～2 分钟**；
- Spring Boot 首次启动 + Flyway 检查 + 健康检查：通常约 **1.5～3 分钟**（免费版 CPU 较弱，属正常现象）。
- 状态变为 **`Live`** 后，访问 `https://<name>.onrender.com/actuator/health`，看到 `{"status":"UP"}`（通常包含 `groups: ["liveness", "readiness"]`）即成功。

> **关于休眠与唤醒体验**：Render Free 在 **15 分钟无请求**后自动休眠。再次访问时，第一个请求需要等待容器唤醒（常见 30～90 秒）。前端登录按钮建议加上合理的超时时间（如 60s）与 loading 提示，避免用户误以为卡死。

---

## 7. Step 4：部署前端 — Cloudflare Pages 详细步骤

> 以 Monorepo 中部署 `frontend/admin` 为例；部署 `frontend/h5` 时只需替换 Project name 和 Root directory。

### 7.1 找到真正的 Pages 入口（避免误建 Worker）
1. 登录 [Cloudflare Dashboard](https://dash.cloudflare.com/) → 左侧菜单 **Compute (Workers & Pages)** → **Workers & Pages**。
2. 点击 **Create** / **Create application**。
3. **关键：滑到页面最底部**，点击 **`Get started`** 或 **`Continue to Pages`** 链接进入传统 Pages 流程。
4. 选择 **Import an existing Git repository** → 选中你的仓库 → **Begin setup**。

### 7.2 填写构建参数

| 配置项 | 管理端 (`admin`) | 移动端 (`h5`) |
| --- | --- | --- |
| Project name | `your-app-admin` | `your-app-h5` |
| Production branch | `main` | `main` |
| Root directory（在高级/路径项展开） | `frontend/admin` | `frontend/h5` |
| Build command | `npm run build` | `npm run build` |
| Build output directory | `dist` | `dist` |

### 7.3 添加环境变量并部署
展开 **Environment variables (advanced)**，添加：
- `VITE_API_BASE` = `https://<你的后端公网域名>/api`（**注意末尾有 `/api`，不要多斜杠**）
- `NODE_VERSION` = `22`（Vite 7 必需）

点击 **Save and Deploy**。构建完成后你会拿到 `https://<project-name>.pages.dev`。  
确认 `public/_redirects`（内容 `/* /index.html 200`）已随构建产物输出到 `dist/_redirects`，刷新任何子路由（如 `/employees`）均应返回 `200`。

### 7.4 绑定自定义域名
- 进入该项目 **Custom domains → Set up a custom domain**。
- 输入你的子域名（如 `admin.example.com`）。
- 如果域名 DNS 本身就在 Cloudflare，系统会自动添加解析记录并签发 HTTPS 证书，几分钟内生效。

---

## 8. Step 5：部署前端 — Vercel 详细步骤

> 以部署 `frontend/h5`（或 `frontend/admin`）为例。

### 8.1 导入项目
1. 登录 [Vercel](https://vercel.com/) → **Add New... → Project**。
2. 找到你的 GitHub 仓库，点击 **Import**（看不到组织仓库时，点下拉框 **Adjust GitHub App Permissions** 给组织授权）。

### 8.2 配置构建参数
- **Project Name**：`your-app-h5`（或 `your-app-admin`）
- **Framework Preset**：**`Vite`**（通常自动识别）
- **Root Directory**：点右侧 **Edit**，选中 **`frontend/h5`**（或 `frontend/admin`）
- 展开 **Build and Output Settings** 核对：
  - **Build Command**：`npm run build`
  - **Output Directory**：`dist`
  - **Install Command**：`npm install`

### 8.3 配置环境变量
展开 **Environment Variables**，添加：
- **Key**：`VITE_API_BASE`
- **Value**：`https://<你的后端公网域名>/api`
- 作用域勾选 Production / Preview / Development。

> **SPA 路由提醒**：如果部署的是使用 `createWebHistory()` 的前端（如管理后台），Vercel **会忽略 `_redirects`**，务必在该前端根目录放置 `vercel.json`（见[附录 11.4](#114-vercel-spa-回退配置verceljson)），否则刷新子页面会报 `404`。单页无路由切换的 H5 可不加。

点击 **Deploy**，约 1 分钟即可拿到 `https://<project>.vercel.app`。  
若遇到 Node 版本报错，进入 **Settings → General → Node.js Version** 切换为 **`22.x`** 后重新部署。

### 8.4 绑定自定义域名（含 Cloudflare DNS 注意事项）
1. 进入项目 **Settings → Domains**，填入子域名（如 `h5.example.com`），点击 **Add**。
2. 按提示前往你的 DNS 服务商添加一条 `CNAME` 记录（通常指向 `cname.vercel-dns.com`）。
3. **重要提醒**：如果你的域名 DNS 托管在 **Cloudflare**，把这条 `CNAME` 的代理状态设为 **`DNS only`（灰色云朵，关闭橙色代理）**，否则可能导致 Vercel 的 SSL 证书验证或续期失败。

---

## 9. 联调验证与常见报错速查

### 9.1 三步验证法

```bash
# 1. 验证后端健康与连通数据库
curl -sS https://<后端域名>/actuator/health
# 期望：{"status":"UP"}

# 2. 验证 CORS 预检放行前端域名
curl -i -sS -X OPTIONS "https://<后端域名>/api/auth/login" \
  -H "Origin: https://<前端域名>" \
  -H "Access-Control-Request-Method: POST" \
  -H "Access-Control-Request-Headers: content-type"
# 期望：HTTP 200，包含 access-control-allow-origin 与 access-control-allow-credentials: true

# 3. 验证前端根路径与 SPA 子路由回退（刷新不 404）
curl -sS -o /dev/null -w "ROOT:%{http_code}\n" https://<前端域名>/
curl -sS -o /dev/null -w "SUB:%{http_code}\n"  https://<前端域名>/employees
# 期望：均为 200
```

此外，用浏览器开发者工具 **Network** 检查实际登录请求的 URL 是否打向了你的后端域名（而非 `https://<前端域名>/api/...`）。

### 9.2 常见报错速查表

| 现象 / 报错 | 原因 | 解决方法 |
| --- | --- | --- |
| Railway：`Railpack could not determine how to build the app` | Monorepo 未指定子目录或未选 Docker 构建器 | Settings → `Root Directory` 设为 `/backend`，Builder 设为 `Dockerfile` |
| Render：找不到 `Dockerfile` 或路径重复 | `rootDir` 设为 `backend` 后又填了 `backend/Dockerfile` | `Dockerfile Path` 改为 `./Dockerfile`，Context 设为 `.` |
| Spring Boot：`UnknownHostException: mysql` | 激活了 `prod`，但没填 `SPRING_DATASOURCE_URL`，回退到了本地 compose 主机名 | 在 Variables 正确填写 TiDB/MySQL 的 JDBC URL |
| 连接 TiDB 报 SSL / TLS / Communications link failure | 少了 TLS 参数或数据库还没创建 | 先在 SQL Editor 执行 `CREATE DATABASE`，URL 加上 `sslMode=VERIFY_IDENTITY` |
| 容器启动中突然重启（Exit Code `137`） | 512MB 内存容器 JVM OOM | 设置 `JAVA_OPTS="-XX:+UseSerialGC -Xms128m -Xmx320m -XX:MaxMetaspaceSize=128m"` |
| 前端请求报 CORS 错误（或预检 403） | 后端未放行前端公网域名，或逗号拼接了多个域名 | 临时用 `*` 验证；正式用数组索引环境变量（如 `*_0`、`*_1`）或代码 split |
| 刷新前端子页面返回 `404` | Cloudflare Pages 缺 `_redirects`，或 Vercel 缺 `vercel.json` | 补齐对应文件并确认随构建发布 |
| 前端构建报 Node 版本不支持 | Vite 7 要求 Node 20.19+ / 22.12+ | 设置环境变量 `NODE_VERSION=22` 或在控制台选 `22.x` |
| 定时任务在数据库里执行了两次 | 同时运行了 Railway 和 Render 连向同一个库 | 只保留一个活跃后端，另一个暂停/停止 |
| Vercel 绑域名后 SSL 一直 Pending/失败 | Cloudflare DNS 开了橙色代理云朵 | 将指向 Vercel/Railway 的 `CNAME` 改为 **`DNS only`（灰云）** |

---

## 10. 域名规划、安全习惯与成本控制（含暂停不删）

### 10.1 推荐的子域名规划
不要把整个根域名 `@` 占用给单个后端接口，建议按职责划分子域名：
- 管理端：`admin.example.com`（或 `hr.example.com`）
- 移动端：`h5.example.com`（或 `m.example.com`）
- 后端 API：直接使用平台默认域名（如 `*.up.railway.app`），或绑 `api.example.com`

### 10.2 安全习惯清单
- **所有密钥随机生成**，绝不把生产密钥、数据库密码提交进 Git 仓库。
- **字段级加密密钥 / HMAC 盐值一旦入库真实数据就不要随意修改**，否则已有密文无法解密、检索哈希失效。
- **演示完成后关闭演示数据开关**，或修改默认管理员密码，并把 CORS 从 `*` 收紧到你的真实前端域名。

### 10.3 测试完想“保留配置但停止运行”怎么操作？

如果你只是验证部署、暂时不想让服务一直运行或消耗额度，各平台都可以**无损暂停**：

| 平台 | 操作路径 | 效果 | 恢复方式 |
| --- | --- | --- | --- |
| **Render**（后端） | 服务 → **Settings** → 最底部 **Suspend Web Service** | 彻底停止容器，保留全部配置与环境变量，不耗小时数 | 点 **Resume**（顺便建议关 Auto-Deploy 防误触） |
| **Railway**（后端） | 服务 → **Deployments** → 当前 Active 部署右侧 `⋯` → **Remove** | 移除运行实例，保留服务/变量/域名，不再扣费 | 点 **Redeploy**（或只开 Settings → Serverless 休眠） |
| **Vercel**（前端） | 项目 → **Settings → General → Pause Project** | 保留项目与环境变量，访问返回 `503` | 总览页横幅点 **Resume Project**（停自动构建可在 Git → Ignored Build Step 填 `exit 0`） |
| **Cloudflare Pages**（前端） | 项目 → **Settings → Builds & deployments** → 关闭自动部署 | 静态 CDN 本身零闲置成本；需要拦外网时可套免费 Cloudflare Access | 重新开启自动部署 |
| **TiDB Cloud Starter** | 无需手动操作 | Serverless 零请求自动缩容到 0，免费额度内零成本 | 后端启动后自动恢复连接 |

---

## 11. 附录：可直接复制的配置模板

### 11.1 后端 `Dockerfile`（512MB 内存友好）

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/app.jar app.jar
EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_OPTS="-XX:+UseSerialGC -Xms128m -Xmx320m -XX:MaxMetaspaceSize=128m"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
```

*(请将 `target/app.jar` 替换为你 `pom.xml` 中 `<finalName>` 实际生成的 jar 文件名。)*

### 11.2 后端 `application-prod.yml` 参考

```yaml
server:
  port: ${PORT:8080}

spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL}
    driver-class-name: com.mysql.cj.jdbc.Driver
    username: ${SPRING_DATASOURCE_USERNAME}
    password: ${SPRING_DATASOURCE_PASSWORD}

app:
  demo-data: ${APP_DEMO_DATA:false}
  cors:
    allowed-origins:
      - ${APP_ALLOWED_ORIGIN:*}
```

*(若生产需要精确放行两个前端域名，可用环境变量 `APP_CORS_ALLOWED_ORIGINS_0` 与 `APP_CORS_ALLOWED_ORIGINS_1` 分别传入。)*

### 11.3 Cloudflare Pages SPA 回退（`public/_redirects`）

```text
/* /index.html 200
```

### 11.4 Vercel SPA 回退配置（`vercel.json`）

```json
{
  "rewrites": [
    {
      "source": "/(.*)",
      "destination": "/index.html"
    }
  ]
}
```

### 11.5 随机密钥生成命令

```bash
# JWT 签名密钥（≥32 字节）
openssl rand -base64 32

# AES-256 加密密钥（严格 32 字节 Base64，长度 44、以 = 结尾）
openssl rand -base64 32

# HMAC 哈希检索盐值
openssl rand -hex 16
```

### 11.6 后端环境变量速查清单

```env
SPRING_PROFILES_ACTIVE=prod
SPRING_DATASOURCE_URL=jdbc:mysql://<Host>:4000/<db_name>?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&sslMode=VERIFY_IDENTITY
SPRING_DATASOURCE_USERNAME=<tidb_username>
SPRING_DATASOURCE_PASSWORD=<tidb_password>
APP_ALLOWED_ORIGIN=*
APP_DEMO_DATA=false
JWT_SECRET=<replace_with_openssl_rand_base64_32>
CRYPTO_KEY=<replace_with_openssl_rand_base64_32>
HASH_SALT=<replace_with_openssl_rand_hex_16>
```
