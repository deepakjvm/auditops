import { useMemo } from "react";
import { ListBase, useListContext } from "ra-core";
import type { RaRecord } from "ra-core";
import { AgGridReact } from "ag-grid-react";
import { AllCommunityModule, ColDef, ModuleRegistry } from "ag-grid-community";
import { useTheme } from "@/components/admin/use-theme";
import { Card, CardContent } from "@/components/ui/card";
import { Users } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";

ModuleRegistry.registerModules([AllCommunityModule]);

interface EmployeeWorkloadRow extends RaRecord {
  name?: string;
  today?: number;
  assigned?: number;
  completed?: number;
}

interface EmployeeWorkloadProps {
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const EmployeeWorkloadGrid = () => {
  const { data, isPending } = useListContext<EmployeeWorkloadRow>();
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
      filter: true,
      resizable: true,
    }),
    []
  );

  const columnDefs = useMemo<ColDef<EmployeeWorkloadRow>[]>(
    () => [
      {
        headerName: "Auditor",
        field: "name",
        minWidth: 140,
        flex: 1.5,
        cellClass: "font-medium",
      },
      {
        headerName: "Today",
        field: "today",
        minWidth: 90,
        flex: 1,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? String(params.value) : "0",
      },
      {
        headerName: "Assigned",
        field: "assigned",
        minWidth: 95,
        flex: 1,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? String(params.value) : "0",
      },
      {
        headerName: "Completed",
        field: "completed",
        minWidth: 95,
        flex: 1,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? String(params.value) : "0",
      },
    ],
    []
  );

  return (
    <div className={`w-full h-[305px] rounded-md border shadow-xs ${gridThemeClass}`}>
      <AgGridReact<EmployeeWorkloadRow>
        rowData={data || []}
        columnDefs={columnDefs}
        defaultColDef={defaultColDef}
        suppressCellFocus={true}
        loading={isPending}
        pagination={true}
        paginationPageSize={10}
        paginationPageSizeSelector={[5, 10, 20]}
        enableCellTextSelection={true}
        animateRows={true}
      />
    </div>
  );
};

export const EmployeeWorkload = ({ dateRange, pmId, isOyo }: EmployeeWorkloadProps) => {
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
    return Object.keys(filterObj).length > 0 ? filterObj : undefined;
  }, [dateRange, pmId, isOyo]);

  return (
    <Card>
      <CardContent>
        <ListBase
          key={filter ? JSON.stringify(filter) : "all"}
          resource="internal-auditors/workload"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "name", order: "ASC" }}
        >
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-violet-50 text-violet-600 dark:bg-violet-950/60 dark:text-violet-400">
              <Users className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Auditor work summary</h2>
          </div>
          <EmployeeWorkloadGrid />
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default EmployeeWorkload;
