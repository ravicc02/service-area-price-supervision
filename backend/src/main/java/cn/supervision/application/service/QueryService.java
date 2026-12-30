package cn.supervision.application.service;

import cn.supervision.application.dto.InspectionView;
import cn.supervision.application.dto.TaskView;
import cn.supervision.application.dto.TicketView;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.Inspection;
import cn.supervision.domain.model.TaskProjection;
import cn.supervision.domain.model.TicketProjection;
import cn.supervision.domain.port.CatalogRepository;
import cn.supervision.domain.port.InspectionRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TaskRepository;
import cn.supervision.domain.port.TicketRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 跨用例共享的范围查询（任务/工单/巡检视图组装）。 */
@Service
public class QueryService {
    private final ScopeService scope;
    private final TaskRepository tasks;
    private final TicketRepository tickets;
    private final InspectionRepository inspections;
    private final OrgRepository org;
    private final CatalogRepository catalog;
    private final NotificationService notifications;

    public QueryService(ScopeService scope, TaskRepository tasks, TicketRepository tickets,
                        InspectionRepository inspections, OrgRepository org, CatalogRepository catalog,
                        NotificationService notifications) {
        this.scope = scope;
        this.tasks = tasks;
        this.tickets = tickets;
        this.inspections = inspections;
        this.org = org;
        this.catalog = catalog;
        this.notifications = notifications;
    }

    public TaskView taskView(TaskProjection p) {
        return ViewMapper.task(p, tasks.latestReport(p.task().id()).orElse(null), LocalDateTime.now());
    }

    public List<TaskView> taskViews(Account u, LocalDate date, Long storeId, String status, String keyword) {
        List<Long> storeIds = scope.scopedStoreIds(u);
        if (storeId != null) {
            scope.requireStore(u, storeId);
            storeIds = List.of(storeId);
        }
        if (storeIds.isEmpty()) return List.of();
        List<TaskView> items = new ArrayList<>();
        for (TaskProjection p : tasks.taskProjections(storeIds, date, keyword)) {
            TaskView item = taskView(p);
            if (status != null && !status.isBlank() && !status.equals(item.status())) continue;
            items.add(item);
        }
        return items;
    }

    public List<TicketView> ticketViews(Account u, String status, String ruleType, Long storeId,
                                        Boolean overdue) {
        notifications.checkOverdue();
        List<Long> storeIds = scope.scopedStoreIds(u);
        if (storeId != null) {
            scope.requireStore(u, storeId);
            storeIds = List.of(storeId);
        }
        if (storeIds.isEmpty()) return List.of();
        List<TicketView> items = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (TicketProjection p : tickets.projections(storeIds, status, ruleType)) {
            if (u.isInspector()) {
                Long inspId = p.ticket().inspectionId();
                Inspection insp = inspId == null ? null : inspections.byId(inspId).orElse(null);
                if (insp == null || insp.inspectorId() == null || insp.inspectorId() != u.id()) continue;
            }
            TicketView item = ViewMapper.ticket(p, now);
            if (overdue != null && overdue != item.overdue()) continue;
            items.add(item);
        }
        return items;
    }

    public InspectionView inspectionView(Inspection i) {
        String storeName = org.storeById(i.storeId()).map(s -> s.name()).orElse(null);
        return ViewMapper.inspection(i, storeName, catalog.skuById(i.skuId()).orElse(null));
    }
}
