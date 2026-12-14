# 费用报销审核系统 · 前端

基于规则引擎的企业费用报销审核系统前端工程。技术栈：**Vue 3 + Vite + Pinia + Vue Router + Element Plus**，
全量使用 **JavaScript**（不使用 TypeScript），工程结构与 `codehub-front` 保持一致的分层约定。

---

## 快速开始

```bash
# 1. 安装依赖
npm install

# 2. 启动开发服务器（默认 http://localhost:5318，自动打开浏览器）
npm run dev

# 3. 生产构建（产物输出到 dist/）
npm run build

# 4. 本地预览构建产物
npm run preview
```

开发服务器通过 Vite 代理把 `/api` 转发到后端 `http://localhost:8080` 并剔除 `/api` 前缀
（后端未配置 `context-path`，故需 rewrite）。代理目标可在 `.env.development` 中通过
`VITE_PROXY_TARGET` 调整。

---

## 目录结构

```
fronted/
├── index.html                 入口 HTML
├── vite.config.js             构建与开发服务器配置（含 /api 代理）
├── jsconfig.json              @ 别名与编辑器提示
├── .env.development           开发环境变量
├── .env.example               环境变量模板
├── scripts/
│   └── gen-dict.mjs           由后端字典枚举生成前端兜底常量
└── src/
    ├── main.js                应用装配（Pinia / Router / Element Plus / 图标）
    ├── App.vue                根组件（仅路由出口）
    ├── api/                   接口层，按后端资源拆分
    │   ├── request.js         Axios 实例、拦截器、表单编码辅助、统一错误提示
    │   ├── user.js            /user/**      登录、注册
    │   ├── dict.js            /dict/**      全量字典、单字典
    │   ├── claim.js           /claim/**     报销单与明细
    │   ├── approval.js        /approval/**  审批待办与流转
    │   ├── invoice.js         /invoice/**   发票池与 OCR
    │   └── base.js            /project · /standard · /rule 基础数据
    ├── constants/
    │   └── dict.js            字典兜底常量（自动生成，勿手改）
    ├── layouts/
    │   └── BasicLayout.vue    侧边栏 + 顶栏 + 内容区骨架
    ├── router/
    │   └── index.js           路由表、全局守卫、标题设置
    ├── stores/
    │   ├── user.js            登录态与身份信息
    │   └── dict.js            字典的两级数据源
    ├── styles/
    │   └── index.css          设计变量、全局重置、通用原子类
    ├── utils/
    │   ├── auth.js            令牌读写、登录态判定、跳转登录
    │   ├── jwt.js             JWT 载荷解析（不做签名校验）
    │   ├── format.js          金额 / 日期 / 求和 / 脱敏
    │   └── status.js          业务状态到标签样式的映射
    └── views/
        ├── Login.vue
        ├── Register.vue
        ├── Dashboard.vue      工作台
        ├── Placeholder.vue    待接入模块的统一占位页
        ├── NotFound.vue
        ├── claim/ClaimList.vue
        ├── claim/ClaimForm.vue
        ├── claim/ClaimDetail.vue
        └── approval/ApprovalTodo.vue
```

---

## 工程约定

### 1. 接口层

`src/api/request.js` 统一处理三件事：

| 场景 | 后端返回 | 拦截器行为 |
| --- | --- | --- |
| 业务成功 | `{ code: 0, message, data }` | 直接 resolve `data`，页面无需判断 `code` |
| 业务失败 | `{ code: 1, message }`（HTTP 200） | reject `Error(message)`，`message` 即后端文案 |
| 令牌失效 | HTTP 401 | 清除凭证并整页跳转 `/login?redirect=...` |

补充约定：

- **表单提交走 `application/x-www-form-urlencoded`**。后端 `UserController.register(String username, String password)`
  未加 `@RequestBody`，Spring MVC 按 `@RequestParam` 语义绑定，传 JSON 会绑定失败。
  统一使用 `api/request.js` 导出的 `postForm()`。
- **Authorization 头直接放令牌本身，不加 `Bearer ` 前缀**，与 `LoginInterceptor` 的解析方式一致。
- 页面无需自己弹错误提示，`showError(error, fallback)` 会做 404 → 「该功能接口尚未在后端实现」的语义转换。

### 2. 字典

字典不落库，全部来自后端枚举，接口 `GET /dict/all` 一次下发（30 个字典 / 121 项）。
`stores/dict.js` 采用两级数据源：

1. `constants/dict.js` —— 由 `npm run gen:dict` 从后端 Java 枚举自动导出，保证首屏渲染与接口故障时不白屏；
2. `GET /dict/all` —— 运行时唯一事实来源，成功后整体覆盖兜底值。

> 后端枚举发生变更后，务必执行 `npm run gen:dict` 重新生成常量。

组件内统一通过 `useDictStore()` 取值：

```js
const dictStore = useDictStore()
dictStore.options('ClaimStatus')        // [{ code: 0, label: '草稿' }, ...]
dictStore.label('ClaimType', 1)         // '差旅费'
```

### 3. 菜单与权限

侧边菜单由路由表派生：`meta.icon` 存在且 `meta.hidden` 为假的路由自动进入菜单，
因此**新增页面只需在 `router/index.js` 注册路由并补上 `meta.title` 与 `meta.icon`**。
详情页等隐藏路由用 `meta.activeMenu` 指向父级菜单路径，保证高亮正确。

鉴权由全局前置守卫完成：非 `meta.public` 路由未登录时跳转登录页并携带 `redirect` 参数，
登录成功后回到原地址。

### 4. 样式

- 设计变量集中在 `styles/index.css` 的 `:root`，同时覆盖 Element Plus 的 `--el-color-primary` 等变量实现主题对齐。
- 组件样式一律写在 `.vue` 的 `scoped` 块内；跨页面复用的只有少量原子类（`.panel`、`.toolbar`、`.amount` 等）。
- 金额统一 `font-variant-numeric: tabular-nums` 并保留 2 位小数，通过 `utils/format.js` 格式化。

---

## 后端接口对接状态

| 模块 | 接口前缀 | 状态 |
| --- | --- | --- |
| 用户认证 | `/user/login`、`/user/register` | ✅ 已实现，前端已对接 |
| 数据字典 | `/dict/all`、`/dict/{name}` | ✅ 已实现，前端已对接 |
| 报销单 | `/claim/**` | ⏳ 待实现（`api/claim.js` 契约已就绪） |
| 审批中心 | `/approval/**` | ⏳ 待实现（`api/approval.js` 契约已就绪） |
| 发票与 OCR | `/invoice/**` | ⏳ 待实现（`api/invoice.js` 契约已就绪） |
| 项目 / 费用标准 / 规则 | `/project`、`/standard`、`/rule` | ⏳ 待实现（`api/base.js` 契约已就绪） |

未实现的模块：

- 页面已建好路由、菜单、筛选条、表格、分页与交互骨架，接口返回 404 时降级为空态说明，**不弹错误框、不白屏**；
- 发票池、项目费用、费用标准、规则引擎目前由 `views/Placeholder.vue` 承载，页面上列出了规划接口与关联数据表；
- 接口实现后，把 `Placeholder.vue` 替换为业务组件即可，路由与菜单无需改动。

---

## 运行前置条件

1. 后端 Spring Boot 服务监听 `8080`。
2. MySQL 已导入 `backend/sql/expense.sql`。

> **注意**：当前 `backend/src/main/resources/application.yml` 存在两处问题会导致后端无法启动，需先行修正：
> 1. `datasource` 被错误嵌套在 `spring.application` 下，应提升为 `spring.datasource`；
> 2. JDBC URL 缺少数据库名，`jdbc:mysql://localhost:3306/` 应补全为 `jdbc:mysql://localhost:3306/expense`。

---

## 部署说明

生产环境由 Nginx 托管 `dist/`，需要两条关键配置（history 路由模式下缺一不可）：

```nginx
location / {
    root /usr/share/nginx/html;
    try_files $uri $uri/ /index.html;   # SPA 路由回退
}

location /api/ {
    proxy_pass http://127.0.0.1:8080/;  # 末尾斜杠用于剔除 /api 前缀
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
```
