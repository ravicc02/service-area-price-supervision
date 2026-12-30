package cn.supervision.application.service;

import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.Store;
import cn.supervision.domain.policy.AccessPolicy;
import cn.supervision.domain.port.AccountRepository;
import cn.supervision.domain.port.OrgRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 当前账号加载与数据范围解析（查库事实 + AccessPolicy 纯策略）。 */
@Service
public class ScopeService {
    private final AccountRepository accounts;
    private final OrgRepository org;

    public ScopeService(AccountRepository accounts, OrgRepository org) {
        this.accounts = accounts;
        this.org = org;
    }

    public Account actor(long actorId) {
        return accounts.findById(actorId)
            .orElseThrow(() -> BusinessException.unauthorized("账号不存在"));
    }

    public List<Long> scopedStoreIds(Account u) {
        if (u.isAdmin()) return org.allStoreIds();
        if (u.isRegulator()) return u.regionId() == null ? List.of() : org.storeIdsInRegion(u.regionId());
        if (u.isStore()) return u.storeId() == null ? List.of() : List.of(u.storeId());
        if (u.isInspector()) return u.storeIds();
        return List.of();
    }

    public Store requireStore(Account u, long storeId) {
        Store store = org.storeById(storeId)
            .orElseThrow(() -> BusinessException.notFound("门店不存在"));
        AccessPolicy.requireStoreAccess(u, storeId, org.regionOfStore(storeId));
        return store;
    }

    public boolean canAccessStore(Account u, long storeId) {
        return AccessPolicy.canAccessStore(u, storeId, org.regionOfStore(storeId));
    }

    public void requireRegion(Account u, long regionId) {
        List<Long> storeRegions = new ArrayList<>();
        if (u.isStore() && u.storeId() != null) storeRegions.add(org.regionOfStore(u.storeId()));
        if (u.isInspector()) for (Long s : u.storeIds()) storeRegions.add(org.regionOfStore(s));
        AccessPolicy.requireRegionAccess(u, regionId, storeRegions);
    }
}
