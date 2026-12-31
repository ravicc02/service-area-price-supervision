# 服务区超市商品价格监管系统

高速公路服务区超市价格监管系统：门店每日报送价格，巡检员现场核对价签与小票，监管员按参考价判定报送价偏高（R1）与标价结算不一致（R2），预警工单派发、整改、复核闭环，工作台汇总漏报与待办，台账跨店对比，报表统计报送率、预警率与办结率。

技术栈：Vue 3 + Vite + TypeScript 前端，Spring Boot 3.5.7 + Java 21 + JdbcTemplate 后端，MySQL 8.0.46，Docker Compose 部署。前端构建产物打进后端 JAR，由后端统一托管。架构见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)，功能追踪见 [docs/PRD-TRACEABILITY.md](docs/PRD-TRACEABILITY.md)，验证范围见 [docs/VALIDATION.md](docs/VALIDATION.md)。

## 快速启动（Docker Compose）

需要 Docker Desktop。复制 `.env.example` 为 `.env`，把占位值逐项换成真实值，随后执行：

```powershell
./deploy.ps1
```

脚本校验 `.env` 必填项，构建前后端镜像，启动 MySQL 与应用，轮询 `/api/health` 直到就绪。默认访问 http://127.0.0.1:8080，端口由 `.env` 的 `APP_PORT` 决定。等价的手工命令：

```bash
docker compose up -d --build
docker compose logs -f app
docker compose down
```

空库首次启动只创建管理员账号 `admin`，初始口令为 `.env` 的 `INITIAL_PASSWORD`，首次登录改密。组织、商品、监管清单与参考价由管理员和监管员在系统内录入。数据库与附件图片分别保存在数据卷 `db-data` 与 `app-data`，`docker compose down` 保留数据卷。

## 配置

| 变量 | 说明 | 默认 |
| --- | --- | --- |
| `DB_PASSWORD` | MySQL 应用账号口令 | 必填 |
| `DB_ROOT_PASSWORD` | MySQL root 口令 | 必填 |
| `INITIAL_PASSWORD` | 空库管理员 `admin` 初始口令 | 必填 |
| `JWT_SECRET` | JWT 签名密钥，至少 32 字节随机串 | 必填 |
| `APP_PORT` | 应用对外端口 | `8080` |
| `SEED_DEMO` | 演示种子开关 | `false` |
| `DB_NAME` | 数据库名 | `price_supervision` |
| `DB_USER` | MySQL 应用账号 | `supervision` |
| `REVISION` | 镜像 revision 标签，deploy.ps1 自动注入 | `local` |

应用容器内固定使用 `DB_HOST=db`、`DB_PORT=3306`、`PORT=8080`、`IMAGE_DIR=/app/data/images`。无 Docker 本地运行时可另设 `REPORT_DEADLINE`（报送截止，默认 `10:00`）、`RECTIFY_HOURS`（整改时限小时，默认 48）、`TOKEN_TTL_HOURS`（令牌有效期小时，默认 12）。

## 演示模式

`.env` 中设 `SEED_DEMO=true` 后启动，系统写入演示种子：2 片区、2 服务区、4 门店、14 SKU、覆盖当日的监管清单与任务、参考价，以及预置的 R1 与 R2 待核查工单各一张。演示账号只在演示模式存在：

| 账号 | 口令 | 角色 |
| --- | --- | --- |
| admin | Admin@123 | 系统管理员 |
| regulator | Demo@123 | 华东片区监管员 |
| regulator2 | Demo@123 | 华南片区监管员 |
| store_north | Demo@123 | 临江北向店经办人 |
| store_south | Demo@123 | 临江南向店经办人 |
| inspector | Demo@123 | 巡检员（临江两店） |

试算场景：临江北向店 550mL 饮用水报送 2.50 元、参考价 2.00 元上浮 20%，已生成 R1 待核查工单（偏离 25.00%）；价签 2.50 元、小票 2.80 元已生成 R2 待核查工单（高收 0.30 元）。巧克力华东片区未设参考价，报送后进入待补基准。

测试容器使用独立库、独立数据卷与独立端口，固定开启演示种子：

```bash
docker compose -f compose.test.yaml up -d --build   # http://127.0.0.1:18081
docker compose -f compose.test.yaml down
```

## 无 Docker 本地启动

本机需要 Node.js 24、Java 21 与 Maven 3.9+。`run.sh` 构建前端、打包后端并启动，默认 H2 文件库：

```bash
SEED_DEMO=true ./run.sh            # 默认端口 8080，PORT=18080 可改端口
```

切 MySQL 8 时设置 `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD` 后再启动。重置本地演示数据：停服务后删除 `backend/data/` 再启动。

## 架构概览

后端模块化单体与六边形分层：`api/controller` 只依赖 `application/port/in` 用例端口，`application/service` 编排事务、数据范围与幂等，R1/R2 判定与工单状态机在 `domain/service/rules`，持久化与安全实现在 `infrastructure`。退出登录撤销令牌 jti，改密与停用递增 token_version 使旧令牌失效。前端按 `types → config/api/stores → services/router/utils → views/components` 分层，页面经 services 调用后端。细节见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

## 验证

```powershell
./test-local.ps1
```

依次执行后端 `mvn test`、前端 `check:architecture` 与前端生产构建。单独执行：

```bash
mvn -B -ntp -f backend/pom.xml test
npm --prefix frontend ci
npm --prefix frontend run check:architecture
npm --prefix frontend run build
```

验证方法与边界见 [docs/VALIDATION.md](docs/VALIDATION.md)。

## 目录结构

```text
backend/    Spring Boot 后端（api / application / domain / infrastructure / config / bootstrap）
frontend/   Vue 3 前端（src/{api,services,stores,router,types,config,utils,views,components}）
db/         schema.sql 建表脚本、demo-data.sql 演示数据说明
docs/       ARCHITECTURE.md、PRD.md、CONTRACT.md、PRD-TRACEABILITY.md、VALIDATION.md
docs/项目文档/  01–10 全流程文档、实施部署文档、测试用例、分工计划
docs/screenshots/ 桌面与移动、深浅色界面截图
Dockerfile / compose.yaml / compose.test.yaml / .env.example   容器部署
deploy.ps1 / test-local.ps1   部署与本地检查脚本
run.sh      无 Docker 本地启动
```

## 与文档编号对应

- 功能 FR-01～FR-21（03 需求规格说明书）：账号组织 FR-01/02、商品清单 FR-03/04、任务报送 FR-05～09、巡检 FR-10、参考价与判定 FR-11～14、工单 FR-15～18、工作台台账统计 FR-19～21。逐项追踪见 [docs/PRD-TRACEABILITY.md](docs/PRD-TRACEABILITY.md)。
- 模块 M-01～M-08（04 系统设计）：账号组织、商品清单、任务报送、现场巡检、参考价与判定、工单、统计台账、附件审计。
- 接口按 04 §5 与 docs/CONTRACT.md；判定与状态机决策见 05 ADR-003～005。
- 验收用例 A01–A12（PRD §8）与 AC-01～AC-14（03 表 7）的执行记录填入 07 测试报告与 09 交付验收报告。
