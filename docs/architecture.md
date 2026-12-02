# 架构与技术栈

> 读者：项目作者本人。
> 目标：在动手写第一行代码前，知道系统长什么样、每一层负责什么、用什么工具。

---

## 一、系统全景

```
┌──────────────────────────────────────────────────────────────┐
│  浏览器（Vue3 SPA，最终由 Spring Boot 托管静态资源）              │
└───────────────┬──────────────────────────────┬───────────────┘
                │ HTTP (JSON)                  │ SSE (text/event-stream)
                ▼                              ▼
┌──────────────────────────────────────────────────────────────┐
│  Spring Boot 3.2  :8080        ← 你负责的部分                   │
│  ├─ Controller  参数校验 / 权限 / 统一响应                       │
│  ├─ Service     业务逻辑 / 事务                                 │
│  ├─ Mapper      MyBatis-Plus + 手写 XML                        │
│  ├─ SSE Hub     订阅 Redis → 推给浏览器                         │
│  └─ Agent       工具调用 → LLM → 流式返回                       │
└──────┬──────────────────┬──────────────────┬─────────────────┘
       │                  │                  │
       ▼                  ▼                  ▼
   MySQL 8            Redis 7           LLM API
 (真相/历史)      (最新态/推送通道)   (OpenAI 兼容)
       ▲                  ▲
       │                  │
┌──────┴──────────────────┴────────────────────────────────────┐
│  数据面（独立进程，DSH 负责）                                    │
│  Producer ──► Kafka(iot_msg) ──► Spark Structured Streaming   │
└──────────────────────────────────────────────────────────────┘
```

**关键点：数据面和服务面是两个独立进程，通过 MySQL / Redis 解耦。**
你不用关心 Spark 怎么跑，只要知道它往哪几张表写数据、按什么格式写 Redis。

---

## 二、你的边界

| 归你 | 归我（DSH） |
|---|---|
| `server` 模块（Spring Boot 全部业务） | `producer` 模块 |
| `web` 模块（Vue3 全部页面） | `stream-job` 模块（Spark） |
| 接口实现、权限、Agent、报告 | 建表脚本、Redis key、对账脚本 |
| 前端交互与图表 | 一键启动、回填数据 |

**交界处只有三样**：表结构、Redis key、接口文档。前两样已经冻结在 `docs/data-contract.md`，第三样是本目录的 `api.md`。

---

## 三、后端分层（每层的职责和禁止事项）

```
controller   接请求、校验参数、取当前用户、调 service、返回统一响应
             ❌ 不写业务逻辑，不直接调 mapper

service      业务规则、事务边界、组合多个 mapper
             ❌ 不拼 HTTP 相关的东西，不返回 DTO 以外的对象

mapper       只做数据访问（MyBatis-Plus 或 XML）
             ❌ 不写业务判断

domain       entity（对应表）/ dto（入参）/ vo（出参）/ enums（枚举）
             ❌ 不把 entity 直接返回给前端
```

### 目录结构

```
server/src/main/java/com/example/iot/
├── IotApplication.java
├── config/            # SecurityConfig, RedisConfig, WebConfig, MybatisPlusConfig
├── common/
│   ├── ApiResponse.java      # 统一响应体
│   ├── BizException.java
│   ├── GlobalExceptionHandler.java
│   ├── TraceIdFilter.java
│   └── PageResult.java
├── domain/
│   ├── entity/        # Sensor, AlarmItem, AlarmMinuteStat, SysUser, AuditLog, AlarmAck, Report
│   ├── dto/           # LoginDTO, SensorStatusDTO, AlarmQueryDTO, ChatDTO
│   ├── vo/            # OverviewVO, AlarmVO, MinuteStatVO, SensorVO, ReportVO
│   └── enums/         # SensorStatus, AlarmType, AlarmLevel, AckStatus, UserRole
├── mapper/            # 接口 + resources/mapper/*.xml
├── service/           # 接口 + impl
├── controller/        # AuthController, DashboardController, SensorController,
│                      # AlarmController, AuditController, AgentController,
│                      # ReportController, SseController
├── security/          # UserDetailsServiceImpl, SessionConfig
├── sse/               # SseHub（管理连接）、RedisSubscriber（订阅报警频道）
├── agent/             # AgentService, ToolRegistry, tools/*
└── report/            # ReportService, TemplateGenerator, AiGenerator
```

---

## 四、前端结构

```
web/src/
├── main.js
├── App.vue
├── router/index.js         # 路由 + 守卫（/admin 需要 ADMIN）
├── stores/
│   ├── user.js             # 当前用户、登录态
│   └── alarm.js            # SSE 收到的实时报警
├── api/
│   ├── request.js          # axios 实例：baseURL、拦截器、统一错误
│   ├── auth.js  sensor.js  alarm.js  stats.js  agent.js  report.js
├── views/
│   ├── Dashboard.vue       # 大屏（公开）
│   ├── Login.vue
│   ├── admin/Sensors.vue
│   ├── admin/Audit.vue
│   └── Report.vue
├── components/
│   ├── KpiCard.vue
│   ├── SensorGrid.vue      # 10 台状态阵列
│   ├── MinuteChart.vue     # ECharts 柱状图
│   ├── AlarmTable.vue
│   ├── StreamTable.vue     # 实时数据流
│   └── AgentDrawer.vue     # 右下角 Agent 抽屉
└── utils/format.js
```

---

## 五、技术栈（版本锁死，不要中途升级）

### 后端

| 技术 | 版本 | 用途 | 备注 |
|---|---|---|---|
| JDK | 17 | 运行 | Boot 3 与 Spark 3.5 都要求 17 |
| Maven | 3.9.x | 构建 | 用阿里云镜像 |
| Spring Boot | 3.2.5 | 全家桶 | 别用 3.3+，教程少 |
| Spring Web | 随 Boot | REST | |
| Spring Security | 随 Boot | 登录鉴权 | Session 模式 |
| MyBatis-Plus | 3.5.6 | ORM | Boot 3 必须用 `mybatis-plus-spring-boot3-starter` |
| MySQL Connector | 8.0.33 | 驱动 | |
| spring-boot-starter-data-redis | 随 Boot | Redis | |
| spring-boot-starter-validation | 随 Boot | 参数校验 | |
| springdoc-openapi | 2.3.0 | 接口文档 UI | 访问 `/swagger-ui.html` |
| Lombok | 1.18.30 | 减少样板 | 装 IDEA 插件 |
| EasyExcel | 3.3.4 | 导出 Excel | 报告导出用 |

> **不要加**：Spark、Kafka 客户端、Netty 相关依赖。它们在独立模块里，加进 server 会导致包冲突。

### 前端

| 技术 | 版本 | 用途 |
|---|---|---|
| Node.js | 20 LTS | 运行时 |
| Vite | 5.x | 构建 |
| Vue | 3.4 | 框架 |
| Vue Router | 4.x | 路由 |
| Pinia | 2.x | 状态 |
| Axios | 1.x | 请求 |
| Element Plus | 2.x | 组件库（表格/表单/弹窗） |
| ECharts | 5.5 | 图表 |
| dayjs | 1.11 | 时间格式化 |

> 大屏页面**不用** Element Plus 的布局组件，手写 CSS Grid 更可控；Element Plus 只用于管理台的表格和表单。

### 工具

| 工具 | 用途 | 备注 |
|---|---|---|
| IntelliJ IDEA | 后端 IDE | 社区版够用 |
| VS Code | 前端 IDE | 也可用 IDEA |
| Docker Desktop | 起 MySQL/Redis/Kafka | Windows 需要 WSL2 |
| Apifox / Postman | 调接口 | **先建接口集，再写代码** |
| DBeaver / Navicat | 看数据库 | 免费选 DBeaver |
| RedisInsight | 看 Redis | 可选 |
| Git | 版本管理 | 每个阶段至少一次 commit |
| Chrome DevTools | 看网络/SSE | Network → EventStream |

---

## 六、六个关键决策（别改，改了会踩坑）

### 1. 最终单端口，开发双端口

- **开发时**：Vue 跑 5173，Spring Boot 跑 8080，用 **Vite 的 proxy** 把 `/api` 转发到 8080。
- **交付时**：`npm run build`，产物拷到 `server/src/main/resources/static/`，只有一个 8080。

用 proxy 而不是配 CORS——**CORS 是新手最容易卡一天的东西，proxy 一行配置解决**。

### 2. 登录用 Session，不用 JWT

同源部署，Session 最省事：浏览器自动带 Cookie，后端 `HttpSession` 直接取用户。
JWT 要处理令牌存储、过期刷新、登出失效，全是额外的工作量。

### 3. 实时推送用 SSE，不用 WebSocket

单向推送（服务器 → 浏览器），`EventSource` 浏览器自带断线重连，后端一个 `SseEmitter` 就够。
WebSocket 是双向的，你这里没有客户端发消息的需求。

### 4. MyBatis-Plus 和 XML 分工

- 单表 CRUD、分页 → MyBatis-Plus 的 `BaseMapper` + `LambdaQueryWrapper`
- 多表 / 聚合 / `GROUP BY` → 手写 XML

不要用 MP 的 `selectMaps` 拼复杂 SQL，可读性极差。

### 5. Agent 只读，且必须复用 Service

Agent 的每个工具，内部调的都是**你已经写好的 Service 方法**，不是新写一套 SQL。
这样页面数字和 Agent 回答永远一致——这是“闭环”的技术保证。

### 6. 所有接口先定文档，再写代码

本文档就是契约。改接口先改文档，再改代码，再改前端。

---

## 七、一次请求的完整链路

以「大屏加载概览」为例：

```
Dashboard.vue  onMounted()
  → api/stats.js  getOverview()
  → axios GET /api/overview
  → Vite proxy 转发到 :8080
  → TraceIdFilter 生成 traceId 放进 MDC
  → DashboardController.overview()
  → AlarmService.getOverview(date)
  → AlarmMapper (XML) 查 MySQL
  → 组装 OverviewVO
  → 返回 ApiResponse{code:0, data:..., traceId}
  → axios 拦截器判断 code
  → 页面渲染
```

排查问题时，顺着这条链从两端往中间夹：**先看浏览器 Network，再看后端日志的 traceId**。

---

## 八、配置分层

```
application.yml          公共配置
application-dev.yml      本地：localhost 的 MySQL/Redis，日志 DEBUG
application-prod.yml     部署：环境变量注入密码，日志 INFO
```

启动时 `--spring.profiles.active=dev`。

**密码不要写进 git**：本地可以写，但提交前改成环境变量占位符。

---

## 九、下一步

接口细节见 [`api.md`](api.md)，开发顺序见 [`plan.md`](plan.md)。
