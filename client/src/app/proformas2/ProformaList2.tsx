import { useCallback, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router";
import { useGetList } from "ra-core";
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
  Ban,
  Download,
  ExternalLink,
  Eye,
  RefreshCw,
  X,
} from "lucide-react";
import { format, parseISO } from "date-fns";

import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { CancelDialog } from "../audits/CancelDialog";
import { PiDetailsSheet } from "../proformas/PiDetailsSheet";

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

const formatDate = (val: string | null | undefined) => {
  if (!val) return "-";
  try {
    return format(parseISO(val), "MMMM yyyy");
  } catch {
    return String(val);
  }
};

export const ProformaList2 = () => {
  const navigate = useNavigate();
  const [gridApi, setGridApi] = useState<GridApi<ProformaItem> | null>(null);

  // Selection & Bulk cancel
  const [selectedProformas, setSelectedProformas] = useState<ProformaItem[]>([]);
  const [cancelDialogOpen, setCancelDialogOpen] = useState(false);
  const [selectedPi, setSelectedPi] = useState<ProformaItem | null>(null);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const { data, isPending, refetch } = useGetList<ProformaItem>("proformas", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "id", order: "DESC" },
  });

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

  const exportCsv = useCallback(() => {
    if (gridApi) {
      gridApi.exportDataAsCsv({
        fileName: `proforma-invoices-${format(new Date(), "yyyy-MM-dd")}.csv`,
      });
    }
  }, [gridApi]);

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
      filter: true,
      resizable: true,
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
                setSelectedPi(params.data!);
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
          if (!params.data) return null;
          const clientId = params.data.clientId;
          if (clientId) {
            return (
              <Link
                to={`/proformas/forClient/${clientId}`}
                className="font-semibold text-foreground hover:text-primary hover:underline"
                onClick={(e) => e.stopPropagation()}
              >
                {params.value || "-"}
              </Link>
            );
          }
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
        headerName: "Created",
        field: "creationDate",
        minWidth: 130,
        flex: 1,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Actions",
        minWidth: 195,
        flex: 1.1,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          if (!params.data) return null;
          return (
            <div className="flex items-center gap-1.5 h-full">
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-xs px-2 gap-1 text-primary hover:text-primary cursor-pointer"
                onClick={(e) => {
                  e.stopPropagation();
                  setSelectedPi(params.data!);
                }}
                title="View PI details"
              >
                <Eye className="w-3 h-3" />
                PI details
              </Button>
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-xs px-2 gap-1 cursor-pointer"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate(`/audits?proformaId=${params.data!.id}`);
                }}
                title="View Audits for this PI"
              >
                <ExternalLink className="w-3 h-3" />
                Audits
              </Button>
            </div>
          );
        },
      },
    ],
    [navigate]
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
          Export CSV
        </Button>
      </div>

      {/* Bulk Action Toolbar */}
      {selectedProformas.length > 0 && (
        <div className="flex items-center justify-between p-2.5 px-4 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-2">
          <div className="flex items-center gap-2">
            <Badge variant="default" className="font-semibold text-xs">
              {selectedProformas.length} Selected
            </Badge>
            <span className="text-xs text-muted-foreground hidden sm:inline">
              Bulk actions for selected PI order(s):
            </span>
          </div>

          <div className="flex items-center gap-2">
            <Button
              variant="destructive"
              size="sm"
              className="h-8 text-xs gap-1.5"
              onClick={() => setCancelDialogOpen(true)}
            >
              <Ban className="w-3.5 h-3.5" />
              Cancel Order(s)
            </Button>

            <Button
              variant="ghost"
              size="sm"
              className="h-8 text-xs text-muted-foreground hover:text-foreground"
              onClick={clearSelection}
            >
              <X className="w-3.5 h-3.5 mr-1" />
              Deselect
            </Button>
          </div>
        </div>
      )}

      <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<ProformaItem>
          rowData={data || []}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          rowSelection={{ mode: "multiRow", headerCheckbox: true }}
          pagination={true}
          paginationPageSize={20}
          paginationPageSizeSelector={[10, 20, 50, 100]}
          enableCellTextSelection={true}
          animateRows={true}
          loading={isPending}
          onGridReady={onGridReady}
          onSelectionChanged={onSelectionChanged}
          onRowDoubleClicked={onRowDoubleClicked}
        />
      </div>

      <div className="flex items-center justify-between text-xs text-muted-foreground pt-1 pb-4">
        <span>
          Tip: Use checkboxes for bulk actions. Double-click any row or click Audits to view
          PI audits.
        </span>
        <span>Showing {data?.length || 0} proforma invoice(s)</span>
      </div>

      {/* Cancel Dialog */}
      <CancelDialog
        open={cancelDialogOpen}
        onClose={() => setCancelDialogOpen(false)}
        type="proforma"
        ids={selectedProformas.map((p) => p.id)}
        onSuccess={() => {
          setCancelDialogOpen(false);
          clearSelection();
          refetch();
        }}
      />

      {/* PI Details Sheet */}
      <PiDetailsSheet
        proforma={selectedPi}
        open={Boolean(selectedPi)}
        onClose={() => setSelectedPi(null)}
      />
    </div>
  );
};
