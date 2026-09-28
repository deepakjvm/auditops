import { useSearchParams } from "react-router";

import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { CompletedBillingGroupByClient } from "./CompletedBillingGroupByClient";
import { CompletedBillingOverview } from "./CompletedBillingOverview";

export const CompletedBillingList = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const activeTab = tabParam === "clients" ? "clients" : "overview";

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

  return (
    <Tabs value={activeTab} onValueChange={handleTabChange}>
      <TabsList>
        <TabsTrigger value="overview">Overview</TabsTrigger>
        <TabsTrigger value="clients">Group by Client</TabsTrigger>
      </TabsList>
      <TabsContent value="overview">
        <CompletedBillingOverview />
      </TabsContent>
      <TabsContent value="clients">
        <CompletedBillingGroupByClient />
      </TabsContent>
    </Tabs>
  );
};
