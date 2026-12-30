package cn.supervision.application.dto;
import java.math.BigDecimal;
import java.util.List;
public record InspectionView(long id, long inspectionId, long storeId, String storeName, long skuId,
                             String skuCode, String skuName, String spec, String unit, Long inspectorId,
                             String checkedAt, BigDecimal shelfPrice, String conditionType,
                             String conditionNote, boolean conditionUncertain, BigDecimal receiptPrice,
                             Integer receiptQty, String receiptAt, String judgement, String judgementLabel,
                             BigDecimal diffAmount, String direction, Long ticketId,
                             List<Long> attachmentIds, int version) {}
