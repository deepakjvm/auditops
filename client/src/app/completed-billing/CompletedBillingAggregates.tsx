import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { BriefcaseBusiness, CheckCircle2, IndianRupee, PackageCheck } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const CompletedBillingAggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["pm", "completedBilling", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/audits/completed-billing/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        totalApprovedAmount: number;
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
          to="/audits/completed-billing?tab=overview"
          icon={CheckCircle2}
          title="Completed Billing Audits"
          subtitle={data.auditsCount}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/audits/completed-billing?tab=clients"
          icon={BriefcaseBusiness}
          title="Clients"
          subtitle={data.clientsCount}
          iconBgClass="bg-blue-100 dark:bg-blue-950/60"
          iconColorClass="text-blue-600 dark:text-blue-400"
          borderAccentClass="hover:border-blue-400 dark:hover:border-blue-600 border-t-2 border-t-blue-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/audits/completed-billing?tab=overview"
          icon={IndianRupee}
          title="Approved Reimbursements"
          subtitle={formatCurrency(data.totalApprovedAmount || 0)}
          iconBgClass="bg-violet-100 dark:bg-violet-950/60"
          iconColorClass="text-violet-600 dark:text-violet-400"
          borderAccentClass="hover:border-violet-400 dark:hover:border-violet-600 border-t-2 border-t-violet-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/audits/completed-billing?tab=overview"
          icon={PackageCheck}
          title="Verified Stock Value"
          subtitle={formatCurrency(data.totalStockValueCounted || 0)}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
        />
      </div>
    </div>
  );
};
