package com.adjectus.silver.admin.dto;

public record CityDistributionDto(
    Long id,
    String name,
    long totalAudits,
    long completedAudits
) {}
