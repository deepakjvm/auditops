import * as React from "react";
import { useMemo } from "react";
import {
  AutocompleteInput,
  List,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Clock, Eye, RotateCcw, XCircle } from "lucide-react";
import { format, parseISO } from "date-fns";
import { useListContext } from "ra-core";
import { useSearchParams } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { AuditorInReviewAggregates } from "./AuditorInReviewAggregates";
import { DateRangeInput } from "@/components/admin";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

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

const formatDateDisplay = (val: string | undefined | null) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

interface AuditorInReviewGridProps {
  onSelectAudit: (id: number | string) => void;
  onResubmitAudit: (audit: any) => void;
}

const AuditorInReviewGrid = ({
  onSelectAudit,
  onResubmitAudit,
}: AuditorInReviewGridProps) => {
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
        headerName: "Code",
        field: "store.code",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.code || "-",
      },
      {
        headerName: "Client",
        field: "store.brand.client.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.brand?.client?.name || "-",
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
        headerName: "City",
        field: "store.city.name",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.city?.name || "-",
      },
      {
        headerName: "Audit date",
        field: "scheduledDate",
        minWidth: 120,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDateDisplay(params.value),
      },
      {
        headerName: "Submitted date",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueGetter: (params) =>
          params.data?.completed?.date || params.data?.completed?.submittedAt || null,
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
        minWidth: 110,
        width: 120,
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
    [onResubmitAudit, onSelectAudit]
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

export const AuditorInReviewOverview = () => {
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [resubmitAudit, setResubmitAudit] = React.useState<any | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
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
        resource="auditor/in-review"
        disableBreadcrumb
        perPage={50000}
        sort={{ field: "scheduledDate", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        filterDefaultValues={filterDefaultValues}
        title="In-review audits"
      >
        <AuditorInReviewAggregates />
        <AuditorInReviewGrid
          onSelectAudit={setSelectedAuditId}
          onResubmitAudit={setResubmitAudit}
        />
      </List>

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
    </>
  );
};
