package cn.supervision.domain.model;
import java.time.LocalDate;
import java.time.LocalDateTime;
public record PriceTask(long id, LocalDate bizDate, long storeId, long skuId, LocalDateTime deadline,
                        String specSnapshot, String unitSnapshot, LocalDateTime firstSubmittedAt,
                        Boolean onTime) {}
