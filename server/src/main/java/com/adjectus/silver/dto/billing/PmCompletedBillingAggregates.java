package com.adjectus.silver.dto.billing;

public record PmCompletedBillingAggregates(
    long clientsCount,
    long auditsCount,
    long totalApprovedAmount,
    long totalStockCounted,
    long totalStockValueCounted) {}
