package cn.supervision.application.service;

import cn.supervision.application.command.CatalogCommands;
import cn.supervision.application.dto.RuleView;
import cn.supervision.application.dto.SkuView;
import cn.supervision.application.dto.StopSupervisionResponse;
import cn.supervision.application.dto.SupervisionView;
import cn.supervision.application.observation.TrackBehavior;
import cn.supervision.application.port.in.CatalogUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.PriceReport;
import cn.supervision.domain.model.PriceRule;
import cn.supervision.domain.model.Sku;
import cn.supervision.domain.model.SupervisionEntry;
import cn.supervision.domain.model.TaskProjection;
import cn.supervision.domain.policy.AccessPolicy;
import cn.supervision.domain.policy.Checks;
import cn.supervision.domain.port.CatalogRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TaskRepository;
import cn.supervision.domain.service.rules.HighPriceRule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 商品档案、监管清单、参考价发布（含待补基准重算）。 */
@Service
public class CatalogService implements CatalogUseCase {
    private final CatalogRepository catalog;
    private final TaskRepository tasks;
    private final OrgRepository org;
    private final ScopeService scope;
    private final AttachmentGuard attachmentGuard;
    private final TicketCreationService ticketCreation;
    private final HighPriceRule highPriceRule;

    public CatalogService(CatalogRepository catalog, TaskRepository tasks, OrgRepository org,
                          ScopeService scope, AttachmentGuard attachmentGuard,
                          TicketCreationService ticketCreation, HighPriceRule highPriceRule) {
        this.catalog = catalog;
        this.tasks = tasks;
        this.org = org;
        this.scope = scope;
        this.attachmentGuard = attachmentGuard;
        this.ticketCreation = ticketCreation;
        this.highPriceRule = highPriceRule;
    }

    private Account requireRegulator(long actorId) {
        Account u = scope.actor(actorId);
        AccessPolicy.requireRegulator(u, "仅片区监管员可维护档案与规则");
        return u;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SkuView> skus(long actorId, String keyword) {
        scope.actor(actorId);
        return catalog.skus(keyword).stream().map(ViewMapper::sku).toList();
    }

    @Override
    @Transactional
    public SkuView createSku(long actorId, CatalogCommands.CreateSku command) {
        requireRegulator(actorId);
        if (catalog.skuByCode(command.code()).isPresent())
            throw BusinessException.conflict("商品编码已存在");
        if (command.barcode() != null && catalog.skuByBarcode(command.barcode(), null).isPresent())
            throw BusinessException.conflict("条码已存在");
        long id = catalog.insertSku(command.code(), command.name(), command.brand(), command.spec(),
            command.packQty() != null ? command.packQty() : 1, command.unit(), command.category(),
            command.barcode(), command.status() != null ? command.status() : "ACTIVE");
        return ViewMapper.sku(catalog.skuById(id).orElseThrow());
    }

    @Override
    @Transactional
    public SkuView updateSku(long actorId, long skuId, CatalogCommands.UpdateSku command) {
        requireRegulator(actorId);
        Sku s = catalog.skuById(skuId).orElseThrow(() -> BusinessException.notFound("商品不存在"));
        String barcode = command.barcodePresent() ? command.barcode() : s.barcode();
        if (barcode != null && catalog.skuByBarcode(barcode, skuId).isPresent())
            throw BusinessException.conflict("条码已存在");
        String spec = command.spec() != null ? command.spec() : s.spec();
        String unit = command.unit() != null ? command.unit() : s.unit();
        boolean specChanged = !Objects.equals(spec, s.spec()) || !Objects.equals(unit, s.unit());
        if (specChanged && catalog.countSkuBusinessRefs(skuId) > 0)
            throw BusinessException.unprocessable("已有业务记录，规格与计价单位不可原地改写，请另建 SKU");
        int expected = command.expectedVersion() != null ? command.expectedVersion() : s.version();
        int rows = catalog.updateSku(skuId, command.name() != null ? command.name() : s.name(),
            command.brandPresent() ? command.brand() : s.brand(), spec,
            command.packQty() != null ? command.packQty() : s.packQty(), unit,
            command.categoryPresent() ? command.category() : s.category(), barcode,
            command.status() != null ? command.status() : s.status(), expected);
        if (rows == 0) throw BusinessException.conflict("商品已被更新，请刷新后重试");
        return ViewMapper.sku(catalog.skuById(skuId).orElseThrow());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupervisionView> supervisionList(long actorId, Long storeId) {
        Account u = scope.actor(actorId);
        List<Long> storeIds = scope.scopedStoreIds(u);
        if (storeId != null) {
            scope.requireStore(u, storeId);
            storeIds = List.of(storeId);
        }
        return catalog.supervisionOfStores(storeIds).stream().map(ViewMapper::supervision).toList();
    }

    @Override
    @Transactional
    public SupervisionView createSupervision(long actorId, CatalogCommands.CreateSupervision command) {
        Account u = requireRegulator(actorId);
        scope.requireStore(u, command.storeId());
        catalog.skuById(command.skuId()).orElseThrow(() -> BusinessException.notFound("商品不存在"));
        LocalDate from = command.validFrom() != null ? command.validFrom() : LocalDate.now();
        LocalDate to = command.validTo();
        if (to != null && to.isBefore(from))
            throw BusinessException.unprocessable("结束日期不能早于开始日期");
        for (SupervisionEntry r : catalog.supervisionOfStoreSku(command.storeId(), command.skuId())) {
            boolean overlap = (r.validTo() == null || !r.validTo().isBefore(from))
                && (to == null || !to.isBefore(r.validFrom()));
            if (overlap) throw BusinessException.conflict("同一门店同一商品的清单有效期重叠");
        }
        long id = catalog.insertSupervision(command.storeId(), command.skuId(), from, to);
        return new SupervisionView(id, command.storeId(), null, command.skuId(), null, null, null,
            null, ViewMapper.fmtDate(from), ViewMapper.fmtDate(to), null, 0);
    }

    @Override
    @Transactional
    public StopSupervisionResponse stopSupervision(long actorId, long id,
                                                   CatalogCommands.StopSupervision command) {
        Account u = requireRegulator(actorId);
        SupervisionEntry r = catalog.supervisionById(id)
            .orElseThrow(() -> BusinessException.notFound("清单记录不存在"));
        scope.requireStore(u, r.storeId());
        LocalDate stop = command.stopDate() != null ? command.stopDate() : LocalDate.now();
        // 次日生效：validTo=stopDate，当日任务不变。
        int expected = command.expectedVersion() != null ? command.expectedVersion() : r.version();
        if (catalog.stopSupervision(id, stop, expected) == 0)
            throw BusinessException.conflict("清单已被更新，请刷新后重试");
        return new StopSupervisionResponse(true, id, ViewMapper.fmtDate(stop));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RuleView> rules(long actorId, Long regionId, Long skuId) {
        Account u = scope.actor(actorId);
        List<Long> regionIds;
        if (regionId != null) {
            scope.requireRegion(u, regionId);
            regionIds = List.of(regionId);
        } else if (u.isRegulator()) {
            regionIds = u.regionId() == null ? List.of() : List.of(u.regionId());
        } else if (u.isStore() && u.storeId() != null) {
            Long region = org.regionOfStore(u.storeId());
            regionIds = region == null ? List.of() : List.of(region);
        } else if (u.isInspector()) {
            Set<Long> regs = new HashSet<>();
            for (Long s : u.storeIds()) {
                Long r = org.regionOfStore(s);
                if (r != null) regs.add(r);
            }
            regionIds = List.copyOf(regs);
        } else {
            regionIds = null;
        }
        return catalog.rules(regionIds, skuId).stream().map(p -> ViewMapper.rule(p, null)).toList();
    }

    @Override
    @Transactional
    @TrackBehavior(TrackBehavior.Event.RULE_PUBLISH)
    public RuleView publishRule(long actorId, CatalogCommands.PublishRule command) {
        Account u = requireRegulator(actorId);
        scope.requireRegion(u, command.regionId());
        catalog.skuById(command.skuId()).orElseThrow(() -> BusinessException.notFound("商品不存在"));
        BigDecimal price = command.referencePrice();
        BigDecimal uplift = command.upliftRatio();
        if (price == null || price.signum() <= 0)
            throw BusinessException.unprocessable("参考价必须为正");
        if (uplift == null) uplift = BigDecimal.ZERO;
        if (uplift.signum() < 0) throw BusinessException.unprocessable("上浮比例不得为负");
        // 兼容前端传百分数（20 表示 20%）：大于 1 视为百分数归一为小数。
        if (uplift.compareTo(BigDecimal.ONE) > 0) uplift = uplift.movePointLeft(2);
        attachmentGuard.validate(command.attachmentIds());
        LocalDateTime from = command.validFrom() != null ? command.validFrom() : LocalDateTime.now();
        LocalDateTime to = command.validTo();
        if (to != null && !to.isAfter(from))
            throw BusinessException.unprocessable("结束时间须晚于开始时间");
        for (PriceRule r : catalog.publishedRules(command.regionId(), command.skuId())) {
            boolean overlap = (r.validTo() == null || r.validTo().isAfter(from))
                && (to == null || to.isAfter(r.validFrom()));
            if (overlap) throw BusinessException.conflict("同片区同商品参考价有效期重叠");
        }
        long id = catalog.insertRule(new PriceRule(0, command.regionId(), command.skuId(),
            Checks.money(price), uplift, command.source(), command.sampledOn(), from, to,
            "PUBLISHED", u.id(), command.attachmentIds(), LocalDateTime.now(), 0));
        attachmentGuard.link(command.attachmentIds(), null, command.regionId());
        int recalculated = recalcPendingBase(command.regionId(), command.skuId());
        return ViewMapper.rule(catalog.ruleProjectionById(id).orElseThrow(), recalculated);
    }

    /** 参考价发布后，对该片区同 SKU 待补基准的最新报送重算判定。 */
    private int recalcPendingBase(long regionId, long skuId) {
        int done = 0;
        for (PriceReport r : tasks.pendingBaseReports(regionId, skuId)) {
            PriceReport latest = tasks.latestReport(r.taskId()).orElse(null);
            if (latest == null || latest.id() != r.id()) continue;
            PriceRule rule = catalog.effectiveRule(regionId, skuId, r.collectedAt()).orElse(null);
            if (rule == null) continue;
            HighPriceRule.Result result = highPriceRule.judge(r.price(), rule.referencePrice(),
                rule.upliftRatio());
            tasks.updateReportJudgement(r.id(), result.judgement(), result.deviationRate(),
                Checks.money(rule.referencePrice()), rule.upliftRatio().stripTrailingZeros(), rule.id());
            tasks.insertJudgementLog(r.id(), null, "PENDING_BASE", result.judgement(), "参考价发布后重算");
            if ("R1_ALERT".equals(result.judgement())) {
                TaskProjection task = tasks.taskProjection(r.taskId()).orElseThrow();
                String summary = task.storeName() + " " + task.skuName() + " "
                    + task.task().specSnapshot() + " 报送价 " + Checks.money(r.price())
                    + " 元，参考价 " + Checks.money(rule.referencePrice())
                    + " 元，偏离 " + result.deviationRate() + "%";
                long tid = ticketCreation.createOrAppend("R1", task.task().storeId(), skuId,
                    r.taskId(), null, summary, result.deviationRate(), null, null,
                    "补基准重算触发 R1，偏离率 " + result.deviationRate() + "%");
                tasks.setReportTicket(r.id(), tid);
            }
            done++;
        }
        return done;
    }
}
