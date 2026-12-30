package cn.supervision.domain.port;

import cn.supervision.domain.model.Inspection;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InspectionRepository {
    Optional<Inspection> byId(long id);
    Optional<Inspection> byRequestId(String requestId);
    List<Inspection> list(Collection<Long> storeIds, Long inspectorId);
    long insert(Inspection inspection);
    /** 补证重判（乐观锁），返回受影响行数。 */
    int updateSupplement(long id, BigDecimal receiptPrice, Integer receiptQty, LocalDateTime receiptAt,
                         boolean conditionUncertain, String judgement, BigDecimal diffAmount,
                         String direction, List<Long> attachmentIds, int expectedVersion);
    void setTicket(long inspectionId, long ticketId);
}
