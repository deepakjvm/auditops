import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { useSearchParams } from "react-router";
import { AlertTriangle, CalendarClock } from "lucide-react";
import { differenceInCalendarDays, format, parseISO } from "date-fns";

import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  BulkRescheduleButton,
  RescheduleDialog,
} from "../assigned/RescheduleDialog";
import { BulkCancelButton } from "../audits/BulkCancelButton";

const missedFilters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    dateRestriction="pastAndToday"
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
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const Missed = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<
    number | string | null
  >(null);
  const [rescheduleTarget, setRescheduleTarget] = React.useState<{
    audit?: any;
    ids?: (number | string)[];
    records?: any[];
  } | null>(null);

  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
    if (!filterParam) return undefined;
    try {
      const parsed = JSON.parse(filterParam);
      if (parsed.scheduledDateRange?.from) {
        if (differenceInCalendarDays(parseISO(parsed.scheduledDateRange.from), new Date()) > 0) {
          delete parsed.scheduledDateRange;
        }
      }
      return Object.keys(parsed).length > 0 ? parsed : undefined;
    } catch {
      return undefined;
    }
  }, [filterParam]);

  return (
    <div>
      <Alert
        variant="destructive"
        className="mb-4 border-rose-300 bg-rose-50 text-rose-950 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200"
      >
        <AlertTriangle className="h-4 w-4 text-rose-600 dark:text-rose-400" />
        <AlertTitle className="font-semibold text-rose-900 dark:text-rose-100">
          Missed Audits — Action Required
        </AlertTitle>
        <AlertDescription className="text-xs text-rose-800 dark:text-rose-200/90 leading-relaxed mt-1">
          These audits arrived at or passed their scheduled date without auditor
          assignment. Auditors cannot be assigned to missed audits directly.
          Please reschedule them to a future date first to move them back to
          active Scheduled Audits.
        </AlertDescription>
      </Alert>

      <List
        key={filterParam || "default"}
        resource="audits/scheduled"
        disableBreadcrumb
        filter={{ missed: true }}
        disableSyncWithLocation
        filters={missedFilters}
        filterDefaultValues={filterDefaultValues}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "DESC" }}
        title="Missed audits"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
              bulkActionButtons={
                <div className="flex items-center gap-2">
                  <BulkRescheduleButton
                    onReschedule={(ids, records) => {
                      setRescheduleTarget({ ids, records });
                    }}
                  />
                  <BulkCancelButton type="audit" />
                </div>
              }
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col
                label="Scheduled date"
                source="scheduledDate"
                render={(record) => {
                  if (!record?.scheduledDate) return "-";
                  const formatted =
                    typeof record.scheduledDate === "string"
                      ? format(parseISO(record.scheduledDate), "dd MMM yyyy")
                      : format(new Date(record.scheduledDate), "dd MMM yyyy");
                  return (
                    <div className="flex items-center gap-1.5 text-rose-600 dark:text-rose-400 font-medium">
                      <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
                      <span>{formatted}</span>
                    </div>
                  );
                }}
              />
              <DataTable.Col
                label="Actions"
                className="text-right"
                render={(record) => (
                  <div
                    className="flex items-center justify-end gap-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <Button
                      variant="outline"
                      size="sm"
                      className="cursor-pointer text-rose-600 hover:text-rose-700 hover:bg-rose-50 border-rose-200 dark:border-rose-900/50 dark:text-rose-400 dark:hover:bg-rose-950/40"
                      onClick={() =>
                        setRescheduleTarget({
                          audit: record,
                          ids: [record.id],
                        })
                      }
                    >
                      <CalendarClock className="h-4 w-4 mr-1" />
                      Reschedule
                    </Button>
                  </div>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
        </div>
      </List>

      <RescheduleDialog
        open={!!rescheduleTarget}
        onClose={() => setRescheduleTarget(null)}
        audit={rescheduleTarget?.audit}
        auditIds={rescheduleTarget?.ids}
        audits={rescheduleTarget?.records}
        resource="audits/scheduled"
        onSuccess={() => setRescheduleTarget(null)}
      />

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </div>
  );
};
