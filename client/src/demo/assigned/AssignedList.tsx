import {
  DataTable,
  List,
  ListPagination,
} from "@/components/admin"
import { Aggregates } from "./Aggregates";

const AssignedList = () => (
  <List
    perPage={25}
    sort={{ field: "store.client.name", order: "ASC" }}
    pagination={false}
    disableSyncWithLocation
  >
    <Aggregates />

    <div className="flex flex-row gap-4 mb-4">
      <div className="lg:w-4xl">
        <DataTable rowClick={(id) => `/audits/assigned/forClient/${id}`}>
          <DataTable.Col label="Client" source="clientName" />
          <DataTable.Col label="Scheduled audits" source="auditsCnt" />
          <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
          <DataTable.Col label="RBM number" source="clientRbmNum" />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </div>
  </List>
);

export default AssignedList;
