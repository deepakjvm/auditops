import { Breadcrumb, DataTable, List, ListPagination, SearchInput } from "@/components/admin";
import { Link } from "react-router";

import { AuditorCompletedAggregates } from "./AuditorCompletedAggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn />,
];

export const AuditorCompletedGroupByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/auditor/completed">Completed audits</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
      pagination={false}
      perPage={25}
      resource="auditor/completed/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with completed audits"
    >
      <AuditorCompletedAggregates />

      <div className="flex flex-row gap-4 mb-4">
        <div className="w-full lg:max-w-5xl">
          <DataTable
            hasBulkActions={false}
            rowClick={(clientId) => `/auditor/completed/forClient/${clientId}`}
          >
            <DataTable.Col label="Client" source="clientName" className="font-medium" />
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
