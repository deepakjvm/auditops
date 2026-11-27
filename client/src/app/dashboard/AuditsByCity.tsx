import { useMemo } from "react";
import { ListBase, useListContext } from "ra-core";
import type { RaRecord } from "ra-core";
import { AgGridReact } from "ag-grid-react";
import { AllCommunityModule, ColDef, ModuleRegistry } from "ag-grid-community";
import { useTheme } from "@/components/admin/use-theme";
import { Card, CardContent } from "@/components/ui/card";
import { MapPin } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";

ModuleRegistry.registerModules([AllCommunityModule]);

interface CityRow extends RaRecord {
  city?: string;
  pending?: number;
  completed?: number;
  total?: number;
}

interface AuditsByCityProps {
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const AuditsByCityGrid = () => {
  const { data, isPending } = useListContext<CityRow>();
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

  const columnDefs = useMemo<ColDef<CityRow>[]>(() => {
    return [
      {
        headerName: "City",
        field: "city",
        minWidth: 130,
        flex: 1.4,
        cellClass: "font-medium",
      },
      {
        headerName: "Pending",
        field: "pending",
        minWidth: 105,
        flex: 1,
        type: "numericColumn",
        sort: "desc",
        valueGetter: (params) => {
          if (params.data?.total != null && params.data?.completed != null) {
            return params.data.total - params.data.completed;
          }
          return params.data?.pending ?? 0;
        },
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
    ];
  }, []);

  return (
    <div className={`w-full h-[305px] rounded-md border shadow-xs ${gridThemeClass}`}>
      <AgGridReact<CityRow>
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

export const AuditsByCity = ({ dateRange, pmId, isOyo }: AuditsByCityProps) => {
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
          resource="audits/byCity"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "pending", order: "DESC" }}
        >
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-sky-50 text-sky-600 dark:bg-sky-950/60 dark:text-sky-400">
              <MapPin className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Audits by City</h2>
          </div>
          <AuditsByCityGrid />
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default AuditsByCity;
