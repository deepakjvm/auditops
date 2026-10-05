package com.adjectus.silver.audit.dto;

public record AuditorUpcomingAggregates(
    long clientsCount, long auditsCount, long todayCount, long storesCount) {}
