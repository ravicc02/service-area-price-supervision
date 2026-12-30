package cn.supervision.domain.model;
import java.time.LocalDateTime;
/** properties 只含白名单字段，不含密码/token/表单正文。 */
public record BehaviorEvent(long id, String actorLogin, String eventName, boolean succeeded,
                            String errorCode, long durationMs, String requestId, String properties,
                            LocalDateTime occurredAt) {}
