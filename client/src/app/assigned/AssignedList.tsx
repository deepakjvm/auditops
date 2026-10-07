import { Breadcrumb } from "@/components/admin";
import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { GroupByClient } from "./GroupByClient";
import { Overview } from "./Overview";
import { AssignedDue } from "./AssignedDue";
import { Link, useSearchParams } from "react-router";

export const AssignedList = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const activeTab = tabParam === "due" ? "due" : tabParam === "overview" ? "overview" : "clients";

  const handleTabChange = (value: string) => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.set("tab", value);
        const filterStr = next.get("filter");
        if (filterStr) {
          try {
            const parsed = JSON.parse(filterStr);
            delete parsed.scheduledDateRange;
            if (Object.keys(parsed).length === 0) {
              next.delete("filter");
            } else {
              next.set("filter", JSON.stringify(parsed));
            }
          } catch {
            next.delete("filter");
          }
        }
        return next;
      },
      { replace: true }
    );
  };

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Assigned audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="clients">Group by Client</TabsTrigger>
          <TabsTrigger value="overview">Overview</TabsTrigger>
          <TabsTrigger value="due">Due</TabsTrigger>
        </TabsList>
        <TabsContent value="clients">
          <GroupByClient />
        </TabsContent>
        <TabsContent value="overview">
          <Overview />
        </TabsContent>
        <TabsContent value="due">
          <AssignedDue />
        </TabsContent>
      </Tabs>
    </div>
  );
};
