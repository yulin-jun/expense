# fronted · 前端模块

费用报销审核系统的 Web 前端。**Vue 3 + Vite 6 + Pinia + Vue Router 4 + Element Plus**。

> 完整的项目说明、环境准备、接口对接状态、开发约定与部署方式见仓库根 [`../README.md`](../README.md)。本文件仅保留本模块的运行命令与目录要点。

## 常用命令

```bash
npm install          # 安装依赖
npm run dev          # 开发服务器 http://localhost:5318（/api 代理到后端，保留热更新）
npm run build        # 构建并输出到 ../backend/src/main/resources/static（供后端单端口托管）
npm run build:dist   # 构建到独立 dist/ 目录（供 Nginx 部署）
npm run gen:dict     # 后端字典枚举变更后，重新生成 src/constants/dict.js
```

## 两种访问方式

| 方式 | 入口 | 特点 |
| --- | --- | --- |
| 单端口（后端托管） | `http://localhost:<application.yml 的 server.port>` | 与生产一致，只需启动后端；改前端后须重新 `npm run build` |
| 开发态（Vite） | `http://localhost:5318` | 保留热更新，改代码即时生效 |

## 目录要点

| 路径 | 说明 |
| --- | --- |
| `src/api/request.js` | Axios 实例与拦截器，`baseURL` 为 `/api`。表单提交必须走 `postForm()`（后端按 `@RequestParam` 绑定，传 JSON 会失败）；`Authorization` 头不带 `Bearer` 前缀 |
| `src/api/*.js` | 按后端资源拆分的接口契约，未实现模块在文件头已标注状态 |
| `src/stores/dict.js` | 字典两级数据源：`constants/dict.js` 兜底 + `GET /api/dict/all` 覆盖 |
| `src/router/index.js` | history 模式；路由表即菜单来源，`meta.icon` 存在即进入侧边栏 |
| `src/views/Placeholder.vue` | 待接入模块的统一占位页，列出规划接口与关联数据表 |
| `src/styles/index.css` | 设计变量与 Element Plus 主题变量覆盖 |
| `scripts/gen-dict.mjs` | 解析 `../backend` 的 Java 枚举生成字典常量 |

## 与后端联调

**路径约定：后端接口一律以 `/api` 为前缀**（如 `/api/user/login`），前端基址同为 `/api`，开发与生产行为一致。

```
开发态：浏览器 → Vite (5318) ──/api（原样转发，不改写）──▶ Spring Boot (8080)
生产态：浏览器 → Spring Boot (server.port) 同源直连 /api
```

代理目标在 `.env.development` 中通过 `VITE_PROXY_TARGET` 调整。**若修改后端 `server.port`，此处需同步更新**，否则开发态代理会指向旧端口。
