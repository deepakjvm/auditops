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
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { useState } from "react";
import { useParams } from "react-router";
import { format, parseISO } from "date-fns";
import { Clock, Eye, RotateCcw, XCircle } from "lucide-react";
import { useQueryClient } from "@tanstack/react-query";

import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { ClientAuditBreadcrumb } from "../../audits/ClientAuditBreadcrumb";
import { AuditExecutionModal } from "../AuditExecutionModal";

const filters = [
  <SearchInput source="q" placeholder="Search store, code, client, city..." alwaysOn />,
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

export const AuditorInReviewShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const [resubmitAudit, setResubmitAudit] = useState<any | null>(null);
  const queryClient = useQueryClient();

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
        parentPath="/auditor/in-review"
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
        resource={`auditor/in-review/forClient/${clientId}`}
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
              label="Audit date"
              render={(record: any) => formatDateDisplay(record.scheduledDate)}
            />
            <DataTable.Col
              label="Submitted date"
              source="completed.date"
              render={(record: any) => formatDateDisplay(record.completed?.date || record.completed?.submittedAt)}
            />
            <DataTable.Col
              label="Status"
              render={(record: any) =>
                record.completed?.status === "REJECTED" ? (
                  <Badge
                    variant="outline"
                    className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1.5 font-medium"
                  >
                    <XCircle className="h-3.5 w-3.5" />
                    Rejected
                  </Badge>
                ) : (
                  <Badge
                    variant="outline"
                    className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 gap-1.5 font-medium"
                  >
                    <Clock className="h-3.5 w-3.5" />
                    Awaiting Approval
                  </Badge>
                )
              }
            />
            <DataTable.Col
              label="Actions"
              className="text-right"
              render={(record: any) => (
                <div
                  className="flex items-center justify-end gap-1"
                  onClick={(e) => e.stopPropagation()}
                >
                  {record.completed?.status === "REJECTED" && (
                    <Button
                      size="sm"
                      variant="outline"
                      className="h-8 gap-1.5 text-xs text-rose-700 border-rose-300 hover:bg-rose-50"
                      onClick={(e) => {
                        e.stopPropagation();
                        setResubmitAudit(record);
                      }}
                      title="Fix and resubmit report"
                    >
                      <RotateCcw className="h-3.5 w-3.5" />
                      Fix & Resubmit
                    </Button>
                  )}
                  <Button
                    size="sm"
                    variant="ghost"
                    className="h-8 gap-1.5 text-xs"
                    onClick={(e) => {
                      e.stopPropagation();
                      setSelectedAuditId(record.id);
                    }}
                    title="View audit details"
                  >
                    <Eye className="h-4 w-4" />
                    View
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

      {resubmitAudit && (
        <AuditExecutionModal
          audit={resubmitAudit}
          isOpen={!!resubmitAudit}
          onClose={() => setResubmitAudit(null)}
          onCompleted={() => {
            setResubmitAudit(null);
            queryClient.invalidateQueries({ queryKey: [`auditor/in-review/forClient/${clientId}`] });
            queryClient.invalidateQueries({ queryKey: ["auditor/in-review"] });
            queryClient.invalidateQueries({ queryKey: ["audits"] });
          }}
        />
      )}
    </div>
  );
};
