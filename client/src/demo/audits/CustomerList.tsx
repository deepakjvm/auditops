import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
} from "@/components/admin";

import ImportButton from "./ImportButton";

export const CustomerList = () => {
  return (
    <List
      perPage={25}
      sort={{ field: "partyName", order: "ASC" }}
      filter={{ isPending: true }}
      pagination={false}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ImportButton />
          <ExportButton />
        </div>
      }
    >
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable>
            <DataTable.Col
              label="Store"
              source="partyName"
            />
            <DataTable.Col
              label="Client"
              source="client.name"
            />
            <DataTable.Col
              label="Id"
              source="distributorId"
            />
            <DataTable.Col
              source="type"
            />
            <DataTable.Col
              source="city"
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  );
};
