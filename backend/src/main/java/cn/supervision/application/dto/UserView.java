package cn.supervision.application.dto;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
public record UserView(long id, String username, String displayName, String role, Long regionId,
                       String regionName, Long storeId, String storeName, List<Long> storeIds,
                       boolean mustChangePassword,
                       @JsonInclude(JsonInclude.Include.NON_NULL) Boolean enabled) {}
