import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { Button } from "@/components/ui/button";
import { Eye, Mail } from "lucide-react";
import { format } from "date-fns";

import { useSearchParams } from "react-router";

import { AuditorUpcomingAggregates } from "./AuditorUpcomingAggregates";
import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { Audit } from "../../types";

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
      if (!v || (!v.from && !v.to)) return undefined;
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

  return (
    <>
      <List
        key={filterParam || "default"}
        resource="auditor/upcoming"
        disableBreadcrumb
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        filterDefaultValues={filterDefaultValues}
        title="Upcoming audits"
      >
        <AuditorUpcomingAggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
            hasBulkActions={false}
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

            <DataTable.Col label="Store" source="store.name" className="font-medium" />
            <DataTable.Col label="Store Code" source="store.code" />
            <DataTable.Col label="City" source="store.city.name" />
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
    </>
  );
};
