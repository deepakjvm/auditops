import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, Clock3, DollarSign } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const Aggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["proformas", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/proformas/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        totalAmount: number;
      };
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
          icon={Clock3}
          title="Audits"
          subtitle={data.auditsCount}
        />
      </div>
      <div className="w-1/4">
        <CardWithIcon
          to="#"
          icon={DollarSign}
          title="Total amount"
          subtitle={new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR",
            maximumFractionDigits: 0,
          }).format(data.totalAmount)}
        />
      </div>
    </div>
  );
};
