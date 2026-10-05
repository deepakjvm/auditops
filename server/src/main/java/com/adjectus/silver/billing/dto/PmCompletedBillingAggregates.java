package com.adjectus.silver.billing.dto;

public record PmCompletedBillingAggregates(
    long clientsCount,
    long auditsCount,
    long totalApprovedAmount,
    long totalStockCounted,
    long totalStockValueCounted) {}
