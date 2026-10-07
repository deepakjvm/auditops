package com.adjectus.silver.admin.dto;

public record FinancialKpiDto(
    long totalProformas,
    long totalAmount,
    long totalGst,
    long totalGrossAmount
) {}
