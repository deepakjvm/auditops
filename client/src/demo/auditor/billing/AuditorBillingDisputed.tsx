import React from "react";
import { useNavigate } from "react-router";
import { format } from "date-fns";
import { AlertCircle, Mail } from "lucide-react";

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
import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditorBillingAggregates } from "./AuditorBillingAggregates";

const filters = [
  <SearchInput
    source="q"
    placeholder="Search store, code, client, city..."
    alwaysOn
  />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by city"
      label={false}
      optionText="name"
    />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by client"
      label={false}
      optionText="name"
    />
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

export const AuditorBillingDisputed: React.FC = () => {
  const navigate = useNavigate();

  const formatCurrency = (val: number | null | undefined) => {
    if (val === null || val === undefined) return "—";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(val);
  };

  return (
    <div className="space-y-4">
      {/* Informational Dispute Header Callout */}
      <div className="bg-rose-50 dark:bg-rose-950/40 border border-rose-300 dark:border-rose-900 rounded-lg p-4 text-rose-950 dark:text-rose-200 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 shadow-xs">
        <div className="flex items-start gap-3">
          <AlertCircle className="size-5 text-rose-600 mt-0.5 shrink-0" />
          <div className="text-xs space-y-0.5">
            <p className="font-bold text-sm text-rose-900 dark:text-rose-100">
              Disputed Billing Claims
            </p>
            <p className="text-rose-700 dark:text-rose-300">
              These audits have bills flagged by the Project Manager due to invalid proofs or claimed amounts differing from receipts.
              Review PM remarks, accept invalidations or verified amounts, add notes, and re-submit.
            </p>
          </div>
        </div>
      </div>

      <List
        resource="auditor/billing"
        disableBreadcrumb
        filter={{ billingStatus: "DISPUTED" }}
        perPage={25}
        sort={{ field: "billing.lastInteractionAt", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Disputed Billing"
      >
        <AuditorBillingAggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => `/auditor/billing/${id}`}
            hasBulkActions={false}
          >
            <DataTable.Col source="id" label="Audit #" />

            <DataTable.Col
              label="Dispute Status"
              source="billing.status"
              render={(record: any) => {
                const billing = record.billing;
                const disputedCount = billing?.disputedItemsCount ?? 0;
                const isResponded = billing?.disputeStatus === "RESPONDED_BY_AUDITOR";
                return (
                  <div className="flex flex-col gap-1 items-start">
                    {isResponded ? (
                      <Badge
                        variant="outline"
                        className="bg-blue-50 text-blue-700 border-blue-300 font-semibold gap-1 text-xs"
                      >
                        Responded (Under PM Review)
                      </Badge>
                    ) : (
                      <Badge
                        variant="outline"
                        className="bg-rose-50 text-rose-700 border-rose-300 font-semibold gap-1 text-xs"
                      >
                        <AlertCircle className="size-3 text-rose-600 inline shrink-0" />
                        Disputed by PM
                      </Badge>
                    )}
                    {disputedCount > 0 && (
                      <span className="text-[11px] font-medium text-rose-600">
                        {disputedCount} bill{disputedCount !== 1 ? "s" : ""} flagged
                      </span>
                    )}
                  </div>
                );
              }}
            />

            <DataTable.Col
              label="Last Interaction"
              source="billing.lastInteractionAt"
              render={(record: any) => {
                const dateStr = record.billing?.lastInteractionAt || record.billing?.disputedAt;
                if (!dateStr) return <span className="text-xs text-muted-foreground">—</span>;
                try {
                  return <span className="text-xs font-medium">{format(new Date(dateStr), "dd MMM yyyy")}</span>;
                } catch {
                  return <span className="text-xs">{dateStr}</span>;
                }
              }}
            />

            <DataTable.Col source="completed.date" label="Completed date" />
            <DataTable.Col
              label="Store"
              source="store.name"
              className="font-medium"
            />
            <DataTable.Col label="Store Code" source="store.code" />
            <DataTable.Col label="City" source="store.city.name" />
            <DataTable.Col label="Client" source="store.brand.client.name" />
            <DataTable.Col label="Brand" source="store.brand.name" />

            <DataTable.Col
              label="Total Claim"
              source="billing.totalAmount"
              render={(record: any) => (
                <div className="flex flex-col text-xs font-semibold text-foreground">
                  <span>{formatCurrency(record.billing?.totalAmount)}</span>
                  <span className="text-[11px] font-normal text-muted-foreground">
                    {record.billing?.itemsCount ?? 0} bill{record.billing?.itemsCount !== 1 ? "s" : ""}
                  </span>
                </div>
              )}
            />

            <DataTable.Col
              label="PM Remarks / Reason"
              source="billing.rejectionReason"
              render={(record: any) => (
                <p
                  className="text-xs text-rose-700 dark:text-rose-300 max-w-xs line-clamp-2 italic"
                  title={record.billing?.rejectionReason}
                >
                  "{record.billing?.rejectionReason || "Discrepancy flagged on bills"}"
                </p>
              )}
            />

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
              label="Action"
              render={(record: any) => (
                <Button
                  size="sm"
                  className="bg-rose-600 hover:bg-rose-700 text-white text-xs h-7 px-2.5 gap-1.5 shadow-xs font-semibold"
                  onClick={(e) => {
                    e.stopPropagation();
                    navigate(`/auditor/billing/${record.id}`);
                  }}
                >
                  <AlertCircle className="size-3.5" />
                  <span>Resolve Dispute</span>
                </Button>
              )}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </List>
    </div>
  );
};
