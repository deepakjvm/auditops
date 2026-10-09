package com.adjectus.auditops.admin.dto;

public record AdminClientMetricDto(
    Long id,
    String name,
    long totalAudits,
    long completedAudits,
    long activeAudits,
    long pendingAudits,
    long proformaAmount
) {}
