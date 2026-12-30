package cn.supervision.domain.model;
import java.util.List;
public record Account(long id, String username, String passwordHash, String displayName, String role,
                      Long regionId, Long storeId, List<Long> storeIds,
                      boolean mustChangePassword, boolean enabled, int tokenVersion) {
    public boolean isAdmin() { return "ADMIN".equals(role); }
    public boolean isRegulator() { return "REGULATOR".equals(role); }
    public boolean isStore() { return "STORE".equals(role); }
    public boolean isInspector() { return "INSPECTOR".equals(role); }
}
