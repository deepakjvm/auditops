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
        `${apiUrl}/audits/unassigned/aggregates${filterParam}`
      );
      return json as { clientsCount: number; auditsCount: number };
    },
  });

  const { data: missedCount } = useQuery({
    queryKey: ["audits/unassigned", "missedCount"],
    queryFn: async () => {
      try {
        const { json } = await httpClient(`${apiUrl}/audits/unassigned/missedCount`);
        return typeof json === "number" ? json : 0;
      } catch {
        return 0;
      }
    },
    refetchInterval: 30000,
  });

  if (isPending || !data) return null;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 mb-4">
      <CardWithIcon
        to="/audits/unassigned?tab=clients"
        icon={BriefcaseBusiness}
        title="Clients"
        subtitle={data.clientsCount}
      />
      <CardWithIcon
        to="/audits/unassigned?tab=overview"
        icon={CalendarCheck}
        title="Unassigned audits"
        subtitle={data.auditsCount}
      />
      {typeof missedCount === "number" && missedCount > 0 && (
        <CardWithIcon
          to="/audits/unassigned?tab=missed"
          icon={AlertTriangle}
          title="Missed audits"
          subtitle={missedCount}
          iconBgClass="bg-rose-100 dark:bg-rose-950/60"
          iconColorClass="text-rose-600 dark:text-rose-400"
          borderAccentClass="border-rose-200 dark:border-rose-900/50"
        />
      )}
    </div>
  );
};
