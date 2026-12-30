package cn.supervision.domain.policy;

import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import java.util.List;
import java.util.Map;

/** 工单状态机：动作允许的源状态与执行角色。 */
public final class TicketPolicy {
    private TicketPolicy() {}

    private static final Map<String, List<String>> ALLOWED = Map.of(
        "DISPATCH", List.of("PENDING_CHECK"),
        "EXCLUDE", List.of("PENDING_CHECK"),
        "SUBMIT_RECTIFY", List.of("PENDING_RECTIFY"),
        "APPROVE", List.of("PENDING_REVIEW"),
        "RETURN", List.of("PENDING_REVIEW"),
        "EXTEND", List.of("PENDING_CHECK", "PENDING_RECTIFY", "PENDING_REVIEW"));

    private static final Map<String, String> CONFLICT = Map.of(
        "DISPATCH", "工单状态不允许派发",
        "EXCLUDE", "工单状态不允许排除",
        "SUBMIT_RECTIFY", "工单状态不允许提交整改",
        "APPROVE", "工单状态不允许复核通过",
        "RETURN", "工单状态不允许退回",
        "EXTEND", "工单状态不允许延期");

    public static void requireKnownAction(String action) {
        if (!ALLOWED.containsKey(action)) throw BusinessException.bad("action 不合法");
    }

    public static void requireTransition(String action, String status) {
        if (!ALLOWED.get(action).contains(status))
            throw BusinessException.conflict(CONFLICT.get(action));
    }

    public static void requireActor(String action, Account u) {
        if ("SUBMIT_RECTIFY".equals(action)) {
            if (!u.isStore()) throw BusinessException.forbidden("仅门店经办人可提交整改");
        } else if (!u.isRegulator()) {
            throw BusinessException.forbidden("仅片区监管员可执行该操作");
        }
    }

    public static boolean isOverdue(String status, java.time.LocalDateTime dueAt, java.time.LocalDateTime now) {
        return "PENDING_RECTIFY".equals(status) && dueAt != null && dueAt.isBefore(now);
    }
}
