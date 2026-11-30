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
import {
  Clock,
  ExternalLink,
  MessageSquareCheck,
  Send,
  ShieldAlert,
} from "lucide-react";
import { format } from "date-fns";
import { useNavigate } from "react-router";

import { AuditorBillingAggregates } from "./AuditorBillingAggregates";
import { DateRangeInput } from "@/components/admin";

const filters = [
  <SearchInput source="q" placeholder="Search party or client" alwaysOn key="q" />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn key="cityId">
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn key="clientId">
    <AutocompleteInput placeholder="Filter by clients" label={false} optionText="name" />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    key="scheduledDateRange"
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
  <ReferenceInput source="brandId" reference="brands" alwaysOn key="brandId">
    <AutocompleteInput placeholder="Filter by brand" label={false} optionText="name" />
  </ReferenceInput>,
];

export const AuditorBillingDisputed: React.FC = () => {
  const navigate = useNavigate();
  const [subFilter, setSubFilter] = React.useState<"ALL" | "SENT_TO_AUDITOR" | "RESPONDED_BY_AUDITOR">("ALL");

  const formatCurrency = (val: number | string | null | undefined) => {
    const num = Number(val);
    if (!num || isNaN(num)) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(num);
  };

  const billingStatusFilter =
    subFilter === "SENT_TO_AUDITOR"
      ? "DISPUTED_SENT"
      : subFilter === "RESPONDED_BY_AUDITOR"
        ? "DISPUTED_RESPONDED"
        : "DISPUTED";

  return (
    <>
      <div className="mb-4 bg-rose-50/70 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-900 rounded-lg p-3 text-rose-900 dark:text-rose-200 flex items-start gap-3">
        <ShieldAlert className="size-5 text-rose-600 mt-0.5 shrink-0" />
        <div className="text-xs space-y-1">
          <p className="font-semibold text-sm">Disputed Auditor Reimbursement Claims</p>
          <p className="text-rose-700 dark:text-rose-300">
            Disputed claims track two distinct phases: <strong>Sent to auditor for review</strong> (waiting for the auditor to revise or clarify), and <strong>Responded by auditor</strong> (auditor has updated bills and re-submitted for PM review).
          </p>
        </div>
      </div>

      {/* Sub-filter tabs */}
      <div className="flex items-center gap-2 mb-3">
        <span className="text-xs font-medium text-muted-foreground mr-1">Dispute Phase:</span>
        <Button
          size="sm"
          variant={subFilter === "ALL" ? "default" : "outline"}
          className="h-7 text-xs"
          onClick={() => setSubFilter("ALL")}
        >
          All Disputed
        </Button>
        <Button
          size="sm"
          variant={subFilter === "SENT_TO_AUDITOR" ? "default" : "outline"}
          className={`h-7 text-xs gap-1.5 ${
            subFilter === "SENT_TO_AUDITOR"
              ? "bg-amber-600 hover:bg-amber-700 text-white"
              : "text-amber-800 dark:text-amber-300 border-amber-300"
          }`}
          onClick={() => setSubFilter("SENT_TO_AUDITOR")}
        >
          <Send className="size-3" />
          <span>Sent to auditor for review</span>
        </Button>
        <Button
          size="sm"
          variant={subFilter === "RESPONDED_BY_AUDITOR" ? "default" : "outline"}
          className={`h-7 text-xs gap-1.5 ${
            subFilter === "RESPONDED_BY_AUDITOR"
              ? "bg-blue-600 hover:bg-blue-700 text-white"
              : "text-blue-800 dark:text-blue-300 border-blue-300"
          }`}
          onClick={() => setSubFilter("RESPONDED_BY_AUDITOR")}
        >
          <MessageSquareCheck className="size-3" />
          <span>Responded by auditor</span>
        </Button>
      </div>

      <List
        resource="audits/billing"
        disableBreadcrumb
        filter={{ billingStatus: billingStatusFilter }}
        perPage={25}
        sort={{ field: "billing.lastInteractionAt", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Disputed Billing Claims"
      >
        <AuditorBillingAggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => `/audits/billing/${id}`}
            hasBulkActions={false}
          >
            <DataTable.Col source="id" label="Audit #" />

            <DataTable.Col
              label="Dispute Status"
              source="billing.disputeStatus"
              render={(record: any) => {
                const billing = record.billing;
                const isResponded = billing?.disputeStatus === "RESPONDED_BY_AUDITOR";

                if (isResponded) {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-blue-50 text-blue-700 border-blue-300 font-medium text-xs gap-1"
                    >
                      <MessageSquareCheck className="size-3 text-blue-600" />
                      <span>Responded by auditor</span>
                    </Badge>
                  );
                }

                return (
                  <Badge
                    variant="outline"
                    className="bg-amber-50 text-amber-800 border-amber-300 font-medium text-xs gap-1"
                  >
                    <Clock className="size-3 text-amber-600" />
                    <span>Sent to auditor for review</span>
                  </Badge>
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

            <DataTable.Col source="completed.date" label="Completed Date" />
            <DataTable.Col label="Store" source="store.name" className="font-medium" />
            <DataTable.Col label="Party Code" source="store.code" />
            <DataTable.Col label="City" source="store.city.name" />
            <DataTable.Col label="Client" source="store.brand.client.name" />

            <DataTable.Col
              label="Assigned Auditor"
              source="assignedEmps"
              render={(record: any) => {
                const emp = record.assignedEmps?.[0]?.employee;
                const vVar = (record.assignedAgents || record.assignedVars)?.[0]?.variable;
                const vendor = record.vendor;
                if (emp) return <span className="text-xs font-medium">{emp.name}</span>;
                if (vVar) return <span className="text-xs font-medium">{vVar.name}</span>;
                if (vendor) return <span className="text-xs font-medium">{vendor.name}</span>;
                return <span className="text-xs text-muted-foreground">—</span>;
              }}
            />

            <DataTable.Col
              label="Claim Amount"
              source="billing.totalAmount"
              render={(record: any) => (
                <div className="flex flex-col text-xs font-semibold text-foreground">
                  <span>{formatCurrency(record.billing?.totalAmount)}</span>
                  <span className="text-[10px] text-muted-foreground font-normal">
                    {record.billing?.itemsCount ?? 0} bill{record.billing?.itemsCount !== 1 ? "s" : ""}
                  </span>
                </div>
              )}
            />

            <DataTable.Col
              label="PM Dispute Remarks"
              source="billing.rejectionReason"
              render={(record: any) => (
                <span
                  className="text-xs italic text-rose-800 dark:text-rose-300 line-clamp-1 max-w-[200px]"
                  title={record.billing?.rejectionReason}
                >
                  "{record.billing?.rejectionReason || "Discrepancy flagged on bills"}"
                </span>
              )}
            />

            <DataTable.Col
              label="Action"
              source="id"
              render={(record: any) => {
                const isResponded = record.billing?.disputeStatus === "RESPONDED_BY_AUDITOR";
                return (
                  <Button
                    size="sm"
                    variant={isResponded ? "default" : "outline"}
                    className={`h-7 text-xs gap-1 ${
                      isResponded
                        ? "bg-blue-600 hover:bg-blue-700 text-white"
                        : "border-amber-300 text-amber-800 hover:bg-amber-50"
                    }`}
                    onClick={(e) => {
                      e.stopPropagation();
                      navigate(`/audits/billing/${record.id}`);
                    }}
                  >
                    <ExternalLink className="size-3" />
                    <span>{isResponded ? "Review Response" : "View Dispute"}</span>
                  </Button>
                );
              }}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </List>
    </>
  );
};
