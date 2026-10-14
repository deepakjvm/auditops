package com.adjectus.auditops.businesshead.dto;

public record CityDistributionDto(
    Long id,
    String name,
    long totalAudits,
    long completedAudits
) {}
