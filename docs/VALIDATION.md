# 验证记录

## 验证方法

| 检查 | 命令 | 范围 |
| --- | --- | --- |
| 后端测试 | `mvn -B -ntp -f backend/pom.xml test` | R1 边界、R2 差额、requestId 幂等、越权 403、状态冲突 409、任务去重、报送率试算、令牌撤销与版本失效 |
| 前端架构检查 | `npm --prefix frontend run check:architecture` | 前端层间引用方向、页面经 services 调用后端、统一请求入口 |
| 前端构建 | `npm --prefix frontend run build` | 类型检查与生产构建 |
| 本地全量检查 | `./test-local.ps1` | 依次执行后端测试、前端架构检查与构建 |
| 容器部署 | `./deploy.ps1` 后访问 `/api/health` | 镜像构建、MySQL 健康检查、应用启动与健康接口 |
| 测试容器 | `docker compose -f compose.test.yaml up -d --build` | 独立库与数据卷、演示种子、独立端口 18081 |

## 执行结果

2026-12-29 本 VM 实测：

| 检查 | 结果 |
| --- | --- |
| 后端测试 `mvn -o test` | 32/32 通过（集成 10、ArchUnit 分层 10、认证撤销 5、AOP 观察 3、空库管理员 1、schema 迁移 1、R1/R2 规则边界 2） |
| 前端架构检查 | 通过，34 个源文件 |
| 前端构建（含 vue-tsc） | 通过 |
| 本地冒烟（SEED_DEMO=true、H2、端口 18081） | `/api/health` 200；regulator 登录 200；工作台 200；退出后旧 token 401；重复退出 200；管理员查 login_logs 200（5 条）；非管理员 403；behaviors 200 |
| Playwright 回归（隔离环境变量 + 18081） | 12/12 通过 |
| 界面截图 | screenshots/10~12，登录页、工作台桌面与移动端目检完好 |
| 容器启动与健康检查 | 本 VM 无 Docker，未执行 |

## 验证边界

- MySQL 真库与 Docker 镜像构建在本 VM 未实测，本 VM 无 Docker。compose 文件只做了文本层面的静态核对，`docker compose config` 未执行。
- 后端集成测试在 H2 的 MySQL 兼容模式运行。MySQL 8.0.46 真库的建表、判定与工单流程在部署机用 compose.test.yaml 验证。
- 演示种子只在 `SEED_DEMO=true` 时写入。正式部署的空库只创建管理员账号，组织、商品与清单由管理员录入。
- 附件图片保存在应用数据卷。数据库卷与附件卷配套备份与恢复的演练记录填入 08 部署方案与运维手册。
- 性能指标（任务与工单列表第 95 百分位响应时间）的测量条件与结果填入 07 测试报告。
