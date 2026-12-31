import { Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { apiUrl, httpClient } from "../dataProvider";
import { Breadcrumb } from "@/components/admin";
import { CardWithIcon } from "../dashboard/CardWithIcon";
import { addDays, format } from "date-fns";
import {
  CalendarClock,
  CheckCircle2,
  ClipboardPenLine,
  Clock,
  ReceiptText,
} from "lucide-react";

export const AuditorDashboard = () => {
  // Fetch auditor profile & stats
  const profileQry = useQuery({
    queryKey: ["auditorProfile"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/profile`);
      return json;
    },
  });

  const stats = profileQry.data?.stats;

  const today = new Date();
  const todayStr = format(today, "yyyy-MM-dd");
  const next7Days = addDays(today, 7);

  const next7DaysFilterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: todayStr,
        to: format(next7Days, "yyyy-MM-dd"),
      },
    })
  );

  return (
    <>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/auditor/running">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            Dashboard
          </Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="p-4 md:p-6 space-y-6 max-w-7xl mx-auto">
      {/* KPI Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-5 gap-4 mb-4">
        <CardWithIcon
          to="/auditor/upcoming"
          icon={CalendarClock}
          title="Assigned"
          subtitle={stats?.assignedCount ?? 0}
          iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
          iconColorClass="text-indigo-600 dark:text-indigo-400"
          borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
        />
        <CardWithIcon
          to="/auditor/running"
          icon={Clock}
          title="Running audits"
          subtitle={stats?.runningCount ?? stats?.todayCount ?? 0}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
        />
        <CardWithIcon
          to={`/auditor/upcoming?tab=overview&filter=${next7DaysFilterParam}`}
          icon={ClipboardPenLine}
          title="Next 7 days"
          subtitle={stats?.next7DaysCount ?? 0}
          iconBgClass="bg-teal-100 dark:bg-teal-950/60"
          iconColorClass="text-teal-600 dark:text-teal-400"
          borderAccentClass="hover:border-teal-400 dark:hover:border-teal-600 border-t-2 border-t-teal-500"
        />
        <CardWithIcon
          to="/auditor/billing"
          icon={ReceiptText}
          title="Billing"
          subtitle={stats?.billingCount ?? 0}
          iconBgClass="bg-purple-100 dark:bg-purple-950/60"
          iconColorClass="text-purple-600 dark:text-purple-400"
          borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
        />
        <CardWithIcon
          to="/auditor/completed"
          icon={CheckCircle2}
          title="Completed audits"
          subtitle={stats?.completedCount ?? 0}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
        />
      </div>
    </div>
    </>
  );
};
