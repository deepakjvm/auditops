import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { useSearchParams } from "react-router";
import { format } from "date-fns";

import { Aggregates } from "./Aggregates";
import { DateRangeInput } from "./DateRangeInput";
import { BulkResetToPendingButton } from "./BulkResetToPendingButton";
import { ResetToPendingButton } from "./ResetToPendingButton";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";

const overviewFilters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="cancelledDateRange"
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
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const Overview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<
    number | string | null
  >(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
    if (!filterParam) return undefined;
    try {
      return JSON.parse(filterParam);
    } catch {
      return undefined;
    }
  }, [filterParam]);

  return (
    <>
      <List
        key={filterParam || "default"}
        resource="audits/cancelled"
        disableBreadcrumb
        disableSyncWithLocation
        filters={overviewFilters}
        filterDefaultValues={filterDefaultValues}
        perPage={25}
        pagination={false}
        sort={{ field: "id", order: "DESC" }}
        title="Cancelled audits"
      >
        <Aggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
            bulkActionButtons={<BulkResetToPendingButton />}
          >
            <DataTable.Col source="id" />
            <DataTable.Col source="store.name" label="Party name" />
            <DataTable.Col source="store.code" label="Code" />
            <DataTable.Col source="store.brand.client.name" label="Client" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col source="store.city.name" label="City" />
            <DataTable.Col source="proforma.number" label="PI No." />
            <DataTable.Col
              source="cancelled.date"
              label="Cancelled on"
              render={(record: any) => (
                <span>
                  {record.cancelled?.date
                    ? format(new Date(record.cancelled.date), "dd MMM yyyy")
                    : "-"}
                </span>
              )}
            />
            <DataTable.Col
              source="cancelled.reason"
              label="Reason"
              className="max-w-xs truncate"
              render={(record: any) => (
                <span title={record.cancelled?.reason} className="truncate">
                  {record.cancelled?.reason || "-"}
                </span>
              )}
            />
            <DataTable.Col
              label="Actions"
              className="text-right"
              render={(record: any) => (
                <div
                  className="flex items-center justify-end"
                  onClick={(e) => e.stopPropagation()}
                >
                  <ResetToPendingButton auditId={record.id} />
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
    </>
  );
};
