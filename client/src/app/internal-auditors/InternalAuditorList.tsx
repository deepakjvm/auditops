import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
  SearchInput,
  EditButton,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";

const internalAuditorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, code, phone, or location..."
    alwaysOn
  />,
];

export const InternalAuditorList = () => {
  return (
    <List
      filters={internalAuditorFilters}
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
      <div className="w-full min-w-0 max-w-full mb-4">
        <DataTable rowClick="edit">
          <DataTable.Col source="name" label="Name" />
          <DataTable.Col source="employeeCode" label="Employee Code" />
          <DataTable.Col source="phoneNum" label="Phone no." />
          <DataTable.Col source="email" label="Email" />
          <DataTable.Col source="location" label="Location" />
          <DataTable.Col
            source="vehicle"
            label="Vehicle"
            render={(record) =>
              record?.vehicle ? (
                <Badge variant="secondary" className="text-xs">
                  {record.vehicle}
                </Badge>
              ) : (
                <span className="text-muted-foreground text-xs">-</span>
              )
            }
          />
          <DataTable.Col
            render={(record) => (
              <div className="flex items-center justify-end">
                <EditButton record={record} />
              </div>
            )}
          />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>
    </List>
  );
};
