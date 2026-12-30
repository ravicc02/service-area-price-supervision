package cn.supervision.config.observation;

import cn.supervision.api.security.JwtTokenService;
import cn.supervision.application.command.LoginCommand;
import cn.supervision.application.dto.LoginObservation;
import cn.supervision.application.dto.LoginResponse;
import cn.supervision.application.observation.TrackLogin;
import cn.supervision.application.port.in.ObservationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 登录/登出观察：记录账号、动作、IP、User-Agent 解析的设备/系统/浏览器、
 * 脱敏会话标识（jti）、结果、耗时与请求 ID。独立事务写入，失败不影响业务。
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class LoginObservationAspect {
    private static final Logger LOG = LoggerFactory.getLogger(LoginObservationAspect.class);
    private final ObservationUseCase observations;
    private final JwtTokenService tokens;

    public LoginObservationAspect(ObservationUseCase observations, JwtTokenService tokens) {
        this.observations = observations;
        this.tokens = tokens;
    }

    @Around("@annotation(tracking)")
    public Object observe(ProceedingJoinPoint point, TrackLogin tracking) throws Throwable {
        LocalDateTime occurredAt = LocalDateTime.now();
        long started = System.nanoTime();
        HttpServletRequest request = ObservationContext.request();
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
            ObservationContext.safely(LOG, () -> observations.recordLogin(
                observation(point, tracking, request, completed, outcome, started, occurredAt)));
        }
    }

    private LoginObservation observation(ProceedingJoinPoint point, TrackLogin tracking,
                                         HttpServletRequest request, Object result, Throwable failure,
                                         long started, LocalDateTime occurredAt) {
        boolean logout = tracking.action() == TrackLogin.Action.LOGOUT;
        String username = null;
        String sessionId = null;
        for (Object argument : point.getArgs()) {
            if (argument instanceof LoginCommand command)
                username = ObservationContext.account(command.username());
            if (argument instanceof java.util.Map<?, ?> body && body.get("username") != null)
                username = ObservationContext.account(body.get("username").toString());
        }
        if (result instanceof LoginResponse login) {
            username = ObservationContext.account(login.user().username());
            try {
                sessionId = JwtTokenService.maskSessionId(tokens.parse(login.token()).tokenId());
            } catch (RuntimeException ignored) {
                sessionId = null;
            }
        }
        if (logout && request != null) {
            Object actor = request.getAttribute("actorUsername");
            if (actor != null) username = ObservationContext.account(actor.toString());
            String authorization = request.getHeader("Authorization");
            if (authorization != null && authorization.startsWith("Bearer ")) {
                try {
                    JwtTokenService.Identity identity = tokens.parse(authorization.substring(7).trim());
                    sessionId = JwtTokenService.maskSessionId(identity.tokenId());
                    if (username == null) username = ObservationContext.account(identity.username());
                } catch (RuntimeException ignored) {
                    sessionId = null;
                }
            }
        }
        String userAgent = request == null ? null
            : ObservationContext.bounded(request.getHeader("User-Agent"), 512);
        var client = ObservationContext.clientDetails(userAgent);
        return new LoginObservation(username, logout ? "logout" : "login", failure == null,
            ObservationContext.failureReason(failure),
            request == null ? null : ObservationContext.bounded(request.getRemoteAddr(), 45),
            userAgent, client.deviceType(), client.os(), client.browser(), sessionId, "JWT",
            ObservationContext.duration(started), ObservationContext.requestId(), occurredAt);
    }
}
