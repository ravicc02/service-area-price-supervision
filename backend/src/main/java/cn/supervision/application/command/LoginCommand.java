package cn.supervision.application.command;
import java.util.Map;
public record LoginCommand(String username, String password) {
    public static LoginCommand from(Map<String, Object> body) {
        return new LoginCommand(Inputs.reqStr(body, "username"), Inputs.reqStr(body, "password"));
    }
}
