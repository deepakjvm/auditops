import { useQuery } from "@tanstack/react-query";
import { BriefcaseBusiness, CalendarCheck, Clock } from "lucide-react";
import { format } from "date-fns";

import CardWithIcon from "../../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../../dataProvider";

interface AuditorDueAggregatesProps {
  filterValues?: Record<string, any>;
  onFilterChange?: (next: Record<string, any>) => void;
}

export const AuditorDueAggregates = ({
  filterValues,
  onFilterChange,
}: AuditorDueAggregatesProps) => {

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

  const todayFilterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: todayStr,
        to: todayStr,
      },
    })
  );

  return (
    <div className="mb-4 grid grid-cols-1 sm:grid-cols-3 gap-4">
      <div>
        <CardWithIcon
          to="/auditor/due?tab=overview"
          onClick={() => {
            if (filterValues?.scheduledDateRange) {
              const { scheduledDateRange: _range, ...rest } = filterValues;
              onFilterChange?.(rest);
            }
          }}
          icon={Clock}
          title="Running audits"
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
            onFilterChange?.({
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
          to="/auditor/due"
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
