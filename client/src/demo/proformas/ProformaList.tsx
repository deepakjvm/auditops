import { Breadcrumb, DataTable, List, ListPagination } from "@/components/admin";
import { Link } from "react-router";

export const ProformaList = () => {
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
        disableBreadcrumb
        perPage={25}
        pagination={false}
        resource="proformas/groupedByClient"
        sort={{ field: "clientName", order: "ASC" }}
        title="Proforamas by client"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable hasBulkActions={false} rowClick={(id) => `forClient/${id}`}>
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
