import { useState } from "react";
import {
  AutocompleteInput,
  Breadcrumb,
  BulkExportButton,
  RecordField,
  Show,
  DataTable,
  ExportButton,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { Link, useParams } from "react-router";

import ScheduleButton from "./ScheduleButton";
import { RecordRepresentation } from "ra-core";

const filters = [
  <SearchInput source="q" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
];

export const PendingAuditShow = () => {
  const { id: clientId } = useParams();
  const [date, setDate] = useState<Date>();

  return (
    <div>
      <Show resource="clients" id={clientId} disableBreadcrumb>
        <Breadcrumb>
          <Breadcrumb.Item>
            <Link to="/">Dashboard</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Link to="/audits/pending">Pending audits</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            Client "<RecordRepresentation />"
          </Breadcrumb.Item>
        </Breadcrumb>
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
        resource="audits/pending/forClient"
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        filter={{ clientId: clientId }}
        filters={filters}
        pagination={false}
        actions={<ExportButton />}
        title="Pending audits"
        disableBreadcrumb
        disableSyncWithLocation
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              bulkActionButtons={
                <>
                  <BulkExportButton />
                </>
              }
            >
              <DataTable.Col source="store.name" label="Party name" />
              <DataTable.Col source="store.phoneNum" label="Phone no." />
              <DataTable.Col source="stockQty" label="Soh" />
              <DataTable.Col source="city.name" label="City" />
              <DataTable.Col source="city.state" label="State" />
              <DataTable.Col source="city.zone" label="Zone" />
              <DataTable.Col
                source="schedule"
                label="Scheduled date"
                render={(record) => <ScheduleButton id={Number(record.id)} />}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </div>
  );
};
