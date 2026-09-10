import { Breadcrumb, DataTable, List, ListPagination } from "@/components/admin";

import { Link } from "react-router";

import { Aggregates } from "./Aggregates";

export const FilterByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/audit/scheduled">Scheduled audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableSyncWithLocation
      pagination={false}
      perPage={25}
      resource="audits/scheduled/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with scheduled audits"
    >
      <Aggregates />
    
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable hasBulkActions={false} rowClick={(id) => `/audits/scheduled/forClient/${id}`}>
            <DataTable.Col source="id" />
            <DataTable.Col label="Client" source="clientName" />
            <DataTable.Col label="Scheduled audits" source="auditsCnt" />
            <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
            <DataTable.Col label="RBM number" source="clientRbmNum" />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  </div>
);
