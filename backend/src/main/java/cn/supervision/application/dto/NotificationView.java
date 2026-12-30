package cn.supervision.application.dto;
public record NotificationView(long id, String title, String content, Long ticketId, boolean read,
                               String createdAt) {}
