package cn.supervision.application.port.in;
import cn.supervision.application.command.UserCommand;
import cn.supervision.application.dto.UserView;
import java.util.List;
public interface UserAdminUseCase {
    List<UserView> users(long actorId);
    UserView createUser(long actorId, UserCommand command);
    void disableUser(long actorId, long userId);
    void enableUser(long actorId, long userId);
}
