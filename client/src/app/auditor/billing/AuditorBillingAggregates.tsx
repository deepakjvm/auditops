import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { AlertCircle, BriefcaseBusiness, IndianRupee, ReceiptText } from "lucide-react";

import CardWithIcon from "../../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../../dataProvider";

export const AuditorBillingAggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["auditor", "billing", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/auditor/billing/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        totalStockCounted: number;
        totalStockValueCounted: number;
        disputedAuditsCount?: number;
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
          to="/auditor/billing?tab=overview"
          icon={ReceiptText}
          title="Audits for Billing"
          subtitle={data.auditsCount}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/auditor/billing?tab=clients"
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
          to="/auditor/billing?tab=disputed"
          icon={AlertCircle}
          title="Disputed Audits"
          subtitle={data.disputedAuditsCount ?? 0}
          iconBgClass="bg-rose-100 dark:bg-rose-950/60"
          iconColorClass="text-rose-600 dark:text-rose-400"
          borderAccentClass="hover:border-rose-400 dark:hover:border-rose-600 border-t-2 border-t-rose-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/auditor/billing"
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
