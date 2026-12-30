package cn.supervision.domain.port;

import cn.supervision.domain.model.Ticket;
import cn.supervision.domain.model.TicketFlow;
import cn.supervision.domain.model.TicketProjection;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketRepository {
    Optional<TicketProjection> projection(long id);
    List<TicketProjection> projections(Collection<Long> storeIds, String status, String ruleType);
    List<TicketProjection> related(long storeId, long skuId, long excludeId);
    Optional<Ticket> openTicket(String ruleType, Long taskId, Long inspectionId);
    Optional<Ticket> latestTicket(String ruleType, Long taskId, Long inspectionId);
    long insertTicket(Ticket ticket);
    /** 追加判定更新摘要（乐观锁），返回受影响行数。 */
    int updateSummary(long id, String summary, BigDecimal deviationRate, BigDecimal diffAmount, int expectedVersion);
    int dispatch(long id, LocalDateTime dueAt, LocalDateTime now, Long assigneeId, String assigneeName, int expectedVersion);
    int exclude(long id, LocalDateTime closedAt, int expectedVersion);
    int submitRectify(long id, boolean everOverdue, int expectedVersion);
    int approve(long id, LocalDateTime closedAt, int expectedVersion);
    int returnRectify(long id, int expectedVersion);
    int extend(long id, LocalDateTime dueAt, boolean everOverdue, int expectedVersion);
    List<Ticket> overdueUnnotified(LocalDateTime now);
    int markOverdueNotified(long id, int expectedVersion);

    void appendFlow(long ticketId, String action, Long operatorId, String operatorName, String opinion,
                    List<Long> attachmentIds, String requestId, String resultStatus);
    List<TicketFlow> flows(long ticketId);
    Optional<TicketFlow> flowByRequestId(String requestId);

    record TicketStats(long dispatched, long closed) {}
    TicketStats stats(Collection<Long> storeIds, LocalDate from, LocalDate to);
}
