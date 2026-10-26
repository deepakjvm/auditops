import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { usePermissions } from "ra-core";
import { Breadcrumb } from "@/components/admin";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { DateRange } from "react-day-picker";
import { addDays, format } from "date-fns";

import { apiUrl, httpClient } from "../dataProvider";

import PendingAudits from "./PendingAudits";
import UnassignedAudits from "./UnassignedAudits";
import AssignedAudits from "./AssignedAudits";
import CompletedAudits from "./CompletedAudits";
import TodaysAudits from "./TodaysAudits";
import TomorrowsAudits from "./TomorrowsAudits";
import AuditsNext7Days from "./AuditsNext7Days";
import AuditsOverview from "./AuditsOverview";
import AuditsByCity from "./AuditsByCity";
import AuditsByClient from "./AuditsByClient";
import EmployeeWorkload from "./EmployeeWorkload";
import VendorWorkload from "./VendorWorkload";
import NeedsAttention from "./NeedsAttention";
import DateRangeFilter from "./DateRangeFilter";

export const PmDashboard = () => {
  const { permissions, isPending: isPermissionsPending } = usePermissions();
  const isBusinessHead = !isPermissionsPending && permissions === "ROLE_BUSINESS_HEAD";

  const [dateRange, setDateRange] = useState<DateRange | undefined>();
  const [selectedPmId, setSelectedPmId] = useState<number | undefined>();

  const projectManagersQry = useQuery({
    queryKey: ["projectManagers"],
    enabled: isBusinessHead,
    queryFn: async (): Promise<Array<{ id: number; name: string; email: string }>> => {
      const { json } = await httpClient(`${apiUrl}/business-head/project-managers`);
      return json;
    },
  });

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
    const params = new URLSearchParams();
    if (Object.keys(filterObj).length > 0) {
      params.set("filter", JSON.stringify(filterObj));
    }
    if (selectedPmId) {
      params.set("pmId", String(selectedPmId));
    }
    const qs = params.toString();
    return qs ? `?${qs}` : "";
  };

  const filterQuery = buildQuery(fromStr && toStr ? { from: fromStr, to: toStr } : undefined);
  const pmOnlyQuery = buildQuery();

  const pendingQry = useQuery({
    queryKey: ["pendingCnt", selectedPmId],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/unscheduled/count${pmOnlyQuery}`);
      return json;
    },
  });
  const unassignedQry = useQuery({
    queryKey: ["unassignedCnt", fromStr, toStr, selectedPmId],
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/unassigned/count${filterQuery}`,
      );
      return json;
    },
  });
  const assignedQry = useQuery({
    queryKey: ["assignedCnt", fromStr, toStr, selectedPmId],
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/assigned/count${filterQuery}`,
      );
      return json;
    },
  });
  const completedQry = useQuery({
    queryKey: ["completedCnt", fromStr, toStr, selectedPmId],
    enabled: !!dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/completed/count${filterQuery}`,
      );
      return json;
    },
  });
  const todayQry = useQuery({
    queryKey: ["todayCnt", selectedPmId],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/todayCount${pmOnlyQuery}`);
      return json;
    },
  });
  const tomorrowQry = useQuery({
    queryKey: ["tomorrowCnt", selectedPmId],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      try {
        const { json } = await httpClient(`${apiUrl}/audits/tomorrowCount${pmOnlyQuery}`);
        return json;
      } catch {
        const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");
        const filterObj: Record<string, any> = {
          scheduledDateRange: {
            from: tomorrowStr,
            to: tomorrowStr,
          },
        };
        if (selectedPmId) {
          filterObj.pmId = selectedPmId;
        }
        const filterParam = encodeURIComponent(JSON.stringify(filterObj));
        const pmParam = selectedPmId ? `&pmId=${selectedPmId}` : "";
        const { json } = await httpClient(
          `${apiUrl}/audits/assigned/count?filter=${filterParam}${pmParam}`,
        );
        return json;
      }
    },
  });
  const next7DaysQry = useQuery({
    queryKey: ["auditsNext7Days", selectedPmId],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/unassigned/next7DaysCnt${pmOnlyQuery}`,
      );
      return json;
    },
  });

  return (
    <>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            Home
          </Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Audit dashboard</h1>
          {isBusinessHead && (
            <p className="text-xs text-muted-foreground mt-0.5">
              {selectedPmId
                ? `Filtered by Project Manager: ${projectManagersQry.data?.find((p) => p.id === selectedPmId)?.name || projectManagersQry.data?.find((p) => p.id === selectedPmId)?.email || "Selected PM"}`
                : "Aggregated view across all project managers"}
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
                  <SelectValue placeholder="All Project Managers" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All Project Managers</SelectItem>
                  {projectManagersQry.data?.map((pm) => (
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
            ? "grid grid-cols-1 sm:grid-cols-3 gap-4 mb-4"
            : "grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4 mb-4"
        }
      >
        {!dateRange && (
          <PendingAudits pendingCnt={pendingQry.data ?? 0} pmId={selectedPmId} />
        )}
        <UnassignedAudits
          unassignedCnt={unassignedQry.data ?? 0}
          dateRange={dateRange}
          pmId={selectedPmId}
        />
        <AssignedAudits
          assignedCnt={assignedQry.data ?? 0}
          dateRange={dateRange}
          pmId={selectedPmId}
        />
        {dateRange && (
          <CompletedAudits
            completedCnt={completedQry.data ?? 0}
            dateRange={dateRange}
            pmId={selectedPmId}
          />
        )}
        {!dateRange && (
          <TodaysAudits todayCnt={todayQry.data ?? 0} pmId={selectedPmId} />
        )}
        {!dateRange && (
          <TomorrowsAudits tomorrowCnt={tomorrowQry.data ?? 0} pmId={selectedPmId} />
        )}
        {!dateRange && (
          <AuditsNext7Days next7DaysCnt={next7DaysQry.data ?? 0} pmId={selectedPmId} />
        )}
      </div>

      <div className="w-full mb-4">
        <AuditsOverview dateRange={dateRange} pmId={selectedPmId} />
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <AuditsByCity dateRange={dateRange} pmId={selectedPmId} />
        </div>
        <div className="flex-1 min-w-0">
          <AuditsByClient dateRange={dateRange} pmId={selectedPmId} />
        </div>
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <EmployeeWorkload dateRange={dateRange} pmId={selectedPmId} />
        </div>
        <div className="flex-1 min-w-0">
          <VendorWorkload dateRange={dateRange} pmId={selectedPmId} />
        </div>
      </div>

      {!dateRange && (
        <div className="flex flex-col lg:flex-row gap-4 mb-4">
          <div className="flex-1 min-w-0">
            <NeedsAttention pmId={selectedPmId} />
          </div>
          <div className="flex-1 min-w-0 hidden lg:block" />
        </div>
      )}
    </>
  );
};

export default PmDashboard;
