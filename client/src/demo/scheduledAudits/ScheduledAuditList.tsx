import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs"
import { FilterByClient } from "./FilterByClient";
import { Overview } from "./Overview";

export const ScheduledAuditList = () => (
  <Tabs defaultValue="clients">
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
