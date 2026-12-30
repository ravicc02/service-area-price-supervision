package cn.supervision.domain.model;
import java.time.LocalDateTime;
public record Notification(long id, long userId, String title, String content, Long ticketId,
                           boolean read, LocalDateTime createdAt) {}
