import { useState } from "react";
import { useListContext, useNotify } from "ra-core";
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
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { CalendarClock, UserCheck } from "lucide-react";
import { useParams } from "react-router";
import { DateRangeInput } from "./DateRangeInput";
import { differenceInCalendarDays, format, parseISO } from "date-fns";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AssignAuditors, getReassignInitialValues } from "../scheduled/AssignAuditors";
import { BulkRescheduleButton, RescheduleDialog } from "./RescheduleDialog";
import { BulkCancelButton } from "../audits/BulkCancelButton";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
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
  onReassign: (ids: (number | string)[], records: any[]) => void;
}) => {
  const { selectedIds, data } = useListContext();
  const notify = useNotify();
  return (
    <Button
      variant="outline"
      size="sm"
      className="cursor-pointer"
      onClick={() => {
        const selectedRecords = (data || []).filter((r: any) =>
          selectedIds.includes(r.id)
        );
        const futureRecords = selectedRecords.filter(
          (r: any) =>
            r.scheduledDate &&
            differenceInCalendarDays(parseISO(r.scheduledDate), new Date()) > 0
        );
        if (futureRecords.length === 0) {
          notify("Due audits cannot be reassigned. Please reschedule them first.", {
            type: "warning",
          });
          return;
        }
        if (futureRecords.length < selectedRecords.length) {
          notify(
            `Due audits cannot be reassigned. Proceeding with ${futureRecords.length} future audit(s).`,
            { type: "info" }
          );
        }
        onReassign(
          futureRecords.map((r: any) => r.id),
          futureRecords
        );
      }}
    >
      <UserCheck className="h-4 w-4 mr-1" />
      Reassign auditors
    </Button>
  );
};

export const AssignedShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const [reassignAuditIds, setReassignAuditIds] = useState<(number | string)[] | null>(null);
  const [reassignInitialValues, setReassignInitialValues] = useState<any>(null);
  const [rescheduleTarget, setRescheduleTarget] = useState<{
    audit?: any;
    auditIds?: (number | string)[];
    audits?: any[];
  } | null>(null);

  const handleOpenReassign = (ids: (number | string)[], records?: any[]) => {
    setReassignAuditIds(ids);
    setReassignInitialValues(getReassignInitialValues(records || []));
  };

  const handleCloseReassign = () => {
    setReassignAuditIds(null);
    setReassignInitialValues(null);
  };

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/assigned"
        parentTitle="Assigned audits"
        clientId={clientId}
      />

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-4 mb-4">
          <RecordField source="name" label="Client" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField source="rbmNum" label="RBM phone no." />
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filter={{ status: "upcoming" }}
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`audits/assigned/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Assigned audits for client"
      >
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
              <DataTable.Col source="store.name" label="Party name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col
                source="scheduledDate"
                label="Scheduled date"
                render={(record: any) => (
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
                render={(record: any) => (
                  <>
                    {record.assignedEmps?.map((av: any, i: number) => (
                      <span key={av.employee?.id ?? i} title={av.employee?.phoneNum}>
                        {i > 0 && ", "}
                        {av.employee?.name}
                      </span>
                    ))}
                  </>
                )}
              />

              <DataTable.Col
                label="Freelancers"
                source="assignedFreelancers"
                render={(record: any) => (
                  <>
                    {record.assignedFreelancers?.map((af: any, i: number) => (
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
                render={(record: any) => {
                  if (record.assignedVendors && record.assignedVendors.length > 0) {
                    return (
                      <>
                        {record.assignedVendors.map((av: any, i: number) => (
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
                label="Variables"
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
                render={(record: any) => {
                  const isFuture =
                    record.scheduledDate &&
                    differenceInCalendarDays(parseISO(record.scheduledDate), new Date()) > 0;
                  return (
                    <div
                      className="flex items-center justify-end gap-1"
                      onClick={(e) => e.stopPropagation()}
                    >
                      {isFuture && (
                        <Button
                          variant="outline"
                          size="sm"
                          className="cursor-pointer h-7 text-xs px-2"
                          onClick={() => handleOpenReassign([record.id], [record])}
                        >
                          <UserCheck className="h-3.5 w-3.5 mr-1" />
                          Reassign
                        </Button>
                      )}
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
                  );
                }}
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
    </div>
  );
};
