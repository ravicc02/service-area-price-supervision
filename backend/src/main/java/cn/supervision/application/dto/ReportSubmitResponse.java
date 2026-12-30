package cn.supervision.application.dto;
import java.math.BigDecimal;
public record ReportSubmitResponse(long reportId, long taskId, int version, String submittedAt,
                                   Boolean onTime, String judgement, String judgementLabel,
                                   BigDecimal deviationRate, BigDecimal referencePrice,
                                   BigDecimal upliftRatio, Long ticketId, String message) {}
