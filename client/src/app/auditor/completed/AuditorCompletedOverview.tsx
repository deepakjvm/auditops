import * as React from "react";
import { useEffect, useMemo, useState } from "react";
import { useGetList } from "ra-core";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Activity, CheckCircle2, Eye, FileText, Mail } from "lucide-react";
import { format, parseISO } from "date-fns";
import { useSearchParams } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { AuditorFilterBar, parseFilterParam } from "../AuditorFilterBar";
import { AuditorCompletedAggregates } from "./AuditorCompletedAggregates";
import { agDateFilterParams } from "@/lib/agGridDateFilter";
import {
  getAuditBrandName,
  getAuditCityName,
  getAuditClientName,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditFieldActivitySheet } from "../../audits/AuditFieldActivitySheet";

ModuleRegistry.registerModules([AllCommunityModule]);

const formatCurrency = (val: number | null | undefined) => {
  if (val === null || val === undefined) return "—";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};

const formatDateDisplay = (val: string | undefined | null) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

interface AuditorCompletedGridProps {
  data: any[];
  isPending: boolean;
  onSelectAudit: (id: number | string) => void;
  onOpenFieldActivity: (id: number | string) => void;
}

const AuditorCompletedGrid = ({
  data,
  isPending,
  onSelectAudit,
  onOpenFieldActivity,
}: AuditorCompletedGridProps) => {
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
        headerName: "Status",
        field: "status",
        minWidth: 120,
        width: 130,
        filter: "agTextColumnFilter",
        cellRenderer: () => (
          <Badge
            variant="outline"
            className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium"
          >
            <CheckCircle2 className="size-3 mr-1 inline" />
            Completed
          </Badge>
        ),
      },
      {
        headerName: "Completed date",
        field: "completed.approvedAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueGetter: (params) =>
          params.data?.completed?.approvedAt || params.data?.completed?.submittedAt || null,
        valueFormatter: (params) => formatDateDisplay(params.value),
      },
      {
        headerName: "Store",
        field: "store.name",
        minWidth: 160,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditLocationName(params.data) || "-",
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
        valueGetter: (params) => getAuditLocationCode(params.data) || "-",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditCityName(params.data) || "-",
      },
      {
        headerName: "Client",
        field: "store.brand.client.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditClientName(params.data) || "-",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 120,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditBrandName(params.data) || "-",
      },
      {
        headerName: "Auditor Remarks",
        field: "completed.notes",
        minWidth: 160,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.completed?.notes || "",
        cellRenderer: (params: ICellRendererParams) => {
          const notes = params.value;
          if (!notes) return <span className="text-xs text-muted-foreground italic">None</span>;
          return (
            <span
              className="text-xs text-muted-foreground truncate flex items-center h-full"
              title={notes}
            >
              <FileText className="size-3 inline mr-1 text-muted-foreground shrink-0" />
              <span className="truncate">{notes}</span>
            </span>
          );
        },
      },
      {
        headerName: "Billing",
        field: "billing.totalAmount",
        minWidth: 140,
        flex: 1.0,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams) => {
          const billing = params.data?.billing;
          if (!billing) {
            return <span className="text-xs text-muted-foreground">—</span>;
          }
          return (
            <Badge
              variant="outline"
              className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium text-xs whitespace-nowrap"
            >
              <CheckCircle2 className="size-3 mr-1 inline" />
              {billing.totalAmount === 0
                ? "No Claim (₹0)"
                : `Approved (${formatCurrency(billing.totalAmount)})`}
            </Badge>
          );
        },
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
        minWidth: 95,
        width: 100,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams) => {
          const record = params.data;
          if (!record) return null;
          return (
            <div
              className="flex items-center justify-center gap-1.5 h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                size="sm"
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer text-black hover:text-black dark:text-foreground dark:hover:text-foreground"
                onClick={() => onOpenFieldActivity(record.id)}
                title="Field activity"
                aria-label="Field activity"
              >
                <Activity className="size-3.5" />
              </Button>
              <Button
                size="sm"
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
                onClick={() => onSelectAudit(record.id)}
                title="View audit details"
                aria-label="View audit details"
              >
                <Eye className="size-3.5" />
              </Button>
            </div>
          );
        },
      },
    ],
    [onSelectAudit, onOpenFieldActivity]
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

export const AuditorCompletedOverview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [fieldActivityAuditId, setFieldActivityAuditId] = React.useState<number | string | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const [filterValues, setFilterValues] = useState<Record<string, any>>(() =>
    parseFilterParam(filterParam)
  );

  useEffect(() => {
    setFilterValues(parseFilterParam(filterParam));
  }, [filterParam]);

  const { data = [], isPending } = useGetList<any>("auditor/completed", {
    pagination: { page: 1, perPage: 500 },
    sort: { field: "scheduledDate", order: "DESC" },
    filter: filterValues,
  });

  return (
    <>
      <div className="space-y-4">
        <h2 className="text-2xl font-bold tracking-tight my-2">Completed audits</h2>
        <AuditorFilterBar
          filterValues={filterValues}
          onChange={setFilterValues}
          showClientFilter
          searchPlaceholder="Search store, code, client, city..."
        />
        <AuditorCompletedAggregates filterValues={filterValues} />
        <AuditorCompletedGrid
          data={data}
          isPending={isPending}
          onSelectAudit={setSelectedAuditId}
          onOpenFieldActivity={setFieldActivityAuditId}
        />
      </div>

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
        canReschedule={false}
      />

      <AuditFieldActivitySheet
        auditId={fieldActivityAuditId}
        open={!!fieldActivityAuditId}
        onClose={() => setFieldActivityAuditId(null)}
      />
    </>
  );
};
