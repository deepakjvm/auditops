import { useCallback, useMemo, useState, useEffect } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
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
import { useQuery } from "@tanstack/react-query";
import {
  Ban,
  BriefcaseBusiness,
  ClipboardCheck,
  Download,
  ExternalLink,
  FileSpreadsheet,
  IndianRupee,
  Plus,
  RefreshCw,
  Search,
  X,
} from "lucide-react";
import { format, parseISO } from "date-fns";

import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { CancelDialog } from "../audits/CancelDialog";
import { apiUrl, httpClient } from "../dataProvider";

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

interface ClientGroupItem {
  id: number;
  clientName: string;
  auditsCnt: number;
  totalAmount: number;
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
  const [searchParams, setSearchParams] = useSearchParams();

  const tabParam = searchParams.get("tab") || "all";
  const [activeTab, setActiveTab] = useState<string>(
    tabParam === "clients" ? "clients" : "all"
  );

  useEffect(() => {
    setActiveTab(tabParam === "clients" ? "clients" : "all");
  }, [tabParam]);

  const handleTabChange = (val: string) => {
    setActiveTab(val);
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        if (val === "clients") {
          next.set("tab", "clients");
        } else {
          next.delete("tab");
        }
        return next;
      },
      { replace: true }
    );
  };

  const [quickFilterText, setQuickFilterText] = useState("");
  const [clientFilter, setClientFilter] = useState<string>("ALL");
  const [brandFilter, setBrandFilter] = useState<string>("ALL");
  const [gridApi, setGridApi] = useState<GridApi<ProformaItem> | null>(null);

  // Selection & Bulk cancel
  const [selectedProformas, setSelectedProformas] = useState<ProformaItem[]>([]);
  const [cancelDialogOpen, setCancelDialogOpen] = useState(false);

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

  const { data: aggregates } = useQuery({
    queryKey: ["proformas", "aggregates"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/proformas/aggregates`);
      return json as {
        clientsCount: number;
        proformasCount: number;
        auditsCount: number;
        totalAmount: number;
      };
    },
  });

  const { data: groupedClients, isPending: isGroupedPending, refetch: refetchGrouped } = useQuery({
    queryKey: ["proformas", "groupedByClient"],
    queryFn: async () => {
      const { json } = await httpClient(
        `${apiUrl}/proformas/groupedByClient?range=[0,1000]&sort=["clientName","ASC"]&filter={}`
      );
      return json as ClientGroupItem[];
    },
  });

  const onGridReady = useCallback((params: GridReadyEvent<ProformaItem>) => {
    setGridApi(params.api);
  }, []);

  const onQuickFilterChanged = useCallback(
    (e: React.ChangeEvent<HTMLInputElement>) => {
      const value = e.target.value;
      setQuickFilterText(value);
      gridApi?.setGridOption("quickFilterText", value);
    },
    [gridApi]
  );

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
        navigate(`/proformas/${event.data.id}/audits`);
      }
    },
    [navigate]
  );

  // Dropdown lists
  const clientOptions = useMemo(() => {
    if (!data) return [];
    const set = new Set<string>();
    data.forEach((p) => {
      if (p.clientName) set.add(p.clientName);
    });
    return Array.from(set).sort();
  }, [data]);

  const brandOptions = useMemo(() => {
    if (!data) return [];
    const set = new Set<string>();
    data.forEach((p) => {
      if (p.brands) {
        p.brands.forEach((b) => set.add(b));
      }
    });
    return Array.from(set).sort();
  }, [data]);

  const filteredData = useMemo(() => {
    if (!data) return [];
    return data.filter((item) => {
      if (clientFilter !== "ALL" && item.clientName !== clientFilter) {
        return false;
      }
      if (brandFilter !== "ALL") {
        if (!item.brands || !item.brands.includes(brandFilter)) {
          return false;
        }
      }
      return true;
    });
  }, [data, clientFilter, brandFilter]);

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
        headerName: "",
        field: "id",
        width: 48,
        minWidth: 48,
        maxWidth: 48,
        checkboxSelection: true,
        headerCheckboxSelection: true,
        pinned: "left",
        sortable: false,
        filter: false,
        resizable: false,
      },
      {
        headerName: "PI No.",
        field: "proformaNum",
        minWidth: 160,
        flex: 1.1,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          if (!params.data) return null;
          return (
            <Link
              to={`/proformas/${params.data.id}/audits`}
              className="font-medium text-primary hover:underline flex items-center gap-1.5 group h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <span className="font-mono">{params.value || "-"}</span>
              <ExternalLink className="w-3 h-3 opacity-0 group-hover:opacity-100 transition-opacity" />
            </Link>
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
        minWidth: 120,
        flex: 0.8,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<ProformaItem>) => {
          if (!params.data) return null;
          return (
            <Button
              variant="outline"
              size="sm"
              className="h-7 text-xs px-2 gap-1 text-primary hover:text-primary"
              onClick={(e) => {
                e.stopPropagation();
                navigate(`/proformas/${params.data!.id}/audits`);
              }}
            >
              <ExternalLink className="w-3 h-3" />
              Audits
            </Button>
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

      {/* Summary Cards */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div
          onClick={() => handleTabChange("clients")}
          className={`p-3.5 rounded-lg border cursor-pointer transition-all ${
            activeTab === "clients"
              ? "border-primary bg-primary/5 shadow-xs"
              : "border-border hover:border-primary/40 bg-card"
          }`}
        >
          <div className="flex items-center justify-between text-muted-foreground mb-1">
            <span className="text-xs font-medium">Clients</span>
            <BriefcaseBusiness className="w-4 h-4 text-primary" />
          </div>
          <div className="text-2xl font-bold text-foreground">
            {aggregates?.clientsCount ?? 0}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("all")}
          className={`p-3.5 rounded-lg border cursor-pointer transition-all ${
            activeTab === "all"
              ? "border-primary bg-primary/5 shadow-xs"
              : "border-border hover:border-primary/40 bg-card"
          }`}
        >
          <div className="flex items-center justify-between text-muted-foreground mb-1">
            <span className="text-xs font-medium">Proformas</span>
            <FileSpreadsheet className="w-4 h-4 text-primary" />
          </div>
          <div className="text-2xl font-bold text-foreground">
            {aggregates?.proformasCount ?? 0}
          </div>
        </div>

        <div className="p-3.5 rounded-lg border border-border bg-card">
          <div className="flex items-center justify-between text-muted-foreground mb-1">
            <span className="text-xs font-medium">Total Audits</span>
            <ClipboardCheck className="w-4 h-4 text-emerald-600" />
          </div>
          <div className="text-2xl font-bold text-foreground">
            {aggregates?.auditsCount ?? 0}
          </div>
        </div>

        <div className="p-3.5 rounded-lg border border-border bg-card">
          <div className="flex items-center justify-between text-muted-foreground mb-1">
            <span className="text-xs font-medium">Total Amount</span>
            <IndianRupee className="w-4 h-4 text-blue-600" />
          </div>
          <div className="text-xl font-bold text-foreground font-mono mt-0.5 truncate">
            {formatCurrency(aggregates?.totalAmount)}
          </div>
        </div>
      </div>

      {/* Tabs */}
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="all">
            All Proformas ({data?.length || 0})
          </TabsTrigger>
          <TabsTrigger value="clients">
            Group by Client ({groupedClients?.length || aggregates?.clientsCount || 0})
          </TabsTrigger>
        </TabsList>
      </Tabs>

      {activeTab === "clients" ? (
        /* Group by Client View */
        <div className="rounded-md border bg-card p-4 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-base font-semibold">Proformas Grouped by Client</h3>
              <p className="text-xs text-muted-foreground mt-0.5">
                Overview of client audit counts and total amounts
              </p>
            </div>
            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => refetchGrouped()}
                disabled={isGroupedPending}
                className="text-xs gap-1.5"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${isGroupedPending ? "animate-spin" : ""}`} />
                Refresh
              </Button>
              <Button asChild size="sm" className="h-8 gap-1.5 text-xs">
                <Link to="/proformas/create">
                  <Plus className="w-3.5 h-3.5" />
                  Create PI
                </Link>
              </Button>
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-muted/50 border-b text-xs text-muted-foreground font-semibold">
                <tr>
                  <th className="py-2.5 px-4">Client</th>
                  <th className="py-2.5 px-4 text-right">Audits</th>
                  <th className="py-2.5 px-4 text-right">Total Amount</th>
                  <th className="py-2.5 px-4 text-center">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {groupedClients?.map((row) => (
                  <tr key={row.id} className="hover:bg-muted/30 transition-colors">
                    <td className="py-3 px-4 font-semibold text-foreground">
                      <Link
                        to={`/proformas/forClient/${row.id}`}
                        className="hover:text-primary hover:underline"
                      >
                        {row.clientName}
                      </Link>
                    </td>
                    <td className="py-3 px-4 text-right">
                      <span className="inline-flex items-center px-2 py-0.5 rounded-full text-xs font-semibold bg-primary/10 text-primary">
                        {row.auditsCnt}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-right font-medium font-mono">
                      {formatCurrency(row.totalAmount)}
                    </td>
                    <td className="py-3 px-4 text-center">
                      <Button
                        asChild
                        variant="outline"
                        size="sm"
                        className="h-7 text-xs px-2.5 text-primary"
                      >
                        <Link to={`/proformas/forClient/${row.id}`}>
                          View Proformas
                        </Link>
                      </Button>
                    </td>
                  </tr>
                ))}
                {(!groupedClients || groupedClients.length === 0) && (
                  <tr>
                    <td colSpan={4} className="py-8 text-center text-muted-foreground text-xs">
                      {isGroupedPending ? "Loading..." : "No proformas found"}
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        /* All Proformas View */
        <>
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-1">
            <div className="flex items-center gap-2 flex-wrap">
              <div className="relative w-56 sm:w-64">
                <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground pointer-events-none" />
                <Input
                  placeholder="Search all columns..."
                  value={quickFilterText}
                  onChange={onQuickFilterChanged}
                  className="pl-8 h-9 text-xs"
                />
                {quickFilterText && (
                  <button
                    type="button"
                    onClick={() => {
                      setQuickFilterText("");
                      gridApi?.setGridOption("quickFilterText", "");
                    }}
                    className="absolute right-2.5 top-2.5 text-xs text-muted-foreground hover:text-foreground cursor-pointer"
                  >
                    ✕
                  </button>
                )}
              </div>

              {/* Client dropdown */}
              <Select value={clientFilter} onValueChange={setClientFilter}>
                <SelectTrigger className="w-40 h-9 text-xs">
                  <SelectValue placeholder="All Clients" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">All Clients</SelectItem>
                  {clientOptions.map((c) => (
                    <SelectItem key={c} value={c}>
                      {c}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>

              {/* Brand dropdown */}
              <Select value={brandFilter} onValueChange={setBrandFilter}>
                <SelectTrigger className="w-36 h-9 text-xs">
                  <SelectValue placeholder="All Brands" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">All Brands</SelectItem>
                  {brandOptions.map((b) => (
                    <SelectItem key={b} value={b}>
                      {b}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>

              {(clientFilter !== "ALL" || brandFilter !== "ALL") && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-9 text-xs gap-1 text-muted-foreground"
                  onClick={() => {
                    setClientFilter("ALL");
                    setBrandFilter("ALL");
                  }}
                >
                  <X className="w-3 h-3" />
                  Reset
                </Button>
              )}
            </div>

            <div className="flex items-center gap-2 flex-wrap">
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
              <Button
                asChild
                size="sm"
                className="h-9 gap-1.5 text-xs"
              >
                <Link to="/proformas/create">
                  <Plus className="w-3.5 h-3.5" />
                  Create PI
                </Link>
              </Button>
            </div>
          </div>

          {/* Bulk Action Toolbar */}
          {selectedProformas.length > 0 && (
            <div className="flex items-center justify-between p-2.5 px-4 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-2">
              <div className="flex items-center gap-2">
                <Badge variant="default" className="font-semibold text-xs">
                  {selectedProformas.length} Selected
                </Badge>
                <span className="text-xs text-muted-foreground hidden sm:inline">
                  Bulk actions for selected proforma order(s):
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
              rowData={filteredData}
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
              proforma audits.
            </span>
            <span>Showing {filteredData.length} of {data?.length || 0} proforma invoice(s)</span>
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
        </>
      )}
    </div>
  );
};
