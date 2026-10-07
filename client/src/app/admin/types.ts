export interface AuditKpi {
  totalAudits: number;
  completedAudits: number;
  activeAudits: number;
  scheduledAudits: number;
  pendingAudits: number;
  cancelledAudits: number;
  completionRate: number;
  totalStockQty: number;
  totalStockValue: number;
}

export interface FinancialKpi {
  totalProformas: number;
  totalAmount: number;
  totalGst: number;
  totalGrossAmount: number;
}

export interface WorkforceKpi {
  totalProjectManagers: number;
  totalEmployees: number;
  totalFreelancers: number;
  totalVendors: number;
  totalVariables: number;
  totalFieldWorkforce: number;
}

export interface EcosystemKpi {
  totalClients: number;
  totalBrands: number;
  totalCities: number;
}

export interface PmWorkload {
  id: number;
  name: string;
  email: string;
  avatar?: string;
  role?: string;
  totalAudits: number;
  completedAudits: number;
  activeAudits: number;
  scheduledAudits: number;
  pendingAudits: number;
  cancelledAudits: number;
  completionRate: number;
  proformaCount: number;
  totalAmount: number;
  totalGst: number;
}

export interface AdminClientMetric {
  id: number;
  name: string;
  totalAudits: number;
  completedAudits: number;
  activeAudits: number;
  pendingAudits: number;
  proformaAmount: number;
}

export interface CityDistribution {
  id: number;
  name: string;
  totalAudits: number;
  completedAudits: number;
}

export interface AdminDashboardData {
  audits: AuditKpi;
  financials: FinancialKpi;
  workforce: WorkforceKpi;
  ecosystem: EcosystemKpi;
  projectManagers: PmWorkload[];
  topClients: AdminClientMetric[];
  cityDistribution: CityDistribution[];
}
