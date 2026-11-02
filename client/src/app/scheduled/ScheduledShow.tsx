import {
  AutocompleteInput,
  DataTable,
  EditButton,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";

import { useState } from "react";
import { useParams } from "react-router";
import { format } from "date-fns";
import { formatStockistType } from "@/lib/formatters";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";
import { isTomorrowOrDayAfter } from "./scheduledUtils";
import { DateRangeInput } from "./DateRangeInput";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    dateRestriction="future"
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

export const ScheduledShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/unassigned"
        parentTitle="Unassigned audits"
        clientId={clientId}
      />

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-4 mb-4">
          <RecordField label="Client" source="name" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField label="RBM phone no." source="rbmNum" />
        </div>
      </Show>

      <List
        resource="audits/unassigned"
        disableBreadcrumb
        disableSyncWithLocation
        filter={{ clientId }}
        filters={filters}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Unassigned audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              bulkActionButtons={<></>}
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
              rowClassName={(record: any) =>
                isTomorrowOrDayAfter(record?.scheduledDate)
                  ? "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10] dark:hover:bg-amber-500/[0.16] transition-colors"
                  : undefined
              }
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col
                label="Stockist type"
                source="store.stockistType"
                render={(record: any) =>
                  formatStockistType(record?.store?.stockistType)
                }
              />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Zone" source="store.city.zone" />
              <DataTable.Col
                label="Audit date"
                source="scheduledDate"
                render={(record: any) => <span>{record?.scheduledDate}</span>}
              />
              <DataTable.Col
                label="Actions"
                className="text-right"
                render={(record) => (
                  <div
                    className="flex items-center justify-end gap-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <EditButton record={record} />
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
    </div>
  );
};
