package cn.supervision.domain.model;
import java.time.LocalDateTime;
/** sessionId 只存脱敏后的 jti，不存 token 原文。 */
public record LoginLog(long id, String username, String action, boolean success, String failReason,
                       String ip, String userAgent, String deviceType, String os, String browser,
                       String sessionId, String channel, long durationMs, String requestId,
                       LocalDateTime occurredAt) {}
