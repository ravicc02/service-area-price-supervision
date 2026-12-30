package cn.supervision.application.dto;
import java.math.BigDecimal;
import java.util.List;
public record ReportView(long id, long reportId, long taskId, int version, String reportType,
                         BigDecimal price, BigDecimal promoPrice, String promoCondition,
                         String promoValidTo, String stockReason, String collectedAt, String submittedAt,
                         Long submittedBy, String correctionReason, String judgement,
                         String judgementLabel, BigDecimal deviationRate, BigDecimal referencePrice,
                         BigDecimal upliftRatio, Long ticketId, List<Long> attachmentIds) {}
