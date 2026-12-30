package cn.supervision.domain.model;
import java.time.LocalDateTime;
public record Feedback(long id, long taskId, Long storeId, String actualSpec, String note,
                       Long createdBy, LocalDateTime createdAt) {}
