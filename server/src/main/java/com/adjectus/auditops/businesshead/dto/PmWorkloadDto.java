package com.adjectus.auditops.businesshead.dto;

public record PmWorkloadDto(
    Long id,
    String name,
    String email,
    String avatar,
    String role,
    long totalAudits,
    long completedAudits,
    long activeAudits,
    long scheduledAudits,
    long pendingAudits,
    long cancelledAudits,
    double completionRate,
    long proformaCount,
    long totalAmount,
    long totalGst
) {}
