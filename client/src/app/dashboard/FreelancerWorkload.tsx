import { useMemo } from "react";
import { useGetList } from "ra-core";
import type { RaRecord } from "ra-core";
import { AgGridReact } from "ag-grid-react";
import { AllCommunityModule, ColDef, ModuleRegistry } from "ag-grid-community";
import { useTheme } from "@/components/admin/use-theme";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import { Card, CardContent } from "@/components/ui/card";
import { UserCheck } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";

ModuleRegistry.registerModules([AllCommunityModule]);

interface FreelancerWorkloadRow extends RaRecord {
  name?: string;
  assigned?: number;
  pending?: number;
  completed?: number;
}

interface FreelancerWorkloadProps {
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const FreelancerWorkloadGrid = ({
  data,
  isPending,
  onGridFilterChanged,
  onGridSortChanged,
}: {
  data: FreelancerWorkloadRow[];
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

  const columnDefs = useMemo<ColDef<FreelancerWorkloadRow>[]>(
    () => [
      {
        headerName: "Freelancer",
        field: "name",
        minWidth: 140,
        flex: 1.5,
        cellClass: "font-medium",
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
      <AgGridReact<FreelancerWorkloadRow>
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

export const FreelancerWorkload = ({ dateRange, pmId, isOyo }: FreelancerWorkloadProps) => {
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

  const { data = [], total, isPending } = useGetList<FreelancerWorkloadRow>(
    "freelancers/workload",
    {
      pagination: { page, perPage },
      sort,
      filter,
    }
  );

  return (
    <Card>
      <CardContent>
        <div className="flex items-center gap-2 mb-3">
          <div className="p-1.5 rounded-lg bg-teal-50 text-teal-600 dark:bg-teal-950/60 dark:text-teal-400">
            <UserCheck className="size-5" />
          </div>
          <h2 className="text-xl font-semibold">Freelancer assignment</h2>
        </div>
        <FreelancerWorkloadGrid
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
          itemLabel="freelancer(s)"
        />
      </CardContent>
    </Card>
  );
};

export default FreelancerWorkload;
