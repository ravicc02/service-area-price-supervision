package cn.supervision.application.service;

import cn.supervision.application.dto.*;
import cn.supervision.domain.model.*;
import cn.supervision.domain.policy.Checks;
import cn.supervision.domain.policy.Labels;
import cn.supervision.domain.policy.TaskStatusPolicy;
import cn.supervision.domain.policy.TicketPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 领域模型 -> 接口 DTO（金额两位小数、时间 ISO 本地字符串、枚举带中文标签）。 */
final class ViewMapper {
    private ViewMapper() {}
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    static String fmt(LocalDateTime t) { return t == null ? null : t.format(DT); }
    static String fmtDate(LocalDate d) { return d == null ? null : d.toString(); }
    static BigDecimal ratio(BigDecimal v) { return v == null ? null : v.stripTrailingZeros(); }

    static UserView user(Account u, String regionName, String storeName, Boolean enabled) {
        return new UserView(u.id(), u.username(), u.displayName(), u.role(), u.regionId(), regionName,
            u.storeId(), storeName, u.storeIds(), u.mustChangePassword(), enabled);
    }

    static OrgViews.StoreView store(Store s) {
        return new OrgViews.StoreView(s.id(), s.code(), s.name(), s.direction(),
            Labels.DIRECTION.getOrDefault(s.direction(), ""), s.manager(), s.status(), s.areaId(),
            s.version());
    }

    static SkuView sku(Sku s) {
        return new SkuView(s.id(), s.code(), s.name(), s.brand(), s.spec(), s.packQty(), s.unit(),
            s.category(), s.barcode(), s.status(), s.version());
    }

    static SupervisionView supervision(SupervisionProjection p) {
        SupervisionEntry e = p.entry();
        return new SupervisionView(e.id(), e.storeId(), p.storeName(), e.skuId(), p.skuCode(),
            p.skuName(), p.spec(), p.unit(), fmtDate(e.validFrom()), fmtDate(e.validTo()),
            e.status(), e.version());
    }

    static RuleView rule(RuleProjection p, Integer recalculated) {
        PriceRule r = p.rule();
        return new RuleView(r.id(), r.regionId(), p.regionName(), r.skuId(), p.skuCode(), p.skuName(),
            p.spec(), p.unit(), Checks.money(r.referencePrice()), ratio(r.upliftRatio()), r.source(),
            fmtDate(r.sampledOn()), fmt(r.validFrom()), fmt(r.validTo()), r.status(),
            r.attachmentIds(), r.version(), recalculated);
    }

    static TaskView task(TaskProjection p, PriceReport latest, LocalDateTime now) {
        PriceTask t = p.task();
        String status = TaskStatusPolicy.status(t, latest, now);
        BigDecimal lastPrice = latest == null ? null
            : Checks.money(latest.price() != null ? latest.price() : latest.promoPrice());
        String judgement = latest == null ? null : latest.judgement();
        return new TaskView(t.id(), fmtDate(t.bizDate()), t.storeId(), p.storeName(), p.areaName(),
            p.regionId(), p.direction(), Labels.DIRECTION.getOrDefault(p.direction(), ""), t.skuId(),
            p.skuCode(), p.skuName(), p.brand(),
            t.specSnapshot() != null ? t.specSnapshot() : p.spec(),
            t.unitSnapshot() != null ? t.unitSnapshot() : p.unit(), p.barcode(), fmt(t.deadline()),
            status, Labels.TASK_STATUS.get(status), fmt(t.firstSubmittedAt()), t.onTime(), lastPrice,
            latest == null ? null : latest.id(), judgement,
            judgement == null ? null : Labels.JUDGEMENT.get(judgement),
            latest == null ? null : Checks.money(latest.deviationRate()),
            latest == null ? null : latest.ticketId());
    }

    static TaskDetailView taskDetail(TaskView v, List<ReportView> reports) {
        return new TaskDetailView(v.id(), v.bizDate(), v.storeId(), v.storeName(), v.areaName(),
            v.regionId(), v.direction(), v.directionLabel(), v.skuId(), v.skuCode(), v.skuName(),
            v.brand(), v.spec(), v.unit(), v.barcode(), v.deadline(), v.status(), v.statusLabel(),
            v.firstSubmittedAt(), v.onTime(), v.lastPrice(), v.reportId(), v.judgement(),
            v.judgementLabel(), v.deviationRate(), v.ticketId(), reports);
    }

    static ReportView report(PriceReport r) {
        return new ReportView(r.id(), r.id(), r.taskId(), r.version(), r.reportType(),
            Checks.money(r.price()), Checks.money(r.promoPrice()), r.promoCondition(),
            fmtDate(r.promoValidTo()), r.stockReason(), fmt(r.collectedAt()), fmt(r.submittedAt()),
            r.submittedBy(), r.correctionReason(), r.judgement(),
            r.judgement() == null ? null : Labels.JUDGEMENT.get(r.judgement()),
            Checks.money(r.deviationRate()), Checks.money(r.referencePrice()), ratio(r.upliftRatio()),
            r.ticketId(), r.attachmentIds());
    }

    static ReportSubmitResponse reportSubmit(PriceReport r, Boolean onTime) {
        String message = switch (r.judgement() == null ? "" : r.judgement()) {
            case "R1_ALERT" -> "报送价偏高，已生成待核查工单";
            case "PENDING_BASE" -> "已报送，暂无有效参考价，待补基准";
            case "CONDITION_REVIEW" -> "已报送，仅条件价转人工核对";
            case "SKIPPED" -> "缺货申报已记录";
            default -> "报送成功，价格正常";
        };
        return new ReportSubmitResponse(r.id(), r.taskId(), r.version(), fmt(r.submittedAt()), onTime,
            r.judgement(), Labels.JUDGEMENT.get(r.judgement()), Checks.money(r.deviationRate()),
            Checks.money(r.referencePrice()), ratio(r.upliftRatio()), r.ticketId(), message);
    }

    static InspectionView inspection(Inspection i, String storeName, Sku sku) {
        return new InspectionView(i.id(), i.id(), i.storeId(), storeName, i.skuId(),
            sku == null ? null : sku.code(), sku == null ? null : sku.name(),
            sku == null ? null : sku.spec(), sku == null ? null : sku.unit(), i.inspectorId(),
            fmt(i.checkedAt()), Checks.money(i.shelfPrice()), i.conditionType(), i.conditionNote(),
            i.conditionUncertain(), Checks.money(i.receiptPrice()), i.receiptQty(), fmt(i.receiptAt()),
            i.judgement(), Labels.JUDGEMENT.get(i.judgement()), Checks.money(i.diffAmount()),
            i.direction(), i.ticketId(), i.attachmentIds(), i.version());
    }

    static InspectionSubmitResponse inspectionSubmit(Inspection i) {
        return new InspectionSubmitResponse(i.id(), i.judgement(), Labels.JUDGEMENT.get(i.judgement()),
            Checks.money(i.diffAmount()), i.direction(), i.ticketId());
    }

    static TicketView ticket(TicketProjection p, LocalDateTime now) {
        Ticket t = p.ticket();
        boolean overdue = TicketPolicy.isOverdue(t.status(), t.dueAt(), now);
        return new TicketView(t.id(), t.ruleType(), t.status(), Labels.TICKET_STATUS.get(t.status()),
            t.storeId(), p.storeName(), t.skuId(), p.skuCode(), p.skuName(), p.spec(), p.unit(),
            t.summary(), Checks.money(t.deviationRate()), Checks.money(t.diffAmount()),
            fmt(t.createdAt()), fmt(t.dueAt()), overdue, t.everOverdue() || overdue,
            t.assigneeId(), t.assigneeName(), t.taskId(), t.inspectionId(), t.version());
    }

    static NotificationView notification(Notification n) {
        return new NotificationView(n.id(), n.title(), n.content(), n.ticketId(), n.read(),
            fmt(n.createdAt()));
    }

    static FeedbackView feedback(FeedbackProjection p) {
        Feedback fb = p.feedback();
        return new FeedbackView(fb.id(), fb.taskId(), fb.storeId(), p.storeName(), p.skuName(),
            p.spec(), fmtDate(p.bizDate()), fb.actualSpec(), fb.note(), fmt(fb.createdAt()));
    }

    static <T> PageView<T> page(List<T> all, Integer page, Integer size) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 20 : Math.min(size, 200);
        int from = Math.min((p - 1) * s, all.size());
        int to = Math.min(from + s, all.size());
        return new PageView<>(List.copyOf(all.subList(from, to)), all.size());
    }
}
