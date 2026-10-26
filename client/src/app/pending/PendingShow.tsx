import {
  AutocompleteInput,
  RecordField,
  Show,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";

import { useState } from "react";
import { useParams } from "react-router";
import { format } from "date-fns";

import { DateRangeInput } from "./DateRangeInput";
import { ScheduleButton } from "./ScheduleButton";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { BulkCancelButton } from "../audits/BulkCancelButton";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="createdDateRange"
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

export const PendingShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/unscheduled"
        parentTitle="Unscheduled audits"
        clientId={clientId}
      />

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-4 mb-4">
          <RecordField source="name" label="Client" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField source="rbmNum" label="RBM phone no." />
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filter={{ clientId }}
        filters={filters}
        pagination={false}
        perPage={25}
        sort={{ field: "id", order: "ASC" }}
        title="Unscheduled audits for client"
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
            <DataTable.Col source="store.name" label="Party name" />
            <DataTable.Col source="store.code" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col source="store.phoneNum" label="Phone no." />
            <DataTable.Col source="stockQty" label="Soh" />
            <DataTable.Col source="store.city.name" label="City" />
            <DataTable.Col source="store.city.zone" label="Zone" />
            <DataTable.Col source="proforma.creationDate" label="Requested on" />
            <DataTable.Col
              disableSort
              source="actions"
              label="Actions"
              className="text-right"
              render={(record) => (
                <div
                  className="flex items-center justify-end"
                  onClick={(e) => e.stopPropagation()}
                >
                  <ScheduleButton id={Number(record.id)} />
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
