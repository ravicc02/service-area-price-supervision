package cn.supervision.application.dto;
import java.time.LocalDateTime;
/** 切面写入的登录观察（sessionId 已脱敏）。 */
public record LoginObservation(String username, String action, boolean success, String failReason,
                               String ip, String userAgent, String deviceType, String os, String browser,
                               String sessionId, String channel, long durationMs, String requestId,
                               LocalDateTime occurredAt) {}
