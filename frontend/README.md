# OBSERVATORY · 前端

温湿度观测台的前端。1920×1080 固定舞台 + 等比缩放。

## 跑起来

```bash
cd frontend
pnpm install
pnpm dev        # http://localhost:5173
pnpm build      # 产物在 dist/
```

开发态 `/api` 已代理到 `http://127.0.0.1:8080`（见 `vite.config.js`）。

**后端没起也能开发 UI**：

```bash
# PowerShell
$env:VITE_MOCK="1"; pnpm dev
# bash
VITE_MOCK=1 pnpm dev
```

假数据在 `src/api/mock.js`，结构与 `docs/api.md` 一致；只在 DEV 下生效，生产构建会被摇掉。

## 目录

```
src/
├── main.js
├── App.vue                  # 1920×1080 舞台 + 等比缩放
├── styles/
│   ├── tokens.css           # 设计令牌（颜色 / 字号 / 间距 / 动效）
│   └── base.css             # 重置 + 流光底 + 通用零件
├── components/
│   ├── Mark.vue             # 标识：被斜切的圆环
│   └── bots/
│       ├── BotA.vue         # 探针（高瘦胶囊 · 扫描条 · 指认）
│       ├── BotB.vue         # 守望（矮宽 · 大镜头）
│       ├── BotC.vue         # 信使（方块 · 波形屏 · 履带 · 螺旋桨）
│       └── BotD.vue         # 门卫（拱形 · 门镜 · 钥匙孔）
└── pages/
    └── HeroPage.vue         # 首屏（封面）
```

## 约定

- 颜色 / 字号 / 间距**只从 `tokens.css` 取**，组件里不写裸值。
- 角色动效只动 `transform` / `opacity`；`prefers-reduced-motion` 下全部静止。
- 角色规格见 `../design/CHARACTERS.md`。

## 页面进度

| 页面 | 状态 |
|---|---|
| 首屏 `/` | ✅ |
| 登录 `/login` | ✅（表单 + 会话 Cookie + 门卫联动） |
| 大屏 `/dashboard` | ✅（六区块 · **SSE 实时**，断线自动降级轮询） |
| AI 助手 `/agent` | ✅（访谈体 + `sources` 出处 + 支持 `?q=` 直达）· **需登录** |
| 报告 `/reports` | ✅（列表 + 正文四章节 + 打印 / 存 PDF）· **需登录** |
| 设备管理 `/admin/devices` | ✅（状态机 + 原因 + 审计）· **需 ADMIN** |
| 审计 `/admin/audit` | ✅（分页 + 变化对比）· **需 ADMIN** |
| 报警处置 `/alarms` | ✅（确认 / 处理中 / 关闭 + 备注）· **需登录** |
| 404 | ✅（兜底路由 + 独立页面） |
| 单端口部署 | ✅（打进 Spring Boot，只开 8080） |

## 登录与权限（阶段 4）

`src/stores/user.js`（Pinia）+ `router/index.js` 的 `beforeEach`

| 路由 | `meta.auth` | 行为 |
|---|---|---|
| `/` `/login` `/dashboard` | `guest` | 任何人都能看 |
| `/agent` `/reports` | `user` | 未登录 → 跳 `/login?redirect=…` |
| （后续管理页） | `admin` | 非 ADMIN → 回 `/dashboard` |

- 登录态只向后端确认**一次**（`ensureLoaded`），之后走内存
- 后端 `/api/auth/me` 未登录返回 `data: null`（不是 401），前端据此判断
- 401 由 axios 拦截器兜底：自动跳登录页

## 单端口部署（阶段 9）

前端产物直接打进 Spring Boot，只跑一个 jar：

```bash
# 1. 构建前端
cd projects/iot-alarm/frontend
pnpm build

# 2. 产物拷进后端
#    → D:\javawebstudyspace\iot-server\src\main\resources\static\
xcopy dist\* ..\..\..\..\javawebstudyspace\iot-server\src\main\resources\static\ /E /Y

# 3. 打包后端
cd D:\javawebstudyspace\iot-server
mvnw.cmd -DskipTests package

# 4. 只开这一个
java -jar target\iot-server-0.0.1-SNAPSHOT.jar
```

然后浏览器打开 **http://127.0.0.1:8080**，前端和接口同源，不用再起 Vite。

### 配套的两处配置

| 位置 | 作用 |
|---|---|
| `vite.config.js` → `base: '/'` | 产物用绝对路径 `/assets/...`，深链接才不会 404 |
| 后端 `SpaController` | 所有不含点号的路径转发 `index.html`；`/api/**` 除外 |

所以 `/dashboard`、`/admin/audit` 直接粘到地址栏也能打开，找不到的路径由前端渲染 404 页。

`src/composables/useAlarmStream.js` · 连的是 **`/api/sse/stream`**

| 事件 | 前端处理 | 后端现状 |
|---|---|---|
| `alarm` | 拆数组 → 逐条插入列表头部 + 高亮滑入，KPI 本地 +1，3s 后拉概览校准 | ✅ 推 `List<Alarm>` |
| `snapshot` | 覆盖 `overview` + `latest` | ⬜ 未实现 |
| `status` | 按 `deviceId` 就地更新设备行 | ⬜ 未实现 |
| `heartbeat` | 忽略（只确认链路活着） | ⬜ 未实现 |

连续失败 3 次自动关掉 EventSource，降级成 10s 轮询，右上角 `LIVE` 变 `轮询 10s`。

## SSE（阶段 3）

> 见下方组件说明。

## 与后端的字段对齐（2026-11-17）

前端一律按 `iot-server` 实际返回取值，和早期设计稿的差异见 `docs/api.md` §1.1：

| 位置 | 用的字段 |
|---|---|
| 设备 | `deviceId` / `location` / `status` / `temperature` / `humidity` / `alarming` |
| 报警 | `alarmLevel` / `metricValue` / `ackStatus` |
| 审计 | `sysName`（无 `action` 字段，用 `fromValue → toValue`） |
| Agent | 请求 `{ message }`；返回 `{ answer, sources: string[] }` |
| 最新报警 | `GET /api/alarms/latest?limit=` —— 后端**优先读 Redis**（Spark 实时写入），Redis 挂了自动退回 MySQL |
