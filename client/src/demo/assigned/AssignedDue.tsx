import * as React from "react";
import { useListContext } from "ra-core";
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
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { AlertTriangle, CalendarClock, UserCheck } from "lucide-react";
import { useSearchParams } from "react-router";
import { differenceInCalendarDays, format, parseISO } from "date-fns";
import { cn } from "@/lib/utils";

import { Aggregates } from "./Aggregates";
import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AssignAuditors, getReassignInitialValues } from "../scheduled/AssignAuditors";
import { BulkRescheduleButton, RescheduleDialog } from "./RescheduleDialog";
import { getOverdueDays, isCriticalOverdue, isDueToday } from "../auditor/due/dueUtils";

const dueFilters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} optionText="name" />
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
  <ReferenceInput source="employeeId" reference="employees" alwaysOn>
    <AutocompleteInput placeholder="Filter by employee" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn>
    <AutocompleteInput placeholder="Filter by variable" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} optionText="name" />
  </ReferenceInput>,
];

const BulkReassignButton = ({
  onReassign,
}: {
  onReassign: (ids: (number | string)[], records: any[]) => void;
}) => {
  const { selectedIds, data } = useListContext();
  return (
    <Button
      variant="outline"
      size="sm"
      className="cursor-pointer"
      onClick={() => {
        const selectedRecords = (data || []).filter((r: any) =>
          selectedIds.includes(r.id)
        );
        onReassign(selectedIds, selectedRecords);
      }}
    >
      <UserCheck className="h-4 w-4 mr-1" />
      Reassign auditors
    </Button>
  );
};

const AssignedDueAlertBanner = () => {
  const { data } = useListContext();
  const criticalCount = React.useMemo(() => {
    return (data || []).filter((item: any) => isCriticalOverdue(item.scheduledDate)).length;
  }, [data]);

  if (!criticalCount) return null;

  return (
    <Alert
      variant="destructive"
      className="mb-4 bg-red-50/90 border-red-300 text-red-950 dark:bg-red-950/40 dark:border-red-800 dark:text-red-200"
    >
      <AlertTriangle className="size-4 text-red-600 dark:text-red-400 shrink-0" />
      <AlertTitle className="font-semibold text-red-900 dark:text-red-200">
        Warning: {criticalCount} Assigned {criticalCount === 1 ? "Audit" : "Audits"} Scheduled 3+ Days Ago
      </AlertTitle>
      <AlertDescription className="text-red-800/90 dark:text-red-300/90 text-xs sm:text-sm">
        {criticalCount === 1
          ? "There is 1 assigned audit that was scheduled 3 or more days ago and has not been completed. It is highlighted below for immediate action."
          : `There are ${criticalCount} assigned audits that were scheduled 3 or more days ago and have not been completed. They are highlighted below for immediate action.`}
      </AlertDescription>
    </Alert>
  );
};

export const AssignedDue = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [reassignAuditIds, setReassignAuditIds] = React.useState<(number | string)[] | null>(null);
  const [reassignInitialValues, setReassignInitialValues] = React.useState<any>(null);
  const [rescheduleTarget, setRescheduleTarget] = React.useState<{
    audit?: any;
    auditIds?: (number | string)[];
    audits?: any[];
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

  const handleOpenReassign = (
    ids: (number | string)[],
    records?: any[]
  ) => {
    setReassignAuditIds(ids);
    setReassignInitialValues(getReassignInitialValues(records || []));
  };

  const handleCloseReassign = () => {
    setReassignAuditIds(null);
    setReassignInitialValues(null);
  };

  return (
    <>
      <List
        key={filterParam || "default"}
        resource="audits/assigned"
        filter={{ status: "due" }}
        disableSyncWithLocation
        filters={dueFilters}
        filterDefaultValues={filterDefaultValues}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Due assigned audits"
      >
        <Aggregates />
        <AssignedDueAlertBanner />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
            rowClassName={(record: any) =>
              isCriticalOverdue(record?.scheduledDate)
                ? "bg-red-500/[0.08] hover:bg-red-500/[0.14] dark:bg-red-950/40 dark:hover:bg-red-950/60 transition-colors"
                : undefined
            }
            bulkActionButtons={
              <div className="flex items-center gap-2">
                <BulkReassignButton
                  onReassign={(ids, records) => handleOpenReassign(ids, records)}
                />
                <BulkRescheduleButton
                  onReschedule={(ids, records) =>
                    setRescheduleTarget({ auditIds: ids, audits: records })
                  }
                />
              </div>
            }
          >
            <DataTable.Col
              source="id"
              render={(record: any) => {
                const isCritical = isCriticalOverdue(record?.scheduledDate);
                return (
                  <span
                    className={cn(
                      "font-mono",
                      isCritical && "font-bold text-red-700 dark:text-red-400"
                    )}
                  >
                    #{record.id}
                  </span>
                );
              }}
            />
            <DataTable.Col source="store.name" label="Store" />
            <DataTable.Col source="store.brand.client.name" label="Client" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col source="store.city.name" label="City" />

            <DataTable.Col
              label="Status"
              render={(record: any) => {
                if (isDueToday(record?.scheduledDate)) {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-amber-50 text-amber-700 border-amber-300 font-semibold"
                    >
                      Due Today
                    </Badge>
                  );
                }
                const overdueDays = getOverdueDays(record?.scheduledDate);
                if (overdueDays >= 3) {
                  return (
                    <Badge
                      variant="destructive"
                      className="bg-red-600 hover:bg-red-700 text-white font-semibold flex items-center gap-1 shrink-0 shadow-xs"
                    >
                      <AlertTriangle className="size-3 shrink-0" />
                      <span>{overdueDays} Days Overdue</span>
                    </Badge>
                  );
                }
                return (
                  <Badge
                    variant="outline"
                    className="bg-rose-50 text-rose-700 border-rose-300 font-semibold"
                  >
                    {overdueDays > 0 ? `${overdueDays}d Overdue` : "Overdue"}
                  </Badge>
                );
              }}
            />

            <DataTable.Col
              source="scheduledDate"
              label="Scheduled date"
              render={(record: any) => {
                const overdueDays = getOverdueDays(record?.scheduledDate);
                if (overdueDays >= 3) {
                  return (
                    <span className="inline-flex items-center gap-1.5 font-semibold text-red-600 dark:text-red-400">
                      <AlertTriangle className="size-3.5 shrink-0 text-red-600 dark:text-red-400" />
                      <span>{record.scheduledDate}</span>
                      <span className="text-[11px] font-normal text-red-500/90 dark:text-red-400/90">
                        ({overdueDays}d ago)
                      </span>
                    </span>
                  );
                }
                if (isDueToday(record?.scheduledDate)) {
                  return (
                    <span className="font-semibold text-amber-700 dark:text-amber-400">
                      {record.scheduledDate} (Today)
                    </span>
                  );
                }
                return <span>{record.scheduledDate}</span>;
              }}
            />

            <DataTable.Col
              label="Internal employees"
              source="assignedEmps"
              render={(record: any) => (
                <>
                  {record.assignedEmps?.map((ae: any, i: number) => (
                    <span key={ae.employee?.id ?? i} title={ae.employee?.phoneNum}>
                      {i > 0 && ", "}
                      {ae.employee?.name}
                    </span>
                  ))}
                </>
              )}
            />

            <DataTable.Col label="Vendor" source="vendor.name" />

            <DataTable.Col
              label="Vendor employees"
              source="assignedVars"
              render={(record: any) => (
                <>
                  {record.assignedVars?.map((av: any, i: number) => (
                    <span key={av.variable?.id ?? i} title={av.variable?.phoneNum}>
                      {i > 0 && ", "}
                      {av.variable?.name}
                    </span>
                  ))}
                </>
              )}
            />

            <DataTable.Col
              label="Actions"
              className="text-right"
              render={(record: any) => (
                <div
                  className="flex items-center justify-end gap-1"
                  onClick={(e) => e.stopPropagation()}
                >
                  <Button
                    variant="outline"
                    size="sm"
                    className="cursor-pointer h-7 text-xs px-2"
                    onClick={() => handleOpenReassign([record.id], [record])}
                  >
                    <UserCheck className="h-3.5 w-3.5 mr-1" />
                    Reassign
                  </Button>
                  <Button
                    variant="outline"
                    size="sm"
                    className="cursor-pointer h-7 text-xs px-2"
                    onClick={() => setRescheduleTarget({ audit: record })}
                  >
                    <CalendarClock className="h-3.5 w-3.5 mr-1" />
                    Reschedule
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
      />
      <RescheduleDialog
        open={!!rescheduleTarget}
        onClose={() => setRescheduleTarget(null)}
        audit={rescheduleTarget?.audit}
        auditIds={rescheduleTarget?.auditIds}
        audits={rescheduleTarget?.audits}
      />
      <Sheet
        open={!!reassignAuditIds}
        onOpenChange={(open) => {
          if (!open) handleCloseReassign();
        }}
      >
        <SheetContent side="right" className="w-full sm:max-w-md p-0 flex flex-col">
          <SheetHeader className="p-4 border-b">
            <SheetTitle className="text-lg font-semibold">
              Reassign auditors
            </SheetTitle>
          </SheetHeader>
          <div className="p-4 flex-1 overflow-y-auto">
            <AssignAuditors
              resource="audits/assigned"
              auditIds={reassignAuditIds}
              initialValues={reassignInitialValues}
              submitLabel="Reassign"
              onCancel={handleCloseReassign}
            />
          </div>
        </SheetContent>
      </Sheet>
    </>
  );
};
