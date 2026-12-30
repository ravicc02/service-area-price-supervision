# 前后端接口契约（开发用，集成后并入 README）

Base: `/api`，JSON，`Authorization: Bearer <token>`。错误统一 `{code, message}`，HTTP 状态码 400/401/403/404/409/422。
金额 JSON 数字（元，两位小数）；时间 ISO 本地时间字符串 `2026-12-29T09:30:00`；日期 `2026-12-29`。
枚举英文码 + 前端中文映射。分页参数 `page`(1起) `size`，列表响应 `{items:[], total:n}`（无分页的下拉类直接数组）。

## 角色与范围
role: `ADMIN`(系统管理员) `REGULATOR`(片区监管员) `STORE`(门店经办人) `INSPECTOR`(巡检员)
用户对象: `{id, username, displayName, role, regionId, regionName, storeId, storeName, storeIds:[], mustChangePassword}`

## 接口清单
- POST /api/auth/login `{username,password}` → `{token, user}`；停用 403，密码错 401
- POST /api/auth/change-password `{oldPassword,newPassword}` → `{ok:true}`
- POST /api/auth/logout → `{ok:true}`（令牌失效，服务端黑名单/版本）
- GET /api/me → user
- GET /api/org/tree → `[{id,name,areas:[{id,name,stores:[{id,code,name,direction,directionLabel,manager,status}]}]}]`（按范围过滤；ADMIN 全量）
- POST /api/org/regions `{name}` / POST /api/org/areas `{regionId,name}` / POST /api/org/stores `{areaId,code,name,direction(NORTH|SOUTH|EAST|WEST),manager}` / PUT /api/org/stores/{id} / POST /api/org/stores/{id}/disable（有未结工单 409）
- GET /api/users（ADMIN）/ POST /api/users `{username,displayName,password,role,regionId,storeId,storeIds}` / POST /api/users/{id}/disable|enable
- GET /api/skus?keyword= → 数组 `{id,code,name,brand,spec,packQty,unit,category,barcode,status}`
- POST /api/skus / PUT /api/skus/{id}（条码重复 409；已有业务记录改规格/单位 422）
- GET /api/supervision-list?storeId= → `[{id,storeId,storeName,skuId,skuCode,skuName,spec,unit,validFrom,validTo}]`
- POST /api/supervision-list `{storeId,skuId,validFrom,validTo}`（重叠 409）/ POST /api/supervision-list/{id}/stop `{stopDate}`（次日生效：validTo=stopDate）
- GET /api/tasks?date=&storeId=&status=&keyword=&page=&size= → items: `{id,bizDate,storeId,storeName,areaName,directionLabel,skuId,skuCode,skuName,brand,spec,unit,barcode,deadline,status(PENDING|REPORTED|OUT_OF_STOCK|CONDITION_ONLY|LATE_REPORTED|MISSING),statusLabel,firstSubmittedAt,onTime,lastPrice,reportId,judgement,judgementLabel,ticketId}`
- POST /api/tasks/generate `{date}` → `{created:n,total:n}`（REGULATOR/ADMIN，幂等只补缺项）
- GET /api/tasks/{id} → 任务 + `reports:[版本列表]`
- POST /api/attachments (multipart file) → `{id,fileName,fileType,fileSize}`；类型非 JPG/PNG 或 >5MB → 400
- GET /api/attachments/{id} → 文件流（范围校验，越权 403）
- POST /api/reports `{taskId,requestId,reportType(NORMAL|PROMO|CONDITION_ONLY|OUT_OF_STOCK),price,promoPrice,promoCondition,promoValidTo,stockReason,collectedAt,attachmentIds:[],correctionReason}` → `{reportId,taskId,version,submittedAt,onTime,judgement(NORMAL|R1_ALERT|PENDING_BASE|CONDITION_REVIEW|SKIPPED),judgementLabel,deviationRate,referencePrice,upliftRatio,ticketId,message}`；相同 requestId 返回原结果；更正=对已报任务再提交（带 correctionReason，生成新版本）
- POST /api/tasks/{id}/feedback `{actualSpec,note}` 档案问题反馈 → `{ok:true}`；GET /api/feedbacks（REGULATOR）
- GET /api/inspections?storeId=&page=&size= / POST /api/inspections `{requestId,storeId,skuId,checkedAt,shelfPrice,conditionType(NORMAL|MEMBER|OTHER),conditionNote,receiptPrice,receiptQty,receiptAt,attachmentIds:[]}` → `{inspectionId,judgement(NORMAL|R2_ALERT|PENDING_EVIDENCE|CONDITION_PENDING),judgementLabel,diffAmount,direction(HIGH|LOW|null),ticketId}`
- POST /api/inspections/{id}/supplement `{receiptPrice,receiptQty,receiptAt,attachmentIds:[]}` 补证重判 → 同上
- GET /api/rules?regionId=&skuId= → 参考价版本数组 `{id,regionId,regionName,skuId,skuCode,skuName,spec,unit,referencePrice,upliftRatio,source,sampledOn,validFrom,validTo,status}`
- POST /api/rules `{regionId,skuId,referencePrice,upliftRatio,source,sampledOn,validFrom,validTo,attachmentIds:[]}`（时段重叠 409，价格非正/比例为负 422）→ 发布后自动对该片区待补基准记录重算
- GET /api/tickets?status=&ruleType=&storeId=&overdue=&page=&size= → items `{id,ruleType(R1|R2),status(PENDING_CHECK|PENDING_RECTIFY|PENDING_REVIEW|CLOSED|EXCLUDED),statusLabel,storeId,storeName,skuName,spec,unit,summary,deviationRate,diffAmount,createdAt,dueAt,overdue,assigneeName}`
- GET /api/tickets/{id} → 工单详情 + `evidence:{report?,inspection?,reference?}` + `flows:[{id,action,actionLabel,operatorName,opinion,createdAt,attachmentIds}]` + `related:[同店同SKU其他工单简表]`
- POST /api/tickets/{id}/actions `{action(DISPATCH|EXCLUDE|SUBMIT_RECTIFY|APPROVE|RETURN|EXTEND),requestId,opinion,requirement,assigneeId,dueAt,attachmentIds:[]}` → `{ticketId,status,statusLabel}`；状态不符 409；相同 requestId 返回原结果
- GET /api/notifications → `[{id,title,content,ticketId,read,createdAt}]`；POST /api/notifications/{id}/read
- GET /api/workbench?date=&regionId=&direction= → `{date,counts:{missing,pendingBase,pendingCheck,overdue,pendingRectify,pendingReview,todayTasks,todayReported},missing:[任务简表],pendingBase:[...],pendingCheck:[工单简表],overdue:[工单简表]}`
- GET /api/ledger?skuId=&date= → `{sku:{...},date,rows:[{storeId,storeName,directionLabel,price,deviationRate,referencePrice,statusLabel,reason}],priceDiff,sampleEnough}`；GET /api/ledger/trend?skuId=&storeId=&days=14 → `[{date,price}]`
- GET /api/statistics?from=&to= → `{from,to,metrics:[{key,label,numerator,denominator,value("80.00%"|null),display}]}`（onTimeRate/currentRate/alertRate/closeRate）
- GET /api/export/tasks.csv?date= / GET /api/export/ledger.csv?skuId=&date= / GET /api/export/statistics.csv?from=&to= → CSV 文件流（带分子分母），范围校验一致

## 演示种子（后端负责，启动自动建表+种子，幂等）
2 片区（华东片区/华南片区）、2 服务区（临江服务区/望海服务区）、4 门店（临江北向店/临江南向店/望海北向店/望海南向店）、≥12 SKU（含同品牌饮用水 550mL/1.5L/550mL六瓶装）、清单覆盖今日、参考价（550mL 饮用水华东片区 2.00 上浮 20%）、当日任务、预置北向店饮用水报送 2.50（R1 工单待核查）与巡检价签 2.50/小票 2.80（R2 工单待核查）。
账号：admin/Admin@123（管理员）、regulator/Demo@123（华东监管员）、regulator2/Demo@123（华南监管员）、store_north/Demo@123（临江北向店）、store_south/Demo@123（临江南向店）、inspector/Demo@123（巡检员，分配临江两店）。
