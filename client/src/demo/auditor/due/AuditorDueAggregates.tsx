import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { AlertTriangle, BriefcaseBusiness, CalendarCheck, Clock } from "lucide-react";
import { format, subDays } from "date-fns";

import CardWithIcon from "../../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../../dataProvider";

export const AuditorDueAggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { scheduledDateRange, ...relevantFilterValues } = filterValues || {};

  const { data, isPending } = useQuery({
    queryKey: ["auditor", "due", "aggregates", relevantFilterValues],
    queryFn: async () => {
      const filterParam =
        relevantFilterValues && Object.keys(relevantFilterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(relevantFilterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/auditor/due/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        todayCount: number;
        overdueCount: number;
        storesCount: number;
        criticalOverdueCount?: number;
      };
    },
  });

  if (isPending || !data) return null;

  const todayStr = format(new Date(), "yyyy-MM-dd");
  const yesterdayStr = format(subDays(new Date(), 1), "yyyy-MM-dd");

  const todayFilterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: todayStr,
        to: todayStr,
      },
    })
  );

  const overdueFilterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        to: yesterdayStr,
      },
    })
  );

  return (
    <div className="mb-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div>
        <CardWithIcon
          to="/auditor/due?tab=overview"
          onClick={() => {
            if (filterValues?.scheduledDateRange) {
              const { scheduledDateRange: _range, ...rest } = filterValues;
              listContext?.setFilters?.(rest);
            }
          }}
          icon={Clock}
          title="Due audits"
          subtitle={data.auditsCount}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
        />
      </div>
      <div>
        <CardWithIcon
          to={`/auditor/due?tab=overview&filter=${todayFilterParam}`}
          onClick={() => {
            listContext?.setFilters?.({
              ...filterValues,
              scheduledDateRange: {
                from: todayStr,
                to: todayStr,
              },
            });
          }}
          icon={CalendarCheck}
          title="Due today"
          subtitle={data.todayCount}
          iconBgClass="bg-purple-100 dark:bg-purple-950/60"
          iconColorClass="text-purple-600 dark:text-purple-400"
          borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
        />
      </div>
      <div>
        <CardWithIcon
          to={`/auditor/due?tab=overview&filter=${overdueFilterParam}`}
          onClick={() => {
            listContext?.setFilters?.({
              ...filterValues,
              scheduledDateRange: {
                from: undefined,
                to: yesterdayStr,
              },
            });
          }}
          icon={AlertTriangle}
          title="Overdue"
          subtitle={
            <div className="flex items-center justify-end gap-1.5">
              <span>{data.overdueCount}</span>
              {!!data.criticalOverdueCount && data.criticalOverdueCount > 0 && (
                <span
                  className="text-[11px] font-semibold px-1.5 py-0.5 rounded bg-red-100 text-red-700 dark:bg-red-950/80 dark:text-red-300 border border-red-300 dark:border-red-800 flex items-center gap-1"
                  title={`${data.criticalOverdueCount} audits were scheduled 3 or more days ago`}
                >
                  <AlertTriangle className="size-2.5 text-red-600 dark:text-red-400" />
                  {data.criticalOverdueCount} critical (3+ days)
                </span>
              )}
            </div>
          }
          iconBgClass="bg-rose-100 dark:bg-rose-950/60"
          iconColorClass="text-rose-600 dark:text-rose-400"
          borderAccentClass={
            (data.criticalOverdueCount || 0) > 0
              ? "hover:border-red-500 dark:hover:border-red-600 border-t-2 border-t-red-600 shadow-xs"
              : "hover:border-rose-400 dark:hover:border-rose-600 border-t-2 border-t-rose-500"
          }
        />
      </div>
      <div>
        <CardWithIcon
          to="/auditor/due?tab=clients"
          icon={BriefcaseBusiness}
          title="Clients"
          subtitle={data.clientsCount}
          iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
          iconColorClass="text-indigo-600 dark:text-indigo-400"
          borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
        />
      </div>
    </div>
  );
};
