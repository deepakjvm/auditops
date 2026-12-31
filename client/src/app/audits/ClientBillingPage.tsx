import { useCallback, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { useGetList } from "ra-core";
import { useQuery } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  CellStyle,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import {
  AlertCircle,
  AlertTriangle,
  Building2,
  Check,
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
import { formatCommercialTypeLabel } from "@/lib/clientBilling";

import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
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
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";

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
  fixedPriceMetro?: number | null;
  fixedPriceNonMetro?: number | null;
  perPieceMetro?: number | null;
  perPieceNonMetro?: number | null;
  stockThreshold?: number | null;
  perAuditorPrice?: number | null;
  perAuditorPriceMetro?: number | null;
  perAuditorPriceNonMetro?: number | null;
  commercialCreatedAt?: string | null;
  completedAuditCount: number;
  pendingAuditCount: number;
}

interface SlabBreakdownItem {
  minQty: number;
  maxQty?: number | null;
  rangeLabel: string;
  slabType: string;
  fixedPrice?: number | null;
  fixedPriceMetro?: number | null;
  fixedPriceNonMetro?: number | null;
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
  gstin?: string | null;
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
  minimumFixed?: number | null;
  perPieceRate?: number | null;
  fixedRate?: number | null;
  slabRange?: string | null;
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
  fixedPriceMetro?: number | null;
  fixedPriceNonMetro?: number | null;
  perPieceMetro?: number | null;
  perPieceNonMetro?: number | null;
  stockThreshold?: number | null;
  perAuditorPrice?: number | null;
  perAuditorPriceMetro?: number | null;
  perAuditorPriceNonMetro?: number | null;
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

type BrandGridRow = {
  rowKind: "intro" | "audit" | "total" | "gst" | "grandTotal";
  auditId?: number | null;
  description: string;
  scanCount?: number | null;
  agreedRate?: number | null;
  amount?: number | null;
  gstin?: string;
  piNumber?: string;
  formulaApplied?: string;
  storeCode?: string;
  cityName?: string;
  metroLabel?: string;
  auditDate?: string;
};

const isSupportedBillingCommercialType = (type?: string | null) => {
  const normalized = (type || "").trim().toLowerCase();
  return normalized === "fixed" || normalized === "per-piece" || normalized === "perpiece";
};

const formatInr = (val: number | null | undefined, fractionDigits = 2) => {
  if (val == null || Number.isNaN(val)) return "—";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: fractionDigits,
  }).format(val);
};

const formatNumber2 = (val: number | null | undefined) => {
  if (val == null || Number.isNaN(val)) return "";
  return new Intl.NumberFormat("en-IN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(val);
};

const formatDateLabel = (val?: string | null) => {
  if (!val) return "";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return val;
  }
};

const round2 = (val: number) => Math.round(val * 100) / 100;

const computeBrandTotals = (audits: { amount?: number | null }[]) => {
  const totalAmount = round2(
    audits.reduce((sum, a) => sum + (typeof a.amount === "number" ? a.amount : 0), 0),
  );
  const gstAmount = round2(totalAmount * 0.18);
  const grandTotal = round2(totalAmount + gstAmount);
  return { totalAmount, gstAmount, grandTotal };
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
  return (
    <Badge variant="outline" className="text-[11px] font-medium">
      {formatCommercialTypeLabel(type)}
    </Badge>
  );
};

interface BrandBillingGridProps {
  calc: ClientBillingCalculationResponse;
  brand: BrandBillingBreakdown;
  gridThemeClass: string;
  onSelectAudit: (auditId: number) => void;
}

const BrandBillingGrid = ({
  calc,
  brand,
  gridThemeClass,
  onSelectAudit,
}: BrandBillingGridProps) => {
  const normalizedType = (brand.commercialType || "").trim().toLowerCase();
  const isPerPiece = normalizedType === "per-piece" || normalizedType === "perpiece";

  const rowData = useMemo<BrandGridRow[]>(() => {
    const introRow: BrandGridRow = {
      rowKind: "intro",
      description: `${calc.clientName} (${brand.brandName}) Audit`,
    };

    const auditRows: BrandGridRow[] = (brand.audits || []).map((a) => ({
      rowKind: "audit",
      auditId: a.auditId,
      description: a.storeName || "",
      scanCount: a.physicalStockQty ?? a.quantityUsed ?? null,
      agreedRate: a.appliedRate ?? null,
      amount: a.amount ?? null,
      gstin: a.gstin || "",
      piNumber: a.proformaNumber || "",
      formulaApplied: a.explanation || "",
      storeCode: a.storeCode || "",
      cityName: a.cityName || "",
      metroLabel: a.isMetro ? "Metro" : "Non-Metro",
      auditDate: formatDateLabel(a.auditDate),
    }));

    const { totalAmount, gstAmount, grandTotal } = computeBrandTotals(auditRows);

    return [
      introRow,
      ...auditRows,
      {
        rowKind: "total",
        description: "Total",
        amount: totalAmount,
      },
      {
        rowKind: "gst",
        description: "GST 18%",
        amount: gstAmount,
      },
      {
        rowKind: "grandTotal",
        description: "Grand Total",
        amount: grandTotal,
      },
    ];
  }, [calc, brand]);

  const yellowCellStyle = useCallback(
    (params: { data?: BrandGridRow }): CellStyle | null => {
      if (params.data?.rowKind === "grandTotal") {
        return {
          backgroundColor: "#FFFF00",
          color: "#000000",
          fontWeight: "700",
        };
      }
      if (params.data?.rowKind === "total" || params.data?.rowKind === "gst") {
        return {
          fontWeight: "600",
        };
      }
      return null;
    },
    [],
  );

  const columnDefs = useMemo<ColDef<BrandGridRow>[]>(() => {
    const leftCols: ColDef<BrandGridRow>[] = [
      {
        headerName: "Audit ID",
        field: "auditId",
        width: 95,
        sortable: false,
        cellRenderer: (params: ICellRendererParams<BrandGridRow>) => {
          const id = params.data?.auditId;
          if (!id) return null;
          return (
            <button
              type="button"
              className="font-mono text-xs text-primary hover:underline cursor-pointer"
              onClick={() => onSelectAudit(id)}
            >
              {id}
            </button>
          );
        },
      },
    ];

    const mainCols: ColDef<BrandGridRow>[] = [
      {
        headerName: "Description",
        field: "description",
        minWidth: 260,
        flex: 1.5,
        sortable: false,
        headerClass: "billing-yellow-header",
        cellStyle: yellowCellStyle,
      },
    ];

    if (isPerPiece) {
      mainCols.push(
        {
          headerName: "Scan count",
          field: "scanCount",
          minWidth: 115,
          sortable: false,
          type: "numericColumn",
          headerClass: "billing-yellow-header",
          cellStyle: yellowCellStyle,
          valueFormatter: (params) =>
            params.value != null ? Number(params.value).toLocaleString("en-IN") : "",
        },
        {
          headerName: "Agreed Rate",
          field: "agreedRate",
          minWidth: 120,
          sortable: false,
          type: "numericColumn",
          headerClass: "billing-yellow-header",
          cellStyle: yellowCellStyle,
          valueFormatter: (params) =>
            params.value != null ? formatNumber2(Number(params.value)) : "",
        },
      );
    }

    mainCols.push(
      {
        headerName: "Bill Amount",
        field: "amount",
        minWidth: 130,
        sortable: false,
        type: "numericColumn",
        headerClass: "billing-yellow-header",
        cellStyle: yellowCellStyle,
        valueFormatter: (params) =>
          params.value != null ? formatNumber2(Number(params.value)) : "",
      },
      {
        headerName: "GSTIN",
        field: "gstin",
        minWidth: 165,
        sortable: false,
        headerClass: "billing-yellow-header",
        cellStyle: yellowCellStyle,
        cellClass: "font-mono text-xs",
      },
      {
        headerName: "PI NUMBER",
        field: "piNumber",
        minWidth: 145,
        sortable: false,
        headerClass: "billing-yellow-header",
        cellStyle: yellowCellStyle,
        cellClass: "font-mono text-xs",
      },
    );

    const rightCols: ColDef<BrandGridRow>[] = [
      {
        headerName: "Formula Applied",
        field: "formulaApplied",
        minWidth: 260,
        flex: 1.5,
        sortable: false,
        cellClass: "text-xs text-muted-foreground",
      },
      {
        headerName: "Store Code",
        field: "storeCode",
        minWidth: 125,
        sortable: false,
        cellClass: "font-mono text-xs",
      },
      {
        headerName: "City Name",
        field: "cityName",
        minWidth: 130,
        sortable: false,
      },
      {
        headerName: "Metro/Non-Metro",
        field: "metroLabel",
        minWidth: 140,
        sortable: false,
      },
      {
        headerName: "Audit Date",
        field: "auditDate",
        minWidth: 120,
        sortable: false,
      },
    ];

    return [...leftCols, ...mainCols, ...rightCols];
  }, [isPerPiece, onSelectAudit, yellowCellStyle]);

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: false,
      filter: false,
      resizable: true,
    }),
    [],
  );

  const gridHeight = Math.min(560, 56 + rowData.length * 38);

  return (
    <div
      className={cn("w-full rounded-lg border overflow-hidden", gridThemeClass)}
      style={{ height: gridHeight }}
    >
      <AgGridReact<BrandGridRow>
        rowData={rowData}
        columnDefs={columnDefs}
        defaultColDef={defaultColDef}
        rowHeight={38}
        headerHeight={40}
        suppressCellFocus={true}
        enableCellTextSelection={true}
      />
    </div>
  );
};

const isSupportedClientApprovalType = (type?: string | null) => {
  const normalized = (type || "").trim().toLowerCase();
  return (
    normalized === "fixed" ||
    normalized === "per-piece" ||
    normalized === "perpiece" ||
    normalized === "fixed+per-piece" ||
    normalized === "min-fixed-per-piece" ||
    normalized === "slab" ||
    normalized === "mandays"
  );
};

interface ClientApprovalGridRow {
  rowKind: "audit" | "total";
  auditId?: number | null;
  partyCode?: string;
  partyName?: string;
  state?: string;
  city?: string;
  bookQty?: number | null;
  bookValue?: number | null;
  physicalQty?: number | null;
  physicalValue?: number | null;
  diffQty?: number | null;
  diffValue?: number | null;
  auditDate?: string;
  status?: string;
  metroLabel?: string;
  mandays?: number | null;
  slabRange?: string;
  minimumFixed?: number | null;
  fixedRate?: number | null;
  perPieceRate?: number | null;
  stockQtyTimesRate?: number | null;
  baseAmount?: number | null;
  gst?: string;
  amountAfterGst?: number | null;
  formulaApplied?: string;
}

interface ClientApprovalBillingGridProps {
  brand: BrandBillingBreakdown;
  gridThemeClass: string;
  onSelectAudit: (auditId: number) => void;
}

const ClientApprovalBillingGrid = ({
  brand,
  gridThemeClass,
  onSelectAudit,
}: ClientApprovalBillingGridProps) => {
  const normalizedType = (brand.commercialType || "").trim().toLowerCase();
  const isFixed = normalizedType === "fixed";
  const isMinFixed = normalizedType === "min-fixed-per-piece";
  const isSlab = normalizedType === "slab";
  const isMandays = normalizedType === "mandays";
  const isPerPiece =
    normalizedType === "per-piece" ||
    normalizedType === "perpiece" ||
    normalizedType === "fixed+per-piece";

  const rowData = useMemo<ClientApprovalGridRow[]>(() => {
    const auditRows: ClientApprovalGridRow[] = (brand.audits || []).map((a) => {
      const bookQty = a.stockQty ?? null;
      const bookValue = a.stockValue ?? null;
      const physicalQty =
        isMandays || isFixed
          ? a.physicalStockQty ?? null
          : a.physicalStockQty ?? a.quantityUsed ?? null;
      const physicalValue = a.physicalStockValue ?? null;
      const diffQty =
        physicalQty != null && bookQty != null ? physicalQty - bookQty : null;
      const diffValue =
        physicalValue != null && bookValue != null
          ? round2(physicalValue - bookValue)
          : null;
      const resolvedPerPieceRate = isMinFixed
        ? a.perPieceRate ?? null
        : isSlab
          ? a.perPieceRate ?? null
          : isPerPiece
            ? a.perPieceRate ?? a.appliedRate ?? null
            : null;
      const resolvedFixedRate = isMandays
        ? a.fixedRate ?? a.appliedRate ?? null
        : isSlab
          ? a.fixedRate ?? null
          : null;
      const stockQtyTimesRate =
        isMinFixed && physicalQty != null && resolvedPerPieceRate != null
          ? round2(physicalQty * resolvedPerPieceRate)
          : null;
      const baseAmount = a.amount ?? null;
      const amountAfterGst =
        baseAmount != null ? round2(baseAmount * 1.18) : null;

      return {
        rowKind: "audit",
        auditId: a.auditId,
        partyCode: a.storeCode || "",
        partyName: a.storeName || "",
        state: a.state || "",
        city: a.cityName || "",
        bookQty,
        bookValue,
        physicalQty,
        physicalValue,
        diffQty,
        diffValue,
        auditDate: formatDateLabel(a.auditDate),
        status: "Complete",
        metroLabel: a.isMetro ? "Metro" : "Non-Metro",
        mandays: a.mandays ?? null,
        slabRange: a.slabRange || "",
        minimumFixed: isMinFixed ? a.minimumFixed ?? null : null,
        fixedRate: resolvedFixedRate,
        perPieceRate: resolvedPerPieceRate,
        stockQtyTimesRate,
        baseAmount,
        gst: "18%",
        amountAfterGst,
        formulaApplied: a.explanation || "",
      };
    });

    if (isFixed) {
      return auditRows;
    }

    const totalBase = round2(
      auditRows.reduce(
        (sum, r) => sum + (typeof r.baseAmount === "number" ? r.baseAmount : 0),
        0,
      ),
    );
    const totalAfterGst = round2(
      auditRows.reduce(
        (sum, r) =>
          sum + (typeof r.amountAfterGst === "number" ? r.amountAfterGst : 0),
        0,
      ),
    );

    return [
      ...auditRows,
      {
        rowKind: "total",
        baseAmount: totalBase,
        amountAfterGst: totalAfterGst,
      },
    ];
  }, [brand, isFixed, isMinFixed, isSlab, isMandays, isPerPiece]);

  const totalBoldStyle = useCallback(
    (params: { data?: ClientApprovalGridRow }): CellStyle | null =>
      params.data?.rowKind === "total" ? { fontWeight: "700" } : null,
    [],
  );

  const columnDefs = useMemo<ColDef<ClientApprovalGridRow>[]>(() => {
    const totalLabelField: keyof ClientApprovalGridRow = isMinFixed
      ? "minimumFixed"
      : isSlab
        ? "slabRange"
        : "status";

    const withTotalLabel = (
      col: ColDef<ClientApprovalGridRow>,
    ): ColDef<ClientApprovalGridRow> => {
      if (isFixed || col.field !== totalLabelField) {
        return col;
      }
      const origValueFormatter = col.valueFormatter;
      return {
        ...col,
        colSpan: (params) => (params.data?.rowKind === "total" ? 3 : 1),
        cellStyle: (params): CellStyle | null =>
          params.data?.rowKind === "total"
            ? { fontWeight: "700", textAlign: "right" }
            : null,
        valueGetter: (params) =>
          params.data?.rowKind === "total"
            ? "Total"
            : params.data?.[totalLabelField],
        valueFormatter: (params) =>
          params.data?.rowKind === "total"
            ? "Total"
            : typeof origValueFormatter === "function"
              ? origValueFormatter(params)
              : params.value != null
                ? String(params.value)
                : "",
      };
    };

    const cols: ColDef<ClientApprovalGridRow>[] = [
      {
        headerName: "Audit ID",
        field: "auditId",
        width: 100,
        minWidth: 88,
        sortable: false,
        cellRenderer: (params: ICellRendererParams<ClientApprovalGridRow>) => {
          const id = params.data?.auditId;
          if (!id) return null;
          return (
            <button
              type="button"
              className="font-mono text-xs text-primary hover:underline cursor-pointer"
              onClick={() => onSelectAudit(id)}
            >
              {id}
            </button>
          );
        },
      },
      {
        headerName: "Party code",
        field: "partyCode",
        width: 116,
        minWidth: 100,
        sortable: false,
        cellClass: "font-mono text-xs",
      },
      {
        headerName: "Party name",
        field: "partyName",
        width: 170,
        minWidth: 120,
        tooltipField: "partyName",
        sortable: false,
      },
      {
        headerName: "State",
        field: "state",
        width: 105,
        minWidth: 80,
        sortable: false,
      },
      {
        headerName: "City",
        field: "city",
        width: 105,
        minWidth: 80,
        sortable: false,
      },
    ];

    cols.push(
      {
        headerName: "Book qty",
        field: "bookQty",
        width: 92,
        minWidth: 72,
        sortable: false,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? Number(params.value).toLocaleString("en-IN") : "",
      },
      {
        headerName: "Book value",
        field: "bookValue",
        width: 108,
        minWidth: 82,
        sortable: false,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? formatNumber2(Number(params.value)) : "",
      },
      {
        headerName: "Physical qty",
        field: "physicalQty",
        width: 106,
        minWidth: 78,
        sortable: false,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? Number(params.value).toLocaleString("en-IN") : "",
      },
      {
        headerName: "Physical value",
        field: "physicalValue",
        width: 118,
        minWidth: 86,
        sortable: false,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? formatNumber2(Number(params.value)) : "",
      },
      {
        headerName: "Diff. in qty",
        field: "diffQty",
        width: 96,
        minWidth: 74,
        sortable: false,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? Number(params.value).toLocaleString("en-IN") : "",
      },
      {
        headerName: "Diff. in value",
        field: "diffValue",
        width: 108,
        minWidth: 82,
        sortable: false,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? formatNumber2(Number(params.value)) : "",
      },
    );

    cols.push(
      {
        headerName: "Audit date",
        field: "auditDate",
        width: 98,
        minWidth: 86,
        sortable: false,
      },
      withTotalLabel({
        headerName: "Status",
        field: "status",
        width: 84,
        minWidth: 70,
        sortable: false,
      }),
    );

    if (isMandays) {
      cols.push(
        {
          headerName: "Fixed rate",
          field: "fixedRate",
          width: 90,
          minWidth: 74,
          sortable: false,
          type: "numericColumn",
          valueFormatter: (params) =>
            params.value != null ? formatNumber2(Number(params.value)) : "",
        },
        {
          headerName: "Mandays",
          field: "mandays",
          width: 78,
          minWidth: 66,
          sortable: false,
          type: "numericColumn",
          valueFormatter: (params) =>
            params.value != null ? Number(params.value).toLocaleString("en-IN") : "",
        },
      );
    } else {
      cols.push({
        headerName: "Metro",
        field: "metroLabel",
        width: 88,
        minWidth: 74,
        sortable: false,
      });

      if (isMinFixed) {
        cols.push(
          withTotalLabel({
            headerName: "Minimum fixed",
            field: "minimumFixed",
            width: 118,
            minWidth: 84,
            sortable: false,
            type: "numericColumn",
            valueFormatter: (params) =>
              params.value != null ? formatNumber2(Number(params.value)) : "",
          }),
          {
            headerName: "Per-piece rate",
            field: "perPieceRate",
            width: 114,
            minWidth: 82,
            sortable: false,
            type: "numericColumn",
            valueFormatter: (params) =>
              params.value != null ? formatNumber2(Number(params.value)) : "",
          },
          {
            headerName: "Stock qty * Rate",
            field: "stockQtyTimesRate",
            width: 122,
            minWidth: 88,
            sortable: false,
            type: "numericColumn",
            valueFormatter: (params) =>
              params.value != null ? formatNumber2(Number(params.value)) : "",
          },
        );
      } else if (isSlab) {
        cols.push(
          withTotalLabel({
            headerName: "Stock qty range",
            field: "slabRange",
            width: 126,
            minWidth: 96,
            sortable: false,
          }),
          {
            headerName: "Fixed rate",
            field: "fixedRate",
            width: 96,
            minWidth: 76,
            sortable: false,
            type: "numericColumn",
            valueFormatter: (params) =>
              params.value != null ? formatNumber2(Number(params.value)) : "",
          },
          {
            headerName: "Per-piece rate",
            field: "perPieceRate",
            width: 114,
            minWidth: 82,
            sortable: false,
            type: "numericColumn",
            valueFormatter: (params) =>
              params.value != null ? formatNumber2(Number(params.value)) : "",
          },
        );
      } else if (isPerPiece) {
        cols.push({
          headerName: "Per-piece rate",
          field: "perPieceRate",
          width: 114,
          minWidth: 82,
          sortable: false,
          type: "numericColumn",
          valueFormatter: (params) =>
            params.value != null ? formatNumber2(Number(params.value)) : "",
        });
      }
    }

    if (!isFixed) {
      cols.push(
        {
          headerName: "Base amount",
          field: "baseAmount",
          width: 114,
          minWidth: 86,
          sortable: false,
          type: "numericColumn",
          cellStyle: totalBoldStyle,
          valueFormatter: (params) =>
            params.value != null ? formatNumber2(Number(params.value)) : "",
        },
        {
          headerName: "GST",
          field: "gst",
          width: 58,
          minWidth: 50,
          sortable: false,
        },
        {
          headerName: "Amount after GST",
          field: "amountAfterGst",
          width: 132,
          minWidth: 96,
          sortable: false,
          type: "numericColumn",
          cellStyle: totalBoldStyle,
          valueFormatter: (params) =>
            params.value != null ? formatNumber2(Number(params.value)) : "",
        },
      );
    }

    cols.push({
      headerName: "Formula applied",
      field: "formulaApplied",
      width: 240,
      minWidth: 180,
      flex: 1,
      tooltipField: "formulaApplied",
      sortable: false,
      cellClass: "text-xs text-muted-foreground",
    });

    return cols;
  }, [isFixed, isMandays, isMinFixed, isPerPiece, isSlab, onSelectAudit, totalBoldStyle]);

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: false,
      filter: false,
      resizable: true,
    }),
    [],
  );

  const gridHeight = Math.min(560, 56 + rowData.length * 36);

  return (
    <div
      className={cn("w-full rounded-lg border overflow-hidden", gridThemeClass)}
      style={{ height: gridHeight }}
    >
      <AgGridReact<ClientApprovalGridRow>
        rowData={rowData}
        columnDefs={columnDefs}
        defaultColDef={defaultColDef}
        rowHeight={36}
        headerHeight={40}
        tooltipShowDelay={300}
        suppressCellFocus={true}
        enableCellTextSelection={true}
      />
    </div>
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
  const [activeTab, setActiveTab] = useState<"client" | "finance">("client");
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
  const unsupportedCommercialBrands = useMemo(
    () =>
      calc
        ? calc.brands.filter((b) => !isSupportedBillingCommercialType(b.commercialType))
        : [],
    [calc],
  );
  const hasMissingCommercialBrands = missingCommercialBrands.length > 0;
  const hasUnsupportedFinanceBrands = unsupportedCommercialBrands.length > 0;
  const hasUnsupportedCommercialBrands =
    activeTab === "finance" && hasUnsupportedFinanceBrands;
  const hasNoCompletedAudits = Boolean(calc && calc.completedAudits === 0);
  const hasMissingPhysicalQtyAudits = Boolean(
    calc && calc.missingPhysicalQtyAudits > 0,
  );
  const hasZeroAuditorAudits = Boolean(calc && calc.zeroAuditorAudits > 0);
  const billingTotals = useMemo(() => {
    if (!calc || calc.totalBillableAmount == null) return null;
    return calc.brands.reduce(
      (acc, b) => {
        if (!b.audits || b.audits.length === 0) return acc;
        const { totalAmount, grandTotal } = computeBrandTotals(b.audits);
        return {
          totalBase: round2(acc.totalBase + totalAmount),
          totalAfterGst: round2(acc.totalAfterGst + grandTotal),
        };
      },
      { totalBase: 0, totalAfterGst: 0 },
    );
  }, [calc]);
  const isWorksheetDisabled =
    !selectedClientId ||
    isDownloading ||
    calculationQry.isLoading ||
    hasMissingCommercialBrands ||
    hasUnsupportedCommercialBrands ||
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
        type: activeTab,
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
      const filePrefix = activeTab === "client" ? "billing-for-client" : "billing-worksheet";
      let filename = `${filePrefix}-${clientSlug || `client-${selectedClientId}`}-${durationSlug}.xlsx`;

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
        headerName: "Completed audits",
        field: "completedAuditCount",
        minWidth: 145,
        flex: 0.8,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? Number(params.value).toLocaleString("en-IN") : "0",
      },
      {
        headerName: "Pending audits",
        field: "pendingAuditCount",
        minWidth: 135,
        flex: 0.75,
        type: "numericColumn",
        valueFormatter: (params) =>
          params.value != null ? Number(params.value).toLocaleString("en-IN") : "0",
      },
    ],
    [],
  );

  const rows = billingTableQry.data ?? [];

  const worksheetDisabledReason = !selectedClientId
    ? "Select a client filter to enable worksheet download"
    : hasMissingCommercialBrands
      ? "Configure commercial data for all brands of this client to download the worksheet"
      : hasUnsupportedCommercialBrands
        ? "One or more brands use a commercial type not yet supported by the worksheet"
        : hasNoCompletedAudits
          ? "No completed audits found for this client in the selected duration"
          : hasMissingPhysicalQtyAudits
            ? "Physical stock quantity is missing for one or more quantity-based completed audits"
            : hasZeroAuditorAudits
              ? "One or more completed audits have 0 assigned auditors"
              : "Download Excel billing worksheet for selected client";

  return (
    <div className="space-y-4 pb-12">
      <style>{`
        .ag-header-cell.billing-yellow-header {
          background-color: #ffff00 !important;
          color: #000000 !important;
          font-weight: 700 !important;
        }
        .ag-header-cell.billing-yellow-header .ag-header-cell-text {
          color: #000000 !important;
          font-weight: 700 !important;
        }
      `}</style>

      <Breadcrumb>
        <Breadcrumb.PageItem>Client Billing</Breadcrumb.PageItem>
      </Breadcrumb>

      {/* Page Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
            <ReceiptText className="h-6 w-6 text-primary" />
            Client Billing
          </h1>
        </div>
      </div>

      {/* Filters on Left, Download Worksheet Button on Right */}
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
      </div>

      {/* Main Table: All Clients & Brands with Commercial Data, Completed & Pending Audits */}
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

      {/* Tabs + Download Worksheet Button below the first table */}
      <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
        <Tabs
          value={activeTab}
          onValueChange={(v) => setActiveTab(v as "client" | "finance")}
        >
          <TabsList>
            <TabsTrigger value="client" className="cursor-pointer">
              Billing for client
            </TabsTrigger>
            <TabsTrigger value="finance" className="cursor-pointer">
              Billing for finance
            </TabsTrigger>
          </TabsList>
        </Tabs>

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
          <span>Download worksheet</span>
        </Button>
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

          {hasUnsupportedCommercialBrands && !hasMissingCommercialBrands && (
            <div className="rounded-lg border border-amber-300 bg-amber-50/90 dark:border-amber-800 dark:bg-amber-950/40 p-3.5 flex items-start gap-3 text-xs text-amber-950 dark:text-amber-200">
              <AlertTriangle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
              <div className="space-y-1">
                <p className="font-semibold">
                  Worksheet export unavailable for unsupported commercial type(s)
                </p>
                <p className="text-amber-900/90 dark:text-amber-300/90">
                  Only Fixed and Per-Piece commercial types are currently supported for worksheet download. Unsupported brand(s):{" "}
                  <span className="font-semibold">
                    {unsupportedCommercialBrands
                      .map((b) => `${b.brandName} (${b.commercialType || "unconfigured"})`)
                      .join(", ")}
                  </span>
                  .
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
            <div>
              <h2 className="text-lg font-semibold tracking-tight">
                {calc?.clientName || selectedClient?.name || "Client"} —{" "}
                {activeTab === "client" ? "Billing for client" : "Billing for finance"}
              </h2>
            </div>

            {calculationQry.isLoading ? (
              <div className="space-y-3">
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 max-w-2xl">
                  <Skeleton className="h-16 w-full rounded-lg" />
                  <Skeleton className="h-16 w-full rounded-lg" />
                  <Skeleton className="h-16 w-full rounded-lg" />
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
                {/* Compact KPI Cards */}
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5 max-w-2xl">
                  <Card>
                    <CardContent className="px-3 py-2.5">
                      <span className="text-[10px] font-medium uppercase tracking-wider text-muted-foreground block">
                        Total base amt
                      </span>
                      <span className="text-lg font-bold text-foreground mt-0.5 block leading-tight">
                        {billingTotals != null
                          ? formatInr(billingTotals.totalBase)
                          : "Pending Requirements"}
                      </span>
                    </CardContent>
                  </Card>

                  <Card>
                    <CardContent className="px-3 py-2.5">
                      <span className="text-[10px] font-medium uppercase tracking-wider text-muted-foreground block">
                        Amount after GST
                      </span>
                      <span className="text-lg font-bold text-foreground mt-0.5 block leading-tight">
                        {billingTotals != null
                          ? formatInr(billingTotals.totalAfterGst)
                          : "Pending Requirements"}
                      </span>
                    </CardContent>
                  </Card>

                  <Card>
                    <CardContent className="px-3 py-2.5">
                      <span className="text-[10px] font-medium uppercase tracking-wider text-muted-foreground block">
                        Completed Audits
                      </span>
                      <span className="text-lg font-bold text-foreground mt-0.5 block leading-tight">
                        {calc.completedAudits.toLocaleString("en-IN")}
                      </span>
                    </CardContent>
                  </Card>
                </div>

                {/* Brand-by-Brand Billing Grids (always visible) */}
                {calc.brands.length === 0 ? (
                  <Card>
                    <CardContent className="p-8 text-center text-sm text-muted-foreground">
                      No brands are configured for {calc.clientName}. Add a brand and commercial agreement under Clients to calculate billing.
                    </CardContent>
                  </Card>
                ) : (
                  <div className="space-y-6 pt-1">
                    {calc.brands.map((b) => {
                      const supported =
                        activeTab === "client"
                          ? isSupportedClientApprovalType(b.commercialType)
                          : isSupportedBillingCommercialType(b.commercialType);
                      return (
                        <div key={b.brandId} className="space-y-2.5">
                          <div className="flex flex-col sm:flex-row sm:items-baseline justify-between gap-1.5">
                            <div className="flex flex-wrap items-center gap-2">
                              <h3 className="text-base font-semibold tracking-tight">
                                {b.brandName}
                              </h3>
                              <CommercialTypeBadge type={b.commercialType} />
                              <Badge variant="secondary" className="text-[11px]">
                                {b.completedCount.toLocaleString("en-IN")} completed audit
                                {b.completedCount === 1 ? "" : "s"}
                              </Badge>
                            </div>
                            <div className="text-xs text-muted-foreground">
                              <span className="font-medium text-foreground">
                                {b.commercialSummary}
                              </span>
                            </div>
                          </div>

                          {!supported ? (
                            <div className="rounded-lg border border-dashed bg-muted/30 p-4 text-sm text-muted-foreground">
                              This page does not support the{" "}
                              <span className="font-medium text-foreground">
                                {b.commercialType || "unconfigured"}
                              </span>{" "}
                              commercial type yet.
                            </div>
                          ) : b.completedCount > 0 && (b.audits?.length ?? 0) > 0 ? (
                            activeTab === "client" ? (
                              <ClientApprovalBillingGrid
                                brand={b}
                                gridThemeClass={gridThemeClass}
                                onSelectAudit={setSelectedAuditId}
                              />
                            ) : (
                              <BrandBillingGrid
                                calc={calc}
                                brand={b}
                                gridThemeClass={gridThemeClass}
                                onSelectAudit={setSelectedAuditId}
                              />
                            )
                          ) : null}
                        </div>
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
