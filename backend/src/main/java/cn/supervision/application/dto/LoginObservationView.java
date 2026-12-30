package cn.supervision.application.dto;
public record LoginObservationView(long id, String username, String action, boolean success,
                                   String failReason, String ip, String userAgent, String deviceType,
                                   String os, String browser, String sessionId, String channel,
                                   long durationMs, String requestId, String occurredAt) {}
