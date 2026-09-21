import { Breadcrumb, DataTable, List, ListPagination, SearchInput } from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Clock } from "lucide-react";
import { Link } from "react-router";

import { Aggregates } from "./Aggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn />,
];

const isRecentlyAssigned = (dateString?: string | null): boolean => {
  if (!dateString) return false;
  const assignedTime = new Date(dateString).getTime();
  const diffMs = Date.now() - assignedTime;
  return diffMs >= 0 && diffMs <= 10 * 60 * 1000;
};

export const GroupByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/audits/assigned">Assigned audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>
    
    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
      pagination={false}
      perPage={25}
      resource="audits/assigned/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with assigned audits"
    >
      <Aggregates />
    
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable
            hasBulkActions={false}
            rowClick={(id) => `/audits/assigned/forClient/${id}`}
            rowClassName={(record) =>
              isRecentlyAssigned(record?.latestAssignedAt ?? record?.latestTimestamp)
                ? "bg-emerald-50/80 hover:bg-emerald-100/80 dark:bg-emerald-950/30 dark:hover:bg-emerald-950/50 border-l-4 border-l-emerald-500 font-medium"
                : undefined
            }
          >
            <DataTable.Col source="id" />
            <DataTable.Col
              label="Client"
              source="clientName"
              render={(record) => {
                const isRecent = isRecentlyAssigned(
                  record?.latestAssignedAt ?? record?.latestTimestamp,
                );
                return (
                  <div className="flex items-center gap-2">
                    <span>{record.clientName}</span>
                    {isRecent && (
                      <Badge
                        variant="outline"
                        className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/70 dark:text-emerald-300 dark:border-emerald-800 text-[11px] px-1.5 py-0 font-medium shrink-0"
                      >
                        <Clock className="w-3 h-3 mr-1 text-emerald-700 dark:text-emerald-300 inline" />
                        Just assigned
                      </Badge>
                    )}
                  </div>
                );
              }}
            />
            <DataTable.Col label="Assigned audits" source="auditsCnt" />
            <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
            <DataTable.Col label="RBM number" source="clientRbmNum" />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  </div>
);
