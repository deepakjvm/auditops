package com.adjectus.silver.dto.filter;

public record ScheduledFilters(
    Long clientId, String q, Long cityId, DateRange scheduledDateRange) {}
