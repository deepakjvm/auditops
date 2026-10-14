package com.adjectus.auditops.businesshead.dto;

public record FinancialKpiDto(
    long totalProformas,
    long totalAmount,
    long totalGst,
    long totalGrossAmount
) {}
