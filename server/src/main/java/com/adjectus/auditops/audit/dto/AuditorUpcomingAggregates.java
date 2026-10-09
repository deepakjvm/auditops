package com.adjectus.auditops.audit.dto;

public record AuditorUpcomingAggregates(
    long clientsCount, long auditsCount, long todayCount, long storesCount) {}
