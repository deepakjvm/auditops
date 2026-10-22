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
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
  DialogFooter,
} from "@/components/ui/dialog";
import { useState } from "react";
import { useParams } from "react-router";
import { format, parseISO } from "date-fns";
import { CheckCircle2, Eye, Loader2 } from "lucide-react";
import { useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";

import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";
import {
  AuditorListCell,
  getAssignedEmpItems,
  getAssignedFreelancerItems,
  getAssignedVendorItems,
  getAssignedVarItems,
} from "../audits/AuditorListCell";
import { Audit } from "../types";
import { apiUrl, httpClient } from "../dataProvider";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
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
  <ReferenceInput source="employeeId" reference="internal-auditors" alwaysOn>
    <AutocompleteInput placeholder="Filter by internal auditor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor agent" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} optionText="name" />
  </ReferenceInput>,
];

export const InReviewShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const [auditToApprove, setAuditToApprove] = useState<Audit | null>(null);
  const [approving, setApproving] = useState(false);
  const queryClient = useQueryClient();

  const handleApprove = async () => {
    if (!auditToApprove) return;
    setApproving(true);
    try {
      await httpClient(`${apiUrl}/audits/in-review/${auditToApprove.id}/approve`, {
        method: "POST",
      });
      toast.success(`Audit #${auditToApprove.id} approved successfully and moved to Completed.`);
      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["audits/in-review"] });
      queryClient.invalidateQueries({ queryKey: ["audits/completed"] });
      setAuditToApprove(null);
    } catch (err: any) {
      toast.error(err.message || "Failed to approve audit");
    } finally {
      setApproving(false);
    }
  };

  const formatDateDisplay = (val: string | undefined | null) => {
    if (!val) return "—";
    try {
      return format(parseISO(val), "dd MMM yyyy");
    } catch {
      return val;
    }
  };

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/in-review"
        parentTitle="In-review audits"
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
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`audits/in-review/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "DESC" }}
        title="In-review audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            hasBulkActions={false}
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
          >
            <DataTable.Col source="id" />
            <DataTable.Col source="store.name" label="Party name" />
            <DataTable.Col source="store.code" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col source="store.city.name" label="City" />
            <DataTable.Col
              source="scheduledDate"
              label="Scheduled date"
              render={(record: Audit) => formatDateDisplay(record.scheduledDate)}
            />
            <DataTable.Col
              label="Submitted date"
              source="completed.date"
              render={(record: Audit) => formatDateDisplay(record.completed?.date || record.completed?.submittedAt)}
            />

            <DataTable.Col
              label="Internal auditors"
              source="assignedEmps"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedEmpItems(record)} />
              )}
            />

            <DataTable.Col
              label="Freelancers"
              source="assignedFreelancers"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedFreelancerItems(record)} />
              )}
            />

            <DataTable.Col
              label="Vendors"
              source="assignedVendors"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedVendorItems(record)} />
              )}
            />

            <DataTable.Col
              label="Vendor Agents"
              source="assignedVars"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedVarItems(record)} />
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
                    size="sm"
                    variant="outline"
                    className="h-8 gap-1.5 text-xs text-emerald-600 hover:text-emerald-700 hover:bg-emerald-50 dark:hover:bg-emerald-950/40 border-emerald-300 dark:border-emerald-700"
                    onClick={(e) => {
                      e.stopPropagation();
                      setAuditToApprove(record);
                    }}
                  >
                    <CheckCircle2 className="h-3.5 w-3.5" />
                    Approve
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    className="h-8 w-8 p-0"
                    onClick={(e) => {
                      e.stopPropagation();
                      setSelectedAuditId(record.id);
                    }}
                    title="View audit details"
                  >
                    <Eye className="h-4 w-4" />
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

      <Dialog
        open={!!auditToApprove}
        onOpenChange={(isOpen: boolean) => {
          if (!isOpen) setAuditToApprove(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <CheckCircle2 className="h-5 w-5 text-emerald-600" />
              Approve Audit Completion
            </DialogTitle>
            <DialogDescription>
              Are you sure you want to approve Audit #{auditToApprove?.id} (
              {auditToApprove?.store?.name})?
              <br />
              <br />
              Once approved, the audit will transition to <strong>Completed audits</strong>,
              and will be available for billing by the assigned auditors.
            </DialogDescription>
          </DialogHeader>
          <DialogFooter className="flex gap-2 justify-end">
            <Button
              variant="outline"
              onClick={() => setAuditToApprove(null)}
              disabled={approving}
            >
              Cancel
            </Button>
            <Button
              onClick={() => handleApprove()}
              disabled={approving}
              className="bg-emerald-600 hover:bg-emerald-700 text-white gap-1.5"
            >
              {approving ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  Approving...
                </>
              ) : (
                <>
                  <CheckCircle2 className="h-4 w-4" />
                  Approve Audit
                </>
              )}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
};
