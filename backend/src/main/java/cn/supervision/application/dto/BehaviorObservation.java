package cn.supervision.application.dto;
import java.time.LocalDateTime;
/** 切面写入的行为观察（properties 为白名单 JSON）。 */
public record BehaviorObservation(String actorLogin, String eventName, boolean succeeded, String errorCode,
                                  long durationMs, String requestId, String properties,
                                  LocalDateTime occurredAt) {}
