import { Breadcrumb } from "@/components/admin";
import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { AuditorCompletedGroupByClient } from "./AuditorCompletedGroupByClient";
import { AuditorCompletedOverview } from "./AuditorCompletedOverview";
import { Link, useSearchParams } from "react-router";

export const AuditorCompletedList = () => {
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
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Completed audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="overview">Overview</TabsTrigger>
          <TabsTrigger value="clients">Group by Client</TabsTrigger>
        </TabsList>
        <TabsContent value="overview">
          <AuditorCompletedOverview />
        </TabsContent>
        <TabsContent value="clients">
          <AuditorCompletedGroupByClient />
        </TabsContent>
      </Tabs>
    </div>
  );
};
