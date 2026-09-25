import {
  AutocompleteInput,
  Breadcrumb,
  DataTable,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  FilePlus2,
  Mail,
} from "lucide-react";
import { Link, useParams } from "react-router";
import { RecordRepresentation } from "ra-core";
import { format } from "date-fns";

import { DateRangeInput } from "../../assigned/DateRangeInput";

const filters = [
  <SearchInput source="q" placeholder="Search store, code..." alwaysOn />,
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

export const AuditorBillingShow = () => {
  const { clientId } = useParams();

  const formatCurrency = (val: number | null | undefined) => {
    if (val === null || val === undefined) return "—";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(val);
  };

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/auditor/billing">Billing</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          Client "<RecordRepresentation />"
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-2 mb-4 bg-muted/30 p-4 rounded-lg border">
          <RecordField source="name" label="Client" className="font-semibold text-lg" />
          <div className="flex gap-6 text-sm text-muted-foreground">
            <RecordField label="Regional business manager" source="regionalBizMgr" />
            <RecordField source="rbmNum" label="RBM phone no." />
          </div>
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`auditor/billing/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "DESC" }}
        title="Billing audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            hasBulkActions={false}
            rowClick={(id) => `/auditor/billing/${id}`}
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
                      className="bg-amber-50 text-amber-700 border-amber-300 font-medium"
                    >
                      <FilePlus2 className="size-3 mr-1 inline" />
                      Not Submitted
                    </Badge>
                  );
                }
                if (billing.status === "APPROVED") {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium"
                    >
                      <CheckCircle2 className="size-3 mr-1 inline" />
                      Approved ({formatCurrency(billing.totalAmount)})
                    </Badge>
                  );
                }
                if (billing.status === "REJECTED") {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-rose-50 text-rose-700 border-rose-300 font-medium"
                    >
                      <AlertCircle className="size-3 mr-1 inline" />
                      Revision Needed
                    </Badge>
                  );
                }
                return (
                  <Badge
                    variant="outline"
                    className="bg-blue-50 text-blue-700 border-blue-300 font-medium"
                  >
                    <Clock className="size-3 mr-1 inline" />
                    Pending PM ({formatCurrency(billing.totalAmount)})
                  </Badge>
                );
              }}
            />

            <DataTable.Col source="completed.date" label="Completed date" />
            <DataTable.Col source="scheduledDate" label="Scheduled date" />
            <DataTable.Col source="store.name" label="Party name" className="font-medium" />
            <DataTable.Col source="store.code" label="Store code" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col source="store.city.name" label="City" />

            <DataTable.Col
              label="Verified Stock"
              source="completed.stockValue"
              render={(record: any) => (
                <div className="flex flex-col text-xs">
                  <span className="font-semibold text-foreground">
                    {(record.completed?.stockQty ?? record.stockQty ?? 0).toLocaleString("en-IN")} units
                  </span>
                  <span className="text-muted-foreground">
                    {formatCurrency(record.completed?.stockValue ?? record.stockValue)}
                  </span>
                </div>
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
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </List>
    </div>
  );
};
