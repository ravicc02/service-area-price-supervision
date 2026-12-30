package cn.supervision.domain.model;
public record RuleProjection(PriceRule rule, String regionName, String skuCode, String skuName,
                             String spec, String unit) {}
