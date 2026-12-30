package cn.supervision.application.dto;
public record SupervisionView(long id, long storeId, String storeName, long skuId, String skuCode,
                              String skuName, String spec, String unit, String validFrom, String validTo,
                              String status, int version) {}
