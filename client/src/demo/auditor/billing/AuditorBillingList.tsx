import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { AuditorBillingGroupByClient } from "./AuditorBillingGroupByClient";
import { AuditorBillingOverview } from "./AuditorBillingOverview";
import { useSearchParams } from "react-router";

export const AuditorBillingList = () => {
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
        <AuditorBillingOverview />
      </TabsContent>
      <TabsContent value="clients">
        <AuditorBillingGroupByClient />
      </TabsContent>
    </Tabs>
  );
};
