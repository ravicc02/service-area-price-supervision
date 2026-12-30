package cn.supervision.application.service;

import cn.supervision.application.command.OrgCommands;
import cn.supervision.application.dto.OrgViews;
import cn.supervision.application.port.in.OrgUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.Area;
import cn.supervision.domain.model.Region;
import cn.supervision.domain.model.Store;
import cn.supervision.domain.policy.AccessPolicy;
import cn.supervision.domain.policy.Labels;
import cn.supervision.domain.port.OrgRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrgService implements OrgUseCase {
    private final OrgRepository org;
    private final ScopeService scope;

    public OrgService(OrgRepository org, ScopeService scope) {
        this.org = org;
        this.scope = scope;
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrgViews.RegionView> tree(long actorId) {
        Account u = scope.actor(actorId);
        List<Long> storeScope = scope.scopedStoreIds(u);
        List<OrgViews.RegionView> out = new ArrayList<>();
        for (Region region : org.regions()) {
            if (u.isRegulator() && !Objects.equals(u.regionId(), region.id())) continue;
            List<OrgViews.AreaView> areas = new ArrayList<>();
            for (Area area : org.areasOfRegion(region.id())) {
                List<OrgViews.StoreView> stores = new ArrayList<>();
                for (Store s : org.storesOfArea(area.id()))
                    if (storeScope.contains(s.id())) stores.add(ViewMapper.store(s));
                if (!stores.isEmpty() || u.isAdmin() || u.isRegulator())
                    areas.add(new OrgViews.AreaView(area.id(), null, area.name(), stores));
            }
            if (!areas.isEmpty()) out.add(new OrgViews.RegionView(region.id(), region.name(), areas));
        }
        return out;
    }

    @Override
    @Transactional
    public OrgViews.RegionView createRegion(long actorId, OrgCommands.CreateRegion command) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        if (org.regionByName(command.name()).isPresent())
            throw BusinessException.conflict("片区名称已存在");
        long id = org.insertRegion(command.name());
        return new OrgViews.RegionView(id, command.name(), null);
    }

    @Override
    @Transactional
    public OrgViews.AreaView createArea(long actorId, OrgCommands.CreateArea command) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        org.regionById(command.regionId())
            .orElseThrow(() -> BusinessException.notFound("片区不存在"));
        long id = org.insertArea(command.regionId(), command.name());
        return new OrgViews.AreaView(id, command.regionId(), command.name(), null);
    }

    @Override
    @Transactional
    public OrgViews.StoreView createStore(long actorId, OrgCommands.CreateStore command) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        if (!Labels.DIRECTION.containsKey(command.direction()))
            throw BusinessException.bad("direction 不合法");
        org.areaById(command.areaId()).orElseThrow(() -> BusinessException.notFound("服务区不存在"));
        if (org.storeByCode(command.code()).isPresent())
            throw BusinessException.conflict("门店编码已存在");
        long id = org.insertStore(command.areaId(), command.code(), command.name(),
            command.direction(), command.manager());
        return ViewMapper.store(org.storeById(id).orElseThrow());
    }

    @Override
    @Transactional
    public OrgViews.StoreView updateStore(long actorId, long storeId, OrgCommands.UpdateStore command) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        Store s = org.storeById(storeId).orElseThrow(() -> BusinessException.notFound("门店不存在"));
        String code = command.code();
        if (code != null && !code.equals(s.code()) && org.storeByCode(code).isPresent())
            throw BusinessException.conflict("门店编码已存在");
        String direction = command.direction();
        if (direction != null && !Labels.DIRECTION.containsKey(direction))
            throw BusinessException.bad("direction 不合法");
        int expected = command.expectedVersion() != null ? command.expectedVersion() : s.version();
        int rows = org.updateStore(storeId, code != null ? code : s.code(),
            command.name() != null ? command.name() : s.name(),
            direction != null ? direction : s.direction(),
            command.managerPresent() ? command.manager() : s.manager(), expected);
        if (rows == 0) throw BusinessException.conflict("门店已被更新，请刷新后重试");
        return ViewMapper.store(org.storeById(storeId).orElseThrow());
    }

    @Override
    @Transactional
    public void disableStore(long actorId, long storeId, Integer expectedVersion) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        Store s = org.storeById(storeId).orElseThrow(() -> BusinessException.notFound("门店不存在"));
        if (org.countOpenTicketsOfStore(storeId) > 0)
            throw BusinessException.conflict("该门店有未结工单，移交后才能停用");
        int expected = expectedVersion != null ? expectedVersion : s.version();
        if (org.disableStore(storeId, expected) == 0)
            throw BusinessException.conflict("门店已被更新，请刷新后重试");
    }
}
