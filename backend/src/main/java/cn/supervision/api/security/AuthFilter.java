package cn.supervision.api.security;

import cn.supervision.application.dto.ActorView;
import cn.supervision.application.port.in.SessionUseCase;
import cn.supervision.domain.exception.BusinessException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Bearer token 认证过滤器：验签、撤销、账号状态、token_version、首次改密闸门。
 * 退出接口只验签不查撤销，保证重复退出成功且不影响其他设备。
 */
@Component
@Order(200)
public class AuthFilter extends OncePerRequestFilter {
    static final String ATTR_ACTOR_ID = "actorId";
    static final String ATTR_ACTOR_USERNAME = "actorUsername";

    private final JwtTokenService tokens;
    private final SessionUseCase sessions;

    public AuthFilter(JwtTokenService tokens, SessionUseCase sessions) {
        this.tokens = tokens;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp,
                                    FilterChain chain) throws ServletException, IOException {
        String path = req.getRequestURI();
        if (!path.startsWith("/api/") || path.equals("/api/auth/login") || path.equals("/api/health")) {
            chain.doFilter(req, resp);
            return;
        }
        try {
            String header = req.getHeader("Authorization");
            if (header == null || !header.startsWith("Bearer "))
                throw BusinessException.unauthorized("未登录");
            String token = header.substring(7).trim();
            if (path.equals("/api/auth/logout")) {
                JwtTokenService.Identity identity;
                try {
                    identity = tokens.parse(token);
                } catch (BusinessException e) {
                    throw e;
                } catch (RuntimeException e) {
                    throw BusinessException.unauthorized("令牌无效或已过期");
                }
                req.setAttribute(ATTR_ACTOR_ID, identity.userId());
                req.setAttribute(ATTR_ACTOR_USERNAME, identity.username());
                chain.doFilter(req, resp);
                return;
            }
            JwtTokenService.Identity identity;
            try {
                identity = tokens.identity(token);
            } catch (BusinessException e) {
                throw e;
            } catch (RuntimeException e) {
                throw BusinessException.unauthorized("令牌无效或已过期");
            }
            ActorView actor = sessions.authenticate(identity.userId(), identity.tokenVersion());
            if (actor.mustChangePassword() && !path.equals("/api/auth/change-password")
                && !path.equals("/api/me"))
                throw BusinessException.forbidden("首次登录须先修改密码");
            req.setAttribute(ATTR_ACTOR_ID, actor.id());
            req.setAttribute(ATTR_ACTOR_USERNAME, actor.username());
            chain.doFilter(req, resp);
        } catch (BusinessException e) {
            resp.setStatus(e.status());
            resp.setContentType("application/json;charset=UTF-8");
            String message = e.getMessage().replace("\\", "\\\\").replace("\"", "\\\"");
            resp.getWriter().write("{\"code\":" + e.status() + ",\"message\":\"" + message + "\"}");
        }
    }
}
