package cn.supervision.domain.model;
import java.time.LocalDate;
public record FeedbackProjection(Feedback feedback, String storeName, String skuName, String spec,
                                 LocalDate bizDate) {}
