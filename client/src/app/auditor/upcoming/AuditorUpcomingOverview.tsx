import { useMemo, useState } from "react";
import { format } from "date-fns";
import {
  AutocompleteInput,
  List,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Button } from "@/components/ui/button";
import { Eye, Mail } from "lucide-react";
import { useListContext } from "ra-core";
import { useSearchParams } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { AuditorUpcomingAggregates } from "./AuditorUpcomingAggregates";
import { DateRangeInput } from "@/components/admin";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";

ModuleRegistry.registerModules([AllCommunityModule]);

const filters = [
  <SearchInput source="q" placeholder="Search store, code, client, city..." alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by client" label={false} optionText="name" />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v: any) => {
      if (v) {
        return {
          from: v.from ? new Date(v.from) : undefined,
          to: v.to ? new Date(v.to) : undefined,
        };
      }
    }}
    parse={(v: any) => {
      if (!v || (!v.from && !v.to)) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
];

interface AuditorUpcomingGridProps {
  onSelectAudit: (id: number | string) => void;
}

const AuditorUpcomingGrid = ({ onSelectAudit }: AuditorUpcomingGridProps) => {
  const { data = [], isPending } = useListContext<any>();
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

  const columnDefs = useMemo<ColDef<any>[]>(
    () => [
      {
        headerName: "Audit #",
        field: "id",
        minWidth: 95,
        width: 100,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        pinned: "left",
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-mono text-xs">#{params.value}</span>
        ),
      },
      {
        headerName: "Audit date",
        field: "scheduledDate",
        minWidth: 140,
        flex: 1.0,
        filter: "agDateColumnFilter",
        cellRenderer: (params: ICellRendererParams) => {
          const record = params.data;
          if (!record) return null;
          return (
            <div className="flex flex-col justify-center h-full">
              <span>{record.scheduledDate || "-"}</span>
              {record.timeFrom && record.timeTo && (
                <span className="text-[11px] text-muted-foreground font-normal">
                  {String(record.timeFrom).slice(0, 5)} - {String(record.timeTo).slice(0, 5)}
                  {String(record.timeTo).slice(0, 5) < String(record.timeFrom).slice(0, 5) &&
                    " (+1 day)"}
                </span>
              )}
            </div>
          );
        },
      },
      {
        headerName: "Shift",
        field: "store.shift",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const shift = params.data?.store?.shift;
          if (!shift) return "—";
          if (shift === "DAY_SHIFT" || shift.toLowerCase() === "day shift") return "Day shift";
          if (shift === "NIGHT_SHIFT" || shift.toLowerCase() === "night shift") return "Night shift";
          return shift.replace(/_/g, " ");
        },
      },
      {
        headerName: "Store",
        field: "store.name",
        minWidth: 160,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.name || "-",
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-medium text-foreground truncate">{params.value}</span>
        ),
      },
      {
        headerName: "Party Code",
        field: "store.code",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.code || "-",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.city?.name || "-",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 120,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.brand?.name || "-",
      },
      {
        headerName: "Project Manager",
        field: "projectManager.name",
        minWidth: 150,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.projectManager?.name || "-",
        cellRenderer: (params: ICellRendererParams) => {
          const pm = params.data?.projectManager;
          if (!pm?.name) return <span className="text-muted-foreground">—</span>;
          return (
            <span className="flex items-center gap-1.5 text-xs text-muted-foreground truncate h-full">
              <span className="truncate">{pm.name}</span>
              {pm.email && (
                <a
                  href={`mailto:${pm.email}`}
                  className="text-primary hover:underline inline-flex items-center shrink-0"
                  onClick={(e) => e.stopPropagation()}
                  title={pm.email}
                >
                  <Mail className="size-3" />
                </a>
              )}
            </span>
          );
        },
      },
      {
        headerName: "Actions",
        minWidth: 70,
        width: 75,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams) => {
          const record = params.data;
          if (!record) return null;
          return (
            <div
              className="flex items-center justify-center h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                size="sm"
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
                onClick={() => onSelectAudit(record.id)}
                title="View Details"
                aria-label="View Details"
              >
                <Eye className="size-3.5" />
              </Button>
            </div>
          );
        },
      },
    ],
    [onSelectAudit]
  );

  return (
    <div
      className={`w-full rounded-lg border border-border shadow-2xs overflow-hidden mb-4 ${gridThemeClass}`}
      style={{ height: "600px" }}
    >
      <AgGridReact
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
        onRowDoubleClicked={(e) => {
          if (e.data?.id) onSelectAudit(e.data.id);
        }}
      />
    </div>
  );
};

export const AuditorUpcomingOverview = () => {
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = useMemo(() => {
    if (!filterParam) return undefined;
    try {
      return JSON.parse(filterParam);
    } catch {
      return undefined;
    }
  }, [filterParam]);

  return (
    <>
      <List
        key={filterParam || "default"}
        resource="auditor/upcoming"
        disableBreadcrumb
        perPage={50000}
        sort={{ field: "scheduledDate", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        filterDefaultValues={filterDefaultValues}
        title="Upcoming audits"
      >
        <AuditorUpcomingAggregates />
        <AuditorUpcomingGrid onSelectAudit={setSelectedAuditId} />
      </List>

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
        canReschedule={false}
      />
    </>
  );
};
