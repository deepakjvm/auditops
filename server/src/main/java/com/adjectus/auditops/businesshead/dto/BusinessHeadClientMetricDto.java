package com.adjectus.auditops.businesshead.dto;

public record BusinessHeadClientMetricDto(
    Long id,
    String name,
    long totalAudits,
    long completedAudits,
    long activeAudits,
    long pendingAudits,
    long proformaAmount
) {}
