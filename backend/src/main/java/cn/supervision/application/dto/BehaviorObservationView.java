package cn.supervision.application.dto;
public record BehaviorObservationView(long id, String actorLogin, String eventName, boolean succeeded,
                                      String errorCode, long durationMs, String requestId,
                                      String properties, String occurredAt) {}
