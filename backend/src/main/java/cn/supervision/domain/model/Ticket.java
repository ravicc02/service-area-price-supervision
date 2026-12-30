package cn.supervision.domain.model;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public record Ticket(long id, String ruleType, String status, long storeId, long skuId,
                     Long taskId, Long inspectionId, Long prevTicketId, String summary,
                     BigDecimal deviationRate, BigDecimal diffAmount, LocalDateTime createdAt,
                     LocalDateTime dueAt, LocalDateTime dispatchedAt, Long assigneeId,
                     String assigneeName, boolean everOverdue, boolean overdueNotified,
                     LocalDateTime closedAt, int version) {}
