import { useState } from "react";
import {
  AutocompleteInput,
  Breadcrumb,
  DataTable,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  SelectInput,
  Show,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { useGetOne } from "ra-core";
import { Link, useParams } from "react-router";
import { format } from "date-fns";

import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { BulkCancelButton } from "../audits/BulkCancelButton";
import type { ProformaInvoice } from "../types";

const statusChoices = [
  { id: "pending", name: "Unscheduled" },
  { id: "scheduled", name: "Unassigned" },
  { id: "assigned", name: "Assigned" },
  { id: "completed", name: "Completed" },
];

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <SelectInput
    source="status"
    emptyText="All statuses"
    choices={statusChoices}
    alwaysOn
    label={false}
  />,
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

export const ProformaAudits = () => {
  const { proformaId } = useParams();
  const numericProformaId = proformaId !== undefined ? Number(proformaId) : undefined;
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const { data: proforma } = useGetOne<ProformaInvoice>(
    "proformas",
    { id: numericProformaId },
    { enabled: !!proformaId && !isNaN(Number(proformaId)) }
  );

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas">Proforma invoices</Link>
        </Breadcrumb.Item>
        {proforma?.client && (
          <Breadcrumb.Item>
            <Link to={`/proformas/forClient/${proforma.client.id}`}>
              Client "{proforma.client.name}"
            </Link>
          </Breadcrumb.Item>
        )}
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            {proforma?.number ? `PI #${proforma.number}` : "Audits"}
          </Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show resource="proformas" id={proformaId} disableBreadcrumb>
        <div className="flex flex-col gap-4 mb-4">
          <RecordField label="PI No." source="number" />
          <RecordField label="PI Amount" source="amount" />
          <RecordField source="creationDate" />
          <RecordField
            label="PI Document"
            source="invoiceDocumentUrl"
            render={(record) =>
              record?.invoiceDocumentUrl ? (
                <a
                  href={record.invoiceDocumentUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-primary underline hover:no-underline text-sm font-medium"
                >
                  View PI document
                </a>
              ) : (
                <span className="text-muted-foreground text-sm">No document</span>
              )
            }
          />
          <RecordField
            label="Purchase Order"
            source="purchaseOrderDocumentUrl"
            render={(record) =>
              record?.purchaseOrderDocumentUrl ? (
                <a
                  href={record.purchaseOrderDocumentUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-primary underline hover:no-underline text-sm font-medium"
                >
                  View purchase order
                </a>
              ) : (
                <span className="text-muted-foreground text-sm">No document</span>
              )
            }
          />
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`proformas/${proformaId}/audits`}
        sort={{ field: "id", order: "ASC" }}
        title="Audits for proforma"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            bulkActionButtons={<BulkCancelButton type="audit" />}
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
          >
              <DataTable.Col source="id" />
              <DataTable.Col label="Party name" source="store.name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Zone" source="store.city.zone" />
              <DataTable.Col label="Soh" source="stockQty" />
              <DataTable.Col
                label="Status"
                source="status"
                disableSort
                render={(record: any) => {
                  const status = record?.status;
                  switch (status) {
                    case "pending":
                      return (
                        <Badge
                          variant="outline"
                          className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 capitalize"
                        >
                          Unscheduled
                        </Badge>
                      );
                    case "scheduled":
                      return (
                        <Badge
                          variant="outline"
                          className="bg-sky-100/80 text-sky-800 border-sky-300 dark:bg-sky-950/60 dark:text-sky-300 capitalize"
                        >
                          Unassigned
                        </Badge>
                      );
                    case "assigned":
                      return (
                        <Badge
                          variant="outline"
                          className="bg-indigo-100/80 text-indigo-800 border-indigo-300 dark:bg-indigo-950/60 dark:text-indigo-300 capitalize"
                        >
                          Assigned
                        </Badge>
                      );
                    case "completed":
                      return (
                        <Badge
                          variant="outline"
                          className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 capitalize"
                        >
                          Completed
                        </Badge>
                      );
                    case "cancelled":
                      return (
                        <Badge
                          variant="outline"
                          className="bg-rose-100/80 text-rose-800 border-rose-300 dark:bg-rose-950/60 dark:text-rose-300 capitalize"
                        >
                          Cancelled
                        </Badge>
                      );
                    default:
                      return status ? (
                        <Badge variant="outline" className="capitalize">
                          {status}
                        </Badge>
                      ) : null;
                  }
                }}
              />
              <DataTable.Col
                source="scheduledDate"
                label="Audit date"
                render={(record: any) => {
                  if (!record?.scheduledDate) return null;
                  const dateStr = record.scheduledDate;
                  const timeStr =
                    record.timeFrom && record.timeTo
                      ? ` (${record.timeFrom.slice(0, 5)} - ${record.timeTo.slice(0, 5)}${
                          record.timeTo < record.timeFrom ? " +1d" : ""
                        })`
                      : "";
                  return `${dateStr}${timeStr}`;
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
    </div>
  );
};
