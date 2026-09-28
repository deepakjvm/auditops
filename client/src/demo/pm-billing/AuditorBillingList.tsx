import { useSearchParams } from "react-router";
import { useQuery } from "@tanstack/react-query";

import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import { AuditorBillingGroupByClient } from "./AuditorBillingGroupByClient";
import { AuditorBillingOverview } from "./AuditorBillingOverview";
import { AuditorBillingNotReceived } from "./AuditorBillingNotReceived";
import { AuditorBillingDisputed } from "./AuditorBillingDisputed";
import { apiUrl, httpClient } from "../dataProvider";

export const AuditorBillingList = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const activeTab =
    tabParam === "clients"
      ? "clients"
      : tabParam === "not-received"
        ? "not-received"
        : tabParam === "disputed"
          ? "disputed"
          : "overview";

  const { data: aggregates } = useQuery({
    queryKey: ["pm", "billing", "aggregates", "tabCounts"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/audits/billing/aggregates`);
      return json as { disputedCount?: number; notSubmittedCount?: number; pendingApprovalCount?: number };
    },
    staleTime: 10000,
  });

  const handleTabChange = (value: string) => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.set("tab", value);
        return next;
      },
      { replace: true }
    );
  };

  const disputedCount = aggregates?.disputedCount ?? 0;
  const notSubmittedCount = aggregates?.notSubmittedCount ?? 0;

  return (
    <Tabs value={activeTab} onValueChange={handleTabChange}>
      <TabsList>
        <TabsTrigger value="overview">Overview</TabsTrigger>
        <TabsTrigger value="not-received" className="gap-1.5 font-medium">
          <span>Not received</span>
          {notSubmittedCount > 0 && (
            <Badge
              variant="secondary"
              className="px-1.5 py-0 text-[10px] font-bold rounded-full h-4 min-w-4 flex items-center justify-center bg-amber-100 dark:bg-amber-900/60 text-amber-800 dark:text-amber-200 border-none"
            >
              {notSubmittedCount}
            </Badge>
          )}
        </TabsTrigger>
        <TabsTrigger value="clients">Group by Client</TabsTrigger>
        <TabsTrigger value="disputed" className="gap-1.5 font-medium">
          <span>Disputed</span>
          {disputedCount > 0 && (
            <Badge
              variant="destructive"
              className="px-1.5 py-0 text-[10px] font-bold rounded-full h-4 min-w-4 flex items-center justify-center bg-rose-600 text-white border-none"
            >
              {disputedCount}
            </Badge>
          )}
        </TabsTrigger>
      </TabsList>
      <TabsContent value="overview">
        <AuditorBillingOverview />
      </TabsContent>
      <TabsContent value="not-received">
        <AuditorBillingNotReceived />
      </TabsContent>
      <TabsContent value="clients">
        <AuditorBillingGroupByClient />
      </TabsContent>
      <TabsContent value="disputed">
        <AuditorBillingDisputed />
      </TabsContent>
    </Tabs>
  );
};
