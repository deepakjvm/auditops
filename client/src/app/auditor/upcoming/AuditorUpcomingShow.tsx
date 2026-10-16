import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";
import { Button } from "@/components/ui/button";
import { Eye, Mail } from "lucide-react";
import { useState } from "react";
import { useParams } from "react-router";
import { format } from "date-fns";
import { ClientAuditBreadcrumb } from "../../audits/ClientAuditBreadcrumb";

import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { Audit } from "../../types";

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
      if (!v || (!v.from && !v.to)) return undefined;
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

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/auditor/upcoming"
        parentTitle="Upcoming audits"
        clientId={clientId}
      />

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
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            hasBulkActions={false}
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
          >
            <DataTable.Col source="id" label="Audit #" />

            <DataTable.Col
              source="scheduledDate"
              label="Scheduled date"
              render={(record: Audit) => (
                <div className="flex flex-col">
                  <span>{record.scheduledDate}</span>
                  {record.timeFrom && record.timeTo && (
                    <span className="text-[11px] text-muted-foreground font-normal">
                      {String(record.timeFrom).slice(0, 5)} - {String(record.timeTo).slice(0, 5)}
                      {String(record.timeTo).slice(0, 5) < String(record.timeFrom).slice(0, 5) && " (+1 day)"}
                    </span>
                  )}
                </div>
              )}
            />

            <DataTable.Col
              label="Shift"
              source="store.shift"
              render={(record: Audit) => {
                const shift = record.store?.shift;
                if (!shift) return "—";
                if (shift === "DAY_SHIFT" || shift.toLowerCase() === "day shift") return "Day shift";
                if (shift === "NIGHT_SHIFT" || shift.toLowerCase() === "night shift") return "Night shift";
                return shift.replace(/_/g, " ");
              }}
            />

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
      </List>

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
        canReschedule={false}
      />
    </div>
  );
};
