import { Breadcrumb } from "@/components/admin";
import { Link, useSearchParams } from "react-router";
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
import { AuditorBillingDisputed } from "./AuditorBillingDisputed";
import { apiUrl, httpClient } from "../../dataProvider";

export const AuditorBillingList = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const activeTab =
    tabParam === "clients"
      ? "clients"
      : tabParam === "disputed"
        ? "disputed"
        : "overview";

  const { data: aggregates } = useQuery({
    queryKey: ["auditor", "billing", "aggregates", "disputedTabCount"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/billing/aggregates`);
      return json as { disputedAuditsCount?: number };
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

  const disputedCount = aggregates?.disputedAuditsCount ?? 0;

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Billing</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="overview">Overview</TabsTrigger>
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
        <TabsContent value="clients">
          <AuditorBillingGroupByClient />
        </TabsContent>
        <TabsContent value="disputed">
          <AuditorBillingDisputed />
        </TabsContent>
      </Tabs>
    </div>
  );
};
