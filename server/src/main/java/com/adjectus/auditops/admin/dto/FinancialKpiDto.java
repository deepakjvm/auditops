package com.adjectus.auditops.admin.dto;

public record FinancialKpiDto(
    long totalProformas,
    long totalAmount,
    long totalGst,
    long totalGrossAmount
) {}
