package cn.supervision.application.dto;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** 组织树视图。areas/stores/regionId 按接口需要出现（null 时省略，与原契约一致）。 */
public final class OrgViews {
    private OrgViews() {}
    public record RegionView(long id, String name,
                             @JsonInclude(JsonInclude.Include.NON_NULL) List<AreaView> areas) {}
    public record AreaView(long id,
                           @JsonInclude(JsonInclude.Include.NON_NULL) Long regionId,
                           String name,
                           @JsonInclude(JsonInclude.Include.NON_NULL) List<StoreView> stores) {}
    public record StoreView(long id, String code, String name, String direction, String directionLabel,
                            String manager, String status, long areaId, int version) {}
}
