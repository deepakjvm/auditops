import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { FilterByClient } from "./FilterByClient";
import { Overview } from "./Overview";
import { useLocation } from "react-router";

export const ScheduledList = () => {
  const location = useLocation();
  const defaultTab = location.pathname.includes("assignAuditors")
    ? "overview"
    : "clients";

  return (
    <Tabs defaultValue={defaultTab}>
      <TabsList>
        <TabsTrigger value="clients">Group by Client</TabsTrigger>
        <TabsTrigger value="overview">Overview</TabsTrigger>
      </TabsList>
      <TabsContent value="clients">
        <FilterByClient />
      </TabsContent>
      <TabsContent value="overview">
        <Overview />
      </TabsContent>
    </Tabs>
  );
};
