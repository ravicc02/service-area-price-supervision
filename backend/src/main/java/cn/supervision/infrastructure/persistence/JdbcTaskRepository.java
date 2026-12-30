package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Feedback;
import cn.supervision.domain.model.FeedbackProjection;
import cn.supervision.domain.model.PriceReport;
import cn.supervision.domain.model.PriceTask;
import cn.supervision.domain.model.TaskCandidate;
import cn.supervision.domain.model.TaskProjection;
import cn.supervision.domain.port.TaskRepository;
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
public class JdbcTaskRepository implements TaskRepository {
    private final JdbcTemplate jdbc;
    public JdbcTaskRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private PriceTask task(ResultSet rs) throws SQLException {
        Boolean onTime = rs.getObject("on_time") == null ? null : rs.getBoolean("on_time");
        return new PriceTask(rs.getLong("id"), JdbcSupport.ld(rs, "biz_date"), rs.getLong("store_id"),
            rs.getLong("sku_id"), JdbcSupport.ldt(rs, "deadline"), rs.getString("spec_snapshot"),
            rs.getString("unit_snapshot"), JdbcSupport.ldt(rs, "first_submitted_at"), onTime);
    }
    private TaskProjection projection(ResultSet rs) throws SQLException {
        return new TaskProjection(task(rs), rs.getString("store_name"), rs.getString("direction"),
            rs.getString("area_name"), rs.getLong("region_id"), rs.getString("sku_code"),
            rs.getString("sku_name"), rs.getString("brand"), rs.getString("spec"),
            rs.getString("unit"), rs.getString("barcode"));
    }
    private static final String TASK_SELECT =
        "SELECT t.*,s.name AS store_name,s.direction,a.name AS area_name,a.region_id,"
            + "k.code AS sku_code,k.name AS sku_name,k.brand,k.spec,k.unit,k.barcode "
            + "FROM tasks t JOIN stores s ON s.id=t.store_id JOIN areas a ON a.id=s.area_id "
            + "JOIN skus k ON k.id=t.sku_id ";
    private PriceReport report(ResultSet rs) throws SQLException {
        return new PriceReport(rs.getLong("id"), rs.getLong("task_id"), rs.getString("request_id"),
            rs.getInt("version"), rs.getString("report_type"), JdbcSupport.bd(rs, "price"),
            JdbcSupport.bd(rs, "promo_price"), rs.getString("promo_condition"),
            JdbcSupport.ld(rs, "promo_valid_to"), rs.getString("stock_reason"),
            JdbcSupport.ldt(rs, "collected_at"), JdbcSupport.ldt(rs, "submitted_at"),
            JdbcSupport.lng(rs, "submitted_by"), rs.getString("correction_reason"),
            rs.getString("judgement"), JdbcSupport.bd(rs, "deviation_rate"),
            JdbcSupport.bd(rs, "reference_price"), JdbcSupport.bd(rs, "uplift_ratio"),
            JdbcSupport.lng(rs, "rule_id"), JdbcSupport.lng(rs, "ticket_id"),
            JdbcSupport.parseIds(rs.getString("attachment_ids")));
    }

    @Override public List<TaskCandidate> generationCandidates(LocalDate date, Collection<Long> storeScope) {
        String sql = "SELECT sl.store_id,sl.sku_id,k.spec,k.unit FROM supervision_list sl "
            + "JOIN stores s ON s.id=sl.store_id JOIN skus k ON k.id=sl.sku_id "
            + "WHERE s.status='ACTIVE' AND sl.valid_from<=? AND (sl.valid_to IS NULL OR sl.valid_to>=?)";
        List<Object> args = new ArrayList<>(List.of(JdbcSupport.dt(date), JdbcSupport.dt(date)));
        if (storeScope != null) {
            if (storeScope.isEmpty()) return List.of();
            sql += " AND sl.store_id IN (" + JdbcSupport.inClause(storeScope) + ")";
            args.addAll(storeScope);
        }
        return jdbc.query(sql, (rs, n) -> new TaskCandidate(rs.getLong("store_id"),
            rs.getLong("sku_id"), rs.getString("spec"), rs.getString("unit")), args.toArray());
    }
    @Override public boolean taskExists(LocalDate date, long storeId, long skuId) {
        Long n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tasks WHERE biz_date=? AND store_id=? AND sku_id=?",
            Long.class, JdbcSupport.dt(date), storeId, skuId);
        return n != null && n > 0;
    }
    @Override public long insertTask(LocalDate date, long storeId, long skuId, LocalDateTime deadline,
                                     String spec, String unit) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO tasks(biz_date,store_id,sku_id,deadline,spec_snapshot,unit_snapshot) VALUES(?,?,?,?,?,?)",
            JdbcSupport.dt(date), storeId, skuId, JdbcSupport.ts(deadline), spec, unit);
    }
    @Override public Optional<TaskProjection> taskProjection(long id) {
        return jdbc.query(TASK_SELECT + "WHERE t.id=?", (rs, n) -> projection(rs), id).stream().findFirst();
    }
    @Override public List<TaskProjection> taskProjections(Collection<Long> storeIds, LocalDate date,
                                                          String keyword) {
        if (storeIds.isEmpty()) return List.of();
        String sql = TASK_SELECT + "WHERE t.store_id IN (" + JdbcSupport.inClause(storeIds) + ")";
        List<Object> args = new ArrayList<>(storeIds);
        if (date != null) { sql += " AND t.biz_date=?"; args.add(JdbcSupport.dt(date)); }
        if (keyword != null && !keyword.isBlank()) {
            sql += " AND (k.name LIKE ? OR k.code LIKE ? OR k.barcode LIKE ? OR s.name LIKE ?)";
            String kw = "%" + keyword.trim() + "%";
            args.addAll(List.of(kw, kw, kw, kw));
        }
        sql += " ORDER BY t.biz_date DESC,s.name,k.code";
        return jdbc.query(sql, (rs, n) -> projection(rs), args.toArray());
    }
    @Override public Optional<PriceTask> taskByStoreSkuDate(long storeId, long skuId, LocalDate date) {
        return jdbc.query("SELECT * FROM tasks WHERE biz_date=? AND store_id=? AND sku_id=?",
            (rs, n) -> task(rs), JdbcSupport.dt(date), storeId, skuId).stream().findFirst();
    }
    @Override public long countTasks(LocalDate date, Collection<Long> storeIds) {
        if (storeIds.isEmpty()) return 0;
        List<Object> args = new ArrayList<>();
        args.add(JdbcSupport.dt(date));
        args.addAll(storeIds);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE biz_date=? AND store_id IN ("
            + JdbcSupport.inClause(storeIds) + ")", Long.class, args.toArray());
        return n == null ? 0 : n;
    }
    @Override public void markFirstSubmitted(long taskId, LocalDateTime submittedAt, boolean onTime) {
        jdbc.update("UPDATE tasks SET first_submitted_at=?,on_time=? WHERE id=?",
            JdbcSupport.ts(submittedAt), onTime, taskId);
    }

    @Override public Optional<PriceReport> latestReport(long taskId) {
        return jdbc.query("SELECT * FROM reports WHERE task_id=? ORDER BY version DESC LIMIT 1",
            (rs, n) -> report(rs), taskId).stream().findFirst();
    }
    @Override public List<PriceReport> reportsOfTask(long taskId) {
        return jdbc.query("SELECT * FROM reports WHERE task_id=? ORDER BY version",
            (rs, n) -> report(rs), taskId);
    }
    @Override public Optional<PriceReport> reportById(long id) {
        return jdbc.query("SELECT * FROM reports WHERE id=?", (rs, n) -> report(rs), id)
            .stream().findFirst();
    }
    @Override public Optional<PriceReport> reportByRequestId(String requestId) {
        return jdbc.query("SELECT * FROM reports WHERE request_id=?", (rs, n) -> report(rs), requestId)
            .stream().findFirst();
    }
    @Override public long countReports(long taskId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM reports WHERE task_id=?", Long.class, taskId);
        return n == null ? 0 : n;
    }
    @Override public long insertReport(PriceReport r) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO reports(task_id,request_id,version,report_type,price,promo_price,promo_condition,"
                + "promo_valid_to,stock_reason,collected_at,submitted_at,submitted_by,correction_reason,"
                + "judgement,deviation_rate,reference_price,uplift_ratio,rule_id,attachment_ids) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            r.taskId(), r.requestId(), r.version(), r.reportType(), r.price(), r.promoPrice(),
            r.promoCondition(), JdbcSupport.dt(r.promoValidTo()), r.stockReason(),
            JdbcSupport.ts(r.collectedAt()), JdbcSupport.ts(r.submittedAt()), r.submittedBy(),
            r.correctionReason(), r.judgement(), r.deviationRate(), r.referencePrice(), r.upliftRatio(),
            r.ruleId(), JdbcSupport.csvIds(r.attachmentIds()));
    }
    @Override public void setReportTicket(long reportId, long ticketId) {
        jdbc.update("UPDATE reports SET ticket_id=? WHERE id=?", ticketId, reportId);
    }
    @Override public void updateReportJudgement(long reportId, String judgement, BigDecimal deviationRate,
                                                BigDecimal referencePrice, BigDecimal upliftRatio, Long ruleId) {
        jdbc.update("UPDATE reports SET judgement=?,deviation_rate=?,reference_price=?,uplift_ratio=?,"
            + "rule_id=? WHERE id=?", judgement, deviationRate, referencePrice, upliftRatio, ruleId, reportId);
    }
    @Override public List<PriceReport> pendingBaseReports(long regionId, long skuId) {
        return jdbc.query(
            "SELECT r.* FROM reports r JOIN tasks t ON t.id=r.task_id "
                + "JOIN stores s ON s.id=t.store_id JOIN areas a ON a.id=s.area_id "
                + "WHERE r.judgement='PENDING_BASE' AND a.region_id=? AND t.sku_id=?",
            (rs, n) -> report(rs), regionId, skuId);
    }
    @Override public void insertJudgementLog(Long reportId, Long inspectionId, String oldJudgement,
                                             String newJudgement, String reason) {
        jdbc.update("INSERT INTO judgement_logs(report_id,inspection_id,old_judgement,new_judgement,"
            + "reason,created_at) VALUES(?,?,?,?,?,?)",
            reportId, inspectionId, oldJudgement, newJudgement, reason,
            JdbcSupport.ts(LocalDateTime.now()));
    }

    @Override public long insertFeedback(long taskId, long storeId, String actualSpec, String note,
                                         long createdBy) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO feedbacks(task_id,store_id,actual_spec,note,created_by,created_at) VALUES(?,?,?,?,?,?)",
            taskId, storeId, actualSpec, note, createdBy, JdbcSupport.ts(LocalDateTime.now()));
    }
    @Override public List<FeedbackProjection> feedbacksOfStores(Collection<Long> storeIds) {
        if (storeIds.isEmpty()) return List.of();
        return jdbc.query(
            "SELECT f.*,s.name AS store_name,k.name AS sku_name,k.spec,t.biz_date FROM feedbacks f "
                + "JOIN stores s ON s.id=f.store_id JOIN tasks t ON t.id=f.task_id "
                + "JOIN skus k ON k.id=t.sku_id WHERE f.store_id IN (" + JdbcSupport.inClause(storeIds)
                + ") ORDER BY f.created_at DESC",
            (rs, n) -> new FeedbackProjection(
                new Feedback(rs.getLong("id"), rs.getLong("task_id"), JdbcSupport.lng(rs, "store_id"),
                    rs.getString("actual_spec"), rs.getString("note"),
                    JdbcSupport.lng(rs, "created_by"), JdbcSupport.ldt(rs, "created_at")),
                rs.getString("store_name"), rs.getString("sku_name"), rs.getString("spec"),
                JdbcSupport.ld(rs, "biz_date")),
            storeIds.toArray());
    }

    @Override public TaskStats taskStats(Collection<Long> storeIds, LocalDate from, LocalDate to) {
        if (storeIds.isEmpty()) return new TaskStats(0, 0, 0);
        List<Object> args = new ArrayList<>(storeIds);
        args.add(JdbcSupport.dt(from));
        args.add(JdbcSupport.dt(to));
        return jdbc.queryForObject(
            "SELECT COUNT(*) AS total,"
                + "SUM(CASE WHEN on_time=TRUE THEN 1 ELSE 0 END) AS on_time_n,"
                + "SUM(CASE WHEN first_submitted_at IS NOT NULL THEN 1 ELSE 0 END) AS reported_n "
                + "FROM tasks WHERE store_id IN (" + JdbcSupport.inClause(storeIds)
                + ") AND biz_date BETWEEN ? AND ?",
            (rs, n) -> new TaskStats(rs.getLong("total"),
                rs.getObject("on_time_n") == null ? 0 : rs.getLong("on_time_n"),
                rs.getObject("reported_n") == null ? 0 : rs.getLong("reported_n")),
            args.toArray());
    }
    @Override public List<Long> taskIdsInRange(Collection<Long> storeIds, LocalDate from, LocalDate to) {
        if (storeIds.isEmpty()) return List.of();
        List<Object> args = new ArrayList<>(storeIds);
        args.add(JdbcSupport.dt(from));
        args.add(JdbcSupport.dt(to));
        return jdbc.queryForList("SELECT id FROM tasks WHERE store_id IN ("
            + JdbcSupport.inClause(storeIds) + ") AND biz_date BETWEEN ? AND ?", Long.class, args.toArray());
    }
}
