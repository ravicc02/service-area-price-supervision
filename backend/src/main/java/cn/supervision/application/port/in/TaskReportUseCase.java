package cn.supervision.application.port.in;
import cn.supervision.application.command.TaskCommands;
import cn.supervision.application.dto.FeedbackResponse;
import cn.supervision.application.dto.FeedbackView;
import cn.supervision.application.dto.GenerateTasksResponse;
import cn.supervision.application.dto.InspectionSubmitResponse;
import cn.supervision.application.dto.InspectionView;
import cn.supervision.application.dto.PageView;
import cn.supervision.application.dto.ReportSubmitResponse;
import cn.supervision.application.dto.TaskDetailView;
import cn.supervision.application.dto.TaskView;
import java.time.LocalDate;
import java.util.List;
public interface TaskReportUseCase {
    PageView<TaskView> tasks(long actorId, LocalDate date, Long storeId, String status,
                             String keyword, Integer page, Integer size);
    GenerateTasksResponse generateTasks(long actorId, TaskCommands.GenerateTasks command);
    TaskDetailView taskDetail(long actorId, long taskId);
    ReportSubmitResponse submitReport(long actorId, TaskCommands.SubmitReport command);
    FeedbackResponse feedback(long actorId, long taskId, TaskCommands.Feedback command);
    List<FeedbackView> feedbacks(long actorId);
    PageView<InspectionView> inspections(long actorId, Long storeId, Integer page, Integer size);
    InspectionSubmitResponse submitInspection(long actorId, TaskCommands.SubmitInspection command);
    InspectionSubmitResponse supplementInspection(long actorId, long inspectionId,
                                                  TaskCommands.SupplementInspection command);
}
