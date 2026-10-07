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
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { CalendarClock, UserCheck } from "lucide-react";
import { useSearchParams } from "react-router";
import { differenceInCalendarDays, format, parseISO } from "date-fns";

import { Aggregates } from "./Aggregates";
import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AssignAuditors, getReassignInitialValues } from "../scheduled/AssignAuditors";
import { BulkRescheduleButton, RescheduleDialog } from "./RescheduleDialog";
import { BulkCancelButton } from "../audits/BulkCancelButton";
import { AssignAuditorsFormData, Audit } from "../types";

const overviewFilters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} optionText="name" />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    dateRestriction="future"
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
  <ReferenceInput source="freelancerId" reference="freelancers" alwaysOn>
    <AutocompleteInput placeholder="Filter by freelancer" label={false} optionText="name" />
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
  onReassign: (ids: (number | string)[], records: Audit[]) => void;
}) => {
  const { selectedIds, data } = useListContext<Audit>();
  return (
    <Button
      variant="outline"
      size="sm"
      className="cursor-pointer"
      onClick={() => {
        const selectedRecords = ((data || []) as Audit[]).filter((r) =>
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

export const Overview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [reassignAuditIds, setReassignAuditIds] = React.useState<(number | string)[] | null>(null);
  const [reassignInitialValues, setReassignInitialValues] = React.useState<AssignAuditorsFormData | null>(null);
  const [rescheduleTarget, setRescheduleTarget] = React.useState<{
    audit?: Audit;
    auditIds?: (number | string)[];
    audits?: Audit[];
  } | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
    if (!filterParam) return undefined;
    try {
      const parsed = JSON.parse(filterParam);
      if (parsed.scheduledDateRange?.from) {
        if (differenceInCalendarDays(parseISO(parsed.scheduledDateRange.from), new Date()) <= 0) {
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
    records?: Audit[]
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
        disableBreadcrumb
        filter={{ status: "upcoming" }}
        disableSyncWithLocation
        filters={overviewFilters}
        filterDefaultValues={filterDefaultValues}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Assigned audits"
      >
        <Aggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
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
                  <BulkCancelButton type="audit" />
                </div>
              }
            >
              <DataTable.Col source="id" />
              <DataTable.Col source="store.name" label="Store" />
              <DataTable.Col source="store.brand.client.name" label="Client" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col
                source="scheduledDate"
                label="Scheduled date"
                render={(record: Audit) => (
                  <div className="flex flex-col">
                    <span>{record.scheduledDate}</span>
                    {record.timeFrom && record.timeTo && (
                      <span className="text-[11px] text-muted-foreground font-normal">
                        {record.timeFrom.slice(0, 5)} - {record.timeTo.slice(0, 5)}
                      </span>
                    )}
                  </div>
                )}
              />

              <DataTable.Col
                label="Internal employees"
                source="assignedEmps"
                render={(record: Audit) => (
                  <>
                    {record.assignedEmps?.map((ae, i: number) => (
                      <span key={ae.employee?.id ?? i} title={ae.employee?.phoneNum}>
                        {i > 0 && ", "}
                        {ae.employee?.name}
                      </span>
                    ))}
                  </>
                )}
              />

              <DataTable.Col
                label="Freelancers"
                source="assignedFreelancers"
                render={(record: Audit) => (
                  <>
                    {record.assignedFreelancers?.map((af, i: number) => (
                      <span key={af.freelancer?.id ?? i} title={af.freelancer?.phoneNum}>
                        {i > 0 && ", "}
                        {af.freelancer?.name}
                      </span>
                    ))}
                  </>
                )}
              />

              <DataTable.Col
                label="Vendors"
                source="assignedVendors"
                render={(record: Audit) => {
                  if (record.assignedVendors && record.assignedVendors.length > 0) {
                    return (
                      <>
                        {record.assignedVendors.map((av, i: number) => (
                          <span key={av.vendor?.id ?? i}>
                            {i > 0 && ", "}
                            {av.vendor?.name}
                          </span>
                        ))}
                      </>
                    );
                  }
                  return record.vendor?.name || "-";
                }}
              />

              <DataTable.Col
                label="Vendor employees"
                source="assignedVars"
                render={(record: Audit) => (
                  <>
                    {record.assignedVars?.map((av, i: number) => (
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
                render={(record: Audit) => (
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
