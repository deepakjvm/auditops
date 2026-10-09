package com.adjectus.auditops.admin.dto;

public record CityDistributionDto(
    Long id,
    String name,
    long totalAudits,
    long completedAudits
) {}
