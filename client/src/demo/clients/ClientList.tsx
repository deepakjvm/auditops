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

const clientFilters = [
  <SearchInput
    source="q"
    placeholder="Search by client or manager..."
    alwaysOn
  />,
];

export const ClientList = () => {
  return (
    <List
      filters={clientFilters}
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
            <DataTable.Col source="name" label="Client Name" />
            <DataTable.Col
              source="regionalBizMgr"
              label="Regional Business Manager"
            />
            <DataTable.Col source="rbmNum" label="Phone No." />
            <DataTable.Col
              label="Brands"
              render={(record) => {
                const brands = record?.brands || [];
                if (brands.length === 0) {
                  return (
                    <span className="text-muted-foreground text-xs italic">
                      No brands
                    </span>
                  );
                }
                return (
                  <div className="flex flex-wrap gap-1.5 max-w-sm py-1">
                    {brands.map((b: { id?: number; name: string }, i: number) => (
                      <Badge
                        key={b.id ?? i}
                        variant="secondary"
                        className="text-xs font-normal"
                      >
                        {b.name}
                      </Badge>
                    ))}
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
