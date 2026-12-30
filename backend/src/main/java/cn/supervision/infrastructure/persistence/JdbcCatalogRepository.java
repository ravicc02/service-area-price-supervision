package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.PriceRule;
import cn.supervision.domain.model.RuleProjection;
import cn.supervision.domain.model.Sku;
import cn.supervision.domain.model.SupervisionEntry;
import cn.supervision.domain.model.SupervisionProjection;
import cn.supervision.domain.port.CatalogRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCatalogRepository implements CatalogRepository {
    private final JdbcTemplate jdbc;
    public JdbcCatalogRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private Sku sku(ResultSet rs) throws SQLException {
        return new Sku(rs.getLong("id"), rs.getString("code"), rs.getString("name"),
            rs.getString("brand"), rs.getString("spec"), JdbcSupport.integer(rs, "pack_qty"),
            rs.getString("unit"), rs.getString("category"), rs.getString("barcode"),
            rs.getString("status"), rs.getInt("version"));
    }
    private SupervisionEntry entry(ResultSet rs) throws SQLException {
        return new SupervisionEntry(rs.getLong("id"), rs.getLong("store_id"), rs.getLong("sku_id"),
            JdbcSupport.ld(rs, "valid_from"), JdbcSupport.ld(rs, "valid_to"),
            rs.getString("status"), rs.getInt("version"));
    }
    private PriceRule rule(ResultSet rs) throws SQLException {
        return new PriceRule(rs.getLong("id"), rs.getLong("region_id"), rs.getLong("sku_id"),
            JdbcSupport.bd(rs, "reference_price"), JdbcSupport.bd(rs, "uplift_ratio"),
            rs.getString("source"), JdbcSupport.ld(rs, "sampled_on"),
            JdbcSupport.ldt(rs, "valid_from"), JdbcSupport.ldt(rs, "valid_to"),
            rs.getString("status"), JdbcSupport.lng(rs, "created_by"),
            JdbcSupport.parseIds(rs.getString("attachment_ids")),
            JdbcSupport.ldt(rs, "created_at"), rs.getInt("version"));
    }
    private RuleProjection ruleProjection(ResultSet rs) throws SQLException {
        return new RuleProjection(rule(rs), rs.getString("region_name"), rs.getString("sku_code"),
            rs.getString("sku_name"), rs.getString("spec"), rs.getString("unit"));
    }
    private static final String RULE_SELECT =
        "SELECT p.*,rg.name AS region_name,k.code AS sku_code,k.name AS sku_name,k.spec,k.unit "
            + "FROM price_rules p JOIN regions rg ON rg.id=p.region_id JOIN skus k ON k.id=p.sku_id ";

    @Override public List<Sku> skus(String keyword) {
        String sql = "SELECT * FROM skus";
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql += " WHERE name LIKE ? OR code LIKE ? OR brand LIKE ? OR barcode LIKE ?";
            String kw = "%" + keyword.trim() + "%";
            args.addAll(List.of(kw, kw, kw, kw));
        }
        sql += " ORDER BY code";
        return jdbc.query(sql, (rs, n) -> sku(rs), args.toArray());
    }
    @Override public Optional<Sku> skuById(long id) {
        return jdbc.query("SELECT * FROM skus WHERE id=?", (rs, n) -> sku(rs), id).stream().findFirst();
    }
    @Override public Optional<Sku> skuByCode(String code) {
        return jdbc.query("SELECT * FROM skus WHERE code=?", (rs, n) -> sku(rs), code).stream().findFirst();
    }
    @Override public Optional<Sku> skuByBarcode(String barcode, Long excludeId) {
        if (excludeId == null)
            return jdbc.query("SELECT * FROM skus WHERE barcode=?", (rs, n) -> sku(rs), barcode)
                .stream().findFirst();
        return jdbc.query("SELECT * FROM skus WHERE barcode=? AND id<>?", (rs, n) -> sku(rs),
            barcode, excludeId).stream().findFirst();
    }
    @Override public long insertSku(String code, String name, String brand, String spec, Integer packQty,
                                    String unit, String category, String barcode, String status) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO skus(code,name,brand,spec,pack_qty,unit,category,barcode,status,version) "
                + "VALUES(?,?,?,?,?,?,?,?,?,0)",
            code, name, brand, spec, packQty, unit, category, barcode, status);
    }
    @Override public int updateSku(long id, String name, String brand, String spec, Integer packQty,
                                   String unit, String category, String barcode, String status,
                                   int expectedVersion) {
        return jdbc.update("UPDATE skus SET name=?,brand=?,spec=?,pack_qty=?,unit=?,category=?,"
            + "barcode=?,status=?,version=version+1 WHERE id=? AND version=?",
            name, brand, spec, packQty, unit, category, barcode, status, id, expectedVersion);
    }
    @Override public long countSkuBusinessRefs(long skuId) {
        Long n = jdbc.queryForObject(
            "SELECT (SELECT COUNT(*) FROM tasks WHERE sku_id=?)"
                + "+(SELECT COUNT(*) FROM inspections WHERE sku_id=?)"
                + "+(SELECT COUNT(*) FROM supervision_list WHERE sku_id=?)",
            Long.class, skuId, skuId, skuId);
        return n == null ? 0 : n;
    }

    @Override public List<SupervisionProjection> supervisionOfStores(Collection<Long> storeIds) {
        if (storeIds.isEmpty()) return List.of();
        return jdbc.query(
            "SELECT sl.*,s.name AS store_name,k.code AS sku_code,k.name AS sku_name,k.spec,k.unit "
                + "FROM supervision_list sl JOIN stores s ON s.id=sl.store_id JOIN skus k ON k.id=sl.sku_id "
                + "WHERE sl.store_id IN (" + JdbcSupport.inClause(storeIds) + ") ORDER BY s.name,k.code",
            (rs, n) -> new SupervisionProjection(entry(rs), rs.getString("store_name"),
                rs.getString("sku_code"), rs.getString("sku_name"), rs.getString("spec"),
                rs.getString("unit")),
            storeIds.toArray());
    }
    @Override public Optional<SupervisionEntry> supervisionById(long id) {
        return jdbc.query("SELECT * FROM supervision_list WHERE id=?", (rs, n) -> entry(rs), id)
            .stream().findFirst();
    }
    @Override public List<SupervisionEntry> supervisionOfStoreSku(long storeId, long skuId) {
        return jdbc.query("SELECT * FROM supervision_list WHERE store_id=? AND sku_id=?",
            (rs, n) -> entry(rs), storeId, skuId);
    }
    @Override public boolean hasOpenSupervision(long storeId, long skuId) {
        Long n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM supervision_list WHERE store_id=? AND sku_id=? AND valid_to IS NULL",
            Long.class, storeId, skuId);
        return n != null && n > 0;
    }
    @Override public long insertSupervision(long storeId, long skuId, LocalDate validFrom, LocalDate validTo) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO supervision_list(store_id,sku_id,valid_from,valid_to,status,version) "
                + "VALUES(?,?,?,?,'ACTIVE',0)",
            storeId, skuId, JdbcSupport.dt(validFrom), JdbcSupport.dt(validTo));
    }
    @Override public int stopSupervision(long id, LocalDate stopDate, int expectedVersion) {
        return jdbc.update("UPDATE supervision_list SET valid_to=?,status='STOPPED',version=version+1 "
            + "WHERE id=? AND version=?", JdbcSupport.dt(stopDate), id, expectedVersion);
    }

    @Override public List<RuleProjection> rules(Collection<Long> regionIds, Long skuId) {
        String sql = RULE_SELECT + "WHERE 1=1";
        List<Object> args = new ArrayList<>();
        if (regionIds != null) {
            if (regionIds.isEmpty()) return List.of();
            sql += " AND p.region_id IN (" + JdbcSupport.inClause(regionIds) + ")";
            args.addAll(regionIds);
        }
        if (skuId != null) { sql += " AND p.sku_id=?"; args.add(skuId); }
        sql += " ORDER BY p.valid_from DESC,p.id DESC";
        return jdbc.query(sql, (rs, n) -> ruleProjection(rs), args.toArray());
    }
    @Override public Optional<RuleProjection> ruleProjectionById(long id) {
        return jdbc.query(RULE_SELECT + "WHERE p.id=?", (rs, n) -> ruleProjection(rs), id)
            .stream().findFirst();
    }
    @Override public List<PriceRule> publishedRules(long regionId, long skuId) {
        return jdbc.query("SELECT * FROM price_rules WHERE region_id=? AND sku_id=? AND status='PUBLISHED'",
            (rs, n) -> rule(rs), regionId, skuId);
    }
    @Override public Optional<PriceRule> effectiveRule(long regionId, long skuId, LocalDateTime at) {
        return jdbc.query(
            "SELECT * FROM price_rules WHERE region_id=? AND sku_id=? AND status='PUBLISHED' "
                + "AND valid_from<=? AND (valid_to IS NULL OR valid_to>?) ORDER BY valid_from DESC LIMIT 1",
            (rs, n) -> rule(rs), regionId, skuId, JdbcSupport.ts(at), JdbcSupport.ts(at))
            .stream().findFirst();
    }
    @Override public long insertRule(PriceRule r) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO price_rules(region_id,sku_id,reference_price,uplift_ratio,source,sampled_on,"
                + "valid_from,valid_to,status,created_by,attachment_ids,created_at,version) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,0)",
            r.regionId(), r.skuId(), r.referencePrice(), r.upliftRatio(), r.source(),
            JdbcSupport.dt(r.sampledOn()), JdbcSupport.ts(r.validFrom()), JdbcSupport.ts(r.validTo()),
            r.status(), r.createdBy(), JdbcSupport.csvIds(r.attachmentIds()),
            JdbcSupport.ts(r.createdAt()));
    }
}
