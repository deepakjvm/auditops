package com.adjectus.auditops.billing.dto;

public record PmCompletedBillingAggregates(
    long clientsCount,
    long auditsCount,
    long totalApprovedAmount,
    long totalStockCounted,
    long totalStockValueCounted) {}
