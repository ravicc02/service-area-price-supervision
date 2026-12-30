package cn.supervision.domain.model;
import java.time.LocalDateTime;
import java.util.List;
public record TicketFlow(long id, long ticketId, String action, Long operatorId, String operatorName,
                         String opinion, List<Long> attachmentIds, String requestId,
                         String resultStatus, LocalDateTime createdAt) {}
