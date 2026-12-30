package cn.supervision.application.service;

import cn.supervision.application.dto.*;
import cn.supervision.application.port.in.AnalyticsUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.*;
import cn.supervision.domain.policy.Checks;
import cn.supervision.domain.policy.Labels;
import cn.supervision.domain.port.CatalogRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TaskRepository;
import cn.supervision.domain.port.TicketRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 工作台、同品台账、趋势、统计与 CSV 导出（范围口径与查询一致）。 */
@Service
public class AnalyticsService implements AnalyticsUseCase {
    private final TaskRepository tasks;
    private final TicketRepository tickets;
    private final CatalogRepository catalog;
    private final OrgRepository org;
    private final ScopeService scope;
    private final QueryService query;

    public AnalyticsService(TaskRepository tasks, TicketRepository tickets, CatalogRepository catalog,
                            OrgRepository org, ScopeService scope, QueryService query) {
        this.tasks = tasks;
        this.tickets = tickets;
        this.catalog = catalog;
        this.org = org;
        this.scope = scope;
        this.query = query;
    }

    @Override
    @Transactional
    public WorkbenchView workbench(long actorId, LocalDate date, Long regionId, String direction) {
        Account u = scope.actor(actorId);
        LocalDate d = date != null ? date : LocalDate.now();
        List<TaskView> taskViews = query.taskViews(u, d, null, null, null);
        if (regionId != null) {
            scope.requireRegion(u, regionId);
            taskViews = taskViews.stream().filter(t -> t.regionId() == regionId).toList();
        }
        if (direction != null && !direction.isBlank())
            taskViews = taskViews.stream().filter(t -> direction.equals(t.direction())).toList();
        List<TaskView> missing = taskViews.stream().filter(t -> "MISSING".equals(t.status())).toList();
        List<TaskView> pendingBase = taskViews.stream()
            .filter(t -> "PENDING_BASE".equals(t.judgement())).toList();
        long reported = taskViews.stream().filter(t -> t.firstSubmittedAt() != null).count();
        List<TicketView> ticketViews = query.ticketViews(u, null, null, null, null);
        if (regionId != null)
            ticketViews = ticketViews.stream()
                .filter(t -> Objects.equals(org.regionOfStore(t.storeId()), regionId)).toList();
        List<TicketView> pendingCheck = ticketViews.stream()
            .filter(t -> "PENDING_CHECK".equals(t.status())).toList();
        List<TicketView> overdue = ticketViews.stream().filter(TicketView::overdue).toList();
        WorkbenchView.Counts counts = new WorkbenchView.Counts(missing.size(), pendingBase.size(),
            pendingCheck.size(), overdue.size(),
            ticketViews.stream().filter(t -> "PENDING_RECTIFY".equals(t.status())).count(),
            ticketViews.stream().filter(t -> "PENDING_REVIEW".equals(t.status())).count(),
            taskViews.size(), reported);
        return new WorkbenchView(ViewMapper.fmtDate(d), counts,
            missing.stream().limit(20).toList(), pendingBase.stream().limit(20).toList(),
            pendingCheck.stream().limit(20).toList(), overdue.stream().limit(20).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerView ledger(long actorId, long skuId, LocalDate date) {
        Account u = scope.actor(actorId);
        LocalDate d = date != null ? date : LocalDate.now();
        Sku sku = catalog.skuById(skuId).orElseThrow(() -> BusinessException.notFound("商品不存在"));
        List<LedgerView.Row> rows = new ArrayList<>();
        List<BigDecimal> prices = new ArrayList<>();
        for (Long storeId : scope.scopedStoreIds(u)) {
            Store store = org.storeById(storeId).orElseThrow();
            String areaName = org.areaById(store.areaId()).map(Area::name).orElse(null);
            PriceTask task = tasks.taskByStoreSkuDate(storeId, skuId, d).orElse(null);
            BigDecimal price = null, deviation = null, reference = null;
            String statusLabel;
            String reason = null;
            if (task == null) {
                statusLabel = "无任务";
                reason = "当日未纳入监管清单";
            } else {
                PriceReport latest = tasks.latestReport(task.id()).orElse(null);
                if (latest == null) {
                    statusLabel = "未报送";
                    reason = "尚未报送";
                } else {
                    price = Checks.money(latest.price());
                    deviation = Checks.money(latest.deviationRate());
                    reference = Checks.money(latest.referencePrice());
                    switch (latest.reportType()) {
                        case "OUT_OF_STOCK" -> {
                            statusLabel = "缺货";
                            reason = latest.stockReason();
                            price = null;
                        }
                        case "CONDITION_ONLY" -> {
                            statusLabel = "仅条件价";
                            reason = latest.promoCondition();
                            price = null;
                        }
                        default -> {
                            statusLabel = Labels.JUDGEMENT.getOrDefault(latest.judgement(), "已报送");
                            if ("PENDING_BASE".equals(latest.judgement())) reason = "暂无有效参考价";
                        }
                    }
                    if (price != null) prices.add(price);
                }
            }
            rows.add(new LedgerView.Row(storeId, store.name(), areaName, store.direction(),
                Labels.DIRECTION.getOrDefault(store.direction(), ""), price, deviation, reference,
                statusLabel, reason));
        }
        BigDecimal diff = null;
        if (prices.size() >= 2)
            diff = Checks.money(prices.stream().max(BigDecimal::compareTo).orElseThrow()
                .subtract(prices.stream().min(BigDecimal::compareTo).orElseThrow()));
        return new LedgerView(ViewMapper.sku(sku), ViewMapper.fmtDate(d), rows, diff,
            prices.size() >= 2);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrendPoint> trend(long actorId, long skuId, long storeId, Integer days) {
        Account u = scope.actor(actorId);
        scope.requireStore(u, storeId);
        int n = days == null ? 14 : Math.max(1, Math.min(days, 90));
        List<TrendPoint> out = new ArrayList<>();
        for (int i = n - 1; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            BigDecimal price = null;
            PriceTask task = tasks.taskByStoreSkuDate(storeId, skuId, d).orElse(null);
            if (task != null) {
                PriceReport latest = tasks.latestReport(task.id()).orElse(null);
                if (latest != null) price = Checks.money(latest.price());
            }
            out.add(new TrendPoint(ViewMapper.fmtDate(d), price));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public StatisticsView statistics(long actorId, LocalDate from, LocalDate to) {
        Account u = scope.actor(actorId);
        LocalDate t = to != null ? to : LocalDate.now();
        LocalDate f = from != null ? from : t.minusDays(6);
        if (f.isAfter(t)) throw BusinessException.bad("开始日期不能晚于结束日期");
        List<Long> storeIds = scope.scopedStoreIds(u);
        TaskRepository.TaskStats taskStats = tasks.taskStats(storeIds, f, t);
        long comparable = 0, alerts = 0;
        for (Long taskId : tasks.taskIdsInRange(storeIds, f, t)) {
            PriceReport latest = tasks.latestReport(taskId).orElse(null);
            if (latest == null) continue;
            String j = latest.judgement();
            if ("NORMAL".equals(j) || "R1_ALERT".equals(j)) {
                comparable++;
                if ("R1_ALERT".equals(j)) alerts++;
            }
        }
        TicketRepository.TicketStats ticketStats = tickets.stats(storeIds, f, t);
        List<StatisticsView.Metric> metrics = List.of(
            metric("onTimeRate", "按时报送率", taskStats.onTime(), taskStats.total()),
            metric("currentRate", "当前报送率", taskStats.reported(), taskStats.total()),
            metric("alertRate", "偏高预警率", alerts, comparable),
            metric("closeRate", "整改办结率", ticketStats.closed(), ticketStats.dispatched()));
        return new StatisticsView(ViewMapper.fmtDate(f), ViewMapper.fmtDate(t), metrics);
    }

    private StatisticsView.Metric metric(String key, String label, long num, long den) {
        if (den == 0) return new StatisticsView.Metric(key, label, num, den, null, "暂无样本");
        String v = BigDecimal.valueOf(num).multiply(new BigDecimal("100"))
            .divide(BigDecimal.valueOf(den), 2, RoundingMode.HALF_UP).toPlainString() + "%";
        return new StatisticsView.Metric(key, label, num, den, v, v);
    }

    private static String esc(Object o) {
        if (o == null) return "";
        String s = o.toString();
        return s.contains(",") || s.contains("\"") || s.contains("\n")
            ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }

    private static String line(Object... cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(esc(cells[i]));
        }
        return sb.append('\n').toString();
    }

    @Override
    @Transactional(readOnly = true)
    public CsvExport exportTasks(long actorId, LocalDate date) {
        Account u = scope.actor(actorId);
        LocalDate d = date != null ? date : LocalDate.now();
        StringBuilder sb = new StringBuilder(line("业务日", "门店", "服务区", "方向", "商品编码",
            "商品", "规格", "单位", "截止时间", "状态", "首次提交", "按时", "最新价格", "判定",
            "偏离率%", "工单ID"));
        for (TaskView t : query.taskViews(u, d, null, null, null)) {
            sb.append(line(t.bizDate(), t.storeName(), t.areaName(), t.directionLabel(), t.skuCode(),
                t.skuName(), t.spec(), t.unit(), t.deadline(), t.statusLabel(), t.firstSubmittedAt(),
                t.onTime(), t.lastPrice(), t.judgementLabel(), t.deviationRate(), t.ticketId()));
        }
        return new CsvExport("tasks-" + d + ".csv", sb.toString());
    }

    @Override
    @Transactional(readOnly = true)
    public CsvExport exportLedger(long actorId, long skuId, LocalDate date) {
        LedgerView data = ledger(actorId, skuId, date);
        StringBuilder sb = new StringBuilder(line("日期", "商品", "规格", "单位", "门店", "方向",
            "价格", "偏离率%", "参考价", "状态", "原因"));
        for (LedgerView.Row r : data.rows()) {
            sb.append(line(data.date(), data.sku().name(), data.sku().spec(), data.sku().unit(),
                r.storeName(), r.directionLabel(), r.price(), r.deviationRate(), r.referencePrice(),
                r.statusLabel(), r.reason()));
        }
        sb.append(line("价差", data.priceDiff(), "样本充足", data.sampleEnough()));
        return new CsvExport("ledger-" + skuId + "-" + data.date() + ".csv", sb.toString());
    }

    @Override
    @Transactional(readOnly = true)
    public CsvExport exportStatistics(long actorId, LocalDate from, LocalDate to) {
        StatisticsView data = statistics(actorId, from, to);
        StringBuilder sb = new StringBuilder(line("开始日期", "结束日期", "指标", "分子", "分母", "比例"));
        for (StatisticsView.Metric m : data.metrics()) {
            sb.append(line(data.from(), data.to(), m.label(), m.numerator(), m.denominator(),
                m.display()));
        }
        return new CsvExport("statistics.csv", sb.toString());
    }
}
