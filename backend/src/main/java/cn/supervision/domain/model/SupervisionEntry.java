package cn.supervision.domain.model;
import java.time.LocalDate;
public record SupervisionEntry(long id, long storeId, long skuId, LocalDate validFrom,
                               LocalDate validTo, String status, int version) {}
