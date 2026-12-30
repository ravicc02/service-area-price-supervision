package cn.supervision.application.command;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 任务、报送、巡检、反馈命令。 */
public final class TaskCommands {
    private TaskCommands() {}

    public record GenerateTasks(LocalDate date) {
        public static GenerateTasks from(Map<String, Object> b) {
            return new GenerateTasks(b == null ? null : Inputs.parseDate(Inputs.str(b, "date")));
        }
    }

    /**
     * submittedAt 仅供演示种子内部注入（控制器恒传 null），接口不接受客户端指定提交时间。
     */
    public record SubmitReport(long taskId, String requestId, String reportType, BigDecimal price,
                               BigDecimal promoPrice, String promoCondition, LocalDate promoValidTo,
                               String stockReason, LocalDateTime collectedAt, List<Long> attachmentIds,
                               String correctionReason, LocalDateTime submittedAt) {
        public static SubmitReport from(Map<String, Object> b) {
            return new SubmitReport(Inputs.reqLng(b, "taskId"), Inputs.reqStr(b, "requestId"),
                Inputs.str(b, "reportType"), Inputs.bd(b, "price"), Inputs.bd(b, "promoPrice"),
                Inputs.str(b, "promoCondition"), Inputs.parseDate(Inputs.str(b, "promoValidTo")),
                Inputs.str(b, "stockReason"), Inputs.parseDateTime(Inputs.str(b, "collectedAt")),
                Inputs.longList(b, "attachmentIds"), Inputs.str(b, "correctionReason"), null);
        }
    }

    public record Feedback(String actualSpec, String note) {
        public static Feedback from(Map<String, Object> b) {
            return new Feedback(Inputs.str(b, "actualSpec"), Inputs.str(b, "note"));
        }
    }

    public record SubmitInspection(String requestId, long storeId, long skuId, LocalDateTime checkedAt,
                                   BigDecimal shelfPrice, String conditionType, String conditionNote,
                                   Boolean conditionUncertain, BigDecimal receiptPrice, Integer receiptQty,
                                   LocalDateTime receiptAt, List<Long> attachmentIds) {
        public static SubmitInspection from(Map<String, Object> b) {
            return new SubmitInspection(Inputs.reqStr(b, "requestId"), Inputs.reqLng(b, "storeId"),
                Inputs.reqLng(b, "skuId"), Inputs.parseDateTime(Inputs.str(b, "checkedAt")),
                Inputs.bd(b, "shelfPrice"), Inputs.str(b, "conditionType"), Inputs.str(b, "conditionNote"),
                Inputs.bool(b, "conditionUncertain"), Inputs.bd(b, "receiptPrice"),
                Inputs.intg(b, "receiptQty"), Inputs.parseDateTime(Inputs.str(b, "receiptAt")),
                Inputs.longList(b, "attachmentIds"));
        }
    }

    public record SupplementInspection(BigDecimal receiptPrice, Integer receiptQty, LocalDateTime receiptAt,
                                       Boolean conditionUncertain, boolean conditionUncertainPresent,
                                       List<Long> attachmentIds, Integer expectedVersion) {
        public static SupplementInspection from(Map<String, Object> b) {
            return new SupplementInspection(Inputs.bd(b, "receiptPrice"), Inputs.intg(b, "receiptQty"),
                Inputs.parseDateTime(Inputs.str(b, "receiptAt")), Inputs.bool(b, "conditionUncertain"),
                b != null && b.containsKey("conditionUncertain"),
                Inputs.longList(b, "attachmentIds"), Inputs.intg(b, "version"));
        }
    }
}
