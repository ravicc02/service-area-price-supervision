package cn.supervision.application.command;
import java.util.List;
import java.util.Map;
public record UserCommand(String username, String displayName, String password, String role,
                          Long regionId, Long storeId, List<Long> storeIds) {
    public static UserCommand from(Map<String, Object> b) {
        return new UserCommand(Inputs.reqStr(b, "username"), Inputs.str(b, "displayName"),
            Inputs.reqStr(b, "password"), Inputs.reqStr(b, "role"),
            Inputs.lng(b, "regionId"), Inputs.lng(b, "storeId"), Inputs.longList(b, "storeIds"));
    }
}
