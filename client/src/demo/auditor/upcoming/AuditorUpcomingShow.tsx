import {
  AutocompleteInput,
  Breadcrumb,
  DataTable,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { CalendarCheck, Eye, Mail } from "lucide-react";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { RecordRepresentation } from "ra-core";
import { format } from "date-fns";

import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

const filters = [
  <SearchInput source="q" placeholder="Search store, code..." alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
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

export const AuditorUpcomingShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const [executingAudit, setExecutingAudit] = useState<any | null>(null);
  const todayStr = format(new Date(), "yyyy-MM-dd");

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/auditor/upcoming">Upcoming audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          Client "<RecordRepresentation />"
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-2 mb-4 bg-muted/30 p-4 rounded-lg border">
          <RecordField source="name" label="Client" className="font-semibold text-lg" />
          <div className="flex gap-6 text-sm text-muted-foreground">
            <RecordField label="Regional business manager" source="regionalBizMgr" />
            <RecordField source="rbmNum" label="RBM phone no." />
          </div>
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`auditor/upcoming/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Upcoming audits for client"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="w-full">
            <DataTable
              hasBulkActions={false}
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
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
              <DataTable.Col source="store.name" label="Party name" className="font-medium" />
              <DataTable.Col source="store.code" label="Store code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col source="store.city.name" label="City" />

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
    </div>
  );
};
