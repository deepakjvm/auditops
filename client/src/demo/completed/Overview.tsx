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

const filters = [
  <SearchInput source="q" placeholder="Filter by party name" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v: any) => {
      if (v) {
        return { from: new Date(v.from), to: new Date(v.to) };
      }
    }}
    parse={(v: any) => {
      return {
        from: format(v.from, "yyyy-MM-dd"),
        to: format(v.to, "yyyy-MM-dd"),
      };
    }}
    alwaysOn
  />,
  <ReferenceInput source="employeeId" reference="employees" alwaysOn>
    <AutocompleteInput placeholder="Filter by employee" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn>
    <AutocompleteInput placeholder="Filter by variable" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const Overview = () => (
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
        <DataTable rowClick="" hasBulkActions={false}>
          <DataTable.Col source="id" />
          <DataTable.Col label="Store" source="store.name" />
          <DataTable.Col label="Client" source="store.brand.client.name" />
          <DataTable.Col label="Brand" source="store.brand.name" />
          <DataTable.Col label="City" source="store.city.name" />
          <DataTable.Col label="Scheduled date" source="scheduledDate" />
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
);
