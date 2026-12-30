package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.command.Inputs;
import cn.supervision.application.command.TaskCommands;
import cn.supervision.application.command.UploadCommand;
import cn.supervision.application.dto.*;
import cn.supervision.application.port.in.AttachmentUseCase;
import cn.supervision.application.port.in.TaskReportUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class TaskReportController {
    private final TaskReportUseCase taskReports;
    private final AttachmentUseCase attachments;
    private final CurrentActorResolver actors;

    public TaskReportController(TaskReportUseCase taskReports, AttachmentUseCase attachments,
                                CurrentActorResolver actors) {
        this.taskReports = taskReports;
        this.attachments = attachments;
        this.actors = actors;
    }

    @GetMapping("/tasks")
    public PageView<TaskView> tasks(HttpServletRequest req,
                                    @RequestParam(required = false) String date,
                                    @RequestParam(required = false) Long storeId,
                                    @RequestParam(required = false) String status,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) Integer page,
                                    @RequestParam(required = false) Integer size) {
        return taskReports.tasks(actors.requireActorId(req), Inputs.parseDate(date), storeId, status,
            keyword, page, size);
    }

    @PostMapping("/tasks/generate")
    public GenerateTasksResponse generate(HttpServletRequest req,
                                          @RequestBody(required = false) Map<String, Object> body) {
        return taskReports.generateTasks(actors.requireActorId(req),
            TaskCommands.GenerateTasks.from(body));
    }

    @GetMapping("/tasks/{id}")
    public TaskDetailView taskDetail(HttpServletRequest req, @PathVariable long id) {
        return taskReports.taskDetail(actors.requireActorId(req), id);
    }

    @PostMapping("/reports")
    public ReportSubmitResponse report(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        return taskReports.submitReport(actors.requireActorId(req),
            TaskCommands.SubmitReport.from(body));
    }

    @PostMapping("/tasks/{id}/feedback")
    public FeedbackResponse feedback(HttpServletRequest req, @PathVariable long id,
                                     @RequestBody Map<String, Object> body) {
        return taskReports.feedback(actors.requireActorId(req), id, TaskCommands.Feedback.from(body));
    }

    @GetMapping("/feedbacks")
    public List<FeedbackView> feedbacks(HttpServletRequest req) {
        return taskReports.feedbacks(actors.requireActorId(req));
    }

    @GetMapping("/inspections")
    public PageView<InspectionView> inspections(HttpServletRequest req,
                                                @RequestParam(required = false) Long storeId,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        return taskReports.inspections(actors.requireActorId(req), storeId, page, size);
    }

    @PostMapping("/inspections")
    public InspectionSubmitResponse createInspection(HttpServletRequest req,
                                                     @RequestBody Map<String, Object> body) {
        return taskReports.submitInspection(actors.requireActorId(req),
            TaskCommands.SubmitInspection.from(body));
    }

    @PostMapping("/inspections/{id}/supplement")
    public InspectionSubmitResponse supplement(HttpServletRequest req, @PathVariable long id,
                                               @RequestBody Map<String, Object> body) {
        return taskReports.supplementInspection(actors.requireActorId(req), id,
            TaskCommands.SupplementInspection.from(body));
    }

    @PostMapping("/attachments")
    public AttachmentView upload(HttpServletRequest req, @RequestParam("file") MultipartFile file)
            throws IOException {
        return attachments.upload(actors.requireActorId(req),
            new UploadCommand(file.getOriginalFilename(), file.getContentType(), file.getBytes()));
    }

    @GetMapping("/attachments/{id}")
    public ResponseEntity<byte[]> download(HttpServletRequest req, @PathVariable long id) {
        AttachmentDownload download = attachments.download(actors.requireActorId(req), id);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(download.fileType()))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "inline; filename=\"" + download.fileName() + "\"")
            .body(download.content());
    }
}
