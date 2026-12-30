package cn.supervision.domain.policy;

import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import java.util.Collection;
import java.util.Objects;

/**
 * 数据范围与角色权限策略（纯函数，不查库）。
 * 门店所属片区等需要查库的事实由应用层解析后传入。
 */
public final class AccessPolicy {
    private AccessPolicy() {}

    public static boolean canAccessStore(Account u, long storeId, Long regionOfStore) {
        if (u.isAdmin()) return true;
        if (u.isRegulator()) return regionOfStore != null && regionOfStore.equals(u.regionId());
        if (u.isStore()) return u.storeId() != null && u.storeId() == storeId;
        if (u.isInspector()) return u.storeIds().contains(storeId);
        return false;
    }

    public static void requireStoreAccess(Account u, long storeId, Long regionOfStore) {
        if (!canAccessStore(u, storeId, regionOfStore))
            throw BusinessException.forbidden("无权访问该门店数据");
    }

    /** storeRegions 为账号绑定门店所属片区集合（门店/巡检员用）。 */
    public static void requireRegionAccess(Account u, long regionId, Collection<Long> storeRegions) {
        if (u.isAdmin()) return;
        if (u.isRegulator() && u.regionId() != null && u.regionId() == regionId) return;
        if ((u.isStore() || u.isInspector()) && storeRegions.stream().anyMatch(r -> Objects.equals(r, regionId))) return;
        throw BusinessException.forbidden("无权访问该片区数据");
    }

    public static void requireAdmin(Account u) {
        if (!u.isAdmin()) throw BusinessException.forbidden("仅系统管理员可维护组织与账号");
    }

    public static void requireBusinessWrite(Account u) {
        if (u.isAdmin()) throw BusinessException.forbidden("系统管理员无业务操作权限");
    }

    public static void requireRegulator(Account u, String message) {
        requireBusinessWrite(u);
        if (!u.isRegulator()) throw BusinessException.forbidden(message);
    }
}
