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
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  ExternalLink,
  FilePlus2,
  Mail,
} from "lucide-react";
import { useNavigate, useParams } from "react-router";
import { format } from "date-fns";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";

import { DateRangeInput } from "@/components/admin";

const filters = [
  <SearchInput source="q" placeholder="Search store, code..." alwaysOn key="q" />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn key="cityId">
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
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
];

export const AuditorBillingShow = () => {
  const { clientId } = useParams();
  const navigate = useNavigate();

  const formatCurrency = (val: number | string | null | undefined) => {
    const num = Number(val);
    if (!num || isNaN(num)) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(num);
  };

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/billing"
        parentTitle="Auditor billing"
        clientId={clientId}
      />

      <Show resource="clients" id={clientId} disableBreadcrumb>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4 p-4 border rounded-md mb-4 bg-muted/40">
          <div>
            <div className="text-sm text-muted-foreground">Client</div>
            <RecordField source="name" className="text-base font-semibold" />
          </div>
          <div>
            <div className="text-sm text-muted-foreground">Contact Person</div>
            <RecordField source="contactPerson" className="text-base font-medium" />
          </div>
          <div>
            <div className="text-sm text-muted-foreground">Regional Biz. Manager</div>
            <RecordField source="regionalBizMgr" className="text-base font-medium" />
          </div>
          <div>
            <div className="text-sm text-muted-foreground">RBM Contact</div>
            <div className="text-base font-medium">
              <RecordField source="rbmNum" />
              <RecordField
                source="rbmEmail"
                render={(record: any) =>
                  record?.rbmEmail ? (
                    <span className="text-xs text-muted-foreground flex items-center gap-1 mt-0.5">
                      <Mail className="size-3" />
                      {record.rbmEmail}
                    </span>
                  ) : null
                }
              />
            </div>
          </div>
        </div>
      </Show>

      <List
        disableBreadcrumb
        resource={`audits/billing/forClient/${clientId}`}
        sort={{ field: "billing.submittedAt", order: "DESC" }}
        filters={filters}
        title="Billing audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => `/audits/billing/${id}`}
            hasBulkActions={false}
          >
            <DataTable.Col source="id" label="Audit #" />

            <DataTable.Col
              label="Billing Status"
              source="billing.status"
              render={(record: any) => {
                const billing = record.billing;
                if (!billing || billing.status === "NOT_SUBMITTED") {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-amber-50 text-amber-700 border-amber-300 font-medium text-xs gap-1"
                    >
                      <FilePlus2 className="size-3" />
                      Not Submitted
                    </Badge>
                  );
                }
                if (billing.status === "APPROVED") {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium text-xs gap-1"
                    >
                      <CheckCircle2 className="size-3" />
                      Approved ({formatCurrency(billing.totalAmount)})
                    </Badge>
                  );
                }
                if (billing.status === "DISPUTED") {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-rose-50 text-rose-700 border-rose-300 font-medium text-xs gap-1"
                    >
                      <AlertCircle className="size-3" />
                      Disputed ({formatCurrency(billing.totalAmount)})
                    </Badge>
                  );
                }
                return (
                  <Badge
                    variant="outline"
                    className="bg-blue-50 text-blue-700 border-blue-300 font-medium text-xs gap-1"
                  >
                    <Clock className="size-3" />
                    Pending PM Review ({formatCurrency(billing.totalAmount)})
                  </Badge>
                );
              }}
            />

            <DataTable.Col
              label="Received Date"
              source="billing.submittedAt"
              render={(record: any) => {
                const dateStr = record.billing?.submittedAt;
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
            <DataTable.Col label="Brand" source="store.brand.name" />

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
              render={(record: any) => {
                const billing = record.billing;
                if (!billing || !billing.totalAmount) {
                  return <span className="text-xs text-muted-foreground">₹0</span>;
                }
                return (
                  <div className="flex flex-col text-xs font-semibold text-foreground">
                    <span>{formatCurrency(billing.totalAmount)}</span>
                    <span className="text-[10px] text-muted-foreground font-normal">
                      {billing.itemsCount} bill{billing.itemsCount !== 1 ? "s" : ""}
                    </span>
                  </div>
                );
              }}
            />

            <DataTable.Col
              label="Action"
              source="id"
              render={(record: any) => (
                <Button
                  size="sm"
                  variant="outline"
                  className="h-7 text-xs gap-1"
                  onClick={(e) => {
                    e.stopPropagation();
                    navigate(`/audits/billing/${record.id}`);
                  }}
                >
                  <ExternalLink className="size-3" />
                  <span>Review Claim</span>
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
