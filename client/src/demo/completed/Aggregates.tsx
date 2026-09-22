import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, CalendarCheck } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const Aggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["audits", "completed", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/audits/completed/aggregates${filterParam}`
      );
      return json as { clientsCount: number; auditsCount: number };
    },
  });

  if (isPending || !data) return null;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 mb-4">
      <CardWithIcon
        to="/audits/completed?tab=clients"
        icon={BriefcaseBusiness}
        title="Clients"
        subtitle={data.clientsCount}
      />
      <CardWithIcon
        to="/audits/completed?tab=overview"
        icon={CalendarCheck}
        title="Completed audits"
        subtitle={data.auditsCount}
      />
    </div>
  );
};
