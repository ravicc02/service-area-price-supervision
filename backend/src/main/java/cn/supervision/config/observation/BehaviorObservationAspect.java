package cn.supervision.config.observation;

import cn.supervision.application.command.TaskCommands;
import cn.supervision.application.command.TicketActionCommand;
import cn.supervision.application.dto.BehaviorObservation;
import cn.supervision.application.dto.GenerateTasksResponse;
import cn.supervision.application.dto.InspectionSubmitResponse;
import cn.supervision.application.dto.ReportSubmitResponse;
import cn.supervision.application.dto.RuleView;
import cn.supervision.application.dto.TicketActionResponse;
import cn.supervision.application.observation.TrackBehavior;
import cn.supervision.application.port.in.ObservationUseCase;
import cn.supervision.application.port.in.SessionUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 关键用例行为埋点：白名单字段（判定/动作/状态/计数），
 * 不存密码、token、表单正文与业务记录 ID。位于事务外层，成功即已提交；
 * 独立事务写入，失败不影响业务。
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class BehaviorObservationAspect {
    private static final Logger LOG = LoggerFactory.getLogger(BehaviorObservationAspect.class);
    private static final Set<String> REPORT_TYPES = Set.of(
        "NORMAL", "PROMO", "CONDITION_ONLY", "OUT_OF_STOCK");
    private static final Set<String> JUDGEMENTS = Set.of(
        "NORMAL", "R1_ALERT", "PENDING_BASE", "CONDITION_REVIEW", "SKIPPED",
        "R2_ALERT", "PENDING_EVIDENCE", "CONDITION_PENDING");
    private static final Set<String> ACTIONS = Set.of(
        "DISPATCH", "EXCLUDE", "SUBMIT_RECTIFY", "APPROVE", "RETURN", "EXTEND");
    private static final Set<String> TICKET_STATUSES = Set.of(
        "PENDING_CHECK", "PENDING_RECTIFY", "PENDING_REVIEW", "CLOSED", "EXCLUDED");
    private static final Set<String> DIRECTIONS = Set.of("HIGH", "LOW");

    private final ObservationUseCase observations;
    private final SessionUseCase sessions;

    public BehaviorObservationAspect(ObservationUseCase observations, SessionUseCase sessions) {
        this.observations = observations;
        this.sessions = sessions;
    }

    @Around("@annotation(tracking)")
    public Object observe(ProceedingJoinPoint point, TrackBehavior tracking) throws Throwable {
        LocalDateTime occurredAt = LocalDateTime.now();
        long started = System.nanoTime();
        Object result = null;
        Throwable failure = null;
        try {
            result = point.proceed();
            return result;
        } catch (Throwable error) {
            failure = error;
            throw error;
        } finally {
            Object completed = result;
            Throwable outcome = failure;
            ObservationContext.safely(LOG, () -> observations.recordBehavior(new BehaviorObservation(
                actor(point), tracking.value().name(), outcome == null,
                ObservationContext.errorCode(outcome), ObservationContext.duration(started),
                ObservationContext.requestId(), properties(point.getArgs(), completed), occurredAt)));
        }
    }

    private String actor(ProceedingJoinPoint point) {
        HttpServletRequest request = ObservationContext.request();
        if (request != null && request.getAttribute("actorUsername") != null)
            return ObservationContext.account(request.getAttribute("actorUsername").toString());
        Object[] args = point.getArgs();
        if (args.length > 0 && args[0] instanceof Long actorId) {
            try {
                return ObservationContext.account(sessions.usernameOf(actorId));
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    private String properties(Object[] args, Object result) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Object arg : args) {
            if (arg instanceof TaskCommands.SubmitReport command)
                values.put("reportType", allowed(command.reportType(), REPORT_TYPES));
            if (arg instanceof TicketActionCommand command)
                values.put("action", allowed(command.action(), ACTIONS));
        }
        if (result instanceof ReportSubmitResponse report) {
            values.put("judgement", allowed(report.judgement(), JUDGEMENTS));
            if (report.onTime() != null) values.put("onTime", report.onTime());
        } else if (result instanceof InspectionSubmitResponse inspection) {
            values.put("judgement", allowed(inspection.judgement(), JUDGEMENTS));
            if (inspection.direction() != null)
                values.put("direction", allowed(inspection.direction(), DIRECTIONS));
        } else if (result instanceof TicketActionResponse ticket) {
            values.put("status", allowed(ticket.status(), TICKET_STATUSES));
        } else if (result instanceof RuleView rule) {
            if (rule.recalculated() != null) values.put("recalculated", rule.recalculated());
        } else if (result instanceof GenerateTasksResponse generated) {
            values.put("created", generated.created());
            values.put("total", generated.total());
        }
        return toJson(values);
    }

    private String allowed(String value, Set<String> whitelist) {
        return value != null && whitelist.contains(value) ? value : "unknown";
    }

    /** 值只来自白名单字符串/数字/布尔，手工拼 JSON 安全。 */
    private String toJson(Map<String, Object> values) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (var entry : values.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(entry.getKey()).append("\":");
            Object v = entry.getValue();
            if (v instanceof String s) sb.append('"').append(s).append('"');
            else sb.append(v);
        }
        return sb.append('}').toString();
    }
}
