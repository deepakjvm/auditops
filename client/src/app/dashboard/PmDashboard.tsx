import { useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { useGetIdentity, usePermissions } from "ra-core";
import { Breadcrumb } from "@/components/admin";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import { Building2, Store } from "lucide-react";
import { DateRange } from "react-day-picker";
import { format } from "date-fns";

import { apiUrl, httpClient } from "../dataProvider";

import PendingAudits from "./PendingAudits";
import UnscheduledAudits from "./UnscheduledAudits";
import UnassignedAudits from "./UnassignedAudits";
import CompletedAudits from "./CompletedAudits";
import TodaysAudits from "./TodaysAudits";
import TomorrowsAudits from "./TomorrowsAudits";
import RescheduledAuditsCard from "./RescheduledAuditsCard";
import AuditsOverview from "./AuditsOverview";
import AuditsByCity from "./AuditsByCity";
import AuditsByClient from "./AuditsByClient";
import EmployeeWorkload from "./EmployeeWorkload";
import VendorWorkload from "./VendorWorkload";
import FreelancerWorkload from "./FreelancerWorkload";
import NeedsAttention from "./NeedsAttention";
import DateRangeFilter from "./DateRangeFilter";

export const PmDashboard = () => {
  const { permissions, isPending: isPermissionsPending } = usePermissions();
  const { data: identity } = useGetIdentity();
  const isBusinessHead = !isPermissionsPending && permissions === "ROLE_BUSINESS_HEAD";
  const isOyo = Boolean(identity?.isOyo);

  const [searchParams, setSearchParams] = useSearchParams();
  const urlDashboard = searchParams.get("dashboard");
  // Default to "retail": "Let Retail dashboard be the initially opened one."
  const bhDashboardType: "retail" | "oyo" = urlDashboard === "oyo" ? "oyo" : "retail";

  const effectiveIsOyo = isBusinessHead ? bhDashboardType === "oyo" : isOyo;

  const [dateRange, setDateRange] = useState<DateRange | undefined>();
  const [selectedPmId, setSelectedPmId] = useState<number | undefined>();

  const handleDashboardChange = (val: "retail" | "oyo") => {
    setSelectedPmId(undefined);
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        if (val === "oyo") {
          next.set("dashboard", "oyo");
        } else {
          next.delete("dashboard");
        }
        next.delete("pmId");
        return next;
      },
      { replace: true }
    );
  };

  const projectManagersQry = useQuery({
    queryKey: ["projectManagers", "dropdown"],
    enabled: isBusinessHead,
    queryFn: async (): Promise<Array<{ id: number; name: string; email: string; isOyo?: boolean }>> => {
      const params = new URLSearchParams({
        range: JSON.stringify([0, 99]),
        sort: JSON.stringify(["name", "ASC"]),
      });
      const { json } = await httpClient(`${apiUrl}/project-managers?${params.toString()}`);
      return Array.isArray(json) ? json : [];
    },
    staleTime: 5 * 60_000,
  });

  const relevantPms = useMemo(() => {
    return (projectManagersQry.data || []).filter((pm) =>
      effectiveIsOyo ? Boolean(pm.isOyo) : !Boolean(pm.isOyo)
    );
  }, [projectManagersQry.data, effectiveIsOyo]);

  const fromStr = dateRange?.from
    ? format(dateRange.from, "yyyy-MM-dd")
    : undefined;
  const toStr = dateRange?.to
    ? format(dateRange.to, "yyyy-MM-dd")
    : dateRange?.from
      ? format(dateRange.from, "yyyy-MM-dd")
      : undefined;

  const buildQuery = (dateRangeFilter?: { from: string; to: string }) => {
    const filterObj: Record<string, any> = {};
    if (dateRangeFilter) {
      filterObj.dateRange = dateRangeFilter;
    }
    if (selectedPmId) {
      filterObj.pmId = selectedPmId;
    }
    filterObj.isOyo = effectiveIsOyo;
    const params = new URLSearchParams();
    params.set("filter", JSON.stringify(filterObj));
    if (selectedPmId) {
      params.set("pmId", String(selectedPmId));
    }
    params.set("isOyo", String(effectiveIsOyo));
    const qs = params.toString();
    return qs ? `?${qs}` : "";
  };

  const filterQuery = buildQuery(fromStr && toStr ? { from: fromStr, to: toStr } : undefined);

  interface DashboardStats {
    pendingCount: number;
    unscheduledCount: number;
    unassignedCount: number;
    todayCount: number;
    tomorrowCount: number;
    completedCount: number;
    rescheduledCount: number;
    unassignedWithin2Days: number;
    unscheduledFor7Days: number;
  }

  const statsQry = useQuery({
    queryKey: ["dashboardStats", fromStr, toStr, selectedPmId, effectiveIsOyo],
    queryFn: async (): Promise<DashboardStats> => {
      const { json } = await httpClient(`${apiUrl}/dashboard/stats${filterQuery}`);
      return json;
    },
    staleTime: 60_000,
  });
  const stats = statsQry.data;

  return (
    <>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            Home
          </Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      {/* BH Dashboard Selector: Retail Dashboard vs Oyo Dashboard */}
      {isBusinessHead && (
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 bg-muted/40 p-2.5 rounded-xl border mb-4 shadow-2xs">
          <Tabs
            value={bhDashboardType}
            onValueChange={(val) => handleDashboardChange(val as "retail" | "oyo")}
            className="w-full sm:w-auto"
          >
            <TabsList className="grid grid-cols-2 w-full sm:w-[340px] h-9">
              <TabsTrigger value="retail" className="flex items-center gap-2 text-xs font-medium">
                <Store className="size-3.5" />
                <span>Retail Dashboard</span>
              </TabsTrigger>
              <TabsTrigger value="oyo" className="flex items-center gap-2 text-xs font-medium">
                <Building2 className="size-3.5" />
                <span>Oyo Dashboard</span>
              </TabsTrigger>
            </TabsList>
          </Tabs>

          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground hidden md:inline">
              Active Scope:
            </span>
            <Badge variant={effectiveIsOyo ? "destructive" : "secondary"} className="text-xs font-medium">
              {effectiveIsOyo ? "Oyo Hotels Pool" : "Retail Brands Pool"}
            </Badge>
          </div>
        </div>
      )}

      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">
            {isBusinessHead
              ? effectiveIsOyo
                ? "Oyo audit dashboard"
                : "Retail audit dashboard"
              : effectiveIsOyo
                ? "Oyo audit dashboard"
                : "Audit dashboard"}
          </h1>
          {isBusinessHead && (
            <p className="text-xs text-muted-foreground mt-0.5">
              {selectedPmId
                ? `Filtered by Project Manager: ${relevantPms.find((p) => p.id === selectedPmId)?.name || relevantPms.find((p) => p.id === selectedPmId)?.email || "Selected PM"}`
                : effectiveIsOyo
                  ? "Aggregated view across all Oyo hotel audits and Oyo project managers"
                  : "Aggregated view across all retail brand audits and retail project managers"}
            </p>
          )}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {isBusinessHead && (
            <div className="flex items-center gap-2">
              <span className="text-sm font-medium text-muted-foreground whitespace-nowrap">
                PM:
              </span>
              <Select
                value={selectedPmId !== undefined ? String(selectedPmId) : "all"}
                onValueChange={(val) => {
                  setSelectedPmId(val === "all" ? undefined : Number(val));
                }}
              >
                <SelectTrigger className="w-[190px] h-9">
                  <SelectValue
                    placeholder={
                      effectiveIsOyo ? "All Oyo PMs" : "All Retail PMs"
                    }
                  />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">
                    {effectiveIsOyo ? "All Oyo Project Managers" : "All Retail Project Managers"}
                  </SelectItem>
                  {relevantPms.map((pm) => (
                    <SelectItem key={pm.id} value={String(pm.id)}>
                      {pm.name || pm.email}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          )}
          <DateRangeFilter dateRange={dateRange} setDateRange={setDateRange} />
        </div>
      </div>
      <div
        className={
          dateRange
            ? isBusinessHead
              ? "grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 mb-4"
              : "grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4 mb-4"
            : "grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4 mb-4"
        }
      >
        <PendingAudits
          pendingCnt={stats?.pendingCount ?? 0}
          dateRange={dateRange}
          pmId={selectedPmId}
          isOyo={isBusinessHead ? effectiveIsOyo : undefined}
        />
        {!dateRange && (
          <UnscheduledAudits
            unscheduledCnt={stats?.unscheduledCount ?? 0}
            pmId={selectedPmId}
            isOyo={isBusinessHead ? effectiveIsOyo : undefined}
          />
        )}
        <UnassignedAudits
          unassignedCnt={stats?.unassignedCount ?? 0}
          dateRange={dateRange}
          pmId={selectedPmId}
          isOyo={isBusinessHead ? effectiveIsOyo : undefined}
        />
        {!dateRange && (
          <TodaysAudits
            todayCnt={stats?.todayCount ?? 0}
            pmId={selectedPmId}
            isOyo={isBusinessHead ? effectiveIsOyo : undefined}
          />
        )}
        {!dateRange && !isBusinessHead && (
          <TomorrowsAudits
            tomorrowCnt={stats?.tomorrowCount ?? 0}
            pmId={selectedPmId}
          />
        )}
        <CompletedAudits
          completedCnt={stats?.completedCount ?? 0}
          dateRange={dateRange}
          pmId={selectedPmId}
          isOyo={isBusinessHead ? effectiveIsOyo : undefined}
        />
        {isBusinessHead && (
          <RescheduledAuditsCard
            rescheduledCnt={stats?.rescheduledCount ?? 0}
            dateRange={dateRange}
            pmId={selectedPmId}
            isOyo={effectiveIsOyo}
          />
        )}
      </div>

      <div className="w-full mb-4">
        <AuditsOverview
          dateRange={dateRange}
          pmId={selectedPmId}
          isOyo={effectiveIsOyo}
        />
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <AuditsByCity dateRange={dateRange} pmId={selectedPmId} isOyo={effectiveIsOyo} />
        </div>
        {!effectiveIsOyo && (
          <div className="flex-1 min-w-0">
            <AuditsByClient dateRange={dateRange} pmId={selectedPmId} />
          </div>
        )}
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <EmployeeWorkload dateRange={dateRange} pmId={selectedPmId} isOyo={effectiveIsOyo} />
        </div>
        <div className="flex-1 min-w-0">
          <VendorWorkload dateRange={dateRange} pmId={selectedPmId} isOyo={effectiveIsOyo} />
        </div>
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <FreelancerWorkload dateRange={dateRange} pmId={selectedPmId} isOyo={effectiveIsOyo} />
        </div>
        {!dateRange ? (
          <div className="flex-1 min-w-0">
            <NeedsAttention
              pmId={selectedPmId}
              isOyo={effectiveIsOyo}
              initialScheduled2={stats?.unassignedWithin2Days}
              initialPending7={stats?.unscheduledFor7Days}
            />
          </div>
        ) : (
          <div className="flex-1 min-w-0 hidden lg:block" />
        )}
      </div>
    </>
  );
};

export default PmDashboard;
