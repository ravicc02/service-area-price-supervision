package cn.supervision.domain.model;
public record TaskProjection(PriceTask task, String storeName, String direction, String areaName,
                             long regionId, String skuCode, String skuName, String brand,
                             String spec, String unit, String barcode) {}
