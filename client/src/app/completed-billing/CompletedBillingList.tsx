import { Breadcrumb } from "@/components/admin";
import { Link, useSearchParams } from "react-router";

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
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Completed billing</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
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
    </div>
  );
};
