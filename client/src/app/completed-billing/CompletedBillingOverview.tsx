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
  CheckCircle2,
  ExternalLink,
  Eye,
} from "lucide-react";
import { format } from "date-fns";
import { useNavigate } from "react-router";

import { CompletedBillingAggregates } from "./CompletedBillingAggregates";
import { DateRangeInput } from "../assigned/DateRangeInput";

const filters = [
  <SearchInput source="q" placeholder="Search store, code..." alwaysOn key="q" />,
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
  <ReferenceInput source="employeeId" reference="internal-auditors" alwaysOn key="employeeId">
    <AutocompleteInput placeholder="Filter by internal auditor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn key="vendorId">
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn key="variableId">
    <AutocompleteInput placeholder="Filter by vendor agent" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn key="brandId">
    <AutocompleteInput placeholder="Filter by brand" label={false} optionText="name" />
  </ReferenceInput>,
];

export const CompletedBillingOverview = () => {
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
    <>
      <List
        resource="audits/completed-billing"
        disableBreadcrumb
        perPage={25}
        sort={{ field: "billing.approvedAt", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Completed Billing"
      >
        <CompletedBillingAggregates />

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
                const approvedAmount = billing?.approvedTotalAmount ?? billing?.totalAmount;
                return (
                  <Badge
                    variant="outline"
                    className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium text-xs gap-1"
                  >
                    <CheckCircle2 className="size-3 text-emerald-600" />
                    {approvedAmount === 0 ? "No Claim (₹0)" : `Approved (${formatCurrency(approvedAmount)})`}
                  </Badge>
                );
              }}
            />

            <DataTable.Col
              label="Approval Date"
              source="billing.approvedAt"
              render={(record: any) => {
                const dateStr = record.billing?.approvedAt;
                if (!dateStr) return <span className="text-xs text-muted-foreground">—</span>;
                try {
                  return <span className="text-xs font-medium">{format(new Date(dateStr), "dd MMM yyyy")}</span>;
                } catch {
                  return <span className="text-xs">{dateStr}</span>;
                }
              }}
            />

            <DataTable.Col label="Store" source="store.name" className="font-medium" />
            <DataTable.Col label="Client" source="store.brand.client.name" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col label="City" source="store.city.name" />
            <DataTable.Col source="scheduledDate" label="Scheduled Date" />
            <DataTable.Col label="Completed Date" source="completed.date" />

            <DataTable.Col
              label="Assigned Auditor"
              source="assignedEmps"
              render={(record: any) => {
                const emp = record.assignedEmps?.[0]?.employee;
                const vVar = record.assignedVars?.[0]?.variable;
                const vendor = record.vendor;
                if (emp) return <span className="text-xs font-medium">{emp.name}</span>;
                if (vVar) return <span className="text-xs font-medium">{vVar.name}</span>;
                if (vendor) return <span className="text-xs font-medium">{vendor.name}</span>;
                return <span className="text-xs text-muted-foreground">—</span>;
              }}
            />

            <DataTable.Col
              label="Approved Amount"
              source="billing.totalAmount"
              render={(record: any) => {
                const billing = record.billing;
                if (!billing) {
                  return <span className="text-xs text-muted-foreground">₹0</span>;
                }
                const approvedAmt = billing.approvedTotalAmount ?? billing.totalAmount;
                return (
                  <div className="flex flex-col text-xs font-semibold text-emerald-700 dark:text-emerald-400">
                    <span>{formatCurrency(approvedAmt)}</span>
                    <span className="text-[10px] text-muted-foreground font-normal">
                      {approvedAmt === 0 && (billing.itemsCount ?? 0) === 0
                        ? "No claims"
                        : `${billing.itemsCount ?? 0} bill${billing.itemsCount !== 1 ? "s" : ""}`}
                    </span>
                  </div>
                );
              }}
            />

            <DataTable.Col
              label="Approved By"
              source="billing.approvedBy"
              render={(record: any) => {
                const billing = record.billing;
                if (!billing?.approvedBy) {
                  return <span className="text-xs text-muted-foreground">—</span>;
                }
                return (
                  <div className="flex flex-col text-xs">
                    <span className="font-medium text-foreground">{billing.approvedBy.name}</span>
                    {billing.reviewDate && (
                      <span className="text-[10px] text-muted-foreground">
                        {billing.reviewDate}
                      </span>
                    )}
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
                  className="h-7 text-xs gap-1 hover:bg-emerald-50 hover:text-emerald-700 hover:border-emerald-300 transition-colors"
                  onClick={(e) => {
                    e.stopPropagation();
                    navigate(`/audits/billing/${record.id}`);
                  }}
                >
                  <Eye className="size-3" />
                  <span>View Bills</span>
                  <ExternalLink className="size-2.5 opacity-60 ml-0.5" />
                </Button>
              )}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </List>
    </>
  );
};
