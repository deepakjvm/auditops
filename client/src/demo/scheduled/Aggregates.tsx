import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { AlertTriangle, BriefcaseBusiness, CalendarCheck } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const Aggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["audits", "scheduled", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/audits/scheduled/aggregates${filterParam}`
      );
      return json as { clientsCount: number; auditsCount: number };
    },
  });

  const { data: missedCount } = useQuery({
    queryKey: ["audits/scheduled", "missedCount"],
    queryFn: async () => {
      try {
        const { json } = await httpClient(`${apiUrl}/audits/scheduled/missedCount`);
        return typeof json === "number" ? json : 0;
      } catch {
        return 0;
      }
    },
    refetchInterval: 30000,
  });

  if (isPending || !data) return null;

  return (
    <div className="mb-4 flex gap-4">
      <div className="w-1/4">
        <CardWithIcon
          to="/audits/scheduled?tab=clients"
          icon={BriefcaseBusiness}
          title="Clients"
          subtitle={data.clientsCount}
        />
      </div>
      <div className="w-1/4">
        <CardWithIcon
          to="/audits/scheduled?tab=overview"
          icon={CalendarCheck}
          title="Scheduled audits"
          subtitle={data.auditsCount}
        />
      </div>
      {typeof missedCount === "number" && missedCount > 0 && (
        <div className="w-1/4">
          <CardWithIcon
            to="/audits/scheduled?tab=missed"
            icon={AlertTriangle}
            title="Missed audits"
            subtitle={missedCount}
            iconBgClass="bg-rose-100 dark:bg-rose-950/60"
            iconColorClass="text-rose-600 dark:text-rose-400"
            borderAccentClass="border-rose-200 dark:border-rose-900/50"
          />
        </div>
      )}
    </div>
  );
};
