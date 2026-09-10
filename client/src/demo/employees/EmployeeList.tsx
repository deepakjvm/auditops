import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
} from "@/components/admin";

export const EmployeeList = () => {
  return (
    <List
      perPage={25}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ExportButton />
        </div>
      }
    >
      <div className="flex flex-row gap-4 mb-4">
        <div className="lg:w-4xl">
          <DataTable>
            <DataTable.Col source="name" />
            <DataTable.Col source="phoneNum" label="Phone no."/>
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  );
};
