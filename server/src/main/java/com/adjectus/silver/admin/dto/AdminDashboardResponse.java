package com.adjectus.silver.admin.dto;

import java.util.List;

public record AdminDashboardResponse(
    AuditKpiDto audits,
    FinancialKpiDto financials,
    WorkforceKpiDto workforce,
    EcosystemKpiDto ecosystem,
    List<PmWorkloadDto> projectManagers,
    List<AdminClientMetricDto> topClients,
    List<CityDistributionDto> cityDistribution
) {}
