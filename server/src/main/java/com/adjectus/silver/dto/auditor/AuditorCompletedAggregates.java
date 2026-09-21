package com.adjectus.silver.dto.auditor;

public record AuditorCompletedAggregates(
    long clientsCount,
    long auditsCount,
    long totalStockCounted,
    long totalStockValueCounted) {}
