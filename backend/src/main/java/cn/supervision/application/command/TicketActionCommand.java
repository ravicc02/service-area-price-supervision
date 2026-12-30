package cn.supervision.application.command;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
public record TicketActionCommand(String action, String requestId, String opinion, String requirement,
                                  Long assigneeId, LocalDateTime dueAt, List<Long> attachmentIds,
                                  Integer expectedVersion) {
    public static TicketActionCommand from(Map<String, Object> b) {
        return new TicketActionCommand(Inputs.reqStr(b, "action"), Inputs.str(b, "requestId"),
            Inputs.str(b, "opinion"), Inputs.str(b, "requirement"), Inputs.lng(b, "assigneeId"),
            Inputs.parseDateTime(Inputs.str(b, "dueAt")), Inputs.longList(b, "attachmentIds"),
            Inputs.intg(b, "version"));
    }
}
