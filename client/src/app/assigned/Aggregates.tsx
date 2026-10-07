import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, CalendarCheck, CalendarClock, Clock } from "lucide-react";
import { format } from "date-fns";
import { useSearchParams } from "react-router";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const Aggregates = () => {
  const [searchParams] = useSearchParams();
  const currentTab = searchParams.get("tab") || "clients";
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["audits", "assigned", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/audits/assigned/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        todayCount?: number;
        dueCount?: number;
        upcomingCount?: number;
      };
    },
  });

  if (isPending || !data) return null;

  const todayStr = format(new Date(), "yyyy-MM-dd");
  const todayFilterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: todayStr,
        to: todayStr,
      },
    })
  );

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 mb-4">
      <CardWithIcon
        to="/audits/assigned?tab=clients"
        icon={BriefcaseBusiness}
        title="Clients"
        subtitle={data.clientsCount}
      />
      <CardWithIcon
        to="/audits/assigned?tab=overview"
        onClick={() => {
          if (currentTab === "overview" && listContext?.setFilters) {
            const next = { ...filterValues };
            delete next.scheduledDateRange;
            listContext.setFilters(next);
          }
        }}
        icon={CalendarClock}
        title="Upcoming"
        subtitle={data.upcomingCount ?? data.auditsCount}
        iconBgClass="bg-sky-100 dark:bg-sky-950/60"
        iconColorClass="text-sky-600 dark:text-sky-400"
        borderAccentClass="hover:border-sky-400 dark:hover:border-sky-600 border-t-2 border-t-sky-500"
      />
      <CardWithIcon
        to="/audits/assigned?tab=due"
        onClick={() => {
          if (currentTab === "due" && listContext?.setFilters) {
            const next = { ...filterValues };
            delete next.scheduledDateRange;
            listContext.setFilters(next);
          }
        }}
        icon={Clock}
        title="Due"
        subtitle={data.dueCount ?? 0}
        iconBgClass="bg-amber-100 dark:bg-amber-950/60"
        iconColorClass="text-amber-600 dark:text-amber-400"
        borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
      />
      <CardWithIcon
        to={`/audits/assigned?tab=due&filter=${todayFilterParam}`}
        onClick={() => {
          if (currentTab === "due" && listContext?.setFilters) {
            listContext.setFilters({
              ...filterValues,
              scheduledDateRange: {
                from: todayStr,
                to: todayStr,
              },
            });
          }
        }}
        icon={CalendarCheck}
        title="Due today"
        subtitle={data.todayCount ?? 0}
        iconBgClass="bg-purple-100 dark:bg-purple-950/60"
        iconColorClass="text-purple-600 dark:text-purple-400"
        borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
      />
    </div>
  );
};
