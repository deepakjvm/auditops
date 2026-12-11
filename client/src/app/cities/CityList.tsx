import { useMemo } from "react";
import { Link, useNavigate } from "react-router";
import { DirectoryHeader } from "@/components/DirectoryHeader";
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
import { useGetList, usePermissions } from "ra-core";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";
import { citiesExporter } from "@/lib/exportUtils";
import { City } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

const CityGrid = ({
  data,
  isPending,
  isFetching,
  isReadOnly,
  onFilterChanged,
  onSortChanged,
  page,
  perPage,
  total,
  onPageChange,
  onPerPageChange,
}: {
  data: City[];
  isPending: boolean;
  isFetching: boolean;
  isReadOnly?: boolean;
  onFilterChanged: (api: any) => void;
  onSortChanged: (api: any) => void;
  page: number;
  perPage: number;
  total?: number;
  onPageChange: (page: number) => void;
  onPerPageChange: (perPage: number) => void;
}) => {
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
      filter: "agTextColumnFilter",
      resizable: true,
      comparator: SERVER_SORT_COMPARATOR,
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
      <div className={`w-full h-[620px] rounded-t-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<City>
          rowData={data}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          suppressCellFocus={true}
          pagination={false}
          enableFilterHandlers={true}
          filterHandlers={SERVER_FILTER_HANDLERS}
          enableCellTextSelection={true}
          animateRows={true}
          loading={isPending || isFetching}
          onFilterChanged={(e) => onFilterChanged(e.api)}
          onSortChanged={(e) => onSortChanged(e.api)}
          onRowDoubleClicked={onRowDoubleClicked}
        />
      </div>
      <ServerPaginationBar
        page={page}
        perPage={perPage}
        total={total}
        itemCount={data.length}
        pageSizeOptions={[25, 50, 100]}
        onPageChange={onPageChange}
        onPerPageChange={onPerPageChange}
        isLoading={isPending || isFetching}
        itemLabel="city(ies)"
      />
      <div className="flex items-center justify-between text-xs text-muted-foreground px-1">
        <span>
          {!isReadOnly
            ? "Tip: Double-click any row to edit city information."
            : "Read-only view of cities."}
        </span>
      </div>
    </div>
  );
};

export const CityList = () => {
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";
  const { gridFilters, syncGridFilters } = useServerGridFilters({ debounceMs: 200 });
  const { sort, syncGridSort } = useServerGridSort({ field: "name", order: "ASC" });

  const cityFilter = useMemo(
    () => (gridFilters ? { gridFilters } : undefined),
    [gridFilters]
  );

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    50,
    JSON.stringify({ cityFilter: cityFilter ?? {}, sort })
  );

  const { data = [], total, isPending, isFetching, refetch } = useGetList<City>("cities", {
    pagination: { page, perPage },
    sort,
    filter: cityFilter,
  });

  return (
    <div>
      <DirectoryHeader
        title="Cities"
        resource="cities"
        createTo={isBusinessHead ? "/cities/create" : undefined}
        sort={sort}
        filter={cityFilter}
        exporter={citiesExporter}
        isPending={isPending}
        onRefresh={refetch}
      />
      <CityGrid
        data={data}
        isPending={isPending}
        isFetching={isFetching}
        isReadOnly={!isBusinessHead}
        onFilterChanged={syncGridFilters}
        onSortChanged={syncGridSort}
        page={page}
        perPage={perPage}
        total={total}
        onPageChange={setPage}
        onPerPageChange={handlePerPageChange}
      />
    </div>
  );
};
