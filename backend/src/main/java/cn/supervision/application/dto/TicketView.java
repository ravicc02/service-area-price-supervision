package cn.supervision.application.dto;
import java.math.BigDecimal;
public record TicketView(long id, String ruleType, String status, String statusLabel, long storeId,
                         String storeName, long skuId, String skuCode, String skuName, String spec,
                         String unit, String summary, BigDecimal deviationRate, BigDecimal diffAmount,
                         String createdAt, String dueAt, boolean overdue, boolean everOverdue,
                         Long assigneeId, String assigneeName, Long taskId, Long inspectionId, int version) {}
