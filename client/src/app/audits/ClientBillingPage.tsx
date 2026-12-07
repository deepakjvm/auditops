import { useCallback, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { useGetList } from "ra-core";
import { useQuery } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import {
  AlertCircle,
  AlertTriangle,
  Building2,
  Calculator,
  Check,
  ChevronDown,
  ChevronUp,
  ChevronsUpDown,
  ExternalLink,
  FileSpreadsheet,
  FileText,
  Info,
  Loader2,
  ReceiptText,
  X,
} from "lucide-react";
import { format, parseISO } from "date-fns";
import type { DateRange } from "react-day-picker";
import { toast } from "sonner";
import { cn } from "@/lib/utils";

import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { Skeleton } from "@/components/ui/skeleton";

import { apiUrl, httpClient } from "../dataProvider";
import DateRangeFilter from "../dashboard/DateRangeFilter";
import { AuditDetailsSheet } from "./AuditDetailsSheet";
import type { Client } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

interface ClientBrandBillingRow {
  id: number;
  clientId: number;
  clientName: string;
  brandId?: number | null;
  brandName?: string | null;
  commercialNo?: string | null;
  commercialType?: string | null;
  commercialSummary?: string | null;
  commercialAgreementUrl?: string | null;
  fixedPrice?: number | null;
  perPieceMetro?: number | null;
  perPieceNonMetro?: number | null;
  stockThreshold?: number | null;
  perAuditorPrice?: number | null;
  commercialCreatedAt?: string | null;
  completedAuditCount: number;
}

interface SlabBreakdownItem {
  minQty: number;
  maxQty?: number | null;
  rangeLabel: string;
  slabType: string;
  fixedPrice?: number | null;
  perPieceMetro?: number | null;
  perPieceNonMetro?: number | null;
  auditCount: number;
  metroAuditCount: number;
  nonMetroAuditCount: number;
  metroPieces: number;
  nonMetroPieces: number;
  totalPieces: number;
  subtotalAmount?: number | null;
}

interface AuditBillingLineItem {
  auditId: number;
  proformaNumber?: string | null;
  proformaDate?: string | null;
  commercialNo?: string | null;
  commercialType?: string | null;
  storeCode?: string | null;
  storeName?: string | null;
  storeType?: string | null;
  cityName?: string | null;
  state?: string | null;
  zone?: string | null;
  isMetro: boolean;
  auditDate?: string | null;
  completedDate?: string | null;
  status?: string | null;
  projectManagerName?: string | null;
  stockQty?: number | null;
  stockValue?: number | null;
  physicalStockQty?: number | null;
  physicalStockValue?: number | null;
  quantityUsed?: number | null;
  mandays?: number | null;
  appliedRate?: number | null;
  slabApplied?: string | null;
  amount?: number | null;
  explanation?: string | null;
  missingPhysicalQty: boolean;
  zeroAuditors: boolean;
}

interface BrandBillingBreakdown {
  brandId: number;
  brandName: string;
  commercialNo?: string | null;
  commercialType?: string | null;
  commercialConfigured: boolean;
  commercialSummary: string;
  fixedPrice?: number | null;
  perPieceMetro?: number | null;
  perPieceNonMetro?: number | null;
  stockThreshold?: number | null;
  perAuditorPrice?: number | null;
  auditCount: number;
  completedCount: number;
  ongoingCount: number;
  unconfiguredCount: number;
  missingPhysicalQtyCount: number;
  zeroAuditorCount: number;
  hasMultipleCommercials: boolean;
  metroAuditCount: number;
  nonMetroAuditCount: number;
  metroPieces: number;
  nonMetroPieces: number;
  totalPieces: number;
  metroAmount?: number | null;
  nonMetroAmount?: number | null;
  totalMandays: number;
  totalAmount?: number | null;
  slabs: SlabBreakdownItem[];
  formulaSteps: string[];
  audits: AuditBillingLineItem[];
}

interface ClientBillingCalculationResponse {
  clientId: number;
  clientName: string;
  regionalBizMgr?: string | null;
  rbmNum?: string | null;
  fromDate?: string | null;
  toDate?: string | null;
  durationLabel: string;
  totalAudits: number;
  completedAudits: number;
  ongoingAudits: number;
  unconfiguredAudits: number;
  missingPhysicalQtyAudits: number;
  missingPhysicalQtyAuditIds: number[];
  zeroAuditorAudits: number;
  zeroAuditorAuditIds: number[];
  totalBillableAmount?: number | null;
  brands: BrandBillingBreakdown[];
}

const formatInr = (val: number | null | undefined, fractionDigits = 2) => {
  if (val == null || Number.isNaN(val)) return "—";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: fractionDigits,
  }).format(val);
};

const formatDateLabel = (val?: string | null) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return val;
  }
};

const formatCommercialTypeLabel = (type?: string | null) => {
  if (!type) return "Not Configured";
  switch (type.toLowerCase()) {
    case "fixed":
      return "Fixed";
    case "per-piece":
    case "perpiece":
      return "Per-Piece";
    case "fixed+per-piece":
      return "Fixed + Per-Piece";
    case "slab":
      return "Slab";
    case "mandays":
      return "Mandays";
    default:
      return type;
  }
};

const CommercialTypeBadge = ({ type }: { type?: string | null }) => {
  if (!type) {
    return (
      <Badge
        variant="outline"
        className="text-[11px] font-normal text-muted-foreground border-dashed"
      >
        Not Configured
      </Badge>
    );
  }
  const lower = type.toLowerCase();
  const colorClass =
    lower === "fixed"
      ? "bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800"
      : lower === "slab"
        ? "bg-purple-50 text-purple-700 border-purple-200 dark:bg-purple-950/50 dark:text-purple-300 dark:border-purple-800"
        : lower === "mandays"
          ? "bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800"
          : "bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800";

  return (
    <Badge variant="outline" className={cn("text-[11px] font-medium", colorClass)}>
      {formatCommercialTypeLabel(type)}
    </Badge>
  );
};

export const ClientBillingPage = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const initialClientParam = searchParams.get("clientId");
  const initialFromParam = searchParams.get("from");
  const initialToParam = searchParams.get("to");

  const [selectedClientId, setSelectedClientId] = useState<number | null>(() => {
    if (!initialClientParam) return null;
    const n = Number(initialClientParam);
    return Number.isFinite(n) && n > 0 ? n : null;
  });
  const [dateRange, setDateRange] = useState<DateRange | undefined>(() => {
    if (!initialFromParam) return undefined;
    try {
      const fromDate = parseISO(initialFromParam);
      const toDate = initialToParam ? parseISO(initialToParam) : fromDate;
      if (!Number.isNaN(fromDate.getTime())) {
        return { from: fromDate, to: toDate };
      }
    } catch {
      // ignore invalid URL dates
    }
    return undefined;
  });

  const [clientComboOpen, setClientComboOpen] = useState(false);
  const [isDownloading, setIsDownloading] = useState(false);
  const [expandedBrandIds, setExpandedBrandIds] = useState<Record<number, boolean>>({});
  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(null);

  const fromStr = dateRange?.from ? format(dateRange.from, "yyyy-MM-dd") : undefined;
  const toStr = dateRange?.to
    ? format(dateRange.to, "yyyy-MM-dd")
    : dateRange?.from
      ? format(dateRange.from, "yyyy-MM-dd")
      : undefined;

  const updateUrlParams = useCallback(
    (nextClientId: number | null, nextRange: DateRange | undefined) => {
      setSearchParams(
        (prev) => {
          const next = new URLSearchParams(prev);
          if (nextClientId) {
            next.set("clientId", String(nextClientId));
          } else {
            next.delete("clientId");
          }
          if (nextRange?.from) {
            next.set("from", format(nextRange.from, "yyyy-MM-dd"));
            next.set("to", format(nextRange.to ?? nextRange.from, "yyyy-MM-dd"));
          } else {
            next.delete("from");
            next.delete("to");
          }
          return next;
        },
        { replace: true },
      );
    },
    [setSearchParams],
  );

  const handleSelectClient = useCallback(
    (clientId: number | null) => {
      setSelectedClientId(clientId);
      setExpandedBrandIds({});
      updateUrlParams(clientId, dateRange);
    },
    [dateRange, updateUrlParams],
  );

  const handleDateRangeChange = useCallback(
    (nextRange: DateRange | undefined) => {
      setDateRange(nextRange);
      updateUrlParams(selectedClientId, nextRange);
    },
    [selectedClientId, updateUrlParams],
  );

  // Accessible clients for the Client filter
  const { data: clients = [] } = useGetList<Client>("clients", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const selectedClient = useMemo(
    () => clients.find((c) => c.id === selectedClientId) || null,
    [clients, selectedClientId],
  );

  // Fetch all accessible (client, brand) billing rows
  const billingTableQry = useQuery({
    queryKey: ["client-billing-rows", selectedClientId, fromStr, toStr],
    queryFn: async () => {
      const params = new URLSearchParams({
        sort: JSON.stringify(["clientName", "ASC"]),
      });
      if (selectedClientId) {
        params.set("clientId", String(selectedClientId));
      }
      if (fromStr) {
        params.set("from", fromStr);
      }
      if (toStr) {
        params.set("to", toStr);
      }
      const { json } = await httpClient(
        `${apiUrl}/client-billing?${params.toString()}`,
      );
      return (Array.isArray(json) ? json : []) as ClientBrandBillingRow[];
    },
  });

  // Detailed billing calculation when a client is filtered
  const calculationQry = useQuery({
    queryKey: ["client-billing-calculation", selectedClientId, fromStr, toStr],
    enabled: selectedClientId != null,
    queryFn: async (): Promise<ClientBillingCalculationResponse> => {
      const params = new URLSearchParams({
        clientId: String(selectedClientId),
      });
      if (fromStr) params.set("from", fromStr);
      if (toStr) params.set("to", toStr);
      const { json } = await httpClient(
        `${apiUrl}/client-billing/calculation?${params.toString()}`,
      );
      return json as ClientBillingCalculationResponse;
    },
  });

  const calc = calculationQry.data;
  const missingCommercialBrands = useMemo(
    () => (calc ? calc.brands.filter((b) => !b.commercialConfigured) : []),
    [calc],
  );
  const hasMissingCommercialBrands = missingCommercialBrands.length > 0;
  const hasNoCompletedAudits = Boolean(calc && calc.completedAudits === 0);
  const hasMissingPhysicalQtyAudits = Boolean(
    calc && calc.missingPhysicalQtyAudits > 0,
  );
  const hasZeroAuditorAudits = Boolean(calc && calc.zeroAuditorAudits > 0);
  const isWorksheetDisabled =
    !selectedClientId ||
    isDownloading ||
    calculationQry.isLoading ||
    hasMissingCommercialBrands ||
    hasNoCompletedAudits ||
    hasMissingPhysicalQtyAudits ||
    hasZeroAuditorAudits;

  const handleDownloadWorksheet = async () => {
    if (isWorksheetDisabled || !selectedClientId) return;
    setIsDownloading(true);
    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }
      const params = new URLSearchParams({
        clientId: String(selectedClientId),
      });
      if (fromStr) params.set("from", fromStr);
      if (toStr) params.set("to", toStr);

      const res = await fetch(
        `${apiUrl}/client-billing/worksheet?${params.toString()}`,
        { headers },
      );
      if (!res.ok) {
        let errMsg = "Failed to generate billing worksheet";
        try {
          const errJson = await res.json();
          if (errJson?.message) errMsg = errJson.message;
        } catch {
          // ignore
        }
        throw new Error(errMsg);
      }

      const blob = await res.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;

      const clientSlug = (
        selectedClient?.name ||
        calc?.clientName ||
        `client-${selectedClientId}`
      )
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/(^-|-$)/g, "");
      const durationSlug = fromStr ? `${fromStr}_to_${toStr || fromStr}` : "all-time";
      let filename = `billing-worksheet-${clientSlug || `client-${selectedClientId}`}-${durationSlug}.xlsx`;

      const disposition = res.headers.get("content-disposition");
      if (disposition) {
        const match = disposition.match(/filename="?([^"]+)"?/);
        if (match?.[1]) {
          filename = match[1];
        }
      }

      link.setAttribute("download", filename);
      document.body.appendChild(link);
      link.click();
      link.parentNode?.removeChild(link);
      window.URL.revokeObjectURL(url);
      toast.success("Billing worksheet downloaded");
    } catch (err) {
      toast.error(
        err instanceof Error ? err.message : "Failed to download billing worksheet",
      );
    } finally {
      setIsDownloading(false);
    }
  };

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: false,
      resizable: true,
    }),
    [],
  );

  const columnDefs = useMemo<ColDef<ClientBrandBillingRow>[]>(
    () => [
      {
        headerName: "Client",
        field: "clientName",
        minWidth: 160,
        flex: 1.1,
        cellClass: "font-medium",
      },
      {
        headerName: "Brand",
        field: "brandName",
        minWidth: 150,
        flex: 1,
        valueGetter: (params) => params.data?.brandName || "—",
        cellRenderer: (params: ICellRendererParams<ClientBrandBillingRow>) =>
          params.data?.brandName ? (
            <span>{params.data.brandName}</span>
          ) : (
            <span className="text-muted-foreground italic text-xs">No brand</span>
          ),
      },
      {
        headerName: "Commercial No.",
        field: "commercialNo",
        minWidth: 135,
        flex: 0.9,
        valueGetter: (params) => params.data?.commercialNo || "—",
        cellRenderer: (params: ICellRendererParams<ClientBrandBillingRow>) =>
          params.data?.commercialNo ? (
            <span className="font-mono text-xs">{params.data.commercialNo}</span>
          ) : (
            <span className="text-muted-foreground italic text-xs">—</span>
          ),
      },
      {
        headerName: "Commercial Type",
        field: "commercialType",
        minWidth: 145,
        flex: 0.85,
        valueGetter: (params) => formatCommercialTypeLabel(params.data?.commercialType),
        cellRenderer: (params: ICellRendererParams<ClientBrandBillingRow>) => (
          <div className="flex items-center h-full">
            <CommercialTypeBadge type={params.data?.commercialType} />
          </div>
        ),
      },
      {
        headerName: "Commercial Pricing",
        field: "commercialSummary",
        minWidth: 230,
        flex: 1.6,
        valueGetter: (params) => params.data?.commercialSummary || "Not configured",
        cellRenderer: (params: ICellRendererParams<ClientBrandBillingRow>) => (
          <span
            className="text-xs text-muted-foreground truncate block"
            title={params.data?.commercialSummary || "Not configured"}
          >
            {params.data?.commercialSummary || "Not configured"}
          </span>
        ),
      },
      {
        headerName: "Agreement",
        field: "commercialAgreementUrl",
        minWidth: 120,
        flex: 0.75,
        sortable: false,
        cellRenderer: (params: ICellRendererParams<ClientBrandBillingRow>) => {
          const url = params.data?.commercialAgreementUrl;
          if (!url) {
            return <span className="text-muted-foreground italic text-xs">—</span>;
          }
          return (
            <a
              href={url}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
            >
              <FileText className="w-3.5 h-3.5" />
              <span>View PDF</span>
              <ExternalLink className="w-3 h-3 text-muted-foreground" />
            </a>
          );
        },
      },
      {
        headerName: "Commercial Date",
        field: "commercialCreatedAt",
        minWidth: 130,
        flex: 0.85,
        valueGetter: (params) => formatDateLabel(params.data?.commercialCreatedAt),
        cellClass: "text-xs text-muted-foreground",
      },
      {
        headerName: "Completed audits",
        field: "completedAuditCount",
        minWidth: 145,
        flex: 0.8,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? Number(params.value).toLocaleString("en-IN") : "0",
      },
    ],
    [],
  );

  const toggleBrandExpand = (brandId: number) => {
    setExpandedBrandIds((prev) => ({
      ...prev,
      [brandId]: !prev[brandId],
    }));
  };

  const rows = billingTableQry.data ?? [];

  const worksheetDisabledReason = !selectedClientId
    ? "Select a client filter to enable Billing worksheet export"
    : hasMissingCommercialBrands
      ? "Configure commercial data for all brands of this client to generate the billing worksheet"
      : hasNoCompletedAudits
        ? "No completed audits found for this client in the selected duration"
        : hasMissingPhysicalQtyAudits
          ? "Physical stock quantity is missing for one or more quantity-based completed audits"
          : hasZeroAuditorAudits
            ? "One or more completed audits have 0 assigned auditors"
            : "Download detailed Excel billing worksheet for selected client";

  return (
    <div className="space-y-4 pb-12">
      <Breadcrumb>
        <Breadcrumb.PageItem>Client Billing</Breadcrumb.PageItem>
      </Breadcrumb>

      {/* Page Header (without bottom horizontal rule) */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
            <ReceiptText className="h-6 w-6 text-primary" />
            Client Billing
          </h1>
        </div>
      </div>

      {/* Filters on Left, Billing Worksheet Button on Right (no border/card container) */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-3">
          {/* Client Filter */}
          <div className="flex items-center gap-2">
            <div className="flex items-center gap-1.5 text-sm font-medium text-muted-foreground">
              <Building2 className="h-4 w-4 text-muted-foreground" />
              <span>Client:</span>
            </div>
            <Popover open={clientComboOpen} onOpenChange={setClientComboOpen}>
              <PopoverTrigger asChild>
                <Button
                  variant="outline"
                  role="combobox"
                  aria-expanded={clientComboOpen}
                  className="w-[220px] justify-between font-normal cursor-pointer"
                >
                  <span className="truncate">
                    {selectedClient?.name || "All clients"}
                  </span>
                  <ChevronsUpDown className="ml-2 h-3.5 w-3.5 shrink-0 opacity-50" />
                </Button>
              </PopoverTrigger>
              <PopoverContent className="w-[250px] p-0" align="start">
                <Command>
                  <CommandInput placeholder="Search client..." className="h-8 text-xs" />
                  <CommandList className="max-h-60">
                    <CommandEmpty>No client found.</CommandEmpty>
                    <CommandGroup>
                      <CommandItem
                        value="__all__"
                        onSelect={() => {
                          handleSelectClient(null);
                          setClientComboOpen(false);
                        }}
                        className="text-xs cursor-pointer"
                      >
                        <Check
                          className={cn(
                            "mr-2 h-3.5 w-3.5",
                            selectedClientId == null ? "opacity-100" : "opacity-0",
                          )}
                        />
                        All clients
                      </CommandItem>
                      {clients.map((c) => (
                        <CommandItem
                          key={c.id}
                          value={`${c.name}__${c.id}`}
                          onSelect={() => {
                            handleSelectClient(c.id);
                            setClientComboOpen(false);
                          }}
                          className="text-xs cursor-pointer"
                        >
                          <Check
                            className={cn(
                              "mr-2 h-3.5 w-3.5",
                              selectedClientId === c.id ? "opacity-100" : "opacity-0",
                            )}
                          />
                          <span className="truncate">{c.name}</span>
                        </CommandItem>
                      ))}
                    </CommandGroup>
                  </CommandList>
                </Command>
              </PopoverContent>
            </Popover>
            {selectedClientId != null && (
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="h-8 w-8 text-muted-foreground hover:text-foreground cursor-pointer"
                onClick={() => handleSelectClient(null)}
                title="Clear client filter"
                aria-label="Clear client filter"
              >
                <X className="h-3.5 w-3.5" />
              </Button>
            )}
          </div>

          {/* Duration Filter */}
          <DateRangeFilter
            dateRange={dateRange}
            setDateRange={handleDateRangeChange}
            label="Duration:"
            placeholder="All time"
            align="start"
            showPresets={true}
          />
        </div>

        {/* Right Side: Billing Worksheet Button */}
        <div className="flex items-center justify-end">
          <Button
            type="button"
            onClick={handleDownloadWorksheet}
            disabled={isWorksheetDisabled}
            className="gap-2 cursor-pointer"
            title={worksheetDisabledReason}
          >
            {isDownloading ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <FileSpreadsheet className="h-4 w-4" />
            )}
            <span>Billing worksheet</span>
          </Button>
        </div>
      </div>

      {/* Main Table: All Clients & Brands with Commercial Data & Completed Audits */}
      <div
        className={cn("w-full rounded-lg border shadow-xs overflow-hidden", gridThemeClass)}
        style={{ height: Math.max(320, Math.min(580, 110 + Math.max(rows.length, 4) * 42)) }}
      >
        <AgGridReact<ClientBrandBillingRow>
          rowData={rows}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          loading={billingTableQry.isLoading}
          suppressCellFocus={true}
          enableCellTextSelection={true}
          pagination={true}
          paginationPageSize={50}
          paginationPageSizeSelector={[25, 50, 100, 200]}
          overlayNoRowsTemplate="<span class='text-sm text-muted-foreground'>No client billing records match the selected filters.</span>"
        />
      </div>

      {/* Notices & Calculation Blockers when a client is filtered */}
      {selectedClientId != null && !calculationQry.isLoading && !calculationQry.isError && calc && (
        <div className="space-y-3">
          {hasMissingCommercialBrands && (
            <div className="rounded-lg border border-amber-300 bg-amber-50/90 dark:border-amber-800 dark:bg-amber-950/40 p-3.5 flex items-start gap-3 text-xs text-amber-950 dark:text-amber-200">
              <AlertTriangle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
              <div className="space-y-1">
                <p className="font-semibold">
                  Missing commercial data for {missingCommercialBrands.length} brand
                  {missingCommercialBrands.length === 1 ? "" : "s"}
                </p>
                <p className="text-amber-900/90 dark:text-amber-300/90">
                  This client has brands without commercial data (
                  <span className="font-semibold">
                    {missingCommercialBrands.map((b) => b.brandName).join(", ")}
                  </span>
                  ). Billing worksheet generation is disabled until commercial data is provided for all brands under this client.
                </p>
              </div>
            </div>
          )}

          {hasMissingPhysicalQtyAudits && (
            <div className="rounded-lg border border-destructive/40 bg-destructive/10 p-3.5 flex items-start gap-3 text-xs text-destructive">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
              <div className="space-y-1">
                <p className="font-semibold">
                  Physical quantity missing on {calc.missingPhysicalQtyAudits} completed audit
                  {calc.missingPhysicalQtyAudits === 1 ? "" : "s"}
                </p>
                <p>
                  Audit{" "}
                  <span className="font-mono font-semibold">
                    {calc.missingPhysicalQtyAuditIds.map((id) => `#${id}`).join(", ")}
                  </span>{" "}
                  use quantity-based commercial pricing without a physical stock quantity recorded. Billing worksheet generation is disabled until physical quantity is updated.
                </p>
              </div>
            </div>
          )}

          {hasZeroAuditorAudits && (
            <div className="rounded-lg border border-destructive/40 bg-destructive/10 p-3.5 flex items-start gap-3 text-xs text-destructive">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
              <div className="space-y-1">
                <p className="font-semibold">
                  0 auditors assigned on {calc.zeroAuditorAudits} completed audit
                  {calc.zeroAuditorAudits === 1 ? "" : "s"}
                </p>
                <p>
                  Completed audit{" "}
                  <span className="font-mono font-semibold">
                    {calc.zeroAuditorAuditIds.map((id) => `#${id}`).join(", ")}
                  </span>{" "}
                  have 0 assigned auditors. Client billing and worksheet generation are blocked until auditors are assigned.
                </p>
              </div>
            </div>
          )}

          {hasNoCompletedAudits && (
            <div className="rounded-lg border bg-muted/40 p-3.5 flex items-center gap-3 text-xs text-muted-foreground">
              <Info className="h-4 w-4 text-primary shrink-0" />
              <span>
                Billing calculation is not shown because <strong className="text-foreground">{calc.clientName}</strong> has <strong>0 completed audits</strong> in {calc.durationLabel}.
              </span>
            </div>
          )}
        </div>
      )}

      {/* Billing Calculation Panel (shown only when a client is filtered AND has > 0 completed audits) */}
      {selectedClientId != null &&
        (calculationQry.isLoading ||
          calculationQry.isError ||
          (calc != null && calc.completedAudits > 0)) && (
          <div className="space-y-4 pt-2">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <div className="p-1.5 rounded-lg bg-primary/10 text-primary">
                  <Calculator className="h-5 w-5" />
                </div>
                <div>
                  <h2 className="text-lg font-semibold tracking-tight">
                    How Billing Is Calculated
                    {calc?.clientName ? ` — ${calc.clientName}` : ""}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    Brand-wise commercial rate application for completed audits in{" "}
                    <span className="font-medium text-foreground">
                      {calc?.durationLabel || (fromStr ? `${fromStr} – ${toStr}` : "All Time")}
                    </span>
                  </p>
                </div>
              </div>
              {calc && (
                <Badge variant="secondary" className="w-fit text-xs font-medium">
                  Duration: {calc.durationLabel}
                </Badge>
              )}
            </div>

            {calculationQry.isLoading ? (
              <div className="space-y-3">
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <Skeleton className="h-20 w-full rounded-xl" />
                  <Skeleton className="h-20 w-full rounded-xl" />
                </div>
                <Skeleton className="h-44 w-full rounded-xl" />
              </div>
            ) : calculationQry.isError ? (
              <Card className="border-destructive/40 bg-destructive/5">
                <CardContent className="p-6 flex items-center gap-3 text-sm text-destructive">
                  <AlertCircle className="h-5 w-5 shrink-0" />
                  <span>Failed to load client billing calculation details.</span>
                </CardContent>
              </Card>
            ) : calc ? (
              <>
                {/* Top Summary KPI Cards */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <Card className="border-primary/25 bg-gradient-to-br from-primary/10 via-primary/5 to-transparent">
                    <CardContent className="p-4">
                      <span className="text-[11px] font-medium uppercase tracking-wider text-muted-foreground block">
                        Total Billable Amount
                      </span>
                      <span className="text-2xl font-bold text-foreground mt-1 block">
                        {calc.totalBillableAmount != null
                          ? formatInr(calc.totalBillableAmount)
                          : "Pending Requirements"}
                      </span>
                      <span className="text-[11px] text-muted-foreground mt-0.5 block">
                        Across {calc.brands.length} brand(s)
                      </span>
                    </CardContent>
                  </Card>

                  <Card>
                    <CardContent className="p-4">
                      <span className="text-[11px] font-medium uppercase tracking-wider text-muted-foreground block">
                        Completed Audits
                      </span>
                      <span className="text-2xl font-bold text-foreground mt-1 block">
                        {calc.completedAudits.toLocaleString("en-IN")}
                      </span>
                      <span className="text-[11px] text-muted-foreground mt-0.5 block">
                        Only approved completed audits are included in client billing
                      </span>
                    </CardContent>
                  </Card>
                </div>

                {/* Brand-by-Brand Formula Cards */}
                {calc.brands.length === 0 ? (
                  <Card>
                    <CardContent className="p-8 text-center text-sm text-muted-foreground">
                      No brands are configured for {calc.clientName}. Add a brand and commercial agreement under Clients to calculate billing.
                    </CardContent>
                  </Card>
                ) : (
                  <div className="space-y-3">
                    {calc.brands.map((b) => {
                      const isExpanded = Boolean(expandedBrandIds[b.brandId]);
                      return (
                        <Card key={b.brandId} className="overflow-hidden">
                          <CardHeader className="pb-3 bg-muted/20 border-b">
                            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                              <div className="flex flex-wrap items-center gap-2">
                                <CardTitle className="text-base font-semibold">
                                  {b.brandName}
                                </CardTitle>
                                <CommercialTypeBadge type={b.commercialType} />
                                {b.commercialNo && (
                                  <Badge variant="outline" className="font-mono text-[11px]">
                                    #{b.commercialNo}
                                  </Badge>
                                )}
                                <Badge variant="secondary" className="text-[11px]">
                                  {b.completedCount.toLocaleString("en-IN")} completed audit
                                  {b.completedCount === 1 ? "" : "s"}
                                </Badge>
                              </div>
                              <div className="text-left sm:text-right">
                                <span className="text-[11px] uppercase tracking-wider text-muted-foreground block">
                                  Brand Subtotal
                                </span>
                                <span className="text-lg font-bold text-foreground">
                                  {b.totalAmount != null
                                    ? formatInr(b.totalAmount)
                                    : "Not Configured"}
                                </span>
                              </div>
                            </div>
                            <CardDescription className="text-xs mt-1">
                              Current Commercial Rule:{" "}
                              <span className="font-medium text-foreground">
                                {b.commercialSummary}
                              </span>
                            </CardDescription>
                          </CardHeader>

                          <CardContent className="pt-4 space-y-4">
                            {/* Step-by-step calculation */}
                            <div className="rounded-lg border bg-muted/20 p-3.5 space-y-1.5">
                              <div className="text-xs font-semibold text-foreground mb-1">
                                Calculation Breakdown
                              </div>
                              <ul className="space-y-1 text-xs text-muted-foreground">
                                {b.formulaSteps.map((step, idx) => (
                                  <li key={idx} className="flex items-start gap-2">
                                    <span className="text-primary font-semibold mt-0.5">•</span>
                                    <span className="text-foreground/90">{step}</span>
                                  </li>
                                ))}
                              </ul>
                            </div>

                            {/* Slab summary table when commercial type is Slab */}
                            {b.slabs && b.slabs.length > 0 && (
                              <div className="rounded-md border overflow-hidden">
                                <Table>
                                  <TableHeader>
                                    <TableRow className="bg-muted/40">
                                      <TableHead className="text-xs">Slab Range</TableHead>
                                      <TableHead className="text-xs">Pricing Rule</TableHead>
                                      <TableHead className="text-xs text-right">Audits</TableHead>
                                      <TableHead className="text-xs text-right">Metro Pcs</TableHead>
                                      <TableHead className="text-xs text-right">Non-Metro Pcs</TableHead>
                                      <TableHead className="text-xs text-right">Subtotal</TableHead>
                                    </TableRow>
                                  </TableHeader>
                                  <TableBody>
                                    {b.slabs.map((slab, idx) => (
                                      <TableRow key={idx} className="text-xs">
                                        <TableCell className="font-medium">{slab.rangeLabel}</TableCell>
                                        <TableCell>
                                          {slab.slabType === "fixed"
                                            ? `Fixed ${formatInr(slab.fixedPrice)}`
                                            : `${formatInr(slab.perPieceMetro)} Metro / ${formatInr(slab.perPieceNonMetro)} Non-Metro`}
                                        </TableCell>
                                        <TableCell className="text-right">
                                          {slab.auditCount.toLocaleString("en-IN")}
                                        </TableCell>
                                        <TableCell className="text-right">
                                          {slab.metroPieces.toLocaleString("en-IN")}
                                        </TableCell>
                                        <TableCell className="text-right">
                                          {slab.nonMetroPieces.toLocaleString("en-IN")}
                                        </TableCell>
                                        <TableCell className="text-right font-semibold">
                                          {formatInr(slab.subtotalAmount)}
                                        </TableCell>
                                      </TableRow>
                                    ))}
                                  </TableBody>
                                </Table>
                              </div>
                            )}

                            {/* Expandable line-item audit table */}
                            {b.audits && b.audits.length > 0 && (
                              <div>
                                <Button
                                  type="button"
                                  variant="ghost"
                                  size="sm"
                                  className="h-8 px-2 text-xs text-muted-foreground hover:text-foreground gap-1.5 cursor-pointer"
                                  onClick={() => toggleBrandExpand(b.brandId)}
                                >
                                  {isExpanded ? (
                                    <ChevronUp className="h-3.5 w-3.5" />
                                  ) : (
                                    <ChevronDown className="h-3.5 w-3.5" />
                                  )}
                                  <span>
                                    {isExpanded
                                      ? `Hide audit-wise breakdown (${b.audits.length})`
                                      : `Show audit-wise breakdown (${b.audits.length})`}
                                  </span>
                                </Button>

                                {isExpanded && (
                                  <div className="mt-2 rounded-md border overflow-x-auto">
                                    <Table>
                                      <TableHeader>
                                        <TableRow className="bg-muted/40">
                                          <TableHead className="text-xs">Audit ID</TableHead>
                                          <TableHead className="text-xs">Commercial</TableHead>
                                          <TableHead className="text-xs">Store</TableHead>
                                          <TableHead className="text-xs">City / Tier</TableHead>
                                          <TableHead className="text-xs">Audit Date</TableHead>
                                          <TableHead className="text-xs">Physical Qty / Mandays</TableHead>
                                          <TableHead className="text-xs text-right">Amount</TableHead>
                                          <TableHead className="text-xs">Formula Applied</TableHead>
                                        </TableRow>
                                      </TableHeader>
                                      <TableBody>
                                        {b.audits.map((item) => (
                                          <TableRow key={item.auditId} className="text-xs">
                                            <TableCell className="font-mono">
                                              <button
                                                type="button"
                                                className="text-primary hover:underline font-semibold cursor-pointer"
                                                onClick={() => setSelectedAuditId(item.auditId)}
                                              >
                                                #{item.auditId}
                                              </button>
                                            </TableCell>
                                            <TableCell>
                                              <CommercialTypeBadge type={item.commercialType} />
                                            </TableCell>
                                            <TableCell>
                                              <div className="font-medium">
                                                {item.storeName || "—"}
                                              </div>
                                              {item.storeCode && (
                                                <div className="text-[10px] text-muted-foreground font-mono">
                                                  {item.storeCode}
                                                </div>
                                              )}
                                            </TableCell>
                                            <TableCell>
                                              <div>{item.cityName || "—"}</div>
                                              <div className="text-[10px] text-muted-foreground">
                                                {item.isMetro ? "Metro" : "Non-Metro"}
                                              </div>
                                            </TableCell>
                                            <TableCell>{formatDateLabel(item.auditDate)}</TableCell>
                                            <TableCell>
                                              <div className="flex flex-wrap items-center gap-1.5">
                                                {item.missingPhysicalQty ? (
                                                  <Badge variant="destructive" className="text-[10px] px-1.5 py-0">
                                                    Physical Qty Null
                                                  </Badge>
                                                ) : item.commercialType === "mandays" ? (
                                                  <span>{item.mandays ?? 0} manday(s)</span>
                                                ) : item.quantityUsed != null ? (
                                                  <span>
                                                    {item.quantityUsed.toLocaleString("en-IN")} pcs
                                                  </span>
                                                ) : (
                                                  <span>—</span>
                                                )}
                                                {item.zeroAuditors && (
                                                  <Badge variant="destructive" className="text-[10px] px-1.5 py-0">
                                                    0 Auditors
                                                  </Badge>
                                                )}
                                              </div>
                                            </TableCell>
                                            <TableCell className="text-right font-semibold whitespace-nowrap">
                                              {formatInr(item.amount)}
                                            </TableCell>
                                            <TableCell className="text-muted-foreground max-w-xs">
                                              {item.explanation || "—"}
                                            </TableCell>
                                          </TableRow>
                                        ))}
                                      </TableBody>
                                    </Table>
                                  </div>
                                )}
                              </div>
                            )}
                          </CardContent>
                        </Card>
                      );
                    })}
                  </div>
                )}
              </>
            ) : null}
          </div>
        )}

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={selectedAuditId != null}
        onClose={() => setSelectedAuditId(null)}
      />
    </div>
  );
};

export default ClientBillingPage;
