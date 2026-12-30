package cn.supervision.application.service;

import cn.supervision.application.command.TicketActionCommand;
import cn.supervision.application.dto.*;
import cn.supervision.application.observation.TrackBehavior;
import cn.supervision.application.port.in.TicketUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.*;
import cn.supervision.domain.policy.AccessPolicy;
import cn.supervision.domain.policy.Checks;
import cn.supervision.domain.policy.Labels;
import cn.supervision.domain.policy.TicketPolicy;
import cn.supervision.domain.port.InspectionRepository;
import cn.supervision.domain.port.NotificationRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TaskRepository;
import cn.supervision.domain.port.TicketRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 工单查询、状态流转（乐观锁）、站内通知。 */
@Service
public class TicketService implements TicketUseCase {
    private final TicketRepository tickets;
    private final TaskRepository tasks;
    private final InspectionRepository inspections;
    private final NotificationRepository notificationRepo;
    private final OrgRepository org;
    private final ScopeService scope;
    private final QueryService query;
    private final AttachmentGuard attachmentGuard;
    private final NotificationService notifications;
    private final long rectifyHours;

    public TicketService(TicketRepository tickets, TaskRepository tasks,
                         InspectionRepository inspections, NotificationRepository notificationRepo,
                         OrgRepository org, ScopeService scope, QueryService query,
                         AttachmentGuard attachmentGuard, NotificationService notifications,
                         @Value("${app.rectify-hours:48}") long rectifyHours) {
        this.tickets = tickets;
        this.tasks = tasks;
        this.inspections = inspections;
        this.notificationRepo = notificationRepo;
        this.org = org;
        this.scope = scope;
        this.query = query;
        this.attachmentGuard = attachmentGuard;
        this.notifications = notifications;
        this.rectifyHours = rectifyHours;
    }

    private void requireTicketAccess(Account u, Ticket t) {
        if (u.isAdmin()) return;
        if (u.isInspector()) {
            Inspection insp = t.inspectionId() == null ? null
                : inspections.byId(t.inspectionId()).orElse(null);
            if (insp != null && insp.inspectorId() != null && insp.inspectorId() == u.id()) return;
            throw BusinessException.forbidden("无权访问该工单");
        }
        scope.requireStore(u, t.storeId());
    }

    @Override
    @Transactional
    public PageView<TicketView> tickets(long actorId, String status, String ruleType, Long storeId,
                                        Boolean overdue, Integer page, Integer size) {
        Account u = scope.actor(actorId);
        return ViewMapper.page(query.ticketViews(u, status, ruleType, storeId, overdue), page, size);
    }

    @Override
    @Transactional
    public TicketDetailView detail(long actorId, long ticketId) {
        Account u = scope.actor(actorId);
        TicketProjection p = tickets.projection(ticketId)
            .orElseThrow(() -> BusinessException.notFound("工单不存在"));
        requireTicketAccess(u, p.ticket());
        notifications.checkOverdue();
        p = tickets.projection(ticketId).orElseThrow();
        Ticket t = p.ticket();
        TicketView v = ViewMapper.ticket(p, LocalDateTime.now());
        ReportView report = null;
        InspectionView inspection = null;
        TicketDetailView.ReferenceView reference = null;
        if (t.taskId() != null) {
            PriceReport latest = tasks.latestReport(t.taskId()).orElse(null);
            if (latest != null) {
                report = ViewMapper.report(latest);
                if (latest.referencePrice() != null)
                    reference = new TicketDetailView.ReferenceView(
                        Checks.money(latest.referencePrice()), ViewMapper.ratio(latest.upliftRatio()),
                        latest.ruleId());
            }
        }
        if (t.inspectionId() != null) {
            Inspection insp = inspections.byId(t.inspectionId()).orElse(null);
            if (insp != null) inspection = query.inspectionView(insp);
        }
        List<TicketDetailView.FlowView> flows = tickets.flows(ticketId).stream()
            .map(fl -> new TicketDetailView.FlowView(fl.id(), fl.action(),
                Labels.ACTION.getOrDefault(fl.action(), fl.action()), fl.operatorName(), fl.opinion(),
                ViewMapper.fmt(fl.createdAt()), fl.attachmentIds())).toList();
        List<TicketView> related = tickets.related(t.storeId(), t.skuId(), ticketId).stream()
            .map(r -> ViewMapper.ticket(r, LocalDateTime.now())).toList();
        return new TicketDetailView(v.id(), v.ruleType(), v.status(), v.statusLabel(), v.storeId(),
            v.storeName(), v.skuId(), v.skuCode(), v.skuName(), v.spec(), v.unit(), v.summary(),
            v.deviationRate(), v.diffAmount(), v.createdAt(), v.dueAt(), v.overdue(), v.everOverdue(),
            v.assigneeId(), v.assigneeName(), v.taskId(), v.inspectionId(), v.version(),
            new TicketDetailView.Evidence(report, inspection, reference), flows, related);
    }

    @Override
    @Transactional
    @TrackBehavior(TrackBehavior.Event.TICKET_ACTION)
    public TicketActionResponse action(long actorId, long ticketId, TicketActionCommand command) {
        Account u = scope.actor(actorId);
        AccessPolicy.requireBusinessWrite(u);
        String action = command.action();
        if (command.requestId() != null) {
            Optional<TicketFlow> prev = tickets.flowByRequestId(command.requestId());
            if (prev.isPresent()) {
                if (prev.get().ticketId() != ticketId)
                    throw BusinessException.conflict("requestId 已被其他提交使用");
                String st = prev.get().resultStatus();
                return new TicketActionResponse(ticketId, st, Labels.TICKET_STATUS.get(st));
            }
        }
        TicketProjection p = tickets.projection(ticketId)
            .orElseThrow(() -> BusinessException.notFound("工单不存在"));
        Ticket t = p.ticket();
        requireTicketAccess(u, t);
        TicketPolicy.requireKnownAction(action);
        attachmentGuard.validate(command.attachmentIds());
        String opinion = command.opinion();
        LocalDateTime now = LocalDateTime.now();
        long storeId = t.storeId();
        Long region = org.regionOfStore(storeId);
        int expected = command.expectedVersion() != null ? command.expectedVersion() : t.version();
        TicketPolicy.requireActor(action, u);
        TicketPolicy.requireTransition(action, t.status());
        String newStatus;
        int rows;
        switch (action) {
            case "DISPATCH" -> {
                if (command.requirement() != null && opinion == null) opinion = command.requirement();
                else if (command.requirement() != null)
                    opinion = opinion + "；整改要求：" + command.requirement();
                Long assigneeId = command.assigneeId();
                String assigneeName = null;
                if (assigneeId != null) {
                    assigneeName = notificationRepo.displayNameOf(assigneeId)
                        .orElseThrow(() -> BusinessException.bad("责任人不存在"));
                } else {
                    Optional<Long> storeUser = notificationRepo.firstEnabledUserOfStore(storeId);
                    if (storeUser.isPresent()) {
                        assigneeId = storeUser.get();
                        assigneeName = notificationRepo.displayNameOf(assigneeId).orElse(null);
                    }
                }
                LocalDateTime due = command.dueAt() != null ? command.dueAt() : now.plusHours(rectifyHours);
                if (!due.isAfter(now))
                    throw BusinessException.unprocessable("整改期限须为未来时间");
                rows = tickets.dispatch(ticketId, due, now, assigneeId, assigneeName, expected);
                newStatus = "PENDING_RECTIFY";
                if (rows > 0) {
                    notifications.notifyStore(storeId, "整改工单派发",
                        "工单 #" + ticketId + " 已派发，请在 " + ViewMapper.fmt(due) + " 前整改", ticketId);
                    if (assigneeId != null)
                        notifications.notifyUsers(List.of(assigneeId), "整改工单派发",
                            "工单 #" + ticketId + " 已派发给你", ticketId);
                }
            }
            case "EXCLUDE" -> {
                rows = tickets.exclude(ticketId, now, expected);
                newStatus = "EXCLUDED";
                if (rows > 0) notifications.notifyStore(storeId, "工单已排除",
                    "工单 #" + ticketId + " 经核查已排除", ticketId);
            }
            case "SUBMIT_RECTIFY" -> {
                boolean ever = t.everOverdue()
                    || (t.dueAt() != null && t.dueAt().isBefore(now));
                rows = tickets.submitRectify(ticketId, ever, expected);
                newStatus = "PENDING_REVIEW";
                if (rows > 0 && region != null) notifications.notifyRegulators(region, "整改待复核",
                    "工单 #" + ticketId + " 门店已提交整改，请复核", ticketId);
            }
            case "APPROVE" -> {
                rows = tickets.approve(ticketId, now, expected);
                newStatus = "CLOSED";
                if (rows > 0) notifications.notifyStore(storeId, "整改已办结",
                    "工单 #" + ticketId + " 复核通过，已办结", ticketId);
            }
            case "RETURN" -> {
                rows = tickets.returnRectify(ticketId, expected);
                newStatus = "PENDING_RECTIFY";
                if (rows > 0) notifications.notifyStore(storeId, "整改被退回",
                    "工单 #" + ticketId + " 退回整改：" + (opinion == null ? "" : opinion), ticketId);
            }
            case "EXTEND" -> {
                if (command.dueAt() == null)
                    throw BusinessException.bad("延期须填写新的期限 dueAt");
                if (!command.dueAt().isAfter(now))
                    throw BusinessException.unprocessable("新期限须为未来时间");
                boolean ever = t.everOverdue()
                    || (t.dueAt() != null && t.dueAt().isBefore(now));
                rows = tickets.extend(ticketId, command.dueAt(), ever, expected);
                newStatus = t.status();
                if (rows > 0) notifications.notifyStore(storeId, "整改期限延期",
                    "工单 #" + ticketId + " 期限延至 " + ViewMapper.fmt(command.dueAt()), ticketId);
            }
            default -> throw BusinessException.bad("action 不合法");
        }
        if (rows == 0) throw BusinessException.conflict("工单已被更新，请刷新后重试");
        attachmentGuard.link(command.attachmentIds(), storeId, region);
        tickets.appendFlow(ticketId, action, u.id(), u.displayName(), opinion,
            command.attachmentIds(), command.requestId(), newStatus);
        return new TicketActionResponse(ticketId, newStatus, Labels.TICKET_STATUS.get(newStatus));
    }

    @Override
    @Transactional
    public List<NotificationView> notifications(long actorId) {
        Account u = scope.actor(actorId);
        notifications.checkOverdue();
        return notificationRepo.listByUser(u.id(), 100).stream()
            .map(ViewMapper::notification).toList();
    }

    @Override
    @Transactional
    public void readNotification(long actorId, long notificationId) {
        Account u = scope.actor(actorId);
        if (notificationRepo.markRead(notificationId, u.id()) == 0)
            throw BusinessException.notFound("通知不存在");
    }
}
