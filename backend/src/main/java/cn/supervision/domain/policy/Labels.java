package cn.supervision.domain.policy;

import java.util.Map;

/** 枚举码到中文标签的映射（接口同时返回码与标签）。 */
public final class Labels {
    private Labels() {}
    public static final Map<String, String> DIRECTION = Map.of(
        "NORTH", "北向", "SOUTH", "南向", "EAST", "东向", "WEST", "西向");
    public static final Map<String, String> TASK_STATUS = Map.of(
        "PENDING", "待报送", "REPORTED", "已报送", "OUT_OF_STOCK", "缺货",
        "CONDITION_ONLY", "仅条件价", "LATE_REPORTED", "补报", "MISSING", "漏报");
    public static final Map<String, String> JUDGEMENT = Map.of(
        "NORMAL", "正常", "R1_ALERT", "报送价偏高", "PENDING_BASE", "待补基准",
        "CONDITION_REVIEW", "条件待核", "SKIPPED", "不参与比价",
        "R2_ALERT", "标价与结算价不一致", "PENDING_EVIDENCE", "待补证",
        "CONDITION_PENDING", "条件待核");
    public static final Map<String, String> TICKET_STATUS = Map.of(
        "PENDING_CHECK", "待核查", "PENDING_RECTIFY", "待整改", "PENDING_REVIEW", "待复核",
        "CLOSED", "已办结", "EXCLUDED", "已排除");
    public static final Map<String, String> ACTION = Map.of(
        "CREATED", "生成工单", "JUDGEMENT", "追加判定", "DISPATCH", "派发整改", "EXCLUDE", "排除",
        "SUBMIT_RECTIFY", "提交整改", "APPROVE", "复核通过", "RETURN", "退回整改",
        "EXTEND", "延期", "RECALC", "重算判定");
}
