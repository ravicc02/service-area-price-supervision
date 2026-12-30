package cn.supervision.domain.service.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * R2 标价与结算价不一致规则：|结算价-标价| 达到 0.01 元即预警，
 * direction 区分高收（HIGH）与低收（LOW）；条件不确定或缺小票时转待核/待补证。
 */
public class PriceConsistencyRule {
    public record Result(String judgement, BigDecimal diffAmount, String direction) {}

    public Result judge(BigDecimal shelfPrice, BigDecimal receiptPrice, boolean conditionUncertain) {
        if (conditionUncertain) return new Result("CONDITION_PENDING", null, null);
        if (receiptPrice == null) return new Result("PENDING_EVIDENCE", null, null);
        BigDecimal diff = receiptPrice.subtract(shelfPrice).setScale(2, RoundingMode.HALF_UP);
        if (diff.abs().compareTo(new BigDecimal("0.01")) >= 0)
            return new Result("R2_ALERT", diff, diff.signum() > 0 ? "HIGH" : "LOW");
        return new Result("NORMAL", diff, null);
    }
}
