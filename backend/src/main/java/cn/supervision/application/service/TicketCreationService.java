package cn.supervision.application.service;

import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.Ticket;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.TicketRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** R1/R2 判定触发工单：同源未结工单追加判定，已结则新建并关联前单。 */
@Service
public class TicketCreationService {
    private final TicketRepository tickets;
    private final OrgRepository org;
    private final NotificationService notifications;

    public TicketCreationService(TicketRepository tickets, OrgRepository org,
                                 NotificationService notifications) {
        this.tickets = tickets;
        this.org = org;
        this.notifications = notifications;
    }

    public Optional<Ticket> openTicket(String ruleType, Long taskId, Long inspectionId) {
        return tickets.openTicket(ruleType, taskId, inspectionId);
    }

    public long createOrAppend(String ruleType, long storeId, long skuId, Long taskId, Long inspectionId,
                               String summary, BigDecimal deviation, BigDecimal diff,
                               Account operator, String flowOpinion) {
        Optional<Ticket> open = tickets.openTicket(ruleType, taskId, inspectionId);
        if (open.isPresent()) {
            Ticket t = open.get();
            if (tickets.updateSummary(t.id(), summary, deviation, diff, t.version()) == 0)
                throw BusinessException.conflict("工单已被更新，请刷新后重试");
            tickets.appendFlow(t.id(), "JUDGEMENT", operator == null ? null : operator.id(),
                operator == null ? "系统" : operator.displayName(), flowOpinion, List.of(), null, null);
            return t.id();
        }
        Long prevId = tickets.latestTicket(ruleType, taskId, inspectionId).map(Ticket::id).orElse(null);
        long tid = tickets.insertTicket(new Ticket(0, ruleType, "PENDING_CHECK", storeId, skuId,
            taskId, inspectionId, prevId, summary, deviation, diff, LocalDateTime.now(),
            null, null, null, null, false, false, null, 0));
        tickets.appendFlow(tid, "CREATED", operator == null ? null : operator.id(),
            operator == null ? "系统" : operator.displayName(), flowOpinion, List.of(), null, null);
        Long region = org.regionOfStore(storeId);
        if (region != null)
            notifications.notifyRegulators(region, "新增待核查工单", "工单 #" + tid + "：" + summary, tid);
        return tid;
    }

    public void appendJudgementFlow(long ticketId, Account operator, String opinion) {
        tickets.appendFlow(ticketId, "JUDGEMENT", operator.id(), operator.displayName(), opinion,
            List.of(), null, null);
    }
}
