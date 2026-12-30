package cn.supervision.application.port.in;
import cn.supervision.application.command.TicketActionCommand;
import cn.supervision.application.dto.NotificationView;
import cn.supervision.application.dto.PageView;
import cn.supervision.application.dto.TicketActionResponse;
import cn.supervision.application.dto.TicketDetailView;
import cn.supervision.application.dto.TicketView;
import java.util.List;
public interface TicketUseCase {
    PageView<TicketView> tickets(long actorId, String status, String ruleType, Long storeId,
                                 Boolean overdue, Integer page, Integer size);
    TicketDetailView detail(long actorId, long ticketId);
    TicketActionResponse action(long actorId, long ticketId, TicketActionCommand command);
    List<NotificationView> notifications(long actorId);
    void readNotification(long actorId, long notificationId);
}
