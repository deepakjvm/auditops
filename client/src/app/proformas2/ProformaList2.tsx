import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import { useGetList, useDataProvider } from "ra-core";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  GridApi,
  GridReadyEvent,
  ICellRendererParams,
  ModuleRegistry,
  RowDoubleClickedEvent,
} from "ag-grid-community";
import {
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  Download,
  Eye,
  FileSpreadsheet,
  IndianRupee,
  RefreshCw,
  X,
} from "lucide-react";
import { format } from "date-fns";
import { exportProformasCsv, fetchAllListRecords } from "@/lib/exportUtils";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";

import { Breadcrumb } from "@/components/admin";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { CardWithIcon } from "../dashboard/CardWithIcon";
import { PiDetailsSheet } from "./PiDetailsSheet";
import { cn } from "@/lib/utils";

// Register AG Grid Community Modules
ModuleRegistry.registerModules([AllCommunityModule]);

export interface ProformaItem {
  id: number;
  proformaNum: string;
  clientName: string;
  clientId?: number;
  proformaAmt: number;
  proformaGst?: number;
  brands?: string[];
  auditTypes?: string[];
  auditsCnt?: number;
  completedAuditsCnt?: number;
  allAuditsCompleted?: boolean;
  creationDate?: string;
}

const formatCurrency = (val: number | null | undefined) => {
  if (val == null) return "-";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};



export const ProformaList2 = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const [gridApi, setGridApi] = useState<GridApi<ProformaItem> | null>(null);

  const rawProformaId = searchParams.get("proformaId") || searchParams.get("piId") || searchParams.get("pi");
  const urlProformaId = useMemo(() => {
    if (!rawProformaId) return null;
    const parsed = Number(rawProformaId);
    return !isNaN(parsed) ? parsed : null;
  }, [rawProformaId]);

  const [selectedProformaId, setSelectedProformaId] = useState<number | null>(() => urlProformaId);
  const [selectedPi, setSelectedPi] = useState<ProformaItem | null>(null);
  const [selectedProformas, setSelectedProformas] = useState<ProformaItem[]>([]);
  const [quickFilter, setQuickFilter] = useState<"all" | "completed" | "today">("all");
  const [displayedRows, setDisplayedRows] = useState<ProformaItem[] | null>(null);
  const { gridFilters, syncGridFilters } = useServerGridFilters({ debounceMs: 200 });
  const { sort, syncGridSort } = useServerGridSort({ field: "id", order: "DESC" });

  const proformaFilter = useMemo(() => {
    const f: Record<string, any> = {};
    if (quickFilter !== "all") {
      f.quickFilter = quickFilter;
    }
    if (gridFilters) {
      f.gridFilters = gridFilters;
    }
    return Object.keys(f).length > 0 ? f : undefined;
  }, [quickFilter, gridFilters]);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const dataProvider = useDataProvider();

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    20,
    JSON.stringify({ proformaFilter: proformaFilter ?? {}, sort })
  );

  const { data, total, isPending, isFetching, refetch } = useGetList<ProformaItem>("proformas", {
    pagination: { page, perPage },
    sort,
    filter: proformaFilter,
  });

  useEffect(() => {
    if (urlProformaId) {
      setSelectedProformaId(urlProformaId);
      if (data) {
        const found = data.find((p) => p.id === urlProformaId);
        if (found) {
          setSelectedPi(found);
        }
      }
    } else if (selectedProformaId !== null && !urlProformaId) {
      setSelectedProformaId(null);
      setSelectedPi(null);
    }
  }, [urlProformaId, data]);

  const openPiDetails = useCallback((item: ProformaItem | number | string) => {
    const id = typeof item === "object" ? item.id : Number(item);
    if (typeof item === "object") {
      setSelectedPi(item);
    }
    setSelectedProformaId(id);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set("proformaId", String(id));
      return next;
    });
  }, [setSearchParams]);

  const closePiDetails = useCallback(() => {
    setSelectedPi(null);
    setSelectedProformaId(null);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.delete("proformaId");
      next.delete("piId");
      next.delete("pi");
      return next;
    }, { replace: true });
    refetch();
  }, [setSearchParams, refetch]);

  const todayStr = useMemo(() => format(new Date(), "yyyy-MM-dd"), []);

  const filteredData = useMemo(() => {
    return data ?? [];
  }, [data]);

  const handleFilterChanged = useCallback(
    (event: { api: GridApi<ProformaItem> }) => {
      syncGridFilters(event.api);
      if (!event.api.isAnyFilterPresent()) {
        setDisplayedRows(null);
        return;
      }
      const rows: ProformaItem[] = [];
      event.api.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rows.push(node.data);
        }
      });
      setDisplayedRows((prev) => {
        if (prev && prev.length === rows.length && prev.every((r, i) => r.id === rows[i].id)) {
          return prev;
        }
        return rows;
      });
    },
    [syncGridFilters]
  );

  const activeRows = displayedRows ?? filteredData;

  const totalPiCount = useMemo(() => {
    return total ?? data?.length ?? 0;
  }, [total, data?.length]);

  const totalPiAmount = useMemo(() => {
    return activeRows.reduce((sum, p) => sum + (p.proformaAmt || 0), 0);
  }, [activeRows]);

  const completedPiCount = useMemo(() => {
    return activeRows.filter(
      (p) =>
        p.allAuditsCompleted ||
        (p.auditsCnt != null && p.auditsCnt > 0 && p.completedAuditsCnt === p.auditsCnt)
    ).length;
  }, [activeRows]);

  const todayPiCount = useMemo(() => {
    return activeRows.filter((p) => p.creationDate === todayStr).length;
  }, [activeRows, todayStr]);

  const onGridReady = useCallback((params: GridReadyEvent<ProformaItem>) => {
    setGridApi(params.api);
  }, []);

  const onSelectionChanged = useCallback(() => {
    if (gridApi) {
      const rows = gridApi.getSelectedRows();
      setSelectedProformas(rows);
    }
  }, [gridApi]);

  const clearSelection = useCallback(() => {
    gridApi?.deselectAll();
    setSelectedProformas([]);
  }, [gridApi]);

  const exportCsv = useCallback(async () => {
    const rowsToExport: ProformaItem[] = [];
    if (selectedProformas.length > 0) {
      rowsToExport.push(...selectedProformas);
    } else if (total != null && (data?.length ?? 0) >= total && gridApi) {
      gridApi.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rowsToExport.push(node.data);
        }
      });
    } else {
      const allProformas = await fetchAllListRecords<ProformaItem>(dataProvider, "proformas", {
        sort,
        filter: proformaFilter,
      });
      rowsToExport.push(...allProformas);
    }
    exportProformasCsv(rowsToExport);
  }, [gridApi, selectedProformas, total, data?.length, dataProvider, proformaFilter, sort]);

  const onRowDoubleClicked = useCallback(
    (event: RowDoubleClickedEvent<ProformaItem>) => {
      if (event.data?.id) {
        navigate(`/audits?proformaId=${event.data.id}`);
      }
    },
    [navigate]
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

  const columnDefs = useMemo<ColDef<ProformaItem>[]>(
    () => [
      {
        headerName: "PI No.",
        field: "proformaNum",
        minWidth: 160,
        flex: 1.1,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          if (!params.data) return null;
          return (
            <button
              type="button"
              className="font-medium text-primary hover:underline flex items-center gap-1.5 group h-full text-left cursor-pointer"
              onClick={(e) => {
                e.stopPropagation();
                openPiDetails(params.data!);
              }}
              title="Click to view PI details"
            >
              <span className="font-mono">{params.value || "-"}</span>
              <Eye className="w-3 h-3 opacity-0 group-hover:opacity-100 transition-opacity" />
            </button>
          );
        },
      },
      {
        headerName: "Client",
        field: "clientName",
        minWidth: 180,
        flex: 1.2,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          return (
            <span className="font-semibold text-foreground">
              {params.value || "-"}
            </span>
          );
        },
      },
      {
        headerName: "PI Amount",
        field: "proformaAmt",
        minWidth: 130,
        flex: 1,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) => formatCurrency(params.value),
      },
      {
        headerName: "GST",
        field: "proformaGst",
        minWidth: 120,
        flex: 0.9,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) => formatCurrency(params.value),
      },
      {
        headerName: "Total Amount",
        colId: "totalAmount",
        minWidth: 140,
        flex: 1,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueGetter: (params) =>
          (params.data?.proformaAmt || 0) + (params.data?.proformaGst || 0),
        valueFormatter: (params) => formatCurrency(params.value),
      },
      {
        headerName: "Brand",
        field: "brands",
        minWidth: 170,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) =>
          Array.isArray(params.data?.brands)
            ? params.data.brands.join(", ")
            : params.data?.brands || "",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          const brands = params.data?.brands;
          if (!brands || (Array.isArray(brands) && brands.length === 0)) {
            return <span className="text-muted-foreground">-</span>;
          }
          const list = Array.isArray(brands) ? brands : [String(brands)];
          return (
            <div className="flex items-center gap-1 overflow-hidden truncate h-full">
              {list.map((b, i) => (
                <Badge
                  key={i}
                  variant="outline"
                  className="text-[11px] font-normal px-1.5 py-0 truncate"
                >
                  {b}
                </Badge>
              ))}
            </div>
          );
        },
      },
      {
        headerName: "Audit Type",
        field: "auditTypes",
        minWidth: 170,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) =>
          Array.isArray(params.data?.auditTypes)
            ? params.data.auditTypes.join(", ")
            : params.data?.auditTypes || "",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          const types = params.data?.auditTypes;
          if (!types || (Array.isArray(types) && types.length === 0)) {
            return <span className="text-muted-foreground">-</span>;
          }
          const list = Array.isArray(types) ? types : [String(types)];
          return (
            <div className="flex items-center gap-1 overflow-hidden truncate h-full">
              {list.map((t, i) => (
                <Badge
                  key={i}
                  variant="secondary"
                  className="text-[11px] font-normal px-1.5 py-0 truncate"
                >
                  {t}
                </Badge>
              ))}
            </div>
          );
        },
      },
      {
        headerName: "Audits",
        field: "auditsCnt",
        minWidth: 100,
        flex: 0.8,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          return (
            <span className="inline-flex items-center px-2 py-0.5 rounded-full text-xs font-semibold bg-primary/10 text-primary">
              {params.value ?? 0}
            </span>
          );
        },
      },
      {
        headerName: "Actions",
        minWidth: 85,
        width: 90,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          if (!params.data) return null;
          return (
            <div className="flex items-center gap-1.5 h-full">
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-7 w-7 p-0 text-primary hover:text-primary cursor-pointer"
                onClick={(e) => {
                  e.stopPropagation();
                  openPiDetails(params.data!);
                }}
                title="View PI details"
                aria-label="View PI details"
              >
                <Eye className="size-3.5" />
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate(`/audits?proformaId=${params.data!.id}`);
                }}
                title="View Audits for this PI"
                aria-label="View Audits for this PI"
              >
                <ClipboardCheck className="size-3.5" />
              </Button>
            </div>
          );
        },
      },
    ],
    [navigate, openPiDetails]
  );

  return (
    <div className="space-y-4">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Proforma invoices</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex items-center justify-end gap-2 pt-1">
        <Button
          variant="outline"
          size="sm"
          onClick={() => refetch()}
          disabled={isPending}
          className="h-9 gap-1.5 text-xs"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isPending ? "animate-spin" : ""}`} />
          Refresh
        </Button>
        <Button
          variant="outline"
          size="sm"
          onClick={exportCsv}
          className="h-9 gap-1.5 text-xs"
        >
          <Download className="w-3.5 h-3.5" />
          Export
        </Button>
      </div>

      {/* PI KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <CardWithIcon
          to="#"
          onClick={() => setQuickFilter("all")}
          icon={FileSpreadsheet}
          title="Total PIs"
          subtitle={totalPiCount}
          iconBgClass="bg-blue-100 dark:bg-blue-950/60"
          iconColorClass="text-blue-600 dark:text-blue-400"
          borderAccentClass={cn(
            "hover:border-blue-400 dark:hover:border-blue-600 border-t-2 border-t-blue-500 cursor-pointer",
            quickFilter === "all" ? "ring-2 ring-blue-500/30" : ""
          )}
        />
        <CardWithIcon
          to="#"
          icon={IndianRupee}
          title="Total PI Amount"
          subtitle={formatCurrency(totalPiAmount)}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass="border-t-2 border-t-amber-500"
        />
        <CardWithIcon
          to="#"
          onClick={() => setQuickFilter((prev) => (prev === "completed" ? "all" : "completed"))}
          icon={CheckCircle2}
          title="Completed PIs"
          subtitle={completedPiCount}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass={cn(
            "hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500 cursor-pointer",
            quickFilter === "completed" ? "ring-2 ring-emerald-500/50 shadow-md" : ""
          )}
        />
        <CardWithIcon
          to="#"
          onClick={() => setQuickFilter((prev) => (prev === "today" ? "all" : "today"))}
          icon={Calendar}
          title="PIs Created Today"
          subtitle={todayPiCount}
          iconBgClass="bg-purple-100 dark:bg-purple-950/60"
          iconColorClass="text-purple-600 dark:text-purple-400"
          borderAccentClass={cn(
            "hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500 cursor-pointer",
            quickFilter === "today" ? "ring-2 ring-purple-500/50 shadow-md" : ""
          )}
        />
      </div>

      {/* Selection Toolbar */}
      {selectedProformas.length > 0 && (
        <div className="flex items-center justify-between p-2.5 px-4 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-2">
          <div className="flex items-center gap-2">
            <Badge variant="default" className="font-semibold text-xs">
              {selectedProformas.length} Selected
            </Badge>
            <span className="text-xs text-muted-foreground hidden sm:inline">
              Selected proforma invoices for manual comparison and focus
            </span>
          </div>

          <div className="flex items-center gap-2">
            <Button
              variant="ghost"
              size="sm"
              className="h-8 text-xs text-muted-foreground hover:text-foreground cursor-pointer"
              onClick={clearSelection}
            >
              <X className="w-3.5 h-3.5 mr-1" />
              Deselect ({selectedProformas.length})
            </Button>
          </div>
        </div>
      )}

      <div>
        <div className={`w-full h-[620px] rounded-t-md border shadow-xs ${gridThemeClass}`}>
          <AgGridReact<ProformaItem>
            rowData={filteredData}
            columnDefs={columnDefs}
            defaultColDef={defaultColDef}
            suppressCellFocus={true}
            rowSelection={{ mode: "multiRow", headerCheckbox: true }}
            selectionColumnDef={{ pinned: "left", width: 50, minWidth: 50, maxWidth: 50 }}
            pagination={false}
            enableFilterHandlers={true}
            filterHandlers={SERVER_FILTER_HANDLERS}
            enableCellTextSelection={true}
            animateRows={true}
            loading={isPending || isFetching}
            onGridReady={onGridReady}
            onFilterChanged={handleFilterChanged}
            onSortChanged={(e) => syncGridSort(e.api)}
            onSelectionChanged={onSelectionChanged}
            onRowDoubleClicked={onRowDoubleClicked}
          />
        </div>
        <ServerPaginationBar
          page={page}
          perPage={perPage}
          total={total}
          itemCount={activeRows.length}
          pageSizeOptions={[10, 20, 50, 100]}
          onPageChange={setPage}
          onPerPageChange={handlePerPageChange}
          isLoading={isPending || isFetching}
          itemLabel="proforma invoice(s)"
        />
      </div>

      <div className="flex items-center justify-between text-xs text-muted-foreground pt-1 pb-4">
        <span>
          Tip: Use checkboxes to select and focus on proforma invoices. Double-click any row or click Audits to view
          PI audits.
        </span>
      </div>

      {/* PI Details Sheet */}
      <PiDetailsSheet
        proforma={selectedPi}
        proformaId={selectedProformaId}
        open={selectedProformaId !== null || selectedPi !== null}
        onClose={closePiDetails}
      />
    </div>
  );
};
