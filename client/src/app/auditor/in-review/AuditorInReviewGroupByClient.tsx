import { DataTable, List, ListPagination, SearchInput } from "@/components/admin";

import { AuditorInReviewAggregates } from "./AuditorInReviewAggregates";

const filters = [
  <SearchInput source="q" placeholder="Search client" alwaysOn />,
];

export const AuditorInReviewGroupByClient = () => (
  <div>
    <List
      disableBreadcrumb
      disableSyncWithLocation
      filters={filters}
      pagination={false}
      perPage={25}
      resource="auditor/in-review/groupedByClient"
      sort={{ field: "id", order: "ASC" }}
      title="Clients with in-review audits"
    >
      <AuditorInReviewAggregates />

      <div className="w-full min-w-0 max-w-full mb-4">
        <DataTable
          hasBulkActions={false}
          rowClick={(clientId) => `/auditor/in-review/forClient/${clientId}`}
        >
          <DataTable.Col label="Client" source="clientName" />
          <DataTable.Col label="In-review audits" source="auditsCnt" />
          <DataTable.Col label="Regional Biz. Manager" source="clientRbm" />
          <DataTable.Col label="RBM number" source="clientRbmNum" />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </List>
  </div>
);
