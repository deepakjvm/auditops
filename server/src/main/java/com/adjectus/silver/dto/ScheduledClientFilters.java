package com.adjectus.silver.dto;

public record ScheduledClientFilters(Long clientId, Long cityId, ScheduledDateRange scheduledDateRange, String q) {
}
