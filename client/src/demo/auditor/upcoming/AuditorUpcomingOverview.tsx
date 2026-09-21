import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { CalendarCheck, Eye, Mail } from "lucide-react";
import { format } from "date-fns";

import { useSearchParams } from "react-router";

import { AuditorUpcomingAggregates } from "./AuditorUpcomingAggregates";
import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

const filters = [
  <SearchInput source="q" placeholder="Search store, code, client, city..." alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by client" label={false} optionText="name" />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v: any) => {
      if (v) {
        return {
          from: v.from ? new Date(v.from) : undefined,
          to: v.to ? new Date(v.to) : undefined,
        };
      }
    }}
    parse={(v: any) => {
      if (!v) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
];

export const AuditorUpcomingOverview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [executingAudit, setExecutingAudit] = React.useState<any | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
    if (!filterParam) return undefined;
    try {
      return JSON.parse(filterParam);
    } catch {
      return undefined;
    }
  }, [filterParam]);

  const todayStr = format(new Date(), "yyyy-MM-dd");

  return (
    <>
      <List
        key={filterParam || "default"}
        resource="auditor/upcoming"
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        filterDefaultValues={filterDefaultValues}
        title="Upcoming audits"
      >
        <AuditorUpcomingAggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="w-full">
            <DataTable
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
              hasBulkActions={false}
            >
              <DataTable.Col source="id" label="Audit #" />

              <DataTable.Col
                label="Status"
                source="status"
                render={(record: any) => {
                  const isToday = record.scheduledDate === todayStr || record.status === "TODAY";
                  return isToday ? (
                    <Badge variant="outline" className="bg-amber-50 text-amber-700 border-amber-300 font-semibold animate-pulse">
                      Due Today
                    </Badge>
                  ) : (
                    <Badge variant="outline" className="bg-sky-50 text-sky-700 border-sky-300 font-normal">
                      Upcoming
                    </Badge>
                  );
                }}
              />

              <DataTable.Col source="scheduledDate" label="Scheduled date" />
              <DataTable.Col label="Store" source="store.name" className="font-medium" />
              <DataTable.Col label="Store Code" source="store.code" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="Brand" source="store.brand.name" />

              <DataTable.Col
                label="Project Manager"
                source="projectManager.name"
                render={(record: any) =>
                  record.projectManager ? (
                    <span className="flex items-center gap-1.5 text-xs text-muted-foreground">
                      <span>{record.projectManager.name}</span>
                      {record.projectManager.email && (
                        <a
                          href={`mailto:${record.projectManager.email}`}
                          className="text-primary hover:underline inline-flex items-center"
                          onClick={(e) => e.stopPropagation()}
                          title={record.projectManager.email}
                        >
                          <Mail className="size-3" />
                        </a>
                      )}
                    </span>
                  ) : (
                    "—"
                  )
                }
              />

              <DataTable.Col
                label="Actions"
                source="id"
                render={(record: any) => (
                  <div className="flex items-center gap-2" onClick={(e) => e.stopPropagation()}>
                    <Button
                      size="sm"
                      variant="default"
                      className="h-8 gap-1.5 bg-emerald-600 hover:bg-emerald-700 text-white"
                      onClick={() => setExecutingAudit(record)}
                    >
                      <CalendarCheck className="size-3.5" />
                      <span>Enter Count</span>
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="h-8 w-8 p-0"
                      onClick={() => setSelectedAuditId(record.id)}
                      title="View Details"
                    >
                      <Eye className="size-4" />
                    </Button>
                  </div>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>

      <AuditExecutionModal
        audit={executingAudit}
        isOpen={!!executingAudit}
        onClose={() => setExecutingAudit(null)}
        onCompleted={() => {
          setExecutingAudit(null);
          window.location.reload();
        }}
      />

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </>
  );
};
