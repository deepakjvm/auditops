import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import { AlertTriangle } from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { Breadcrumb } from "@/components/admin";
import { Link, useLocation, useSearchParams } from "react-router";
import { GroupByClient } from "./GroupByClient";
import { Overview } from "./Overview";
import { Missed } from "./Missed";
import { apiUrl, httpClient } from "../dataProvider";

export const ScheduledList = () => {
  const location = useLocation();
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const defaultTab = location.pathname.includes("assignAuditors")
    ? "overview"
    : "clients";
  const activeTab = tabParam
    ? ["clients", "overview", "missed"].includes(tabParam)
      ? tabParam
      : "clients"
    : defaultTab;

  const { data: missedCount } = useQuery({
    queryKey: ["audits/unassigned", "missedCount"],
    queryFn: async () => {
      try {
        const { json } = await httpClient(`${apiUrl}/audits/unassigned/missedCount`);
        return typeof json === "number" ? json : 0;
      } catch {
        return 0;
      }
    },
    refetchInterval: 30000,
  });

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
          <Breadcrumb.PageItem>Unassigned audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="clients">Group by Client</TabsTrigger>
          <TabsTrigger value="overview">Overview</TabsTrigger>
          <TabsTrigger
            value="missed"
            className="text-rose-600 hover:text-rose-700 hover:bg-rose-50/60 data-[state=active]:bg-rose-50 data-[state=active]:text-rose-700 data-[state=active]:border-rose-200 dark:text-rose-400 dark:hover:text-rose-300 dark:hover:bg-rose-950/30 dark:data-[state=active]:bg-rose-950/50 dark:data-[state=active]:text-rose-300 dark:data-[state=active]:border-rose-900 gap-1.5 cursor-pointer"
          >
            <AlertTriangle className="h-3.5 w-3.5 text-rose-600 dark:text-rose-400 shrink-0" />
            <span>Missed</span>
            {typeof missedCount === "number" && missedCount > 0 && (
              <Badge
                variant="destructive"
                className="ml-0.5 px-1.5 py-0 text-[11px] h-4 min-w-4 flex items-center justify-center font-bold rounded-full bg-rose-600 text-white hover:bg-rose-600 dark:bg-rose-600"
              >
                {missedCount}
              </Badge>
            )}
          </TabsTrigger>
        </TabsList>
        <TabsContent value="clients">
          <GroupByClient />
        </TabsContent>
        <TabsContent value="overview">
          <Overview />
        </TabsContent>
        <TabsContent value="missed">
          <Missed />
        </TabsContent>
      </Tabs>
    </div>
  );
};
