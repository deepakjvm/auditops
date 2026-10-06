import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Translate, usePermissions } from "ra-core";
import { Navigate } from "react-router";
import { Breadcrumb } from "@/components/admin";
import { DateRange } from "react-day-picker";
import { format } from "date-fns";

import { apiUrl, httpClient } from "../dataProvider";

import PendingAudits from "./PendingAudits";
import UnassignedAudits from "./UnassignedAudits";
import AssignedAudits from "./AssignedAudits";
import CompletedAudits from "./CompletedAudits";
import TodaysAudits from "./TodaysAudits";
import AuditsNext7Days from "./AuditsNext7Days";
import AuditStatusChart from "./AuditStatusChart";
import AuditsForNext7Days from "./AuditsForNext7Days";
import AuditsByCity from "./AuditsByCity";
import AuditsByClient from "./AuditsByClient";
import EmployeeWorkload from "./EmployeeWorkload";
import VendorWorkload from "./VendorWorkload";
import NeedsAttention from "./NeedsAttention";
import DateRangeFilter from "./DateRangeFilter";
import { AuditorDashboard } from "../auditor";

export const Dashboard = () => {
  const { permissions, isPending: isPermissionsPending } = usePermissions();
  const [dateRange, setDateRange] = useState<DateRange | undefined>();

  const isPm = !isPermissionsPending && permissions === "ROLE_PROJECT_MANAGER";

  const fromStr = dateRange?.from ? format(dateRange.from, "yyyy-MM-dd") : undefined;
  const toStr = dateRange?.to
    ? format(dateRange.to, "yyyy-MM-dd")
    : dateRange?.from
    ? format(dateRange.from, "yyyy-MM-dd")
    : undefined;
  const filterQuery = fromStr && toStr
    ? `?filter=${encodeURIComponent(JSON.stringify({ dateRange: { from: fromStr, to: toStr } }))}`
    : "";

  const pendingQry = useQuery({
    queryKey: ["pendingCnt"],
    enabled: isPm && !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/pending/count`);
      return json;
    },
  });
  const unassignedQry = useQuery({
    queryKey: ["unassignedCnt", fromStr, toStr],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/scheduled/count${filterQuery}`);
      return json;
    },
  });
  const assignedQry = useQuery({
    queryKey: ["assignedCnt", fromStr, toStr],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/assigned/count${filterQuery}`);
      return json;
    },
  });
  const completedQry = useQuery({
    queryKey: ["completedCnt", fromStr, toStr],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/completed/count${filterQuery}`);
      return json;
    },
  });
  const todayQry = useQuery({
    queryKey: ["todayCnt"],
    enabled: isPm && !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/todayCount`);
      return json;
    },
  });
  const next7DaysQry = useQuery({
    queryKey: ["auditsNext7Days"],
    enabled: isPm && !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/scheduled/next7DaysCnt`,
      );
      return json;
    },
  });

  if (!isPermissionsPending && permissions === "ROLE_ADMIN") {
    return <Navigate to="/employees" replace />;
  }

  if (!isPermissionsPending && permissions === "ROLE_AUDITOR") {
    return <AuditorDashboard />;
  }

  return (
    <>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            <Translate i18nKey="ra.page.dashboard">Home</Translate>
          </Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
        <h1 className="text-2xl font-bold tracking-tight">Audit dashboard</h1>
        <DateRangeFilter dateRange={dateRange} setDateRange={setDateRange} />
      </div>
      <div
        className={
          dateRange
            ? "grid grid-cols-1 sm:grid-cols-3 gap-4 mb-4"
            : "grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4 mb-4"
        }
      >
        {!dateRange && (
          <PendingAudits pendingCnt={pendingQry.data ?? 0} />
        )}
        <UnassignedAudits
          unassignedCnt={unassignedQry.data ?? 0}
          dateRange={dateRange}
        />
        <AssignedAudits
          assignedCnt={assignedQry.data ?? 0}
          dateRange={dateRange}
        />
        {!dateRange && (
          <TodaysAudits todayCnt={todayQry.data ?? 0} />
        )}
        {!dateRange && (
          <AuditsNext7Days next7DaysCnt={next7DaysQry.data ?? 0} />
        )}
        <CompletedAudits
          completedCnt={completedQry.data ?? 0}
          dateRange={dateRange}
        />
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <AuditStatusChart
            items={
              dateRange
                ? {
                    Unassigned: unassignedQry.data ?? 0,
                    Assigned: assignedQry.data ?? 0,
                  }
                : {
                    Pending: pendingQry.data ?? 0,
                    Unassigned: unassignedQry.data ?? 0,
                    Assigned: assignedQry.data ?? 0,
                    "Next 7 days": next7DaysQry.data ?? 0,
                  }
            }
          />
        </div>
        {!dateRange && (
          <div className="flex-1 min-w-0">
            <AuditsForNext7Days />
          </div>
        )}
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <AuditsByCity dateRange={dateRange} />
        </div>
        <div className="flex-1 min-w-0">
          <AuditsByClient dateRange={dateRange} />
        </div>
      </div>

      <div className="flex flex-col lg:flex-row gap-4 mb-4">
        <div className="flex-1 min-w-0">
          <EmployeeWorkload dateRange={dateRange} />
        </div>
        <div className="flex-1 min-w-0">
          <VendorWorkload dateRange={dateRange} />
        </div>
      </div>

      {!dateRange && (
        <div className="flex flex-col lg:flex-row gap-4 mb-4">
          <div className="flex-1 min-w-0">
            <NeedsAttention />
          </div>
          <div className="flex-1 min-w-0 hidden lg:block" />
        </div>
      )}
    </>
  );
};

export default Dashboard;
