package cn.supervision.application.dto;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
public record RuleView(long id, long regionId, String regionName, long skuId, String skuCode,
                       String skuName, String spec, String unit, BigDecimal referencePrice,
                       BigDecimal upliftRatio, String source, String sampledOn, String validFrom,
                       String validTo, String status, List<Long> attachmentIds, int version,
                       @JsonInclude(JsonInclude.Include.NON_NULL) Integer recalculated) {}
