package cn.supervision.application.service;

import cn.supervision.application.command.TaskCommands;
import cn.supervision.application.dto.*;
import cn.supervision.application.observation.TrackBehavior;
import cn.supervision.application.port.in.TaskReportUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.*;
import cn.supervision.domain.policy.AccessPolicy;
import cn.supervision.domain.policy.Checks;
import cn.supervision.domain.policy.Labels;
import cn.supervision.domain.port.CatalogRepository;
import cn.supervision.domain.port.InspectionRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TaskRepository;
import cn.supervision.domain.service.rules.HighPriceRule;
import cn.supervision.domain.service.rules.PriceConsistencyRule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 报送任务、价格报送（R1）、巡检（R2）、档案反馈。 */
@Service
public class TaskReportService implements TaskReportUseCase {
    private final TaskRepository tasks;
    private final InspectionRepository inspections;
    private final CatalogRepository catalog;
    private final OrgRepository org;
    private final ScopeService scope;
    private final QueryService query;
    private final AttachmentGuard attachmentGuard;
    private final TicketCreationService ticketCreation;
    private final NotificationService notifications;
    private final HighPriceRule highPriceRule;
    private final PriceConsistencyRule consistencyRule;
    private final LocalTime reportDeadline;

    public TaskReportService(TaskRepository tasks, InspectionRepository inspections,
                             CatalogRepository catalog, OrgRepository org, ScopeService scope,
                             QueryService query, AttachmentGuard attachmentGuard,
                             TicketCreationService ticketCreation, NotificationService notifications,
                             HighPriceRule highPriceRule, PriceConsistencyRule consistencyRule,
                             @Value("${app.report-deadline:10:00}") String deadline) {
        this.tasks = tasks;
        this.inspections = inspections;
        this.catalog = catalog;
        this.org = org;
        this.scope = scope;
        this.query = query;
        this.attachmentGuard = attachmentGuard;
        this.ticketCreation = ticketCreation;
        this.notifications = notifications;
        this.highPriceRule = highPriceRule;
        this.consistencyRule = consistencyRule;
        this.reportDeadline = LocalTime.parse(deadline.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public PageView<TaskView> tasks(long actorId, LocalDate date, Long storeId, String status,
                                    String keyword, Integer page, Integer size) {
        Account u = scope.actor(actorId);
        return ViewMapper.page(query.taskViews(u, date, storeId, status, keyword), page, size);
    }

    @Override
    @Transactional
    @TrackBehavior(TrackBehavior.Event.TASK_GENERATE)
    public GenerateTasksResponse generateTasks(long actorId, TaskCommands.GenerateTasks command) {
        Account u = scope.actor(actorId);
        if (!u.isRegulator() && !u.isAdmin())
            throw BusinessException.forbidden("仅监管员或管理员可生成任务");
        LocalDate date = command.date() != null ? command.date() : LocalDate.now();
        List<Long> storeScope = u.isAdmin() ? null : scope.scopedStoreIds(u);
        int created = 0;
        for (TaskCandidate c : tasks.generationCandidates(date, storeScope)) {
            if (tasks.taskExists(date, c.storeId(), c.skuId())) continue;
            try {
                tasks.insertTask(date, c.storeId(), c.skuId(), date.atTime(reportDeadline),
                    c.spec(), c.unit());
                created++;
            } catch (DataIntegrityViolationException ignored) {
                // 并发生成时唯一键兜底，幂等只补缺项。
            }
        }
        long total = tasks.countTasks(date, scope.scopedStoreIds(u));
        return new GenerateTasksResponse(created, total, ViewMapper.fmtDate(date));
    }

    @Override
    @Transactional(readOnly = true)
    public TaskDetailView taskDetail(long actorId, long taskId) {
        Account u = scope.actor(actorId);
        TaskProjection task = tasks.taskProjection(taskId)
            .orElseThrow(() -> BusinessException.notFound("任务不存在"));
        scope.requireStore(u, task.task().storeId());
        List<ReportView> reports = tasks.reportsOfTask(taskId).stream().map(ViewMapper::report).toList();
        return ViewMapper.taskDetail(query.taskView(task), reports);
    }

    @Override
    @Transactional
    @TrackBehavior(TrackBehavior.Event.REPORT_SUBMIT)
    public ReportSubmitResponse submitReport(long actorId, TaskCommands.SubmitReport command) {
        Account u = scope.actor(actorId);
        AccessPolicy.requireBusinessWrite(u);
        if (!u.isStore()) throw BusinessException.forbidden("仅门店经办人可报送");
        Optional<PriceReport> existing = tasks.reportByRequestId(command.requestId());
        if (existing.isPresent()) {
            if (existing.get().taskId() != command.taskId())
                throw BusinessException.conflict("requestId 已被其他提交使用");
            TaskProjection t = tasks.taskProjection(command.taskId()).orElseThrow();
            scope.requireStore(u, t.task().storeId());
            return ViewMapper.reportSubmit(existing.get(), t.task().onTime());
        }
        TaskProjection task = tasks.taskProjection(command.taskId())
            .orElseThrow(() -> BusinessException.notFound("任务不存在"));
        long storeId = task.task().storeId();
        long skuId = task.task().skuId();
        scope.requireStore(u, storeId);
        String type = command.reportType() != null ? command.reportType() : "NORMAL";
        if (!List.of("NORMAL", "PROMO", "CONDITION_ONLY", "OUT_OF_STOCK").contains(type))
            throw BusinessException.bad("reportType 不合法");
        attachmentGuard.validate(command.attachmentIds());
        BigDecimal price = command.price();
        BigDecimal promo = command.promoPrice();
        if ("NORMAL".equals(type) || "PROMO".equals(type)) Checks.checkPrice(price, "报送价");
        if ("PROMO".equals(type) || "CONDITION_ONLY".equals(type)) {
            Checks.checkPrice(promo, "优惠价");
            if (command.promoCondition() == null)
                throw BusinessException.bad("优惠条件不能为空");
        }
        if ("OUT_OF_STOCK".equals(type)) {
            price = null;
            promo = null;
            if (command.stockReason() == null) throw BusinessException.bad("缺货原因不能为空");
        }
        if ("CONDITION_ONLY".equals(type)) price = null;
        LocalDateTime now = command.submittedAt() != null ? command.submittedAt() : LocalDateTime.now();
        LocalDateTime collected = command.collectedAt() != null ? command.collectedAt() : now;
        if (!collected.toLocalDate().equals(task.task().bizDate()))
            throw BusinessException.unprocessable("采集时间须在业务日内");
        if (collected.isAfter(LocalDateTime.now().plusMinutes(5)))
            throw BusinessException.unprocessable("采集时间不能晚于当前时间");
        int version = (int) tasks.countReports(command.taskId()) + 1;
        Long region = org.regionOfStore(storeId);
        String judgement;
        BigDecimal deviation = null, reference = null, uplift = null;
        Long ruleId = null;
        if ("OUT_OF_STOCK".equals(type)) {
            judgement = "SKIPPED";
        } else if ("CONDITION_ONLY".equals(type)) {
            judgement = "CONDITION_REVIEW";
        } else {
            PriceRule rule = region == null ? null
                : catalog.effectiveRule(region, skuId, collected).orElse(null);
            if (rule == null) {
                judgement = "PENDING_BASE";
            } else {
                HighPriceRule.Result result = highPriceRule.judge(price, rule.referencePrice(),
                    rule.upliftRatio());
                judgement = result.judgement();
                deviation = result.deviationRate();
                reference = Checks.money(rule.referencePrice());
                uplift = rule.upliftRatio().stripTrailingZeros();
                ruleId = rule.id();
            }
        }
        Boolean onTime = task.task().onTime();
        if (task.task().firstSubmittedAt() == null) {
            onTime = !now.isAfter(task.task().deadline());
            tasks.markFirstSubmitted(command.taskId(), now, onTime);
        }
        long reportId = tasks.insertReport(new PriceReport(0, command.taskId(), command.requestId(),
            version, type, Checks.money(price), Checks.money(promo), command.promoCondition(),
            command.promoValidTo(), command.stockReason(), collected, now, u.id(),
            command.correctionReason(), judgement, deviation, reference, uplift, ruleId, null,
            command.attachmentIds()));
        attachmentGuard.link(command.attachmentIds(), storeId, region);
        Long ticketId = null;
        Optional<Ticket> open = ticketCreation.openTicket("R1", command.taskId(), null);
        if ("R1_ALERT".equals(judgement)) {
            String summary = task.storeName() + " " + task.skuName() + " " + task.task().specSnapshot()
                + " 报送价 " + Checks.money(price) + " 元，参考价 " + reference
                + " 元，偏离 " + deviation + "%";
            ticketId = ticketCreation.createOrAppend("R1", storeId, skuId, command.taskId(), null,
                summary, deviation, null, u, "报送版本 v" + version + " 触发 R1，偏离率 " + deviation + "%");
        } else if (open.isPresent()) {
            ticketId = open.get().id();
            ticketCreation.appendJudgementFlow(ticketId, u,
                "报送版本 v" + version + " 判定 " + Labels.JUDGEMENT.get(judgement));
        }
        if (ticketId != null) tasks.setReportTicket(reportId, ticketId);
        PriceReport saved = tasks.reportById(reportId).orElseThrow();
        return ViewMapper.reportSubmit(saved, onTime);
    }

    @Override
    @Transactional
    public FeedbackResponse feedback(long actorId, long taskId, TaskCommands.Feedback command) {
        Account u = scope.actor(actorId);
        AccessPolicy.requireBusinessWrite(u);
        TaskProjection task = tasks.taskProjection(taskId)
            .orElseThrow(() -> BusinessException.notFound("任务不存在"));
        scope.requireStore(u, task.task().storeId());
        long fid = tasks.insertFeedback(taskId, task.task().storeId(), command.actualSpec(),
            command.note(), u.id());
        Long region = org.regionOfStore(task.task().storeId());
        if (region != null)
            notifications.notifyRegulators(region, "档案问题反馈",
                task.storeName() + " " + task.skuName() + " 实物规格：" + command.actualSpec(), null);
        return new FeedbackResponse(true, fid);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeedbackView> feedbacks(long actorId) {
        Account u = scope.actor(actorId);
        if (!u.isRegulator() && !u.isAdmin())
            throw BusinessException.forbidden("仅监管员可查看档案反馈");
        return tasks.feedbacksOfStores(scope.scopedStoreIds(u)).stream()
            .map(ViewMapper::feedback).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageView<InspectionView> inspections(long actorId, Long storeId, Integer page, Integer size) {
        Account u = scope.actor(actorId);
        List<Long> storeIds = scope.scopedStoreIds(u);
        if (storeId != null) {
            scope.requireStore(u, storeId);
            storeIds = List.of(storeId);
        }
        List<InspectionView> items = inspections.list(storeIds, u.isInspector() ? u.id() : null)
            .stream().map(query::inspectionView).toList();
        return ViewMapper.page(items, page, size);
    }

    @Override
    @Transactional
    @TrackBehavior(TrackBehavior.Event.INSPECTION_SUBMIT)
    public InspectionSubmitResponse submitInspection(long actorId, TaskCommands.SubmitInspection command) {
        Account u = scope.actor(actorId);
        AccessPolicy.requireBusinessWrite(u);
        if (!u.isInspector()) throw BusinessException.forbidden("仅巡检员可提交巡检");
        Optional<Inspection> existing = inspections.byRequestId(command.requestId());
        if (existing.isPresent()) {
            if (existing.get().inspectorId() == null || existing.get().inspectorId() != u.id())
                throw BusinessException.conflict("requestId 已被其他提交使用");
            return ViewMapper.inspectionSubmit(existing.get());
        }
        scope.requireStore(u, command.storeId());
        catalog.skuById(command.skuId()).orElseThrow(() -> BusinessException.notFound("商品不存在"));
        Checks.checkPrice(command.shelfPrice(), "标价");
        if (command.receiptPrice() != null) Checks.checkPrice(command.receiptPrice(), "结算价");
        attachmentGuard.validate(command.attachmentIds());
        String cond = command.conditionType() != null ? command.conditionType() : "NORMAL";
        if (!List.of("NORMAL", "MEMBER", "OTHER").contains(cond))
            throw BusinessException.bad("conditionType 不合法");
        boolean uncertain = Boolean.TRUE.equals(command.conditionUncertain());
        LocalDateTime checked = command.checkedAt() != null ? command.checkedAt() : LocalDateTime.now();
        PriceConsistencyRule.Result result = consistencyRule.judge(command.shelfPrice(),
            command.receiptPrice(), uncertain);
        long id = inspections.insert(new Inspection(0, command.requestId(), command.storeId(),
            command.skuId(), u.id(), checked, Checks.money(command.shelfPrice()), cond,
            command.conditionNote(), uncertain, Checks.money(command.receiptPrice()),
            command.receiptQty(), command.receiptAt(), result.judgement(), result.diffAmount(),
            result.direction(), null, command.attachmentIds(), 0));
        attachmentGuard.link(command.attachmentIds(), command.storeId(),
            org.regionOfStore(command.storeId()));
        if ("R2_ALERT".equals(result.judgement())) {
            long tid = createR2Ticket(u, command.storeId(), command.skuId(), id,
                command.shelfPrice(), command.receiptPrice(), result, "巡检触发 R2，差额 "
                    + result.diffAmount() + " 元");
            inspections.setTicket(id, tid);
        }
        return ViewMapper.inspectionSubmit(inspections.byId(id).orElseThrow());
    }

    @Override
    @Transactional
    @TrackBehavior(TrackBehavior.Event.INSPECTION_SUPPLEMENT)
    public InspectionSubmitResponse supplementInspection(long actorId, long inspectionId,
                                                         TaskCommands.SupplementInspection command) {
        Account u = scope.actor(actorId);
        AccessPolicy.requireBusinessWrite(u);
        Inspection r = inspections.byId(inspectionId)
            .orElseThrow(() -> BusinessException.notFound("巡检记录不存在"));
        if (!u.isInspector() || r.inspectorId() == null || r.inspectorId() != u.id())
            throw BusinessException.forbidden("只能补充本人巡检记录");
        attachmentGuard.validate(command.attachmentIds());
        BigDecimal receipt = command.receiptPrice() != null ? command.receiptPrice() : r.receiptPrice();
        if (receipt != null) Checks.checkPrice(receipt, "结算价");
        boolean uncertain = command.conditionUncertainPresent()
            ? Boolean.TRUE.equals(command.conditionUncertain()) : r.conditionUncertain();
        List<Long> merged = new ArrayList<>(r.attachmentIds());
        for (Long a : command.attachmentIds()) if (!merged.contains(a)) merged.add(a);
        if (merged.size() > 3) throw BusinessException.bad("附件最多 3 张");
        PriceConsistencyRule.Result result = consistencyRule.judge(r.shelfPrice(), receipt, uncertain);
        int expected = command.expectedVersion() != null ? command.expectedVersion() : r.version();
        int rows = inspections.updateSupplement(inspectionId, Checks.money(receipt),
            command.receiptQty() != null ? command.receiptQty() : r.receiptQty(),
            command.receiptAt() != null ? command.receiptAt() : r.receiptAt(), uncertain,
            result.judgement(), result.diffAmount(), result.direction(), merged, expected);
        if (rows == 0) throw BusinessException.conflict("巡检记录已被更新，请刷新后重试");
        attachmentGuard.link(command.attachmentIds(), r.storeId(), org.regionOfStore(r.storeId()));
        tasks.insertJudgementLog(null, inspectionId, r.judgement(), result.judgement(), "补证重判");
        if ("R2_ALERT".equals(result.judgement())) {
            long tid = createR2Ticket(u, r.storeId(), r.skuId(), inspectionId, r.shelfPrice(),
                receipt, result, "补证重判触发 R2，差额 " + result.diffAmount() + " 元");
            inspections.setTicket(inspectionId, tid);
        } else {
            ticketCreation.openTicket("R2", null, inspectionId).ifPresent(open ->
                ticketCreation.appendJudgementFlow(open.id(), u,
                    "补证重判：" + Labels.JUDGEMENT.get(result.judgement())));
        }
        return ViewMapper.inspectionSubmit(inspections.byId(inspectionId).orElseThrow());
    }

    private long createR2Ticket(Account u, long storeId, long skuId, long inspectionId,
                                BigDecimal shelf, BigDecimal receipt,
                                PriceConsistencyRule.Result result, String flowOpinion) {
        String storeName = org.storeById(storeId).map(Store::name).orElse("");
        Sku sku = catalog.skuById(skuId).orElseThrow();
        String summary = storeName + " " + sku.name() + " " + sku.spec() + " 标价 "
            + Checks.money(shelf) + " 元，结算价 " + Checks.money(receipt) + " 元，差额 "
            + result.diffAmount() + " 元（" + ("HIGH".equals(result.direction()) ? "高收" : "低收") + "）";
        return ticketCreation.createOrAppend("R2", storeId, skuId, null, inspectionId, summary,
            null, result.diffAmount(), u, flowOpinion);
    }
}
