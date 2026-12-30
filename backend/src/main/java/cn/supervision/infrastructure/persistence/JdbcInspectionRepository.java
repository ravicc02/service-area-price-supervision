package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Inspection;
import cn.supervision.domain.port.InspectionRepository;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcInspectionRepository implements InspectionRepository {
    private final JdbcTemplate jdbc;
    public JdbcInspectionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private Inspection map(ResultSet rs) throws SQLException {
        return new Inspection(rs.getLong("id"), rs.getString("request_id"), rs.getLong("store_id"),
            rs.getLong("sku_id"), JdbcSupport.lng(rs, "inspector_id"), JdbcSupport.ldt(rs, "checked_at"),
            JdbcSupport.bd(rs, "shelf_price"), rs.getString("condition_type"),
            rs.getString("condition_note"), rs.getBoolean("condition_uncertain"),
            JdbcSupport.bd(rs, "receipt_price"), JdbcSupport.integer(rs, "receipt_qty"),
            JdbcSupport.ldt(rs, "receipt_at"), rs.getString("judgement"),
            JdbcSupport.bd(rs, "diff_amount"), rs.getString("direction"),
            JdbcSupport.lng(rs, "ticket_id"), JdbcSupport.parseIds(rs.getString("attachment_ids")),
            rs.getInt("version"));
    }

    @Override public Optional<Inspection> byId(long id) {
        return jdbc.query("SELECT * FROM inspections WHERE id=?", (rs, n) -> map(rs), id)
            .stream().findFirst();
    }
    @Override public Optional<Inspection> byRequestId(String requestId) {
        return jdbc.query("SELECT * FROM inspections WHERE request_id=?", (rs, n) -> map(rs), requestId)
            .stream().findFirst();
    }
    @Override public List<Inspection> list(Collection<Long> storeIds, Long inspectorId) {
        if (storeIds.isEmpty()) return List.of();
        String sql = "SELECT * FROM inspections WHERE store_id IN (" + JdbcSupport.inClause(storeIds) + ")";
        List<Object> args = new ArrayList<>(storeIds);
        if (inspectorId != null) { sql += " AND inspector_id=?"; args.add(inspectorId); }
        sql += " ORDER BY checked_at DESC,id DESC";
        return jdbc.query(sql, (rs, n) -> map(rs), args.toArray());
    }
    @Override public long insert(Inspection i) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO inspections(request_id,store_id,sku_id,inspector_id,checked_at,shelf_price,"
                + "condition_type,condition_note,condition_uncertain,receipt_price,receipt_qty,receipt_at,"
                + "judgement,diff_amount,direction,attachment_ids,version) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0)",
            i.requestId(), i.storeId(), i.skuId(), i.inspectorId(), JdbcSupport.ts(i.checkedAt()),
            i.shelfPrice(), i.conditionType(), i.conditionNote(), i.conditionUncertain(),
            i.receiptPrice(), i.receiptQty(), JdbcSupport.ts(i.receiptAt()), i.judgement(),
            i.diffAmount(), i.direction(), JdbcSupport.csvIds(i.attachmentIds()));
    }
    @Override public int updateSupplement(long id, BigDecimal receiptPrice, Integer receiptQty,
                                          LocalDateTime receiptAt, boolean conditionUncertain,
                                          String judgement, BigDecimal diffAmount, String direction,
                                          List<Long> attachmentIds, int expectedVersion) {
        return jdbc.update("UPDATE inspections SET receipt_price=?,receipt_qty=?,receipt_at=?,"
            + "condition_uncertain=?,judgement=?,diff_amount=?,direction=?,attachment_ids=?,"
            + "version=version+1 WHERE id=? AND version=?",
            receiptPrice, receiptQty, JdbcSupport.ts(receiptAt), conditionUncertain, judgement,
            diffAmount, direction, JdbcSupport.csvIds(attachmentIds), id, expectedVersion);
    }
    @Override public void setTicket(long inspectionId, long ticketId) {
        jdbc.update("UPDATE inspections SET ticket_id=? WHERE id=?", ticketId, inspectionId);
    }
}
