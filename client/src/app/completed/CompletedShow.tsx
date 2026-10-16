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

import { useState } from "react";
import { useParams } from "react-router";
import { format } from "date-fns";

import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";
import {
  AuditorListCell,
  getAssignedEmpItems,
  getAssignedFreelancerItems,
  getAssignedVendorItems,
  getAssignedVarItems,
} from "../audits/AuditorListCell";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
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
  <ReferenceInput source="employeeId" reference="internal-auditors" alwaysOn>
    <AutocompleteInput placeholder="Filter by internal auditor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor agent" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} optionText="name" />
  </ReferenceInput>,
];

export const CompletedShow = () => {
  const { clientId } = useParams();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/completed"
        parentTitle="Completed audits"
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
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`audits/completed/forClient/${clientId}`}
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
            <DataTable.Col source="id" />
            <DataTable.Col source="store.name" label="Party name" />
            <DataTable.Col source="store.code" />
            <DataTable.Col label="Brand" source="store.brand.name" />
            <DataTable.Col source="store.city.name" label="City" />
            <DataTable.Col source="scheduledDate" label="Scheduled date" />
            <DataTable.Col label="Completed date" source="completed.date" />

            <DataTable.Col
              label="Internal auditors"
              source="assignedEmps"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedEmpItems(record)} />
              )}
            />

            <DataTable.Col
              label="Freelancers"
              source="assignedFreelancers"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedFreelancerItems(record)} />
              )}
            />

            <DataTable.Col
              label="Vendors"
              source="assignedVendors"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedVendorItems(record)} />
              )}
            />

            <DataTable.Col
              label="Vendor Agents"
              source="assignedVars"
              className="w-36 max-w-36"
              render={(record: any) => (
                <AuditorListCell items={getAssignedVarItems(record)} />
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
