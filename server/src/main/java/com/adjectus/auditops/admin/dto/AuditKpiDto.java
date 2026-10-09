package com.adjectus.auditops.admin.dto;

public record AuditKpiDto(
    long totalAudits,
    long completedAudits,
    long activeAudits,
    long scheduledAudits,
    long pendingAudits,
    long cancelledAudits,
    double completionRate,
    long totalStockQty,
    long totalStockValue
) {}
