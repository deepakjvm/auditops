package com.adjectus.silver.dto.auditor;

public record AuditorUpcomingAggregates(
    long clientsCount,
    long auditsCount,
    long todayCount,
    long storesCount) {}
