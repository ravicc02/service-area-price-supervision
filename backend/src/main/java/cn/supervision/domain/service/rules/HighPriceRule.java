package cn.supervision.domain.service.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * R1 报送价偏高规则：报送价严格大于 参考价×(1+上浮比例) 才预警（等于不触发）。
 * 无有效参考价时由应用层判为 PENDING_BASE，本策略只做数值判定。
 */
public class HighPriceRule {
    public record Result(String judgement, BigDecimal deviationRate) {}

    public Result judge(BigDecimal price, BigDecimal referencePrice, BigDecimal upliftRatio) {
        BigDecimal deviation = price.subtract(referencePrice)
            .divide(referencePrice, 6, RoundingMode.HALF_UP)
            .multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal threshold = referencePrice.multiply(BigDecimal.ONE.add(upliftRatio));
        return new Result(price.compareTo(threshold) > 0 ? "R1_ALERT" : "NORMAL", deviation);
    }
}
