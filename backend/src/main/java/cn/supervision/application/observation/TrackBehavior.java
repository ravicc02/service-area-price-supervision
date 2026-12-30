package cn.supervision.application.observation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 标记关键用例，由 config/observation 切面记录到 behavior_events（白名单字段）。 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TrackBehavior {
    Event value();
    enum Event {
        REPORT_SUBMIT, INSPECTION_SUBMIT, INSPECTION_SUPPLEMENT,
        TICKET_ACTION, RULE_PUBLISH, TASK_GENERATE
    }
}
