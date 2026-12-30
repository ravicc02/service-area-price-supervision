package cn.supervision.config.observation;

import cn.supervision.domain.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** AOP 观察共用上下文：请求 ID、客户端解析、脱敏与失败兜底。 */
final class ObservationContext {
    private static final String REQUEST_ID = ObservationContext.class.getName() + ".requestId";

    private ObservationContext() {}

    static HttpServletRequest request() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
            ? attributes.getRequest() : null;
    }

    static String requestId() {
        HttpServletRequest request = request();
        if (request != null) {
            if (!(request.getAttribute(REQUEST_ID) instanceof String))
                request.setAttribute(REQUEST_ID, UUID.randomUUID().toString());
            return (String) request.getAttribute(REQUEST_ID);
        }
        return UUID.randomUUID().toString();
    }

    static String bounded(String value, int maximum) {
        if (value == null) return null;
        return value.codePoints().filter(c -> !Character.isISOControl(c)).limit(maximum)
            .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
            .toString();
    }

    static String account(String value) { return bounded(value, 64); }

    record ClientDetails(String deviceType, String os, String browser) {}

    static ClientDetails clientDetails(String userAgent) {
        String normalized = userAgent == null ? "" : userAgent.toLowerCase(Locale.ROOT);
        String device = normalized.contains("ipad") || normalized.contains("tablet") ? "Tablet"
            : normalized.contains("mobile") || normalized.contains("iphone")
                || normalized.contains("android") ? "Mobile" : "PC";
        String browser = normalized.contains("edg/") ? "Edge"
            : normalized.contains("firefox/") ? "Firefox"
            : normalized.contains("chrome/") && !normalized.contains("chromium/") ? "Chrome"
            : normalized.contains("safari/") && !normalized.contains("chrome/") ? "Safari" : "Other";
        String os = normalized.contains("windows") ? "Windows"
            : normalized.contains("android") ? "Android"
            : normalized.contains("iphone") || normalized.contains("ipad")
                || normalized.contains("ios") ? "iOS"
            : normalized.contains("mac os") ? "macOS"
            : normalized.contains("linux") ? "Linux" : "Other";
        return new ClientDetails(device, os, browser);
    }

    static String errorCode(Throwable failure) {
        if (failure == null) return null;
        return failure instanceof BusinessException business
            ? "HTTP_" + business.status() : "INTERNAL_ERROR";
    }

    static String failureReason(Throwable failure) {
        if (failure == null) return null;
        if (failure instanceof BusinessException business) return bounded(business.getMessage(), 512);
        return "系统暂时无法完成登录";
    }

    static long duration(long started) {
        return Math.max(0, (System.nanoTime() - started) / 1_000_000);
    }

    static void safely(Logger logger, Runnable write) {
        try {
            write.run();
        } catch (RuntimeException failure) {
            // 不记录异常消息/参数：JDBC 异常可能包含绑定值。埋点失败不影响业务。
            logger.warn("Observation persistence failed: {}", failure.getClass().getSimpleName());
        }
    }
}
