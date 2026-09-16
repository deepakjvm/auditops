import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
  SearchInput,
  EditButton,
  ShowButton,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";

const vendorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by vendor name or phone..."
    alwaysOn
  />,
];

export const VendorList = () => {
  return (
    <List
      filters={vendorFilters}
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
        <div className="lg:w-5xl">
          <DataTable rowClick="show">
            <DataTable.Col source="name" label="Vendor Name" />
            <DataTable.Col source="phoneNum" label="Phone No." />
            <DataTable.Col
              label="Variables"
              render={(record) => {
                const variables = record?.variables || [];
                if (variables.length === 0) {
                  return (
                    <span className="text-muted-foreground text-xs italic">
                      No variables
                    </span>
                  );
                }
                const display = variables.slice(0, 3);
                const remaining = variables.length - display.length;
                return (
                  <div className="flex flex-wrap items-center gap-1.5 max-w-sm py-1">
                    {display.map(
                      (v: { id?: number; name: string }, i: number) => (
                        <Badge
                          key={v.id ?? i}
                          variant="secondary"
                          className="text-xs font-normal"
                        >
                          {v.name}
                        </Badge>
                      )
                    )}
                    {remaining > 0 && (
                      <span className="text-xs text-muted-foreground font-medium">
                        +{remaining} more
                      </span>
                    )}
                  </div>
                );
              }}
            />
            <DataTable.Col
              label="Actions"
              className="text-right"
              render={(record) => (
                <div
                  className="flex items-center justify-end gap-1"
                  onClick={(e) => e.stopPropagation()}
                >
                  <ShowButton record={record} />
                  <EditButton record={record} />
                </div>
              )}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  );
};
