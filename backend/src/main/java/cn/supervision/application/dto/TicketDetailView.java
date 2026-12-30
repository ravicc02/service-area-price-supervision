package cn.supervision.application.dto;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
public record TicketDetailView(long id, String ruleType, String status, String statusLabel, long storeId,
                               String storeName, long skuId, String skuCode, String skuName, String spec,
                               String unit, String summary, BigDecimal deviationRate, BigDecimal diffAmount,
                               String createdAt, String dueAt, boolean overdue, boolean everOverdue,
                               Long assigneeId, String assigneeName, Long taskId, Long inspectionId, int version,
                               Evidence evidence, List<FlowView> flows, List<TicketView> related) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Evidence(ReportView report, InspectionView inspection, ReferenceView reference) {}
    public record ReferenceView(BigDecimal referencePrice, BigDecimal upliftRatio, Long ruleId) {}
    public record FlowView(long id, String action, String actionLabel, String operatorName,
                           String opinion, String createdAt, List<Long> attachmentIds) {}
}
