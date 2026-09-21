import {
  Breadcrumb,
  CreateButton,
  DataTable,
  ExportButton,
  List,
  ListPagination,
  SearchInput,
} from "@/components/admin";
import { Link } from "react-router";

import { Aggregates } from "./Aggregates";

const filters = [
  <SearchInput source="q" alwaysOn placeholder="Search client" />,
];

export const GroupByClient = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas">Proforma invoices</Link>
        </Breadcrumb.Item>
      </Breadcrumb>

      <List
        actions={
          <div className="flex items-center gap-2">
            <CreateButton resource="proformas" label="Create PI" />
            <ExportButton />
          </div>
        }
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        perPage={25}
        pagination={false}
        resource="proformas/groupedByClient"
        sort={{ field: "clientName", order: "ASC" }}
        title="Proformas by client"
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable hasBulkActions={false} rowClick={(id) => `/proformas/forClient/${id}`}>
              <DataTable.Col label="Client" source="clientName" />
              <DataTable.Col label="Audits" source="auditsCnt" />
              <DataTable.Col
                label="Total amount"
                render={(record) =>
                  new Intl.NumberFormat("en-IN", {
                    style: "currency",
                    currency: "INR",
                  }).format(record.totalAmount)
                }
                source="totalAmount"
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </div>
  );
};
