package cn.supervision.config;

import cn.supervision.domain.service.rules.HighPriceRule;
import cn.supervision.domain.service.rules.PriceConsistencyRule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 领域规则策略装配（领域层不依赖 Spring 注解）。 */
@Configuration
public class DomainConfiguration {
    @Bean
    public HighPriceRule highPriceRule() { return new HighPriceRule(); }

    @Bean
    public PriceConsistencyRule priceConsistencyRule() { return new PriceConsistencyRule(); }
}
