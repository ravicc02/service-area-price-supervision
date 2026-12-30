package cn.supervision.domain.policy;

import cn.supervision.domain.model.PriceReport;
import cn.supervision.domain.model.PriceTask;
import java.time.LocalDateTime;

/** 报送任务状态推导：由最新报送版本与截止时间决定。 */
public final class TaskStatusPolicy {
    private TaskStatusPolicy() {}
    public static String status(PriceTask task, PriceReport latest, LocalDateTime now) {
        if (latest == null) return now.isAfter(task.deadline()) ? "MISSING" : "PENDING";
        if ("OUT_OF_STOCK".equals(latest.reportType())) return "OUT_OF_STOCK";
        if ("CONDITION_ONLY".equals(latest.reportType())) return "CONDITION_ONLY";
        return Boolean.TRUE.equals(task.onTime()) ? "REPORTED" : "LATE_REPORTED";
    }
}
