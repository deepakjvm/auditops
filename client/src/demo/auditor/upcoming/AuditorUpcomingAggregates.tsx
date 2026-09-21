import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, CalendarCheck, CalendarClock } from "lucide-react";
import { format } from "date-fns";

import CardWithIcon from "../../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../../dataProvider";

export const AuditorUpcomingAggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  // Exclude scheduledDateRange from aggregates calculation so filtering by "Due today"
  // or a date range does not nullify the total upcoming audits and clients count
  const { scheduledDateRange, ...relevantFilterValues } = filterValues || {};

  const { data, isPending } = useQuery({
    queryKey: ["auditor", "upcoming", "aggregates", relevantFilterValues],
    queryFn: async () => {
      const filterParam =
        relevantFilterValues && Object.keys(relevantFilterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(relevantFilterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/auditor/upcoming/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        todayCount: number;
        storesCount: number;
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
          to="/auditor/upcoming?tab=overview"
          onClick={() => {
            if (filterValues?.scheduledDateRange) {
              const { scheduledDateRange: _range, ...rest } = filterValues;
              listContext?.setFilters?.(rest);
            }
          }}
          icon={CalendarClock}
          title="Upcoming audits"
          subtitle={data.auditsCount}
          iconBgClass="bg-sky-100 dark:bg-sky-950/60"
          iconColorClass="text-sky-600 dark:text-sky-400"
          borderAccentClass="hover:border-sky-400 dark:hover:border-sky-600 border-t-2 border-t-sky-500"
        />
      </div>
      <div>
        <CardWithIcon
          to={`/auditor/upcoming?tab=overview&filter=${todayFilterParam}`}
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
          to="/auditor/upcoming?tab=clients"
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
