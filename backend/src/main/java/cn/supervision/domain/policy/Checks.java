package cn.supervision.domain.policy;

import cn.supervision.domain.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** 通用业务校验与金额口径。 */
public final class Checks {
    private Checks() {}
    public static void check(boolean ok, String message) {
        if (!ok) throw BusinessException.bad(message);
    }
    public static void checkPrice(BigDecimal v, String label) {
        if (v == null) throw BusinessException.bad(label + " 不能为空");
        if (v.signum() <= 0) throw BusinessException.unprocessable(label + " 必须大于零");
        if (v.scale() > 2) throw BusinessException.unprocessable(label + " 最多两位小数");
    }
    public static BigDecimal money(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }
}
