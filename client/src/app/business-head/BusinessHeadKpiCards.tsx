import * as React from "react";
import { Card, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import {
  ClipboardCheck,
  IndianRupee,
  Users2,
  Building2,
  TrendingUp,
  Clock,
  Layers,
  Sparkles,
} from "lucide-react";
import { BusinessHeadDashboardData } from "./types";
import { formatCurrency, formatNumber } from "./utils";

interface BusinessHeadKpiCardsProps {
  data: BusinessHeadDashboardData;
}

export const BusinessHeadKpiCards: React.FC<BusinessHeadKpiCardsProps> = ({ data }) => {
  const { audits, financials, workforce, ecosystem } = data;

  const avgAuditsPerPm = workforce.totalProjectManagers > 0
    ? Math.round(audits.totalAudits / workforce.totalProjectManagers)
    : 0;

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
      {/* 1. Audit Operations */}
      <Card className="relative overflow-hidden border-border/60 hover:border-primary/40 transition-all duration-200 shadow-xs">
        <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-emerald-500 to-teal-500" />
        <CardContent className="p-5 flex flex-col justify-between h-full space-y-4">
          <div className="flex items-start justify-between">
            <div>
              <p className="text-xs font-medium text-muted-foreground uppercase tracking-wider">
                Total Audits & Health
              </p>
              <div className="flex items-baseline gap-2 mt-1">
                <span className="text-3xl font-bold tracking-tight text-foreground">
                  {formatNumber(audits.totalAudits)}
                </span>
                <Badge
                  variant="secondary"
                  className="bg-emerald-50 text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-400 font-medium text-xs px-2 py-0.5"
                >
                  <TrendingUp className="size-3 mr-1 inline" />
                  {audits.completionRate}% Done
                </Badge>
              </div>
            </div>
            <div className="p-2.5 rounded-xl bg-emerald-50 text-emerald-600 dark:bg-emerald-950/50 dark:text-emerald-400">
              <ClipboardCheck className="size-5" />
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-border/50 text-xs">
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <span className="size-2 rounded-full bg-emerald-500" />
                Completed
              </span>
              <span className="font-semibold text-foreground">
                {formatNumber(audits.completedAudits)}
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <span className="size-2 rounded-full bg-indigo-500" />
                Active / Assigned
              </span>
              <span className="font-semibold text-foreground">
                {formatNumber(audits.activeAudits)}
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <span className="size-2 rounded-full bg-amber-500" />
                Pending Scheduling
              </span>
              <span className="font-semibold text-foreground">
                {formatNumber(audits.pendingAudits)}
              </span>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* 2. Financial Volume */}
      <Card className="relative overflow-hidden border-border/60 hover:border-primary/40 transition-all duration-200 shadow-xs">
        <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-blue-500 to-indigo-500" />
        <CardContent className="p-5 flex flex-col justify-between h-full space-y-4">
          <div className="flex items-start justify-between">
            <div>
              <p className="text-xs font-medium text-muted-foreground uppercase tracking-wider">
                Proforma Billing Volume
              </p>
              <div className="flex items-baseline gap-2 mt-1">
                <span className="text-3xl font-bold tracking-tight text-foreground">
                  {formatCurrency(financials.totalAmount)}
                </span>
              </div>
              <p className="text-xs text-muted-foreground mt-0.5">
                Gross with GST: {formatCurrency(financials.totalGrossAmount)}
              </p>
            </div>
            <div className="p-2.5 rounded-xl bg-blue-50 text-blue-600 dark:bg-blue-950/50 dark:text-blue-400">
              <IndianRupee className="size-5" />
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-border/50 text-xs">
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <Layers className="size-3.5 text-blue-500" />
                Total Proformas
              </span>
              <span className="font-semibold text-foreground">
                {formatNumber(financials.totalProformas)}
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <span className="size-2 rounded-full bg-blue-400" />
                GST Collected (18%)
              </span>
              <span className="font-semibold text-foreground">
                {formatCurrency(financials.totalGst)}
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <Sparkles className="size-3.5 text-indigo-500" />
                Audited Stock Value
              </span>
              <span className="font-semibold text-foreground">
                {formatCurrency(audits.totalStockValue)}
              </span>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* 3. Project Managers Command */}
      <Card className="relative overflow-hidden border-border/60 hover:border-primary/40 transition-all duration-200 shadow-xs">
        <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-violet-500 to-purple-500" />
        <CardContent className="p-5 flex flex-col justify-between h-full space-y-4">
          <div className="flex items-start justify-between">
            <div>
              <p className="text-xs font-medium text-muted-foreground uppercase tracking-wider">
                Project Managers
              </p>
              <div className="flex items-baseline gap-2 mt-1">
                <span className="text-3xl font-bold tracking-tight text-foreground">
                  {formatNumber(workforce.totalProjectManagers)}
                </span>
                <span className="text-xs font-medium text-muted-foreground">Active Leads</span>
              </div>
              <p className="text-xs text-muted-foreground mt-0.5">
                Avg ~{avgAuditsPerPm} audits per PM
              </p>
            </div>
            <div className="p-2.5 rounded-xl bg-violet-50 text-violet-600 dark:bg-violet-950/50 dark:text-violet-400">
              <Users2 className="size-5" />
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-border/50 text-xs">
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <Clock className="size-3.5 text-violet-500" />
                Active PM Workload
              </span>
              <span className="font-semibold text-foreground">
                {formatNumber(audits.activeAudits)} in progress
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <span className="size-2 rounded-full bg-violet-400" />
                Scheduled Backlog
              </span>
              <span className="font-semibold text-foreground">
                {formatNumber(audits.scheduledAudits)} queued
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <span className="size-2 rounded-full bg-purple-500" />
                Execution Ratio
              </span>
              <span className="font-semibold text-foreground">
                {audits.completionRate}%
              </span>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* 4. Ecosystem & Workforce */}
      <Card className="relative overflow-hidden border-border/60 hover:border-primary/40 transition-all duration-200 shadow-xs">
        <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-amber-500 to-orange-500" />
        <CardContent className="p-5 flex flex-col justify-between h-full space-y-4">
          <div className="flex items-start justify-between">
            <div>
              <p className="text-xs font-medium text-muted-foreground uppercase tracking-wider">
                Workforce & Reach
              </p>
              <div className="flex items-baseline gap-2 mt-1">
                <span className="text-3xl font-bold tracking-tight text-foreground">
                  {formatNumber(workforce.totalFieldWorkforce)}
                </span>
                <span className="text-xs font-medium text-muted-foreground">Auditors</span>
              </div>
              <p className="text-xs text-muted-foreground mt-0.5">
                {formatNumber(ecosystem.totalClients)} Clients • {formatNumber(ecosystem.totalCities)} Cities
              </p>
            </div>
            <div className="p-2.5 rounded-xl bg-amber-50 text-amber-600 dark:bg-amber-950/50 dark:text-amber-400">
              <Building2 className="size-5" />
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-border/50 text-xs">
            <div className="flex items-center justify-between text-muted-foreground">
              <span>Full-Time Employees</span>
              <span className="font-semibold text-foreground">
                {formatNumber(workforce.totalEmployees)}
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span>Freelancers / Vendors</span>
              <span className="font-semibold text-foreground">
                {formatNumber(workforce.totalFreelancers + workforce.totalVendors)}
              </span>
            </div>
            <div className="flex items-center justify-between text-muted-foreground">
              <span>Active Brands</span>
              <span className="font-semibold text-foreground">
                {formatNumber(ecosystem.totalBrands)}
              </span>
            </div>
          </div>
        </CardContent>
      </Card>
    </div>
  );
};
