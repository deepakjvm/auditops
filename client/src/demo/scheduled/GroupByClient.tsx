import { Breadcrumb, DataTable, List, ListPagination, SearchInput } from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Clock } from "lucide-react";
import { Link } from "react-router";

import { Aggregates } from "./Aggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn />,
];

const isRecentlyScheduled = (dateString?: string | null): boolean => {
  if (!dateString) return false;
  const scheduledTime = new Date(dateString).getTime();
  const diffMs = Date.now() - scheduledTime;
  return diffMs >= 0 && diffMs <= 10 * 60 * 1000;
};

export const GroupByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/audits/scheduled">Scheduled audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
      pagination={false}
      perPage={25}
      resource="audits/scheduled/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with scheduled audits"
    >
      <Aggregates />
    
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable
            hasBulkActions={false}
            rowClick={(id) => `/audits/scheduled/forClient/${id}`}
            rowClassName={(record) =>
              isRecentlyScheduled(record?.latestScheduledAt)
                ? "bg-emerald-50/80 hover:bg-emerald-100/80 dark:bg-emerald-950/30 dark:hover:bg-emerald-950/50 border-l-4 border-l-emerald-500 font-medium"
                : undefined
            }
          >
            <DataTable.Col source="id" />
            <DataTable.Col
              label="Client"
              source="clientName"
              render={(record) => {
                const isRecent = isRecentlyScheduled(record?.latestScheduledAt);
                return (
                  <div className="flex items-center gap-2">
                    <span>{record.clientName}</span>
                    {isRecent && (
                      <Badge
                        variant="outline"
                        className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/70 dark:text-emerald-300 dark:border-emerald-800 text-[11px] px-1.5 py-0 font-medium shrink-0"
                      >
                        <Clock className="w-3 h-3 mr-1 text-emerald-700 dark:text-emerald-300 inline" />
                        Just scheduled
                      </Badge>
                    )}
                  </div>
                );
              }}
            />
            <DataTable.Col label="Scheduled audits" source="auditsCnt" />
            <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
            <DataTable.Col label="RBM number" source="clientRbmNum" />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  </div>
);
