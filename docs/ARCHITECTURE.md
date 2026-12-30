# 架构说明

## 组织方式

后端采用模块化单体与六边形分层。HTTP 入站适配器只依赖应用用例端口；应用服务编排事务、权限范围与幂等；价格判定规则集中在领域层；MySQL/H2 持久化、附件文件存储与密码算法在基础设施层实现出站端口。前端构建产物打进后端 JAR 的静态资源，由后端统一托管，部署形态为单个应用容器加 MySQL 容器。

```mermaid
flowchart LR
  HTTP["api/controller 入站适配器"] --> IN["application/port/in 用例"]
  IN --> APP["application/service 用例实现"]
  APP --> RULES["domain/service/rules R1/R2 判定"]
  APP --> OUT["domain/port 出站端口"]
  ADAPTER["infrastructure/persistence 等出站适配器"] -. "实现端口" .-> OUT
  ADAPTER --> DB["MySQL 8.0.46 / H2 演示库"]
  ADAPTER --> FILES["附件图片目录"]
  CONFIG["config 装配与安全过滤"] --> APP
  CONFIG --> ADAPTER
  BOOT["bootstrap 空库初始化与演示种子"] --> OUT
```

## 后端职责

| 位置 | 责任 |
| --- | --- |
| `api/controller` | HTTP 参数校验、DTO 转换、状态码映射，只依赖应用用例端口 |
| `api/security` | 解析 `Authorization: Bearer <token>`，把当前账号放入请求上下文 |
| `api/error` | 业务异常转统一错误体 `{code, message}`，状态码 400/401/403/404/409/422 |
| `application/port/in` | 控制器调用的用例契约：认证、组织、商品清单、任务报送、巡检、参考价、工单、工作台台账统计 |
| `application/service` | 用例编排：数据范围校验、事务边界、requestId 幂等、判定与工单联动、站内通知 |
| `domain/model` | 片区、服务区、门店、账号、SKU、监管清单、任务、报送版本、巡检、参考价版本、工单与流水 |
| `domain/service/rules` | R1/R2 判定规则与工单状态机，见下节 |
| `domain/port` | 仓储与文件存储等出站契约 |
| `infrastructure/persistence` | JdbcTemplate 参数化 SQL、行映射、schema 幂等建表 |
| `infrastructure/security` | BCrypt 密码散列、JWT 签发与校验 |
| `config` | 数据源选择（DB_HOST 存在走 MySQL，否则 H2）、静态资源与 SPA 回退、`/api/health` |
| `bootstrap` | 空库创建管理员；`SEED_DEMO=true` 时写入演示组织、账号、清单、参考价与预置工单 |

## 判定规则位置

两条判定规则都在 `domain/service/rules`，应用服务只负责取数、落库与建单：

- R1 报送价偏高：报送普通单件价高于参考价乘以一加允许上浮比例时命中，偏离率按 `(报送价 - 参考价) / 参考价` 计算并保留两位小数。等于上限不命中。无有效参考价时判定为待补基准，参考价发布后对该片区待补基准记录重算。
- R2 标价结算不一致：同店同 SKU 同计价单位的结算单价与有效标价相差达到 0.01 元时命中，记录差额与方向（高收/低收）。小票证据不全时判定为待补证，补证后重判。
- 条件优惠报送与条件标价巡检进入条件复核，不直接套用 R1/R2。
- 每次判定与重算写入判定日志，保留原结果、重算原因与时间。
- 命中规则生成待核查工单。工单状态机为待核查、待整改、待复核、已办结、已排除；状态不符的动作返回 409。派发后默认 48 小时到期，逾期标记并通知责任人与片区监管员。

金额比较使用十进制定点数。报送版本、判定、工单与流水在同一事务写入；相同 requestId 重试返回原结果。

## 认证与令牌

登录 `POST /api/auth/login` 校验账号口令后签发 JWT。令牌包含账号主体、角色、数据范围、签发时间、过期时间、唯一标识 jti 与账号 token_version。签名密钥由环境变量 `JWT_SECRET` 提供，长度至少 32 字节。

退出登录把当前令牌的 jti 写入撤销表，重复退出返回成功，同账号其他设备令牌继续有效。改密、账号停用与启用递增 token_version，该账号全部旧令牌在后续请求返回 401。撤销状态持久化在数据库，重启后继续生效。首次登录须改密的账号在改密完成前只放行改密与退出接口。

数据范围在服务端逐请求校验：管理员全量，监管员限本片区，门店经办人限本店，巡检员限分配门店。列表、详情、导出与附件下载使用同一套范围校验，越权返回 403。

## 行为埋点 3W1H

| 3W1H | 项目实现 |
| --- | --- |
| What | 登录、退出、改密、报送提交、巡检提交、参考价发布、工单动作与导出记录账号、动作、结果、耗时与时间 |
| Where | 切面位于 `config/observation`，注解位于 `application/observation`，写入经出站端口落到 `infrastructure/persistence` 的行为事件表 |
| Why | 追踪认证结果与关键业务动作的成功率、耗时和操作人，支撑审计与问题定位 |
| How | Spring AOP 切面包裹标注方法，成功与失败都记录；埋点在独立事务写入，业务回滚时埋点保留，埋点写入失败只记受控告警 |

埋点保存令牌 jti 作为会话标识。密码、JWT 原文、小票正文与表单正文不进入埋点与日志。

## 前端分层

```text
views / components
       ↓
services / router / utils
       ↓
stores / api / config
       ↓
types
```

| 位置 | 责任 |
| --- | --- |
| `src/types` | 接口 DTO、枚举码与中文映射 |
| `src/config` | 接口基址、角色与菜单配置 |
| `src/api` | 统一 HTTP 请求、令牌注入、401 清理、文件上传下载、CSV 导出 |
| `src/stores` | 登录态与页面共享状态 |
| `src/services` | 页面动作编排：提交、更正、补证、工单流转后刷新 |
| `src/router` | 路由与按角色的入口守卫 |
| `src/utils` | 金额、日期与状态标签格式化 |
| `src/views` | 工作台、今日报送、巡检、工单、台账、统计、管理页面 |
| `src/components` | 状态块、照片上传、附件预览等复用组件 |

页面与组件经 `services` 调用后端，请求入口集中在 `src/api`。`frontend/scripts/check-architecture.mjs` 检查层间引用方向与统一请求入口，`npm run check:architecture` 执行该检查。

## 部署形态

`Dockerfile` 三阶段构建：Node 构建前端，Maven 把前端 dist 打进后端静态资源并打包 JAR，Temurin JRE 以非 root 用户运行，镜像带 `org.opencontainers.image.revision` 标签。`compose.yaml` 编排 MySQL 8.0.46 与应用，数据库健康检查通过后应用才启动，数据卷分别保存数据库与附件图片。`compose.test.yaml` 使用独立库名、独立数据卷与独立端口，开启演示种子。无 Docker 的本地演示使用 `run.sh`，默认 H2 文件库。
