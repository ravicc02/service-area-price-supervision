package cn.supervision.application.dto;
public record FeedbackView(long id, long taskId, long storeId, String storeName, String skuName,
                           String spec, String bizDate, String actualSpec, String note, String createdAt) {}
