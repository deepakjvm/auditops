import { Breadcrumb, DataTable, List, ListPagination, SearchInput } from "@/components/admin";
import { Link } from "react-router";

import { AuditorUpcomingAggregates } from "./AuditorUpcomingAggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn />,
];

export const AuditorUpcomingGroupByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/auditor/upcoming">Upcoming audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
      pagination={false}
      perPage={25}
      resource="auditor/upcoming/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with upcoming audits"
    >
      <AuditorUpcomingAggregates />

      <div className="w-full min-w-0 max-w-full mb-4">
        <DataTable
          hasBulkActions={false}
          rowClick={(clientId) => `/auditor/upcoming/forClient/${clientId}`}
        >
          <DataTable.Col label="Client" source="clientName" className="font-medium" />
          <DataTable.Col label="Upcoming audits" source="auditsCnt" />
          <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
          <DataTable.Col label="RBM number" source="clientRbmNum" />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </List>
  </div>
);
