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
import { Button } from "@/components/ui/button";
import { CheckCircle2, Eye, FileText, Mail, ReceiptText } from "lucide-react";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { RecordRepresentation } from "ra-core";
import { format } from "date-fns";

import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";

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

export const AuditorCompletedShow = () => {
  const { clientId: routeClientId, id } = useParams();
  const clientId = routeClientId || id;
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);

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
          <Link to="/auditor/completed">Completed audits</Link>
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
        resource={`auditor/completed/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "DESC" }}
        title="Completed audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              hasBulkActions={false}
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
            >
              <DataTable.Col source="id" label="Audit #" />

              <DataTable.Col
                label="Status"
                source="status"
                render={() => (
                  <Badge variant="outline" className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium">
                    <CheckCircle2 className="size-3 mr-1 inline" />
                    Completed
                  </Badge>
                )}
              />

              <DataTable.Col source="completed.date" label="Completed date" />
              <DataTable.Col source="scheduledDate" label="Scheduled date" />
              <DataTable.Col source="store.name" label="Party name" className="font-medium" />
              <DataTable.Col source="store.code" label="Store code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col source="store.city.name" label="City" />

              <DataTable.Col
                label="Verified Qty"
                source="completed.stockQty"
                render={(record: any) => (
                  <span className="font-semibold text-foreground">
                    {(record.completed?.stockQty ?? record.stockQty ?? 0).toLocaleString("en-IN")} units
                  </span>
                )}
              />

              <DataTable.Col
                label="Verified Value"
                source="completed.stockValue"
                render={(record: any) => (
                  <span className="font-medium text-emerald-700 dark:text-emerald-400">
                    {formatCurrency(record.completed?.stockValue ?? record.stockValue)}
                  </span>
                )}
              />

              <DataTable.Col
                label="Auditor Remarks"
                source="completed.notes"
                render={(record: any) =>
                  record.completed?.notes ? (
                    <span className="text-xs text-muted-foreground line-clamp-1 max-w-[200px]" title={record.completed.notes}>
                      <FileText className="size-3 inline mr-1 text-muted-foreground" />
                      {record.completed.notes}
                    </span>
                  ) : (
                    <span className="text-xs text-muted-foreground italic">None</span>
                  )
                }
              />

              <DataTable.Col
                label="Billing"
                source="billing.totalAmount"
                render={(record: any) => {
                  const billing = record.billing;
                  if (!billing) {
                    return <span className="text-xs text-muted-foreground">—</span>;
                  }
                  return (
                    <Badge
                      variant="outline"
                      className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium text-xs whitespace-nowrap"
                    >
                      <CheckCircle2 className="size-3 mr-1 inline" />
                      Approved ({formatCurrency(billing.totalAmount)})
                    </Badge>
                  );
                }}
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
                label="Actions"
                source="id"
                render={(record: any) => (
                  <div className="flex items-center gap-1.5" onClick={(e) => e.stopPropagation()}>
                    <Button
                      size="sm"
                      variant="outline"
                      className="h-8 gap-1 text-xs"
                      onClick={() => setSelectedAuditId(record.id)}
                    >
                      <Eye className="size-3.5" />
                      <span>Details</span>
                    </Button>
                    <Button
                      size="sm"
                      variant="outline"
                      className="h-8 gap-1 text-xs text-emerald-700 hover:text-emerald-800 dark:text-emerald-400 border-emerald-200 hover:bg-emerald-50"
                      asChild
                    >
                      <Link to={`/auditor/billing/${record.id}`}>
                        <ReceiptText className="size-3.5" />
                        <span>Billing</span>
                      </Link>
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
        canReschedule={false}
      />
    </div>
  );
};
