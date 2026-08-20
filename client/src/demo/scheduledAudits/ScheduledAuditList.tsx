import { AutocompleteInput, DataTable, List, ListPagination, ReferenceInput } from "@/components/admin";
import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@/components/ui/tabs"
import { Aggregates } from "./Aggregates";

const overviewFilters = [
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by city"
      label={false}
    />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by clients"
      label={false}
    />
  </ReferenceInput>
];


export const ScheduledAuditList = () => (
  <Tabs defaultValue="clients">
    <TabsList>
      <TabsTrigger value="clients">Group by Client</TabsTrigger>
      <TabsTrigger value="overview">Overview</TabsTrigger>
    </TabsList>
    <TabsContent value="clients">
      <List
        resource="audits/scheduled/filteredByClient"
        title="Filtered by client"
        perPage={25}
        sort={{ field: "store.client.name", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable rowClick={(id) => `/audits/scheduled/forClient/${id}`} >
              <DataTable.Col label="Client" source="clientName" />
              <DataTable.Col label="Scheduled audits" source="auditsCnt" />
              <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
              <DataTable.Col label="RBM number" source="clientRbmNum" />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </TabsContent>
    <TabsContent value="overview">
      <List
        resource="audits/scheduled"
        perPage={25}
        sort={{ field: "store.name", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
        filters={overviewFilters}
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable>
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col label="Client" source="store.client.name" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Scheduled date" source="ongoing.scheduledDate" />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </TabsContent>
  </Tabs>
);
