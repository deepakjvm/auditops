import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
  SearchInput,
} from "@/components/admin";

const cityFilters = [
  <SearchInput source="q" placeholder="Search by name or state..." alwaysOn />,
];

export const CityList = () => {
  return (
    <List
      filters={cityFilters}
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
          <DataTable rowClick="edit">
            <DataTable.Col source="name" label="City" />
            <DataTable.Col source="state" label="State" />
            <DataTable.Col source="zone" label="Zone" />
            <DataTable.Col
              source="isMetro"
              label="Metro"
              render={(record) => (
                <span
                  className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${
                    record.isMetro
                      ? "bg-primary/10 text-primary"
                      : "bg-muted text-muted-foreground"
                  }`}
                >
                  {record.isMetro ? "Metro" : "Non-Metro"}
                </span>
              )}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  );
};
