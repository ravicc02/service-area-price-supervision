package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.command.TicketActionCommand;
import cn.supervision.application.dto.*;
import cn.supervision.application.port.in.TicketUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class TicketController {
    private final TicketUseCase tickets;
    private final CurrentActorResolver actors;

    public TicketController(TicketUseCase tickets, CurrentActorResolver actors) {
        this.tickets = tickets;
        this.actors = actors;
    }

    @GetMapping("/tickets")
    public PageView<TicketView> tickets(HttpServletRequest req,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String ruleType,
                                        @RequestParam(required = false) Long storeId,
                                        @RequestParam(required = false) Boolean overdue,
                                        @RequestParam(required = false) Integer page,
                                        @RequestParam(required = false) Integer size) {
        return tickets.tickets(actors.requireActorId(req), status, ruleType, storeId, overdue, page, size);
    }

    @GetMapping("/tickets/{id}")
    public TicketDetailView detail(HttpServletRequest req, @PathVariable long id) {
        return tickets.detail(actors.requireActorId(req), id);
    }

    @PostMapping("/tickets/{id}/actions")
    public TicketActionResponse action(HttpServletRequest req, @PathVariable long id,
                                       @RequestBody Map<String, Object> body) {
        return tickets.action(actors.requireActorId(req), id, TicketActionCommand.from(body));
    }

    @GetMapping("/notifications")
    public List<NotificationView> notifications(HttpServletRequest req) {
        return tickets.notifications(actors.requireActorId(req));
    }

    @PostMapping("/notifications/{id}/read")
    public OkResponse readNotification(HttpServletRequest req, @PathVariable long id) {
        tickets.readNotification(actors.requireActorId(req), id);
        return OkResponse.of();
    }
}
