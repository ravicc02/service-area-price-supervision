// 枚举英文码 → 中文映射（docs/CONTRACT.md：枚举英文码 + 前端中文映射）。
export const ROLE_LABEL: Record<string, string> = {
  ADMIN: '系统管理员', REGULATOR: '片区监管员', STORE: '门店经办人', INSPECTOR: '巡检员',
}
export const TASK_STATUS: Record<string, string> = {
  PENDING: '待报送', REPORTED: '已报送', OUT_OF_STOCK: '缺货',
  CONDITION_ONLY: '仅条件价', LATE_REPORTED: '补报', MISSING: '漏报',
}
export const JUDGEMENT: Record<string, string> = {
  NORMAL: '正常', R1_ALERT: '报送价偏高', PENDING_BASE: '待补基准',
  CONDITION_REVIEW: '条件待核', SKIPPED: '跳过比价',
  R2_ALERT: '标价与结算不一致', PENDING_EVIDENCE: '待补证', CONDITION_PENDING: '条件待核',
}
export const TICKET_STATUS: Record<string, string> = {
  PENDING_CHECK: '待核查', PENDING_RECTIFY: '待整改', PENDING_REVIEW: '待复核',
  CLOSED: '已办结', EXCLUDED: '已排除',
}
export const REPORT_TYPE: Record<string, string> = {
  NORMAL: '正常在售', PROMO: '有条件优惠', CONDITION_ONLY: '仅有条件价', OUT_OF_STOCK: '缺货',
}
