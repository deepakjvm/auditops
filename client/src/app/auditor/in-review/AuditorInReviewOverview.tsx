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
import { Clock, Eye, RotateCcw, XCircle } from "lucide-react";
import { format, parseISO } from "date-fns";
import { useQueryClient } from "@tanstack/react-query";

import { AuditorInReviewAggregates } from "./AuditorInReviewAggregates";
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
      if (!v || (!v.from && !v.to)) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
];

export const AuditorInReviewOverview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [resubmitAudit, setResubmitAudit] = React.useState<any | null>(null);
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
    <>
      <List
        resource="auditor/in-review"
        disableBreadcrumb
        perPage={25}
        sort={{ field: "scheduledDate", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="In-review audits"
      >
        <AuditorInReviewAggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
            hasBulkActions={false}
          >
            <DataTable.Col source="id" />
            <DataTable.Col label="Store" source="store.name" />
            <DataTable.Col label="Code" source="store.code" />
            <DataTable.Col label="Client" source="store.brand.client.name" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col label="City" source="store.city.name" />
            <DataTable.Col
              label="Audit date"
              source="scheduledDate"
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
            queryClient.invalidateQueries({ queryKey: ["auditor/in-review"] });
            queryClient.invalidateQueries({ queryKey: ["audits"] });
          }}
        />
      )}
    </>
  );
};
