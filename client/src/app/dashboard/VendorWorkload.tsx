import { useMemo } from "react";
import { useGetList } from "ra-core";
import type { RaRecord } from "ra-core";
import { AgGridReact } from "ag-grid-react";
import { AllCommunityModule, ColDef, ModuleRegistry } from "ag-grid-community";
import { useTheme } from "@/components/admin/use-theme";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import { Card, CardContent } from "@/components/ui/card";
import { Truck } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";

ModuleRegistry.registerModules([AllCommunityModule]);

interface VendorWorkloadRow extends RaRecord {
  name?: string;
  variables?: number;
  assigned?: number;
  pending?: number;
  completed?: number;
}

interface VendorWorkloadProps {
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const VendorWorkloadGrid = ({
  data,
  isPending,
  onGridFilterChanged,
  onGridSortChanged,
}: {
  data: VendorWorkloadRow[];
  isPending: boolean;
  onGridFilterChanged?: (api: any) => void;
  onGridSortChanged?: (api: any) => void;
}) => {
  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: "agTextColumnFilter",
      resizable: true,
      comparator: SERVER_SORT_COMPARATOR,
    }),
    []
  );

  const columnDefs = useMemo<ColDef<VendorWorkloadRow>[]>(
    () => [
      {
        headerName: "Vendor",
        field: "name",
        minWidth: 140,
        flex: 1.5,
        cellClass: "font-medium",
      },
      {
        headerName: "Agents",
        field: "variables",
        minWidth: 100,
        flex: 1,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) =>
          params.value != null ? String(params.value) : "0",
      },
      {
        headerName: "Pending",
        field: "pending",
        minWidth: 95,
        flex: 1,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        sort: "desc",
        valueGetter: (params) => params.data?.pending ?? params.data?.assigned ?? 0,
        valueFormatter: (params) =>
          params.value != null ? String(params.value) : "0",
      },
      {
        headerName: "Completed",
        field: "completed",
        minWidth: 95,
        flex: 1,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) =>
          params.value != null ? String(params.value) : "0",
      },
    ],
    []
  );

  return (
    <div className={`w-full h-[265px] rounded-t-md border shadow-xs ${gridThemeClass}`}>
      <AgGridReact<VendorWorkloadRow>
        rowData={data || []}
        columnDefs={columnDefs}
        defaultColDef={defaultColDef}
        suppressCellFocus={true}
        loading={isPending}
        pagination={false}
        enableFilterHandlers={true}
        filterHandlers={SERVER_FILTER_HANDLERS}
        enableCellTextSelection={true}
        animateRows={true}
        onFilterChanged={(e) => onGridFilterChanged?.(e.api)}
        onSortChanged={(e) => onGridSortChanged?.(e.api)}
      />
    </div>
  );
};

export const VendorWorkload = ({ dateRange, pmId, isOyo }: VendorWorkloadProps) => {
  const { gridFilters, syncGridFilters } = useServerGridFilters({ debounceMs: 200 });
  const { sort, syncGridSort } = useServerGridSort({ field: "pending", order: "DESC" });

  const filter = useMemo(() => {
    const filterObj: Record<string, unknown> = {};
    if (isOyo !== undefined) {
      filterObj.isOyo = isOyo;
    }
    if (dateRange?.from) {
      filterObj.dateRange = {
        from: format(dateRange.from, "yyyy-MM-dd"),
        to: format(dateRange.to ?? dateRange.from, "yyyy-MM-dd"),
      };
    }
    if (pmId) {
      filterObj.pmId = pmId;
    }
    if (gridFilters) {
      filterObj.gridFilters = gridFilters;
    }
    return Object.keys(filterObj).length > 0 ? filterObj : undefined;
  }, [dateRange, pmId, isOyo, gridFilters]);

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    10,
    JSON.stringify({ filter: filter ?? {}, sort })
  );

  const { data = [], total, isPending } = useGetList<VendorWorkloadRow>("vendors/workload", {
    pagination: { page, perPage },
    sort,
    filter,
  });

  return (
    <Card>
      <CardContent>
        <div className="flex items-center gap-2 mb-3">
          <div className="p-1.5 rounded-lg bg-amber-50 text-amber-600 dark:bg-amber-950/60 dark:text-amber-400">
            <Truck className="size-5" />
          </div>
          <h2 className="text-xl font-semibold">Vendor assignment</h2>
        </div>
        <VendorWorkloadGrid
          data={data}
          isPending={isPending}
          onGridFilterChanged={syncGridFilters}
          onGridSortChanged={syncGridSort}
        />
        <ServerPaginationBar
          compact
          page={page}
          perPage={perPage}
          total={total}
          itemCount={data.length}
          pageSizeOptions={[5, 10, 20]}
          onPageChange={setPage}
          onPerPageChange={handlePerPageChange}
          isLoading={isPending}
          itemLabel="vendor(s)"
        />
      </CardContent>
    </Card>
  );
};

export default VendorWorkload;
