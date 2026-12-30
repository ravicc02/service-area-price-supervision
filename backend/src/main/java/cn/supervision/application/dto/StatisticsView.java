package cn.supervision.application.dto;
import java.util.List;
public record StatisticsView(String from, String to, List<Metric> metrics) {
    public record Metric(String key, String label, long numerator, long denominator,
                         String value, String display) {}
}
