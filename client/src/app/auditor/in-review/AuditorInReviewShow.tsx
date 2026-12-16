import * as React from "react";
import { useMemo, useState } from "react";
import { RecordField, Show } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Activity, Clock, Eye, RotateCcw, XCircle } from "lucide-react";
import { format, parseISO } from "date-fns";
import { useGetList } from "ra-core";
import { useParams } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { AuditorFilterBar } from "../AuditorFilterBar";
import { ClientAuditBreadcrumb } from "../../audits/ClientAuditBreadcrumb";
import { agDateFilterParams } from "@/lib/agGridDateFilter";
import {
  getAuditBrandName,
  getAuditCityName,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditFieldActivitySheet } from "../../audits/AuditFieldActivitySheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

ModuleRegistry.registerModules([AllCommunityModule]);

const formatDateDisplay = (val: string | undefined | null) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

interface AuditorInReviewClientGridProps {
  data: any[];
  isPending: boolean;
  onSelectAudit: (id: number | string) => void;
  onOpenFieldActivity: (id: number | string) => void;
  onResubmitAudit: (audit: any) => void;
}

const AuditorInReviewClientGrid = ({
  data,
  isPending,
  onSelectAudit,
  onOpenFieldActivity,
  onResubmitAudit,
}: AuditorInReviewClientGridProps) => {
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
        headerName: "Party name",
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
        headerName: "Party code",
        field: "store.code",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditLocationCode(params.data) || "-",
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
        headerName: "City",
        field: "store.city.name",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditCityName(params.data) || "-",
      },
      {
        headerName: "Audit date",
        field: "scheduledDate",
        minWidth: 120,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueFormatter: (params) => formatDateDisplay(params.value),
      },
      {
        headerName: "Submitted date",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueGetter: (params) => params.data?.completed?.submittedAt || null,
        valueFormatter: (params) => formatDateDisplay(params.value),
      },
      {
        headerName: "Status",
        minWidth: 140,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) =>
          params.data?.completed?.status === "REJECTED" ? "Rejected" : "Awaiting Approval",
        cellRenderer: (params: ICellRendererParams) => {
          if (params.data?.completed?.status === "REJECTED") {
            return (
              <Badge
                variant="outline"
                className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1.5 font-medium"
              >
                <XCircle className="h-3.5 w-3.5" />
                Rejected
              </Badge>
            );
          }
          return (
            <Badge
              variant="outline"
              className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 gap-1.5 font-medium"
            >
              <Clock className="h-3.5 w-3.5" />
              Awaiting Approval
            </Badge>
          );
        },
      },
      {
        headerName: "Actions",
        minWidth: 140,
        width: 150,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams) => {
          const record = params.data;
          if (!record) return null;
          const isRejected = record.completed?.status === "REJECTED";
          return (
            <div
              className="flex items-center gap-1.5 h-full"
              onClick={(e) => e.stopPropagation()}
            >
              {isRejected && (
                <Button
                  size="sm"
                  variant="outline"
                  className="h-7 px-2 text-xs text-rose-700 border-rose-300 hover:bg-rose-50 cursor-pointer gap-1"
                  onClick={() => onResubmitAudit(record)}
                  title="Fix and resubmit report"
                >
                  <RotateCcw className="size-3" />
                  <span>Fix</span>
                </Button>
              )}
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
    [onResubmitAudit, onSelectAudit, onOpenFieldActivity]
  );

  return (
    <div
      className={`w-full rounded-lg border border-border shadow-2xs overflow-hidden mb-4 ${gridThemeClass}`}
      style={{ height: "550px" }}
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

export const AuditorInReviewShow = () => {
  const { clientId } = useParams<{ clientId: string }>();
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [fieldActivityAuditId, setFieldActivityAuditId] = React.useState<number | string | null>(null);
  const [resubmitAudit, setResubmitAudit] = React.useState<any | null>(null);
  const [filterValues, setFilterValues] = useState<Record<string, any>>({});

  const { data = [], isPending } = useGetList<any>(
    `auditor/in-review/forClient/${clientId}`,
    {
      pagination: { page: 1, perPage: 500 },
      sort: { field: "scheduledDate", order: "DESC" },
      filter: filterValues,
    }
  );

  return (
    <div className="space-y-4">
      <ClientAuditBreadcrumb
        clientId={clientId}
        parentTitle="In-review audits"
        parentPath="/auditor/in-review"
      />

      <Show id={clientId} resource="clients" actions={false} disableAuthentication>
        <div className="bg-card p-4 rounded-lg border shadow-xs space-y-2">
          <RecordField source="name" label="Client" className="font-semibold text-lg" />
          <div className="flex gap-6 text-sm text-muted-foreground">
            <RecordField label="Regional business manager" source="regionalBizMgr" />
            <RecordField source="rbmNum" label="RBM phone no." />
          </div>
        </div>
      </Show>

      <div className="space-y-4">
        <h2 className="text-2xl font-bold tracking-tight my-2">
          In-review audits for client
        </h2>
        <AuditorFilterBar filterValues={filterValues} onChange={setFilterValues} />
        <AuditorInReviewClientGrid
          data={data}
          isPending={isPending}
          onSelectAudit={setSelectedAuditId}
          onOpenFieldActivity={setFieldActivityAuditId}
          onResubmitAudit={setResubmitAudit}
        />
      </div>

      <AuditExecutionModal
        audit={resubmitAudit}
        isOpen={!!resubmitAudit}
        onClose={() => setResubmitAudit(null)}
        onCompleted={() => {
          setResubmitAudit(null);
          window.location.reload();
        }}
      />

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
    </div>
  );
};
