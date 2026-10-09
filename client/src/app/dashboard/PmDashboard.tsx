import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Breadcrumb } from "@/components/admin";
import { DateRange } from "react-day-picker";
import { addDays, format } from "date-fns";

import { apiUrl, httpClient } from "../dataProvider";

import PendingAudits from "./PendingAudits";
import UnassignedAudits from "./UnassignedAudits";
import AssignedAudits from "./AssignedAudits";
import TodaysAudits from "./TodaysAudits";
import TomorrowsAudits from "./TomorrowsAudits";
import AuditsNext7Days from "./AuditsNext7Days";
import AuditStatusChart from "./AuditStatusChart";
import AuditsForNext7Days from "./AuditsForNext7Days";
import AuditsByCity from "./AuditsByCity";
import AuditsByClient from "./AuditsByClient";
import EmployeeWorkload from "./EmployeeWorkload";
import VendorWorkload from "./VendorWorkload";
import NeedsAttention from "./NeedsAttention";
import DateRangeFilter from "./DateRangeFilter";

export const PmDashboard = () => {
  const [dateRange, setDateRange] = useState<DateRange | undefined>();

  const fromStr = dateRange?.from
    ? format(dateRange.from, "yyyy-MM-dd")
    : undefined;
  const toStr = dateRange?.to
    ? format(dateRange.to, "yyyy-MM-dd")
    : dateRange?.from
      ? format(dateRange.from, "yyyy-MM-dd")
      : undefined;
  const filterQuery =
    fromStr && toStr
      ? `?filter=${encodeURIComponent(JSON.stringify({ dateRange: { from: fromStr, to: toStr } }))}`
      : "";

  const pendingQry = useQuery({
    queryKey: ["pendingCnt"],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/pending/count`);
      return json;
    },
  });
  const unassignedQry = useQuery({
    queryKey: ["unassignedCnt", fromStr, toStr],
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/scheduled/count${filterQuery}`,
      );
      return json;
    },
  });
  const assignedQry = useQuery({
    queryKey: ["assignedCnt", fromStr, toStr],
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/assigned/count${filterQuery}`,
      );
      return json;
    },
  });
  const todayQry = useQuery({
    queryKey: ["todayCnt"],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/todayCount`);
      return json;
    },
  });
  const tomorrowQry = useQuery({
    queryKey: ["tomorrowCnt"],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      try {
        const { json } = await httpClient(`${apiUrl}/audits/tomorrowCount`);
        return json;
      } catch {
        const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");
        const filterParam = encodeURIComponent(
          JSON.stringify({
            scheduledDateRange: {
              from: tomorrowStr,
              to: tomorrowStr,
            },
          }),
        );
        const { json } = await httpClient(
          `${apiUrl}/audits/assigned/count?filter=${filterParam}`,
        );
        return json;
      }
    },
  });
  const next7DaysQry = useQuery({
    queryKey: ["auditsNext7Days"],
    enabled: !dateRange,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/scheduled/next7DaysCnt`,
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
        <h1 className="text-2xl font-bold tracking-tight">Audit dashboard</h1>
        <DateRangeFilter dateRange={dateRange} setDateRange={setDateRange} />
      </div>
      <div
        className={
          dateRange
            ? "grid grid-cols-1 sm:grid-cols-2 gap-4 mb-4"
            : "grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4 mb-4"
        }
      >
        {!dateRange && <PendingAudits pendingCnt={pendingQry.data ?? 0} />}
        <UnassignedAudits
          unassignedCnt={unassignedQry.data ?? 0}
          dateRange={dateRange}
        />
        <AssignedAudits
          assignedCnt={assignedQry.data ?? 0}
          dateRange={dateRange}
        />
        {!dateRange && <TodaysAudits todayCnt={todayQry.data ?? 0} />}
        {!dateRange && <TomorrowsAudits tomorrowCnt={tomorrowQry.data ?? 0} />}
        {!dateRange && (
          <AuditsNext7Days next7DaysCnt={next7DaysQry.data ?? 0} />
        )}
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

export default PmDashboard;
