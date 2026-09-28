import { Breadcrumb, DataTable, List, ListPagination, SearchInput } from "@/components/admin";
import { Link } from "react-router";

import { CompletedBillingAggregates } from "./CompletedBillingAggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn key="q" />,
];

export const CompletedBillingGroupByClient = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/audits/completed-billing">Completed billing</Link>
      </Breadcrumb.Item>
    </Breadcrumb>

    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
      pagination={false}
      perPage={25}
      resource="audits/completed-billing/groupedByClient"
      sort={{ field: "auditsCnt", order: "DESC" }}
      title="Clients with completed billing"
    >
      <CompletedBillingAggregates />

      <div className="w-full min-w-0 max-w-full mb-4">
        <DataTable
          hasBulkActions={false}
          rowClick={(clientId) => `/audits/completed-billing/forClient/${clientId}`}
        >
          <DataTable.Col label="Client" source="clientName" className="font-medium" />
          <DataTable.Col label="Completed billing audits" source="auditsCnt" />
          <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
          <DataTable.Col label="RBM number" source="clientRbmNum" />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </List>
  </div>
);
