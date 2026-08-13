import {
  RecordField,
  Show,
  DataTable,
  ExportButton,
  List,
  ListPagination,
} from "@/components/admin";
import { Link, useParams } from "react-router";

export const PendingAuditShow = () => {
  const { id: clientId } = useParams();

  return (
    <div>
      <Show resource="clients" id={clientId}>
        <div className="flex flex-col gap-4 mb-4">
          <RecordField source="name" label="Client" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField source="rbmNum" label="RBM phone no." />
        </div>
      </Show>

      <List
        perPage={25}
        sort={{ field: "partyName", order: "ASC" }}
        filter={{ client_id: clientId }}
        pagination={false}
        actions={<ExportButton />}
        resource="pendingAudits/forClient"
        title="Pending audits"
        disableSyncWithLocation
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable rowClick={(id) => `/pendingAudits/${id}/assignAuditors`}>
              <DataTable.Col source="partyName" />
              <DataTable.Col source="distributorId" />
              <DataTable.Col source="contactNum" label="Phone no." />
              <DataTable.Col source="type" />
              <DataTable.Col source="city" />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </div>
  );
};
