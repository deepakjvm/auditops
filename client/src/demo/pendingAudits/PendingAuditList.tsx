import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
} from "@/components/admin";
import ImportButton from "./ImportButton";

export const PendingAuditList = () => {
  return (
    <List
      perPage={25}
      sort={{ field: "client.name", order: "ASC" }}
      pagination={false}
      actions={
        <div className="flex items-center gap-2">
          <ImportButton />
          <ExportButton />
        </div>
      }
      disableSyncWithLocation
    >
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable>
            <DataTable.Col
              label="Client"
              source="clientName"
            />
            <DataTable.Col
              label="Pending audits"
              source="auditsCnt"
            />
            <DataTable.Col
              label="Regional Biz. Manager"
              source="clientRbm"
            />
            <DataTable.Col
              label="RBM number"
              source="clientRbmNum"
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  );
};
