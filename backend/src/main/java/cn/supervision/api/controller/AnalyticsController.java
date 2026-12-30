package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.command.Inputs;
import cn.supervision.application.dto.*;
import cn.supervision.application.port.in.AnalyticsUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnalyticsController {
    private final AnalyticsUseCase analytics;
    private final CurrentActorResolver actors;

    public AnalyticsController(AnalyticsUseCase analytics, CurrentActorResolver actors) {
        this.analytics = analytics;
        this.actors = actors;
    }

    @GetMapping("/workbench")
    public WorkbenchView workbench(HttpServletRequest req,
                                   @RequestParam(required = false) String date,
                                   @RequestParam(required = false) Long regionId,
                                   @RequestParam(required = false) String direction) {
        return analytics.workbench(actors.requireActorId(req), Inputs.parseDate(date), regionId, direction);
    }

    @GetMapping("/ledger")
    public LedgerView ledger(HttpServletRequest req, @RequestParam Long skuId,
                             @RequestParam(required = false) String date) {
        return analytics.ledger(actors.requireActorId(req), skuId, Inputs.parseDate(date));
    }

    @GetMapping("/ledger/trend")
    public List<TrendPoint> trend(HttpServletRequest req, @RequestParam Long skuId,
                                  @RequestParam Long storeId,
                                  @RequestParam(required = false) Integer days) {
        return analytics.trend(actors.requireActorId(req), skuId, storeId, days);
    }

    @GetMapping("/statistics")
    public StatisticsView statistics(HttpServletRequest req,
                                     @RequestParam(required = false) String from,
                                     @RequestParam(required = false) String to) {
        return analytics.statistics(actors.requireActorId(req), Inputs.parseDate(from),
            Inputs.parseDate(to));
    }

    private ResponseEntity<byte[]> csv(CsvExport export) {
        byte[] bytes = ("\uFEFF" + export.content()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + export.fileName() + "\"")
            .body(bytes);
    }

    @GetMapping("/export/tasks.csv")
    public ResponseEntity<byte[]> exportTasks(HttpServletRequest req,
                                              @RequestParam(required = false) String date) {
        return csv(analytics.exportTasks(actors.requireActorId(req), Inputs.parseDate(date)));
    }

    @GetMapping("/export/ledger.csv")
    public ResponseEntity<byte[]> exportLedger(HttpServletRequest req, @RequestParam Long skuId,
                                               @RequestParam(required = false) String date) {
        return csv(analytics.exportLedger(actors.requireActorId(req), skuId, Inputs.parseDate(date)));
    }

    @GetMapping("/export/statistics.csv")
    public ResponseEntity<byte[]> exportStatistics(HttpServletRequest req,
                                                   @RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to) {
        return csv(analytics.exportStatistics(actors.requireActorId(req), Inputs.parseDate(from),
            Inputs.parseDate(to)));
    }
}
