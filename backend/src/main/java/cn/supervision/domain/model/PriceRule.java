package cn.supervision.domain.model;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
public record PriceRule(long id, long regionId, long skuId, BigDecimal referencePrice,
                        BigDecimal upliftRatio, String source, LocalDate sampledOn,
                        LocalDateTime validFrom, LocalDateTime validTo, String status,
                        Long createdBy, List<Long> attachmentIds, LocalDateTime createdAt, int version) {}
