import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, CircleCheck, IndianRupee, PackageCheck } from "lucide-react";

import CardWithIcon from "../../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../../dataProvider";

export const AuditorCompletedAggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["auditor", "completed", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/auditor/completed/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        totalStockCounted: number;
        totalStockValueCounted: number;
      };
    },
  });

  if (isPending || !data) return null;

  const formatCurrency = (val: number) => {
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(val);
  };

  return (
    <div className="mb-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div>
        <CardWithIcon
          to="/auditor/completed?tab=overview"
          icon={CircleCheck}
          title="Completed audits"
          subtitle={data.auditsCount}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/auditor/completed?tab=clients"
          icon={BriefcaseBusiness}
          title="Clients"
          subtitle={data.clientsCount}
          iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
          iconColorClass="text-indigo-600 dark:text-indigo-400"
          borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/auditor/completed?tab=overview"
          icon={PackageCheck}
          title="Verified Stock Units"
          subtitle={data.totalStockCounted.toLocaleString("en-IN")}
          iconBgClass="bg-blue-100 dark:bg-blue-950/60"
          iconColorClass="text-blue-600 dark:text-blue-400"
          borderAccentClass="hover:border-blue-400 dark:hover:border-blue-600 border-t-2 border-t-blue-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/auditor/completed"
          icon={IndianRupee}
          title="Verified Stock Value"
          subtitle={formatCurrency(data.totalStockValueCounted)}
          iconBgClass="bg-teal-100 dark:bg-teal-950/60"
          iconColorClass="text-teal-600 dark:text-teal-400"
          borderAccentClass="hover:border-teal-400 dark:hover:border-teal-600 border-t-2 border-t-teal-500"
        />
      </div>
    </div>
  );
};
