package com.adjectus.silver.dto.filter;

public record AllocatedFilters(
    Long clientId, String q, Long cityId, DateRange scheduledDateRange) {}
