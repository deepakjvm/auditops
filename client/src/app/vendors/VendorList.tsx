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
import { FileText } from "lucide-react";

const vendorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by vendor name..."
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
      <div className="w-full min-w-0 max-w-full mb-4">
        <DataTable rowClick="show">
          <DataTable.Col source="name" label="Vendor Name" />
          <DataTable.Col
            label="Vendor Agents"
            render={(record) => {
              const variables = record?.variables || [];
              if (variables.length === 0) {
                return (
                  <span className="text-muted-foreground text-xs italic">
                    No vendor agents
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
            label="Agreement"
            render={(record) => {
              if (!record?.agreementUrl) {
                return (
                  <span className="text-xs text-muted-foreground italic">
                    None
                  </span>
                );
              }
              return (
                <a
                  href={record.agreementUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={(e) => e.stopPropagation()}
                  className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
                >
                  <FileText className="w-3.5 h-3.5" />
                  View
                </a>
              );
            }}
          />
          <DataTable.Col
            label="Commercial"
            render={(record) => {
              if (!record?.commercialUrl) {
                return (
                  <span className="text-xs text-muted-foreground italic">
                    None
                  </span>
                );
              }
              return (
                <a
                  href={record.commercialUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={(e) => e.stopPropagation()}
                  className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
                >
                  <FileText className="w-3.5 h-3.5" />
                  View
                </a>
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
    </List>
  );
};
