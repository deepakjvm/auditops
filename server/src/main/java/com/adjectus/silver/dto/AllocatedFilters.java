package com.adjectus.silver.dto;

public record AllocatedFilters(Long clientId, String q, Long cityId, ScheduledDateRange scheduledDateRange) {
}
