import React, { useState } from "react";
import { Link } from "react-router";
import { usePermissions, useGetIdentity } from "ra-core";
import { CalendarRange } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { Breadcrumb } from "@/components/admin";
import AuditorAssignmentGantt from "@/app/dashboard/AuditorAssignmentGantt";
import DateRangeFilter from "@/app/dashboard/DateRangeFilter";

export const InternalAuditorsSchedulePage: React.FC = () => {
  const { permissions, isPending: isPermissionsPending } = usePermissions();
  const { data: identity } = useGetIdentity();
  const isBusinessHead = !isPermissionsPending && permissions === "ROLE_BUSINESS_HEAD";
  const isOyoPm = Boolean(identity?.isOyo);

  const [dateRange, setDateRange] = useState<DateRange | undefined>();

  return (
    <div className="flex-1 w-full space-y-4 p-4 md:p-6 max-w-7xl mx-auto">
      {/* Breadcrumb Navigation */}
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Internal Auditors Schedule</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      {/* Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 pb-2 border-b">
        <div>
          <div className="flex items-center gap-2">
            <CalendarRange className="size-6 text-primary" />
            <h1 className="text-2xl font-bold tracking-tight text-foreground">
              Internal Auditors Schedule
            </h1>
          </div>
          <p className="text-xs text-muted-foreground mt-1">
            Gantt assignment timelines and real-time availability of internal auditors for scheduling audits.
          </p>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <DateRangeFilter
            dateRange={dateRange}
            setDateRange={setDateRange}
          />
        </div>
      </div>

      {/* Schedule Gantt Chart */}
      <AuditorAssignmentGantt
        isBusinessHead={isBusinessHead}
        isOyoPm={isOyoPm}
        dateRange={dateRange}
      />
    </div>
  );
};

export default InternalAuditorsSchedulePage;
