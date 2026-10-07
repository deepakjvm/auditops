import { useQuery } from "@tanstack/react-query";
import { useListContext } from "ra-core";
import { AlertCircle, Clock, FileClock, IndianRupee } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";

export const AuditorBillingAggregates = () => {
  const listContext = useListContext();
  const filterValues = listContext?.filterValues;

  const { data, isPending } = useQuery({
    queryKey: ["pm", "billing", "aggregates", filterValues],
    queryFn: async () => {
      const filterParam =
        filterValues && Object.keys(filterValues).length > 0
          ? `?filter=${encodeURIComponent(JSON.stringify(filterValues))}`
          : "";
      const { json } = await httpClient(
        `${apiUrl}/audits/billing/aggregates${filterParam}`
      );
      return json as {
        clientsCount: number;
        auditsCount: number;
        pendingApprovalCount: number;
        disputedCount: number;
        disputedSentCount?: number;
        disputedRespondedCount?: number;
        notSubmittedCount: number;
        totalClaimAmount: number;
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
          to="/audits/billing?tab=overview"
          icon={Clock}
          title="Pending PM Approval"
          subtitle={data.pendingApprovalCount}
          iconBgClass="bg-blue-100 dark:bg-blue-950/60"
          iconColorClass="text-blue-600 dark:text-blue-400"
          borderAccentClass="hover:border-blue-400 dark:hover:border-blue-600 border-t-2 border-t-blue-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/audits/billing?tab=not-received"
          icon={FileClock}
          title="Not Received"
          subtitle={data.notSubmittedCount}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/audits/billing?tab=disputed"
          icon={AlertCircle}
          title="Disputed Claims"
          subtitle={data.disputedCount}
          iconBgClass="bg-rose-100 dark:bg-rose-950/60"
          iconColorClass="text-rose-600 dark:text-rose-400"
          borderAccentClass="hover:border-rose-400 dark:hover:border-rose-600 border-t-2 border-t-rose-500"
        />
      </div>
      <div>
        <CardWithIcon
          to="/audits/billing"
          icon={IndianRupee}
          title="Total Active Claims"
          subtitle={formatCurrency(data.totalClaimAmount || 0)}
          iconBgClass="bg-purple-100 dark:bg-purple-950/60"
          iconColorClass="text-purple-600 dark:text-purple-400"
          borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
        />
      </div>
    </div>
  );
};
