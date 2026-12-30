package cn.supervision.application.port.in;
import cn.supervision.application.dto.ActorView;
public interface SessionUseCase {
    /** 校验账号存在、启用、token_version 匹配，返回当前账号摘要。 */
    ActorView authenticate(long userId, long tokenVersion);
    String usernameOf(long userId);
}
