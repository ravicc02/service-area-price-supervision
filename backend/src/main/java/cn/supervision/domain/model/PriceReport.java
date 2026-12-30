package cn.supervision.domain.model;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
public record PriceReport(long id, long taskId, String requestId, int version, String reportType,
                          BigDecimal price, BigDecimal promoPrice, String promoCondition,
                          LocalDate promoValidTo, String stockReason, LocalDateTime collectedAt,
                          LocalDateTime submittedAt, Long submittedBy, String correctionReason,
                          String judgement, BigDecimal deviationRate, BigDecimal referencePrice,
                          BigDecimal upliftRatio, Long ruleId, Long ticketId, List<Long> attachmentIds) {}
