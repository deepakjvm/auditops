import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, Ban } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const Aggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["audits", "cancelled", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/audits/cancelled/aggregates${filterParam}`
      );
      return json as { clientsCount: number; auditsCount: number };
    },
  });

  if (isPending || !data) return null;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 mb-4">
      <CardWithIcon
        to="/audits/cancelled?tab=clients"
        icon={BriefcaseBusiness}
        title="Clients"
        subtitle={data.clientsCount}
      />
      <CardWithIcon
        to="/audits/cancelled?tab=overview"
        icon={Ban}
        title="Cancelled audits"
        subtitle={data.auditsCount}
      />
    </div>
  );
};
