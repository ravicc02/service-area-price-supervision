package cn.supervision.application.command;
import java.util.Map;

/** 组织维护命令（片区/服务区/门店）。 */
public final class OrgCommands {
    private OrgCommands() {}
    public record CreateRegion(String name) {
        public static CreateRegion from(Map<String, Object> b) { return new CreateRegion(Inputs.reqStr(b, "name")); }
    }
    public record CreateArea(long regionId, String name) {
        public static CreateArea from(Map<String, Object> b) {
            return new CreateArea(Inputs.reqLng(b, "regionId"), Inputs.reqStr(b, "name"));
        }
    }
    public record CreateStore(long areaId, String code, String name, String direction, String manager) {
        public static CreateStore from(Map<String, Object> b) {
            return new CreateStore(Inputs.reqLng(b, "areaId"), Inputs.reqStr(b, "code"),
                Inputs.reqStr(b, "name"), Inputs.reqStr(b, "direction"), Inputs.str(b, "manager"));
        }
    }
    /** managerPresent 区分未传与传空（清空负责人）。 */
    public record UpdateStore(String code, String name, String direction, String manager,
                              boolean managerPresent, Integer expectedVersion) {
        public static UpdateStore from(Map<String, Object> b) {
            return new UpdateStore(Inputs.str(b, "code"), Inputs.str(b, "name"),
                Inputs.str(b, "direction"), Inputs.str(b, "manager"),
                b != null && b.containsKey("manager"), Inputs.intg(b, "version"));
        }
    }
}
