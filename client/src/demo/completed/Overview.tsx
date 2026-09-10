import { format } from "date-fns";

import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
} from "@/components/admin";
import { Aggregates } from "./Aggregates";
import { DateRangeInput } from "./DateRangeInput";

const filters = [
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v) => {
      if (v) {
        return { from: new Date(v.from), to: new Date(v.to) };
      }
    }}
    parse={(v) => {
      return {
        from: format(v.from, "yyyy-MM-dd"),
        to: format(v.to, "yyyy-MM-dd"),
      };
    }}
    alwaysOn
  />,
];

export const Overview = () => (
  <List
    perPage={25}
    sort={{ field: "store.name", order: "ASC" }}
    pagination={false}
    disableSyncWithLocation
    filters={filters}
  >
    <Aggregates />

    <div className="flex flex-row gap-4 mb-4">
      <div className="lg:w-4xl">
        <DataTable rowClick="" >
          <DataTable.Col source="id" />
          <DataTable.Col label="Store" source="store.name" />
          <DataTable.Col label="Client" source="client.name" />
          <DataTable.Col label="City" source="city.name" />
          <DataTable.Col
            label="Scheduled date"
            source="ongoing.scheduledDate"
          />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </div>
  </List>
);
