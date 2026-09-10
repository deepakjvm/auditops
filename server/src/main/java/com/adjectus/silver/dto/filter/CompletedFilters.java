package com.adjectus.silver.dto.filter;

public record CompletedFilters(
    Long clientId, String q, Long cityId, DateRange scheduledDateRange) {}
