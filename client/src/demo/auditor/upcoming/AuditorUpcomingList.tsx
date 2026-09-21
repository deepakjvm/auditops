import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { AuditorUpcomingGroupByClient } from "./AuditorUpcomingGroupByClient";
import { AuditorUpcomingOverview } from "./AuditorUpcomingOverview";
import { useSearchParams } from "react-router";

export const AuditorUpcomingList = () => {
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
        <AuditorUpcomingOverview />
      </TabsContent>
      <TabsContent value="clients">
        <AuditorUpcomingGroupByClient />
      </TabsContent>
    </Tabs>
  );
};
