package cn.supervision.application.dto;
import java.util.List;
public record WorkbenchView(String date, Counts counts, List<TaskView> missing, List<TaskView> pendingBase,
                            List<TicketView> pendingCheck, List<TicketView> overdue) {
    public record Counts(long missing, long pendingBase, long pendingCheck, long overdue,
                         long pendingRectify, long pendingReview, long todayTasks, long todayReported) {}
}
