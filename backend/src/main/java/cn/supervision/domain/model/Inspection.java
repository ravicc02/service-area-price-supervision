package cn.supervision.domain.model;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
public record Inspection(long id, String requestId, long storeId, long skuId, Long inspectorId,
                         LocalDateTime checkedAt, BigDecimal shelfPrice, String conditionType,
                         String conditionNote, boolean conditionUncertain, BigDecimal receiptPrice,
                         Integer receiptQty, LocalDateTime receiptAt, String judgement,
                         BigDecimal diffAmount, String direction, Long ticketId,
                         List<Long> attachmentIds, int version) {}
