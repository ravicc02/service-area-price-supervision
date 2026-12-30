package cn.supervision.application.port.in;
import cn.supervision.application.dto.CsvExport;
import cn.supervision.application.dto.LedgerView;
import cn.supervision.application.dto.StatisticsView;
import cn.supervision.application.dto.TrendPoint;
import cn.supervision.application.dto.WorkbenchView;
import java.time.LocalDate;
import java.util.List;
public interface AnalyticsUseCase {
    WorkbenchView workbench(long actorId, LocalDate date, Long regionId, String direction);
    LedgerView ledger(long actorId, long skuId, LocalDate date);
    List<TrendPoint> trend(long actorId, long skuId, long storeId, Integer days);
    StatisticsView statistics(long actorId, LocalDate from, LocalDate to);
    CsvExport exportTasks(long actorId, LocalDate date);
    CsvExport exportLedger(long actorId, long skuId, LocalDate date);
    CsvExport exportStatistics(long actorId, LocalDate from, LocalDate to);
}
