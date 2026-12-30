package cn.supervision.domain.model;
public record TicketProjection(Ticket ticket, String storeName, String skuName, String spec,
                               String unit, String skuCode) {}
