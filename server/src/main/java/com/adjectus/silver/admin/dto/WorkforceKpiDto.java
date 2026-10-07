package com.adjectus.silver.admin.dto;

public record WorkforceKpiDto(
    long totalProjectManagers,
    long totalEmployees,
    long totalFreelancers,
    long totalVendors,
    long totalVariables,
    long totalFieldWorkforce
) {}
