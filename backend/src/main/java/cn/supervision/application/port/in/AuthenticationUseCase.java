package cn.supervision.application.port.in;
import cn.supervision.application.command.ChangePasswordCommand;
import cn.supervision.application.command.LoginCommand;
import cn.supervision.application.dto.LoginResult;
import cn.supervision.application.dto.UserView;
public interface AuthenticationUseCase {
    LoginResult login(LoginCommand command);
    /** 改密后递增 token_version，当前及全部旧 token 失效，须重新登录。 */
    void changePassword(long actorId, ChangePasswordCommand command);
    UserView me(long actorId);
}
