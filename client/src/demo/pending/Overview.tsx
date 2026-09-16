import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
} from "@/components/admin";

import { Aggregates } from "./Aggregates";
import { ScheduleButton } from "./ScheduleButton";

const overviewFilters = [
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const Overview = () => (
  <List
    disableSyncWithLocation
    filters={overviewFilters}
    perPage={25}
    pagination={false}
    sort={{ field: "store.name", order: "ASC" }}
    title="Pending audits"
  >
    <Aggregates />

    <div className="flex flex-row gap-4 mb-4">
      <div className="lg:w-4xl">
        <DataTable rowClick="" bulkActionButtons="false">
          <DataTable.Col source="id" />
          <DataTable.Col source="store.name" label="Party name" />
          <DataTable.Col source="store.code" />
          <DataTable.Col label="Brand" source="store.brand.name" />
          <DataTable.Col source="store.phoneNum" label="Phone no." />
              <DataTable.Col source="stockQty" label="Soh" />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col source="store.city.zone" label="Zone" />
              <DataTable.Col
                source="schedule"
                label="Scheduled date"
                render={(record) => <ScheduleButton id={Number(record.id)} />}
              />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </div>
  </List>
);
