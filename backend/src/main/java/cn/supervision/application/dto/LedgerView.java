package cn.supervision.application.dto;
import java.math.BigDecimal;
import java.util.List;
public record LedgerView(SkuView sku, String date, List<Row> rows, BigDecimal priceDiff,
                         boolean sampleEnough) {
    public record Row(long storeId, String storeName, String areaName, String direction,
                      String directionLabel, BigDecimal price, BigDecimal deviationRate,
                      BigDecimal referencePrice, String statusLabel, String reason) {}
}
