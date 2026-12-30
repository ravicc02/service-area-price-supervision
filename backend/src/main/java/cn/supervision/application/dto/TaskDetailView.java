package cn.supervision.application.dto;
import java.math.BigDecimal;
import java.util.List;
public record TaskDetailView(long id, String bizDate, long storeId, String storeName, String areaName,
                             long regionId, String direction, String directionLabel, long skuId,
                             String skuCode, String skuName, String brand, String spec, String unit,
                             String barcode, String deadline, String status, String statusLabel,
                             String firstSubmittedAt, Boolean onTime, BigDecimal lastPrice, Long reportId,
                             String judgement, String judgementLabel, BigDecimal deviationRate, Long ticketId,
                             List<ReportView> reports) {}
