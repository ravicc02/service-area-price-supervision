package cn.supervision.application.dto;
import java.math.BigDecimal;
public record InspectionSubmitResponse(long inspectionId, String judgement, String judgementLabel,
                                       BigDecimal diffAmount, String direction, Long ticketId) {}
