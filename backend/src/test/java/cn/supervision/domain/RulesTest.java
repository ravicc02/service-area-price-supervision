package cn.supervision.domain;

import cn.supervision.domain.service.rules.HighPriceRule;
import cn.supervision.domain.service.rules.PriceConsistencyRule;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RulesTest {
    @Test void highPriceBoundaryEqualNotTrigger() {
        HighPriceRule rule = new HighPriceRule();
        var at = rule.judge(new BigDecimal("2.40"), new BigDecimal("2.00"), new BigDecimal("0.20"));
        assertEquals("NORMAL", at.judgement());
        assertEquals(new BigDecimal("20.00"), at.deviationRate());
        var over = rule.judge(new BigDecimal("2.41"), new BigDecimal("2.00"), new BigDecimal("0.20"));
        assertEquals("R1_ALERT", over.judgement());
        assertEquals(new BigDecimal("20.50"), over.deviationRate());
    }

    @Test void consistencyBoundaryAndPending() {
        PriceConsistencyRule rule = new PriceConsistencyRule();
        assertEquals("NORMAL", rule.judge(new BigDecimal("3.00"), new BigDecimal("3.00"), false).judgement());
        var high = rule.judge(new BigDecimal("3.00"), new BigDecimal("3.01"), false);
        assertEquals("R2_ALERT", high.judgement());
        assertEquals("HIGH", high.direction());
        var low = rule.judge(new BigDecimal("3.00"), new BigDecimal("2.99"), false);
        assertEquals("LOW", low.direction());
        assertEquals("PENDING_EVIDENCE", rule.judge(new BigDecimal("3.00"), null, false).judgement());
        var pending = rule.judge(new BigDecimal("3.00"), new BigDecimal("3.50"), true);
        assertEquals("CONDITION_PENDING", pending.judgement());
        assertNull(pending.diffAmount());
    }
}
