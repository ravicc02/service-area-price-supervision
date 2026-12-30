package cn.supervision.api.security;

import cn.supervision.domain.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/** 从 AuthFilter 写入的请求属性解析当前账号。 */
@Component
public class CurrentActorResolver {
    public long requireActorId(HttpServletRequest request) {
        Object id = request.getAttribute(AuthFilter.ATTR_ACTOR_ID);
        if (id == null) throw BusinessException.unauthorized("未登录");
        return (Long) id;
    }
    public String username(HttpServletRequest request) {
        Object name = request.getAttribute(AuthFilter.ATTR_ACTOR_USERNAME);
        return name == null ? null : name.toString();
    }
}
