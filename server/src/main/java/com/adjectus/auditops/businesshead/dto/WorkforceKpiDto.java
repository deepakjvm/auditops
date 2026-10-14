package com.adjectus.auditops.businesshead.dto;

public record WorkforceKpiDto(
    long totalProjectManagers,
    long totalEmployees,
    long totalFreelancers,
    long totalVendors,
    long totalVariables,
    long totalFieldWorkforce
) {}
