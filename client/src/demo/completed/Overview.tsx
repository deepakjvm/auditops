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
      if (!v) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
  <ReferenceInput source="employeeId" reference="employees" alwaysOn>
    <AutocompleteInput placeholder="Filter by employee" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn>
    <AutocompleteInput placeholder="Filter by variable" label={false} optionText="name" />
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
        perPage={25}
        sort={{ field: "scheduledDate", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Completed audits"
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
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
                label="Internal employees"
                source="assignedEmps"
                render={(record: any) => (
                  <>
                    {record.assignedEmps?.map((ae: any, i: number) => (
                      <span key={ae.employee?.id ?? i} title={ae.employee?.phoneNum}>
                        {i > 0 && ", "}
                        {ae.employee?.name}
                      </span>
                    ))}
                  </>
                )}
              />

              <DataTable.Col label="Vendor" source="vendor.name" />

              <DataTable.Col
                label="Vendor employees"
                source="assignedVars"
                render={(record: any) => (
                  <>
                    {record.assignedVars?.map((av: any, i: number) => (
                      <span key={av.variable?.id ?? i} title={av.variable?.phoneNum}>
                        {i > 0 && ", "}
                        {av.variable?.name}
                      </span>
                    ))}
                  </>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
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
