package cn.supervision.domain.port;

import cn.supervision.domain.model.Area;
import cn.supervision.domain.model.Region;
import cn.supervision.domain.model.Store;
import java.util.List;
import java.util.Optional;

public interface OrgRepository {
    List<Region> regions();
    Optional<Region> regionById(long id);
    Optional<Region> regionByName(String name);
    List<Area> areasOfRegion(long regionId);
    Optional<Area> areaById(long id);
    Optional<Area> areaByRegionAndName(long regionId, String name);
    List<Store> storesOfArea(long areaId);
    Optional<Store> storeById(long id);
    Optional<Store> storeByCode(String code);
    long insertRegion(String name);
    long insertArea(long regionId, String name);
    long insertStore(long areaId, String code, String name, String direction, String manager);
    /** 乐观锁更新，返回受影响行数（0 表示版本冲突）。 */
    int updateStore(long id, String code, String name, String direction, String manager, int expectedVersion);
    int disableStore(long id, int expectedVersion);
    Long regionOfStore(long storeId);
    List<Long> allStoreIds();
    List<Long> storeIdsInRegion(long regionId);
    long countOpenTicketsOfStore(long storeId);
}
