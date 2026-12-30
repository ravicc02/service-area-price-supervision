package cn.supervision.application.command;
import java.util.Map;
public record ChangePasswordCommand(String oldPassword, String newPassword) {
    public static ChangePasswordCommand from(Map<String, Object> body) {
        return new ChangePasswordCommand(Inputs.reqStr(body, "oldPassword"), Inputs.reqStr(body, "newPassword"));
    }
}
