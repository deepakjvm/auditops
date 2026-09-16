import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, CalendarCheck } from "lucide-react";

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

  if (isPending || !data) return null;

  return (
    <div className="mb-4 flex gap-4">
      <div className="w-1/4">
        <CardWithIcon
          to="#"
          icon={BriefcaseBusiness}
          title="Clients"
          subtitle={data.clientsCount}
        />
      </div>
      <div className="w-1/4">
        <CardWithIcon
          to="#"
          icon={CalendarCheck}
          title="Scheduled audits"
          subtitle={data.auditsCount}
        />
      </div>
    </div>
  );
};
