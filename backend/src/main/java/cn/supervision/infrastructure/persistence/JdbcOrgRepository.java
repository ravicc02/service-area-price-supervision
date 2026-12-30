package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Area;
import cn.supervision.domain.model.Region;
import cn.supervision.domain.model.Store;
import cn.supervision.domain.port.OrgRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOrgRepository implements OrgRepository {
    private final JdbcTemplate jdbc;
    public JdbcOrgRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private Store store(ResultSet rs) throws SQLException {
        return new Store(rs.getLong("id"), rs.getLong("area_id"), rs.getString("code"),
            rs.getString("name"), rs.getString("direction"), rs.getString("manager"),
            rs.getString("status"), rs.getInt("version"));
    }

    @Override public List<Region> regions() {
        return jdbc.query("SELECT * FROM regions ORDER BY id",
            (rs, n) -> new Region(rs.getLong("id"), rs.getString("name")));
    }
    @Override public Optional<Region> regionById(long id) {
        return jdbc.query("SELECT * FROM regions WHERE id=?",
            (rs, n) -> new Region(rs.getLong("id"), rs.getString("name")), id).stream().findFirst();
    }
    @Override public Optional<Region> regionByName(String name) {
        return jdbc.query("SELECT * FROM regions WHERE name=?",
            (rs, n) -> new Region(rs.getLong("id"), rs.getString("name")), name).stream().findFirst();
    }
    @Override public List<Area> areasOfRegion(long regionId) {
        return jdbc.query("SELECT * FROM areas WHERE region_id=? ORDER BY id",
            (rs, n) -> new Area(rs.getLong("id"), rs.getLong("region_id"), rs.getString("name")), regionId);
    }
    @Override public Optional<Area> areaById(long id) {
        return jdbc.query("SELECT * FROM areas WHERE id=?",
            (rs, n) -> new Area(rs.getLong("id"), rs.getLong("region_id"), rs.getString("name")), id)
            .stream().findFirst();
    }
    @Override public Optional<Area> areaByRegionAndName(long regionId, String name) {
        return jdbc.query("SELECT * FROM areas WHERE region_id=? AND name=?",
            (rs, n) -> new Area(rs.getLong("id"), rs.getLong("region_id"), rs.getString("name")),
            regionId, name).stream().findFirst();
    }
    @Override public List<Store> storesOfArea(long areaId) {
        return jdbc.query("SELECT * FROM stores WHERE area_id=? ORDER BY id",
            (rs, n) -> store(rs), areaId);
    }
    @Override public Optional<Store> storeById(long id) {
        return jdbc.query("SELECT * FROM stores WHERE id=?", (rs, n) -> store(rs), id)
            .stream().findFirst();
    }
    @Override public Optional<Store> storeByCode(String code) {
        return jdbc.query("SELECT * FROM stores WHERE code=?", (rs, n) -> store(rs), code)
            .stream().findFirst();
    }
    @Override public long insertRegion(String name) {
        return JdbcSupport.insert(jdbc, "INSERT INTO regions(name) VALUES(?)", name);
    }
    @Override public long insertArea(long regionId, String name) {
        return JdbcSupport.insert(jdbc, "INSERT INTO areas(region_id,name) VALUES(?,?)", regionId, name);
    }
    @Override public long insertStore(long areaId, String code, String name, String direction, String manager) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO stores(area_id,code,name,direction,manager,status,version) VALUES(?,?,?,?,?,'ACTIVE',0)",
            areaId, code, name, direction, manager);
    }
    @Override public int updateStore(long id, String code, String name, String direction,
                                     String manager, int expectedVersion) {
        return jdbc.update("UPDATE stores SET code=?,name=?,direction=?,manager=?,version=version+1 "
            + "WHERE id=? AND version=?", code, name, direction, manager, id, expectedVersion);
    }
    @Override public int disableStore(long id, int expectedVersion) {
        return jdbc.update("UPDATE stores SET status='DISABLED',version=version+1 WHERE id=? AND version=?",
            id, expectedVersion);
    }
    @Override public Long regionOfStore(long storeId) {
        List<Long> rows = jdbc.queryForList(
            "SELECT a.region_id FROM stores s JOIN areas a ON a.id=s.area_id WHERE s.id=?",
            Long.class, storeId);
        return rows.isEmpty() ? null : rows.get(0);
    }
    @Override public List<Long> allStoreIds() {
        return jdbc.queryForList("SELECT id FROM stores ORDER BY id", Long.class);
    }
    @Override public List<Long> storeIdsInRegion(long regionId) {
        return jdbc.queryForList(
            "SELECT s.id FROM stores s JOIN areas a ON a.id=s.area_id WHERE a.region_id=? ORDER BY s.id",
            Long.class, regionId);
    }
    @Override public long countOpenTicketsOfStore(long storeId) {
        Long n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tickets WHERE store_id=? AND status NOT IN ('CLOSED','EXCLUDED')",
            Long.class, storeId);
        return n == null ? 0 : n;
    }
}
