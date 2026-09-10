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
        <Link to="/audit/completed">Completed audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableBreadcrumb
      disableSyncWithLocation
      pagination={false}
      perPage={25}
      resource="audits/completed/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with completed audits"
    >
      <Aggregates />
    
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable
            hasBulkActions={false}
            rowClick={(clientId) => `forClient/${clientId}`}
          >
            <DataTable.Col label="Client" source="clientName" />
            <DataTable.Col label="Completed audits" source="auditsCnt" />
            <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
            <DataTable.Col label="RBM number" source="clientRbmNum" />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  </div>
);
