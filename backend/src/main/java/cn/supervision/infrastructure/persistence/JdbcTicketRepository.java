package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Ticket;
import cn.supervision.domain.model.TicketFlow;
import cn.supervision.domain.model.TicketProjection;
import cn.supervision.domain.port.TicketRepository;
import java.math.BigDecimal;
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
public class JdbcTicketRepository implements TicketRepository {
    private final JdbcTemplate jdbc;
    public JdbcTicketRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private Ticket ticket(ResultSet rs) throws SQLException {
        return new Ticket(rs.getLong("id"), rs.getString("rule_type"), rs.getString("status"),
            rs.getLong("store_id"), rs.getLong("sku_id"), JdbcSupport.lng(rs, "task_id"),
            JdbcSupport.lng(rs, "inspection_id"), JdbcSupport.lng(rs, "prev_ticket_id"),
            rs.getString("summary"), JdbcSupport.bd(rs, "deviation_rate"),
            JdbcSupport.bd(rs, "diff_amount"), JdbcSupport.ldt(rs, "created_at"),
            JdbcSupport.ldt(rs, "due_at"), JdbcSupport.ldt(rs, "dispatched_at"),
            JdbcSupport.lng(rs, "assignee_id"), rs.getString("assignee_name"),
            rs.getBoolean("ever_overdue"), rs.getBoolean("overdue_notified"),
            JdbcSupport.ldt(rs, "closed_at"), rs.getInt("version"));
    }
    private TicketProjection projection(ResultSet rs) throws SQLException {
        return new TicketProjection(ticket(rs), rs.getString("store_name"), rs.getString("sku_name"),
            rs.getString("spec"), rs.getString("unit"), rs.getString("sku_code"));
    }
    private static final String SELECT =
        "SELECT t.*,s.name AS store_name,k.name AS sku_name,k.spec,k.unit,k.code AS sku_code "
            + "FROM tickets t JOIN stores s ON s.id=t.store_id JOIN skus k ON k.id=t.sku_id ";

    @Override public Optional<TicketProjection> projection(long id) {
        return jdbc.query(SELECT + "WHERE t.id=?", (rs, n) -> projection(rs), id).stream().findFirst();
    }
    @Override public List<TicketProjection> projections(Collection<Long> storeIds, String status,
                                                        String ruleType) {
        if (storeIds.isEmpty()) return List.of();
        String sql = SELECT + "WHERE t.store_id IN (" + JdbcSupport.inClause(storeIds) + ")";
        List<Object> args = new ArrayList<>(storeIds);
        if (status != null && !status.isBlank()) { sql += " AND t.status=?"; args.add(status); }
        if (ruleType != null && !ruleType.isBlank()) { sql += " AND t.rule_type=?"; args.add(ruleType); }
        sql += " ORDER BY t.created_at DESC,t.id DESC";
        return jdbc.query(sql, (rs, n) -> projection(rs), args.toArray());
    }
    @Override public List<TicketProjection> related(long storeId, long skuId, long excludeId) {
        return jdbc.query(SELECT + "WHERE t.store_id=? AND t.sku_id=? AND t.id<>? "
            + "ORDER BY t.created_at DESC", (rs, n) -> projection(rs), storeId, skuId, excludeId);
    }
    private Optional<Ticket> bySource(String ruleType, Long taskId, Long inspectionId, boolean openOnly) {
        String sql;
        Object key;
        if ("R1".equals(ruleType)) { sql = "SELECT * FROM tickets WHERE rule_type='R1' AND task_id=?"; key = taskId; }
        else { sql = "SELECT * FROM tickets WHERE rule_type='R2' AND inspection_id=?"; key = inspectionId; }
        if (openOnly) sql += " AND status NOT IN ('CLOSED','EXCLUDED')";
        sql += " ORDER BY id DESC LIMIT 1";
        return jdbc.query(sql, (rs, n) -> ticket(rs), key).stream().findFirst();
    }
    @Override public Optional<Ticket> openTicket(String ruleType, Long taskId, Long inspectionId) {
        return bySource(ruleType, taskId, inspectionId, true);
    }
    @Override public Optional<Ticket> latestTicket(String ruleType, Long taskId, Long inspectionId) {
        return bySource(ruleType, taskId, inspectionId, false);
    }
    @Override public long insertTicket(Ticket t) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO tickets(rule_type,status,store_id,sku_id,task_id,inspection_id,prev_ticket_id,"
                + "summary,deviation_rate,diff_amount,created_at,version) VALUES(?,?,?,?,?,?,?,?,?,?,?,0)",
            t.ruleType(), t.status(), t.storeId(), t.skuId(), t.taskId(), t.inspectionId(),
            t.prevTicketId(), t.summary(), t.deviationRate(), t.diffAmount(),
            JdbcSupport.ts(t.createdAt()));
    }
    @Override public int updateSummary(long id, String summary, BigDecimal deviationRate,
                                       BigDecimal diffAmount, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET summary=?,deviation_rate=COALESCE(?,deviation_rate),"
            + "diff_amount=COALESCE(?,diff_amount),version=version+1 WHERE id=? AND version=?",
            summary, deviationRate, diffAmount, id, expectedVersion);
    }
    @Override public int dispatch(long id, LocalDateTime dueAt, LocalDateTime now, Long assigneeId,
                                  String assigneeName, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET status='PENDING_RECTIFY',due_at=?,"
            + "dispatched_at=COALESCE(dispatched_at,?),assignee_id=?,assignee_name=?,"
            + "overdue_notified=FALSE,version=version+1 WHERE id=? AND version=?",
            JdbcSupport.ts(dueAt), JdbcSupport.ts(now), assigneeId, assigneeName, id, expectedVersion);
    }
    @Override public int exclude(long id, LocalDateTime closedAt, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET status='EXCLUDED',closed_at=?,version=version+1 "
            + "WHERE id=? AND version=?", JdbcSupport.ts(closedAt), id, expectedVersion);
    }
    @Override public int submitRectify(long id, boolean everOverdue, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET status='PENDING_REVIEW',ever_overdue=?,version=version+1 "
            + "WHERE id=? AND version=?", everOverdue, id, expectedVersion);
    }
    @Override public int approve(long id, LocalDateTime closedAt, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET status='CLOSED',closed_at=?,version=version+1 "
            + "WHERE id=? AND version=?", JdbcSupport.ts(closedAt), id, expectedVersion);
    }
    @Override public int returnRectify(long id, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET status='PENDING_RECTIFY',version=version+1 "
            + "WHERE id=? AND version=?", id, expectedVersion);
    }
    @Override public int extend(long id, LocalDateTime dueAt, boolean everOverdue, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET due_at=?,ever_overdue=?,overdue_notified=FALSE,"
            + "version=version+1 WHERE id=? AND version=?",
            JdbcSupport.ts(dueAt), everOverdue, id, expectedVersion);
    }
    @Override public List<Ticket> overdueUnnotified(LocalDateTime now) {
        return jdbc.query("SELECT * FROM tickets WHERE status='PENDING_RECTIFY' AND due_at<? "
            + "AND (overdue_notified=FALSE OR overdue_notified IS NULL)",
            (rs, n) -> ticket(rs), JdbcSupport.ts(now));
    }
    @Override public int markOverdueNotified(long id, int expectedVersion) {
        return jdbc.update("UPDATE tickets SET ever_overdue=TRUE,overdue_notified=TRUE,version=version+1 "
            + "WHERE id=? AND version=?", id, expectedVersion);
    }

    @Override public void appendFlow(long ticketId, String action, Long operatorId, String operatorName,
                                     String opinion, List<Long> attachmentIds, String requestId,
                                     String resultStatus) {
        jdbc.update("INSERT INTO ticket_flows(ticket_id,action,operator_id,operator_name,opinion,"
            + "attachment_ids,request_id,result_status,created_at) VALUES(?,?,?,?,?,?,?,?,?)",
            ticketId, action, operatorId, operatorName, opinion, JdbcSupport.csvIds(attachmentIds),
            requestId, resultStatus, JdbcSupport.ts(LocalDateTime.now()));
    }
    private TicketFlow flow(ResultSet rs) throws SQLException {
        return new TicketFlow(rs.getLong("id"), rs.getLong("ticket_id"), rs.getString("action"),
            JdbcSupport.lng(rs, "operator_id"), rs.getString("operator_name"), rs.getString("opinion"),
            JdbcSupport.parseIds(rs.getString("attachment_ids")), rs.getString("request_id"),
            rs.getString("result_status"), JdbcSupport.ldt(rs, "created_at"));
    }
    @Override public List<TicketFlow> flows(long ticketId) {
        return jdbc.query("SELECT * FROM ticket_flows WHERE ticket_id=? ORDER BY id",
            (rs, n) -> flow(rs), ticketId);
    }
    @Override public Optional<TicketFlow> flowByRequestId(String requestId) {
        return jdbc.query("SELECT * FROM ticket_flows WHERE request_id=?", (rs, n) -> flow(rs), requestId)
            .stream().findFirst();
    }
    @Override public TicketStats stats(Collection<Long> storeIds, LocalDate from, LocalDate to) {
        if (storeIds.isEmpty()) return new TicketStats(0, 0);
        List<Object> args = new ArrayList<>(storeIds);
        args.add(JdbcSupport.dt(from));
        args.add(JdbcSupport.dt(to));
        return jdbc.queryForObject(
            "SELECT SUM(CASE WHEN dispatched_at IS NOT NULL THEN 1 ELSE 0 END) AS disp,"
                + "SUM(CASE WHEN dispatched_at IS NOT NULL AND status='CLOSED' THEN 1 ELSE 0 END) AS closed_n "
                + "FROM tickets WHERE store_id IN (" + JdbcSupport.inClause(storeIds)
                + ") AND CAST(created_at AS DATE) BETWEEN ? AND ?",
            (rs, n) -> new TicketStats(
                rs.getObject("disp") == null ? 0 : rs.getLong("disp"),
                rs.getObject("closed_n") == null ? 0 : rs.getLong("closed_n")),
            args.toArray());
    }
}
