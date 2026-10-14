package com.adjectus.auditops.businesshead.dto;

import java.util.List;

public record BusinessHeadDashboardResponse(
    AuditKpiDto audits,
    FinancialKpiDto financials,
    WorkforceKpiDto workforce,
    EcosystemKpiDto ecosystem,
    List<PmWorkloadDto> projectManagers,
    List<BusinessHeadClientMetricDto> topClients,
    List<CityDistributionDto> cityDistribution
) {}
