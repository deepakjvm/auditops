import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { format } from "date-fns";

import { Aggregates } from "./Aggregates";
import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  AuditorListCell,
  getAssignedEmpItems,
  getAssignedFreelancerItems,
  getAssignedVendorItems,
  getAssignedVarItems,
} from "../audits/AuditorListCell";
import { Audit } from "../types";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} optionText="name" />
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

export const Overview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);

  return (
    <>
      <List
        resource="audits/completed"
        disableBreadcrumb
        perPage={25}
        sort={{ field: "scheduledDate", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Completed audits"
      >
        <Aggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
              hasBulkActions={false}
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col source="scheduledDate" label="Scheduled date" />
              <DataTable.Col label="Completed date" source="completed.date" />

              <DataTable.Col
                label="Internal auditors"
                source="assignedEmps"
                className="w-36 max-w-36"
                render={(record: Audit) => (
                  <AuditorListCell items={getAssignedEmpItems(record)} />
                )}
              />

              <DataTable.Col
                label="Freelancers"
                source="assignedFreelancers"
                className="w-36 max-w-36"
                render={(record: Audit) => (
                  <AuditorListCell items={getAssignedFreelancerItems(record)} />
                )}
              />

              <DataTable.Col
                label="Vendors"
                source="assignedVendors"
                className="w-36 max-w-36"
                render={(record: Audit) => (
                  <AuditorListCell items={getAssignedVendorItems(record)} />
                )}
              />

              <DataTable.Col
                label="Vendor Agents"
                source="assignedVars"
                className="w-36 max-w-36"
                render={(record: Audit) => (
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
    </>
  );
};
