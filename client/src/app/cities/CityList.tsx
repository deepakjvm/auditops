import { useMemo } from "react";
import { Link, useNavigate } from "react-router";
import {
  ExportButton,
  List,
  CreateButton,
  SearchInput,
} from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Button } from "@/components/ui/button";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ModuleRegistry,
  RowDoubleClickedEvent,
} from "ag-grid-community";
import { Pencil } from "lucide-react";
import { useListContext, usePermissions } from "ra-core";
import { citiesExporter } from "@/lib/exportUtils";
import { City } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

const cityFilters = [
  <SearchInput source="q" placeholder="Search by name or state..." alwaysOn key="q" />,
];

const CityGrid = ({ isReadOnly }: { isReadOnly?: boolean }) => {
  const { data = [], isPending } = useListContext<City>();
  const navigate = useNavigate();
  const { theme } = useTheme();

  const gridThemeClass =
    theme === "dark" ? "ag-theme-alpine-dark" : "ag-theme-alpine";

  const columnDefs = useMemo<ColDef<City>[]>(
    () => [
      {
        field: "name",
        headerName: "City",
        minWidth: 160,
        flex: 1.2,
        cellRenderer: (params: any) => (
          <span className="font-medium text-foreground">{params.value || "—"}</span>
        ),
      },
      {
        field: "state",
        headerName: "State",
        minWidth: 160,
        flex: 1,
        cellRenderer: (params: any) => (
          <span className="text-xs">{params.value || "—"}</span>
        ),
      },
      {
        field: "zone",
        headerName: "Zone",
        minWidth: 120,
        cellRenderer: (params: any) => (
          <span className="text-xs">{params.value || "—"}</span>
        ),
      },
      {
        field: "isMetro",
        headerName: "Metro Classification",
        minWidth: 150,
        cellRenderer: (params: any) => (
          <span
            className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${
              params.value
                ? "bg-primary/10 text-primary"
                : "bg-muted text-muted-foreground"
            }`}
          >
            {params.value ? "Metro" : "Non-Metro"}
          </span>
        ),
      },
      ...(!isReadOnly
        ? [
            {
              headerName: "Actions",
              width: 85,
              minWidth: 80,
              pinned: "right" as const,
              sortable: false,
              filter: false,
              resizable: false,
              cellStyle: {
                display: "flex",
                alignItems: "center",
                justifyContent: "flex-end",
                paddingLeft: "4px",
                paddingRight: "8px",
              },
              cellRenderer: (params: any) => {
                const record = params.data;
                if (!record) return null;
                return (
                  <div
                    className="flex items-center justify-end gap-1 h-full"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <Tooltip>
                      <TooltipTrigger asChild>
                        <Button variant="outline" size="icon" className="h-7 w-7" asChild>
                          <Link to={`/cities/${record.id}`} onClick={(e) => e.stopPropagation()}>
                            <Pencil className="w-3.5 h-3.5" />
                          </Link>
                        </Button>
                      </TooltipTrigger>
                      <TooltipContent side="top">
                        <p className="text-xs">Edit</p>
                      </TooltipContent>
                    </Tooltip>
                  </div>
                );
              },
            },
          ]
        : []),
    ],
    [isReadOnly]
  );

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const onRowDoubleClicked = (event: RowDoubleClickedEvent<City>) => {
    if (!isReadOnly && event.data?.id) {
      navigate(`/cities/${event.data.id}`);
    }
  };

  return (
    <div className="w-full space-y-2 mb-4">
      <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<City>
          rowData={data}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          suppressCellFocus={true}
          pagination={true}
          paginationPageSize={25}
          paginationPageSizeSelector={[10, 25, 50, 100]}
          enableCellTextSelection={true}
          animateRows={true}
          loading={isPending}
          onRowDoubleClicked={onRowDoubleClicked}
        />
      </div>
      <div className="flex items-center justify-between text-xs text-muted-foreground px-1">
        <span>
          {!isReadOnly
            ? "Tip: Double-click any row to edit city information."
            : "Read-only view of cities."}
        </span>
        <span>Showing {data.length} cit(ies)</span>
      </div>
    </div>
  );
};

export const CityList = () => {
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";

  return (
    <List
      filters={cityFilters}
      perPage={1000}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      exporter={citiesExporter}
      actions={
        <div className="flex items-center gap-2">
          {isBusinessHead && <CreateButton />}
          <ExportButton exporter={citiesExporter} label="Export" />
        </div>
      }
    >
      <CityGrid isReadOnly={!isBusinessHead} />
    </List>
  );
};
