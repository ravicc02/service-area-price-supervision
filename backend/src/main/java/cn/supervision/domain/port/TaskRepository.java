package cn.supervision.domain.port;

import cn.supervision.domain.model.FeedbackProjection;
import cn.supervision.domain.model.PriceReport;
import cn.supervision.domain.model.PriceTask;
import cn.supervision.domain.model.TaskCandidate;
import cn.supervision.domain.model.TaskProjection;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskRepository {
    List<TaskCandidate> generationCandidates(LocalDate date, Collection<Long> storeScope);
    boolean taskExists(LocalDate date, long storeId, long skuId);
    long insertTask(LocalDate date, long storeId, long skuId, LocalDateTime deadline, String spec, String unit);
    Optional<TaskProjection> taskProjection(long id);
    List<TaskProjection> taskProjections(Collection<Long> storeIds, LocalDate date, String keyword);
    Optional<PriceTask> taskByStoreSkuDate(long storeId, long skuId, LocalDate date);
    long countTasks(LocalDate date, Collection<Long> storeIds);
    void markFirstSubmitted(long taskId, LocalDateTime submittedAt, boolean onTime);

    Optional<PriceReport> latestReport(long taskId);
    List<PriceReport> reportsOfTask(long taskId);
    Optional<PriceReport> reportById(long id);
    Optional<PriceReport> reportByRequestId(String requestId);
    long countReports(long taskId);
    long insertReport(PriceReport report);
    void setReportTicket(long reportId, long ticketId);
    void updateReportJudgement(long reportId, String judgement, BigDecimal deviationRate,
                               BigDecimal referencePrice, BigDecimal upliftRatio, Long ruleId);
    List<PriceReport> pendingBaseReports(long regionId, long skuId);
    void insertJudgementLog(Long reportId, Long inspectionId, String oldJudgement,
                            String newJudgement, String reason);

    long insertFeedback(long taskId, long storeId, String actualSpec, String note, long createdBy);
    List<FeedbackProjection> feedbacksOfStores(Collection<Long> storeIds);

    record TaskStats(long total, long onTime, long reported) {}
    TaskStats taskStats(Collection<Long> storeIds, LocalDate from, LocalDate to);
    List<Long> taskIdsInRange(Collection<Long> storeIds, LocalDate from, LocalDate to);
}
