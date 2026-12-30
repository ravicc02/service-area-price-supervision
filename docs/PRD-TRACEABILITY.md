# PRD 追踪表

功能编号 FR-01～FR-21 出自 03 需求规格说明书，业务口径出自 PRD.md，接口契约见 CONTRACT.md。实现位置按目标分层填写，测试列的执行结果见 VALIDATION.md。

| 编号 | 功能 | 实现位置 | 接口 | 测试 |
| --- | --- | --- | --- | --- |
| FR-01 | 账号登录与会话 | `api/controller` 认证、`application/service` 认证用例、`infrastructure/security` JWT 与 BCrypt；前端 `views` 登录页、`stores` 登录态 | `POST /api/auth/login`、`POST /api/auth/logout`、`POST /api/auth/change-password`、`GET /api/me` | 后端集成测试：停用 403、密码错 401、退出与改密后旧令牌失效 |
| FR-02 | 组织与门店建档 | `application/service` 组织用例、`infrastructure/persistence` 组织仓储；前端 `views` 管理页 | `GET /api/org/tree`、`POST /api/org/regions`、`POST /api/org/areas`、`POST /api/org/stores`、`PUT /api/org/stores/{id}`、`POST /api/org/stores/{id}/disable`、`GET/POST /api/users` | 后端集成测试：有未结工单停用门店 409、范围过滤 |
| FR-03 | 商品档案 | `application/service` 商品用例；前端 `views` 管理页 | `GET/POST /api/skus`、`PUT /api/skus/{id}` | 后端集成测试：条码重复 409、已有业务记录改规格 422 |
| FR-04 | 监管清单维护 | `application/service` 清单用例；前端 `views` 管理页 | `GET/POST /api/supervision-list`、`POST /api/supervision-list/{id}/stop` | 后端集成测试：时段重叠 409、停用次日生效 |
| FR-05 | 日报任务生成 | `application/service` 任务用例、定时生成；前端 `views` 今日报送 | `GET /api/tasks`、`POST /api/tasks/generate`、`GET /api/tasks/{id}` | 后端集成测试：重复生成只补缺项、同店同 SKU 同日唯一 |
| FR-06 | 价格报送提交 | `application/service` 报送用例、`domain/service/rules` R1；前端 `views` 今日报送、`components` 照片上传 | `POST /api/reports`、`POST /api/attachments`、`GET /api/attachments/{id}` | 后端集成测试：requestId 幂等、附件类型与大小校验 |
| FR-07 | 条件优惠与缺货申报 | `application/service` 报送用例、`domain/service/rules` 条件复核分支 | `POST /api/reports`（reportType 为 PROMO、CONDITION_ONLY、OUT_OF_STOCK） | 后端集成测试：条件优惠不直接套 R1、缺货任务状态 |
| FR-08 | 报送更正与版本保留 | `application/service` 报送用例、判定日志 | `POST /api/reports`（带 correctionReason）、`GET /api/tasks/{id}` 版本列表 | 后端集成测试：新版本重判、旧版本保留 |
| FR-09 | 档案问题反馈 | `application/service` 反馈用例；前端 `views` 今日报送与管理页 | `POST /api/tasks/{id}/feedback`、`GET /api/feedbacks` | 页面走查与演示 |
| FR-10 | 现场巡检记录 | `application/service` 巡检用例、`domain/service/rules` R2；前端 `views` 巡检页 | `GET/POST /api/inspections`、`POST /api/inspections/{id}/supplement` | 后端集成测试：R2 差额与方向、补证重判 |
| FR-11 | 参考价发布 | `application/service` 参考价用例；前端 `views` 管理页 | `GET/POST /api/rules` | 后端集成测试：时段重叠 409、价格非正与比例为负 422 |
| FR-12 | R1 报送价偏高判定 | `domain/service/rules` R1 规则 | `POST /api/reports` 返回 judgement、deviationRate、ticketId | 后端集成测试：等于上限不触发、超上限触发且偏离率两位小数 |
| FR-13 | R2 标价结算不一致判定 | `domain/service/rules` R2 规则 | `POST /api/inspections` 返回 judgement、diffAmount、direction、ticketId | 后端集成测试：差额达到 0.01 元触发、高收与低收方向 |
| FR-14 | 补基准补证与重算 | `application/service` 参考价与巡检用例、判定日志 | `POST /api/rules` 发布后重算、`POST /api/inspections/{id}/supplement` | 后端集成测试：待补基准重算、原结果保留 |
| FR-15 | 预警工单核查与派发 | `application/service` 工单用例、`domain/service/rules` 工单状态机；前端 `views` 工单列表与详情 | `GET /api/tickets`、`GET /api/tickets/{id}`、`POST /api/tickets/{id}/actions` | 后端集成测试：派发与排除、状态不符 409 |
| FR-16 | 整改提交与复核 | `application/service` 工单用例；前端 `views` 工单详情 | `POST /api/tickets/{id}/actions`（SUBMIT_RECTIFY、APPROVE、RETURN） | 后端集成测试：退回后重新提交、办结 |
| FR-17 | 工单到期与重复操作控制 | `application/service` 工单用例、逾期扫描 | `GET /api/tickets?overdue=`、`POST /api/tickets/{id}/actions`（EXTEND） | 后端集成测试：requestId 幂等、逾期标记 |
| FR-18 | 站内通知 | `application/service` 通知用例；前端 `components` 通知入口 | `GET /api/notifications`、`POST /api/notifications/{id}/read` | 页面走查与演示 |
| FR-19 | 监管工作台 | `application/service` 工作台用例；前端 `views` 工作台 | `GET /api/workbench` | 后端集成测试：漏报、待补基准、待核查、逾期计数口径 |
| FR-20 | 价格台账与跨店对比 | `application/service` 台账用例；前端 `views` 台账页 | `GET /api/ledger`、`GET /api/ledger/trend`、`GET /api/export/ledger.csv` | 页面走查与演示 |
| FR-21 | 报表统计 | `application/service` 统计用例；前端 `views` 统计页 | `GET /api/statistics`、`GET /api/export/tasks.csv`、`GET /api/export/statistics.csv` | 后端集成测试：按时报送率与当前报送率分子分母试算 |

## 数据范围与安全

管理员全量，监管员限本片区，门店经办人限本店，巡检员限分配门店。列表、详情、导出与附件下载共用同一套服务端范围校验。密码以 BCrypt 散列存储。日志与埋点不记录密码、令牌原文与小票正文。验收用例 A01–A12（PRD §8）与 AC-01～AC-14（03 表 7）的执行记录填入 07 测试报告与 09 交付验收报告。
