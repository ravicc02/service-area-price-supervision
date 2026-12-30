package cn.supervision.application.service;

import cn.supervision.domain.model.Ticket;
import cn.supervision.domain.port.NotificationRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TicketRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 站内通知与工单逾期提醒（在调用方事务内执行）。 */
@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final TicketRepository tickets;
    private final OrgRepository org;

    public NotificationService(NotificationRepository notifications, TicketRepository tickets,
                               OrgRepository org) {
        this.notifications = notifications;
        this.tickets = tickets;
        this.org = org;
    }

    public void notifyUsers(Collection<Long> userIds, String title, String content, Long ticketId) {
        Set<Long> seen = new HashSet<>();
        for (Long uid : userIds) {
            if (uid == null || !seen.add(uid)) continue;
            notifications.insert(uid, title, content, ticketId);
        }
    }

    public void notifyStore(long storeId, String title, String content, Long ticketId) {
        notifyUsers(notifications.enabledUserIdsOfStore(storeId), title, content, ticketId);
    }

    public void notifyRegulators(long regionId, String title, String content, Long ticketId) {
        notifyUsers(notifications.enabledRegulatorIds(regionId), title, content, ticketId);
    }

    /** 逾期未提醒工单：乐观锁标记成功后才发提醒，避免重复通知。 */
    public void checkOverdue() {
        for (Ticket t : tickets.overdueUnnotified(LocalDateTime.now())) {
            if (tickets.markOverdueNotified(t.id(), t.version()) == 0) continue;
            String content = "工单 #" + t.id() + " 已逾期，请尽快处理";
            notifyStore(t.storeId(), "工单逾期提醒", content, t.id());
            Long region = org.regionOfStore(t.storeId());
            if (region != null) notifyRegulators(region, "工单逾期提醒", content, t.id());
            if (t.assigneeId() != null)
                notifyUsers(List.of(t.assigneeId()), "工单逾期提醒", content, t.id());
        }
    }
}
