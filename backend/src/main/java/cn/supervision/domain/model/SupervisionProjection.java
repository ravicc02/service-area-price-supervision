package cn.supervision.domain.model;
public record SupervisionProjection(SupervisionEntry entry, String storeName, String skuCode,
                                    String skuName, String spec, String unit) {}
