import { Breadcrumb, DataTable, List, ListPagination, SearchInput } from "@/components/admin";

import { Link } from "react-router";

import { Aggregates } from "./Aggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn />,
];

export const GroupByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/audits/completed">Completed audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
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
            rowClick={(clientId) => `/audits/completed/forClient/${clientId}`}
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
