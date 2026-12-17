# 基于规则引擎的企业费用报销审核系统

员工填单 → 发票 OCR 识别 → 费用标准校验 → 规则引擎自动机审 → 多级审批流转 → 财务付款，全流程留痕。

仓库包含三个可独立运行的模块：`backend`（Java 服务）、`fronted`（Web 前端）、`ocr`（Python 识别服务）。

---

## 一、系统构成

| 模块 | 技术栈 | 端口 | 当前状态 |
| --- | --- | --- | --- |
| `backend` | Spring Boot 4.1.0、MyBatis 4.1.0、MySQL 8、JDK 21 | **可配置**，当前 3000 | 已实现登录认证、人员管理与角色权限、数据字典、机构部门（公司/部门树形维护 + 数据权限，报销按公司整体归集）；同时托管前端页面（单端口访问）；其余业务模块待开发 |
| `fronted` | Vue 3.5、Vite 6、Pinia、Vue Router 4、Element Plus（**全 JavaScript，无 TS**） | 构建产物由后端托管；开发态 5318 | 登录 / 权限管理（人员、角色权限）/ 字典已对接；业务页交互骨架就绪 |
| `ocr` | PaddleOCR 2.7.3、FastAPI、Python 3.12（CPU） | 8001 | 独立 HTTP 服务可运行，尚未纳入版本管理 |

调用链：

```
【单端口模式 · 默认】后端启动后浏览器直接访问 http://localhost:<server.port>
浏览器 ──▶ Spring Boot (server.port) ──/api/**──▶ 控制器 ──▶ MySQL (3306)
              └─ 托管 classpath:/static/ 下的前端产物，非接口路径回退 index.html

【开发模式】保留热更新
浏览器 ──▶ Vite Dev Server (5318) ──/api（原样转发）──▶ Spring Boot (server.port) ──▶ MySQL

Spring Boot ──(规划，待 InvoiceController 实现)──▶ OCR Service (8001)
```

> 路径约定：**后端所有接口统一以 `/api` 为前缀**。这样页面路由（`/claim/12`、`/approval/todo`）与接口路径（`/api/claim/12`、`/api/approval/todo/page`）互不冲突，同一端口下可共存。

数据模型见 `backend/sql/expense.sql`：**19 张表 / 7 组**（组织权限、报销单据、费用标准、发票识别、规则引擎、审批流程、日志）。

---

## 二、目录结构

```
expense/
├── .gitignore                 全仓库统一的忽略规则（子目录不再单独维护）
├── .run/                      IDEA 共享运行配置（Backend / Frontend Dev / Expense Dev）
├── backend/                   Spring Boot 服务
│   ├── sql/expense.sql        建库建表脚本（含字典与基础数据）
│   └── src/main/
│       ├── java/com/expense/
│       │   ├── controller/    UserController、RoleController、PermissionController、DictController、DeptController（均挂 /api 前缀）
│       │   ├── service/ mapper/   用户 / 角色服务与 Mapper
│       │   ├── security/      PermissionChecker（按权限标识校验，无权限 403）
│       │   ├── entity/        20 张表对应的实体 + Result 统一响应
│       │   ├── dict/          7 个模块字典类 → 30 个字典 / 121 项（不落库）
│       │   ├── config/        WebConfig（拦截器）、SpaResourceConfig（页面托管与路由回退）
│       │   ├── interceptors/  LoginInterceptor（JWT 校验，仅拦 /api/**）
│       │   └── utils/         JwtUtil、MD5Util、ThreadLocalUtil
│       └── resources/
│           ├── application.yml  端口、数据源、MyBatis 配置
│           └── static/          前端构建产物（npm run build 输出，已被 gitignore）
├── docs/
│   └── 接口文档.md             前后端联调契约（全局约定 + 各模块接口 + 联调示例）
├── fronted/                   Vue 3 前端
│   ├── src/api/               请求层（request.js + 按资源拆分，基址 /api）
│   ├── src/components/         OrgTree（左侧公司 → 部门组织树，人员管理页使用）
│   ├── src/stores/            user（资料与权限）、dict
│   ├── src/views/             Login、Dashboard、claim/*、approval/*、company/*（机构部门）、system/*（人员管理、角色管理、角色权限）、Placeholder
│   ├── .env.development       开发态基址与代理目标
│   └── .env.production        构建态基址（同源 /api）
└── ocr/                       PaddleOCR 识别服务（当前被 .gitignore 排除）
    ├── ocr_engine.py          识别引擎封装
    ├── ocr_server.py          FastAPI 服务（/health、/ocr、/ocr/path）
    └── requirements.txt       版本锁定（paddleocr 2.7.3 / numpy<2，勿随意升级）
```

---

## 三、环境要求

| 依赖 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 | `backend/pom.xml` 中 `<java.version>21</java.version>` |
| Maven | 3.10+ | 仓库自带 `mvnw`（Maven Wrapper 3.3.4，`only-script` 模式，首次运行自动下载） |
| MySQL | 8.0+ | 字符集 `utf8mb4` |
| Node.js | ≥ 20.19（实测 22.23.4） | 前端与构建 |
| Python | 3.12 | 仅 OCR 服务需要 |
| IDEA | Ultimate 2023.3（可选） | 已配置 `.run/` 复合启动方案 |

---

## 四、快速开始

### 1. 初始化数据库

```bash
mysql -u root -p < backend/sql/expense.sql
```

脚本会创建 `expense` 库、19 张表及字典基础数据。重复执行前需先 `DROP DATABASE expense;`。
已有旧库（保留数据）请对照 `backend/sql/expense.sql` 手动同步表结构；本目录仅保留 `expense.sql` 一个建库脚本。

### 2. 确认数据源与端口

`backend/src/main/resources/application.yml` 已按下列结构配置，本机密码一致时无需改动：

```yaml
server:
  port: ${SERVER_PORT:8080}      # 改这里即可切换端口；环境变量 SERVER_PORT 优先级更高

spring:
  application:
    name: backend
  datasource:                          # ← 必须与 application 同级，不能缩进在其下
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://localhost:3306/expense?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: 你的密码

mybatis:
  configuration:
    map-underscore-to-camel-case: true
```

**端口即页面入口**：把 `port` 改为 `3000`，浏览器访问 `http://localhost:3000` 就是完整页面，无需再单独访问前端端口。
端口优先级：环境变量 `SERVER_PORT` > `application.yml` > 默认值 8080。

> 开发态（Vite 5318）的代理目标会**自动读取本文件的 `server.port`**，改端口后无需同步前端配置。
> 前端提示语同样不写死端口，连接失败时会回显实际请求目标。

> **版本强约束**：`pom.xml` 中 `mybatis-spring-boot-starter` 必须使用 **4.x**（当前 4.1.0）。
> 3.0.x 的自动配置声明 `@AutoConfiguration(after = DataSourceAutoConfiguration.class)`，
> 该 Boot 3 包名在 Boot 4 中已迁至 `org.springframework.boot.jdbc.autoconfigure`，
> 排序约束会静默失效，导致 MyBatis 先于数据源初始化、`Mapper` 无法注入，启动即报
> `required a bean of type 'com.mapper.UserMapper' that could not be found`。
> `url` 中的 `allowPublicKeyRetrieval=true` 为 MySQL 8 `caching_sha2_password` 认证所需。

### 3. 启动

**方式 A · 单端口（只看成品页面，最省事）**

```bash
cd fronted && npm install && npm run build   # 首次或前端代码变更后执行一次
cd backend && ./mvnw spring-boot:run         # 只启动后端即可
```

浏览器访问 `http://localhost:<server.port>`，页面与接口同端口，与生产形态一致。
**前端代码改动后必须重新 `npm run build`**，否则看到的仍是旧产物。

**方式 B · IDEA 一键启动（开发推荐）**

右上角运行配置选择 `Expense Dev` → Run。复合配置会同时拉起 Spring Boot 与 Vite，前端保留热更新。
首次使用需先在 `Settings → Languages & Frameworks → Node.js` 指定 Node 解释器。

**方式 C · 命令行双终端**

```bash
# 终端 1
cd backend && ./mvnw spring-boot:run

# 终端 2
cd fronted && npm install && npm run dev
```

**方式 D · 一条命令**（需联网拉取 concurrently）

```bash
npx concurrently -n backend,frontend -c blue,green \
  "cd backend && ./mvnw spring-boot:run" \
  "npm --prefix fronted run dev"
```

### 4. 访问

| 入口 | 适用场景 | 说明 |
| --- | --- | --- |
| `http://localhost:<server.port>` | 验收、演示、部署 | 后端托管前端产物，单端口，接口同源走 `/api` |
| `http://localhost:5318` | 日常开发 | Vite 热更新，`/api` 原样转发到后端（不改写前缀） |

两种入口可同时使用：后端 3000 + Vite 5318，改代码看 5318，验收看 3000。
登录用种子账号 `admin / 123456`。系统**不开放自助注册**，新账号由管理员在「权限管理 → 人员管理」中创建并分配角色。

### 5. 可选：启动 OCR 服务

```bash
cd ocr
.venv\Scripts\python.exe -m pip install -r requirements.txt -i https://pypi.tuna.tsinghua.edu.cn/simple
.venv\Scripts\python.exe -m uvicorn ocr_server:app --host 127.0.0.1 --port 8001
```

探活：`curl http://127.0.0.1:8001/health`。注意 `requirements.txt` 中的版本组合不可随意升级（paddlepaddle 3.x 在 Windows CPU 上需关闭 oneDNN，单张耗时从约 1 秒劣化到 25-35 秒）。

---

## 五、开发约定

### 后端

- 统一响应体 `Result<T>`：`{ code, message, data }`，`code=0` 成功、`code=1` 业务失败（HTTP 仍为 200）。
- **接口路径一律以 `/api` 开头**（`@RequestMapping("/api/user")`）。新增 Controller 若漏掉该前缀，既会与前端页面路由冲突，也不会被登录拦截器保护。
- 鉴权由 `LoginInterceptor` 完成，**只拦截 `/api/**`**，白名单仅 `/api/user/login`（不开放注册）；`Authorization` 头**直接放 JWT 原文，不带 `Bearer ` 前缀**。
- 权限控制：`PermissionChecker.require("user:view")` 等校验当前用户启用角色合并后的权限标识，无权限抛 `ForbiddenException` → HTTP 403 + `Result` JSON。人员管理与角色权限查询需 `user:view`、变更需 `user:edit`；机构部门（公司/部门）查询需 `company:view`、变更需 `company:edit`。
- 数据权限：组织为「公司 → 部门」（树形层级，`department.parent_id/ancestors`），人员归属公司 + 部门；报销按公司整体归集。`DataScopeService` 按角色 `data_scope` 合并计算可见范围（1 全部 / 2 本部门及以下 / 3 仅本人 / 4 本公司 / 5 指定公司 / 6 指定部门及以下），公司/部门详情与增删改、公司下拉、人员分页、组织树 `GET /api/dept/tree` 全部校验；其中机构部门页按公司整体口径（`scope=company`），对某公司有权限即可查看与维护该公司完整机构树层级；范围可在「权限管理 → 角色管理」中随时调整，多角色取并集。**内置 `ADMIN` 角色始终可见全部数据，不受管理员本人所属公司/部门限制**。
- 页面托管由 `SpaResourceConfig` 负责：`classpath:/static/` 下的真实文件直接返回；非 `/api` 且无扩展名的路径回退 `index.html`（Vue Router history 模式）；未实现的 `/api/**` 保持 404，不会被回退成 HTML。
- 密码为 MD5 摘要（`MD5Util`），字段预留 64 位以便后续换 BCrypt。
- 字典不落库，全部由 `com.expense.dict` 下的枚举导出，`GET /api/dict/all` 一次下发。
- 金额一律 `decimal`，禁止 `float/double`；外键为逻辑外键，由应用层维护。

### 前端

- **接口层三条约定的由来**（`src/api/request.js` 已统一处理，页面无感知）：
  1. 表单类提交必须用 `application/x-www-form-urlencoded` —— 后端 `UserController.login(String, String)` 未加 `@RequestBody`，按 `@RequestParam` 绑定，传 JSON 必然失败；
  2. 响应拦截器直接返回 `Result.data`，业务失败抛 `Error(message)`，401 清凭证并整页跳登录，403 展示后端无权限说明；
  3. `showError()` 把 404 统一转成「该功能接口尚未在后端实现」，避免误导为系统故障。
- 侧边菜单由路由表派生并按权限过滤：新增页面只需在 `src/router/index.js` 注册路由并补 `meta.title` / `meta.icon`；需要权限的页面加 `meta.permission`（对应 `/api/user/me` 的 `permissions`），同时可用于 `meta.group` 分组标题。
- 登录后 `stores/user.js` 调用 `GET /api/user/me` 缓存角色与权限标识；角色/权限被修改后需刷新页面或重新登录生效。
- 字典只有一个数据来源：`GET /api/dict/all`。前端不保存任何字典副本，`src/stores/dict.js` 在
  路由守卫中登录后拉取一次并常驻内存，**后端枚举变更后无需改动前端**重新构建；刷新字典用界面右上角
  「重新同步字典」，或直接刷新页面。

### 仓库

- `.gitignore` 只有根目录一份，按技术栈分八节；子目录不再维护独立规则。
- 分支：`master`（主分支）、`master_dev`（开发分支，当前领先一个提交）。

---

## 六、接口对接状态

| 模块 | 接口 | 状态 |
| --- | --- | --- |
| 用户认证 | `/api/user/login`、`/api/user/me` | ✅ 已实现并对接 |
| 人员管理 | `/api/user/page`（受数据权限约束）、`/api/user/options`（负责人下拉，按数据权限过滤）、`/api/dept/tree`、`POST /api/user`、`PUT /api/user/{id}`、`PUT /api/user/{id}/status|password|roles`、`DELETE /api/user/{id}` | ✅ 已实现并对接（左侧公司/部门组织树 + 右侧人员表格，点击节点筛选，部门含下级） |
| 角色管理 | `/api/role/list`、`POST/PUT/DELETE /api/role` | ✅ 已实现并对接（菜单「角色管理」） |
| 角色权限 | `/api/role/{id}/permissions`、`/api/permission/list`、`/api/company/options`、`/api/dept/options`、`/api/dept/tree` | ✅ 已实现并对接（角色管理可配置数据范围与指定公司/部门） |
| 机构部门 | `/api/company/page|options|{id}`、`POST/PUT/DELETE /api/company`、`/api/dept/tree`、`/api/dept/{id}`、`POST/PUT/DELETE /api/dept` | ✅ 已实现并对接（菜单「机构部门」，左侧机构树 + 右侧表单，维护公司/部门并可增删改查；报销表单归属公司） |
| 数据字典 | `/api/dict/all`、`/api/dict/{name}` | ✅ 已实现并对接 |
| 报销单 | `/api/claim/page`、`/api/claim/{id}`、`POST/PUT/DELETE /api/claim`、`POST /api/claim/{id}/submit|withdraw|void`、`GET /api/claim/{id}/audit` | ✅ 已实现并对接（增删改查、提交机审、撤回修改、作废、机审明细） |
| 审批中心 | `/api/approval/**` | ⏳ 暂缓（审批流程暂不开放，详情页轨迹静默忽略） |
| 发票与 OCR | `/api/invoice/page`、`/api/invoice/{id}`、`POST /api/invoice/ocr`、`GET /api/invoice/ocr/{ocrId}`、`PUT /api/invoice/{id}|{id}/verify`、`DELETE /api/invoice/{id}`、`GET /api/invoice/duplicate-check` | ✅ 已实现并对接（发票池、OCR 上传识别、人工校对与核验、重复报销校验） |
| 费用标准 / 规则 | `/api/standard`、`/api/rule` | ⏳ 前端契约就绪（规则引擎已内置 R001~R004 用于发票审核） |

已实测通过的链路（端口取 3000 验证可配置性，库 `expense` 含 20 张表）：

- `POST /api/user/login`（form-urlencoded，`admin/123456`）→ 200 返回 JWT；密码错误 → `{"code":1,"message":"密码错误"}`
- 无 `Authorization` 头访问 `/api/dict/all` → HTTP 401
- 携带令牌（**不加 `Bearer ` 前缀**）→ 返回 30 个字典、121 项
- `GET /api/user/me` → ADMIN 角色、16 项权限
- `GET /api/user/page`（admin）→ 5 条人员含部门与角色；普通员工（zhangsan）调用 → HTTP 403
- 新建人员（含角色）→ 新账号可登录；禁用后登录返回「账号已禁用」；重置密码后新密码可登录；角色/删除等均实测通过（测试数据已清理）
- `PUT /api/role/4/permissions` 增删权限即时落库并可还原
- 原 `POST /api/user/register` 已移除（访问返回 405）
- 页面路由 `/`、`/login`、`/claim/12`、`/approval/todo`、`/system/users`、`/system/roles` 等均返回 `200 text/html`（由 index.html 回退）
- 静态资源 `/assets/*.js` 返回 200，缺失文件返回 404
- 未实现接口（如 `/api/approval/todo/page`）携带令牌 → `404 application/json`（未回退成 HTML）

未实现模块的前端处理：路由、菜单、筛选条、表格、分页骨架均已就绪，接口返回 404 时降级为空态说明而非弹错误框；费用标准、规则引擎等仍由 `views/Placeholder.vue` 承载。审批流程暂缓，报销单提交后仅执行机审（状态 3 待审批即止）。

报销单与发票接口实测链路（临时端口 3100 + mock OCR 8001）：

- 报销单：空分页 → 新建草稿 → 详情/修改 → 提交机审通过（状态 3）→ 重复提交拒绝 → 已提交后修改拒绝 → 作废（状态 8）→ 状态/类型/日期筛选命中
- 发票：上传识别成功（发票号/日期/购销方/金额税额/明细行入库）→ 详情 → 核验通过/不通过 → 人工校对 → 票面字段更新 → 列表筛选 → 重复文件上传拒绝 → 发票号查重
- 发票与报销单联动：明细关联发票后 `invoice.useFlag=1`、`claimId` 关联；发票合计与明细合计不一致时提交触发 R002 机审拦截（状态 2）；已使用发票不可核验/删除；作废或删除后发票释放回未使用
- 机审规则：R001 重复报销（拦截）、R002 金额一致性（拦截）、R003 识别置信度（警告）、R004 开票时限 90 天（警告）；命中明细写入 `rule_execute_log`，可在单据统计中查看

---

## 七、构建与部署

### 前端

```bash
cd fronted
npm run build        # 输出到 backend/src/main/resources/static（后端直接托管，单端口）
npm run build:dist   # 输出到 fronted/dist（需要独立 Nginx 静态目录时才用）
```

### 后端

```bash
cd backend && ./mvnw clean package -DskipTests
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

`package` 会把 `src/main/resources/static` 打进 jar，**单个 jar 即包含前端页面**，放到服务器上 `java -jar` 直接可用。

### Nginx（可选）

若不使用后端托管静态资源，改由 Nginx 托管 `dist/`，history 路由两条配置缺一不可：

```nginx
location / {
    root /usr/share/nginx/html;
    try_files $uri $uri/ /index.html;
}

location /api/ {
    proxy_pass http://127.0.0.1:8080;   # 末尾不加斜杠，保留 /api 前缀（后端接口本身带 /api）
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
```

### OCR

首次部署需创建虚拟环境并安装依赖（国内网络建议加清华镜像，否则 pip 直连 PyPI 易失败）：

```bash
cd ocr
python -m venv .venv
.venv\Scripts\python.exe -m pip install -r requirements.txt -i https://pypi.tuna.tsinghua.edu.cn/simple
```

以独立进程常驻（建议注册为系统服务，避免每次调用重复加载模型）：

```bash
.venv\Scripts\python.exe -m uvicorn ocr_server:app --host 127.0.0.1 --port 8001
```

或直接双击 `ocr\start_ocr_server.bat`。启动后访问 `GET http://127.0.0.1:8001/health` 返回 `{"ok":true,...}` 即就绪。

> 依赖注意：`paddleocr 2.7.3` 要求 `opencv-contrib-python<=4.6.0.66`（已锁定在 `requirements.txt`，不可升到 4.10）；`paddlepaddle` 需用 2.6.2（3.x 在 Windows CPU 的 oneDNN 不兼容），`numpy` 需 `<2`。

### 端口一览

| 服务 | 端口 |
| --- | --- |
| 后端 Spring Boot（**同时是页面入口**） | 可配置，默认 8080 |
| 前端 Dev Server（仅开发态） | 5318 |
| Nginx（可选部署方式） | 80 |
| OCR FastAPI | 8001 |
| MySQL | 3306 |

---

## 八、已知问题与待办

| 级别 | 问题 | 说明 |
| --- | --- | --- |
| 🟠 高 | 审批流程暂未实现 | `ClaimController` 提交后停在状态 3（待审批），`/api/approval/**` 与 `approval_record` / `flow_node` 待后续开发 |
| 🟡 中 | OCR 模块被 `.gitignore` 整体排除 | 含 18 MB 模型权重，如需源码入库，按 `.gitignore` 第八节注释切换为「源码入库、模型排除」 |
| 🟡 中 | 单端口模式下前端改动需重新构建 | 后端托管的是 `npm run build` 的产物，不是源码；日常开发请用 5318 热更新 |
| 🟡 中 | 发票 OCR 依赖独立服务 | 后端通过 `expense.ocr.base-url`（默认 `http://127.0.0.1:8001`）调用，OCR 未启动时会降级为识别失败入库（`ocrStatus=3`）供人工补录 |
| 🟢 低 | 费用标准与规则管理页面仍为占位页 | `/api/standard`、`/api/rule` 待实现后替换 `Placeholder.vue` |
