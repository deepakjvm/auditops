import { useMemo } from "react";
import { useGetList } from "ra-core";
import { useTheme } from "@/components/admin/use-theme";
import { agDateFilterParams } from "@/lib/agGridDateFilter";
import { Button } from "@/components/ui/button";
import { Eye } from "lucide-react";
import { format, parseISO } from "date-fns";
import { useNavigate } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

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
  if (!val) return "";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

const joinUnique = (values: Array<string | null | undefined>) => {
  const unique = Array.from(
    new Set(
      values
        .map((v) => (v == null ? "" : String(v).trim()))
        .filter((v) => v.length > 0)
    )
  );
  return unique.length > 0 ? unique.join(", ") : "—";
};

const formatAuditDates = (record: any) => {
  const audits: any[] = Array.isArray(record?.audits) ? record.audits : [];
  const sortedDates = Array.from(
    new Set(
      audits
        .map((a) => a?.scheduledDate)
        .filter((d): d is string => Boolean(d))
    )
  ).sort();
  if (sortedDates.length === 0) return "—";
  return sortedDates.map((d) => formatDateDisplay(d)).join(", ");
};

const AuditorCompletedBillingGrid = ({
  data,
  isPending,
}: {
  data: any[];
  isPending: boolean;
}) => {
  const navigate = useNavigate();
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
        headerName: "Billing ID",
        field: "id",
        minWidth: 105,
        width: 110,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        pinned: "left",
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-mono text-xs">{params.value}</span>
        ),
      },
      {
        headerName: "Audit dates",
        minWidth: 160,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => formatAuditDates(params.data),
      },
      {
        headerName: "Cities",
        minWidth: 140,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const audits: any[] = Array.isArray(params.data?.audits)
            ? params.data.audits
            : [];
          if (audits.length === 0) return params.data?.cityName || "—";
          return joinUnique(audits.map((a) => a?.cityName));
        },
      },
      {
        headerName: "Clients",
        minWidth: 150,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const audits: any[] = Array.isArray(params.data?.audits)
            ? params.data.audits
            : [];
          if (audits.length === 0) return params.data?.clientName || "—";
          return joinUnique(audits.map((a) => a?.clientName));
        },
      },
      {
        headerName: "Brands",
        minWidth: 150,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const audits: any[] = Array.isArray(params.data?.audits)
            ? params.data.audits
            : [];
          if (audits.length === 0) return params.data?.brandName || "—";
          return joinUnique(audits.map((a) => a?.brandName));
        },
      },
      {
        headerName: "Claim",
        field: "totalAmount",
        minWidth: 120,
        flex: 0.85,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) => formatCurrency(params.value),
      },
      {
        headerName: "PMs",
        minWidth: 160,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const audits: any[] = Array.isArray(params.data?.audits)
            ? params.data.audits
            : [];
          const approvals: any[] = Array.isArray(params.data?.pmApprovals)
            ? params.data.pmApprovals
            : [];
          const names =
            audits.length > 0
              ? audits.map((a) => a?.projectManagerName)
              : approvals.map((ap) => ap?.projectManagerName);
          if (names.length === 0) return params.data?.projectManagerName || "—";
          return joinUnique(names);
        },
      },
      {
        headerName: "Approved",
        field: "approvedAt",
        minWidth: 130,
        flex: 0.9,
        sort: "desc",
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueGetter: (params) => params.data?.approvedAt || null,
        valueFormatter: (params) => formatDateDisplay(params.value) || "—",
        comparator: (valueA, valueB) => {
          if (!valueA && !valueB) return 0;
          if (!valueA) return -1;
          if (!valueB) return 1;
          return new Date(valueA).getTime() - new Date(valueB).getTime();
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
                onClick={() =>
                  navigate(`/auditor/completed-billing/requests/${record.id}`)
                }
                title="View billing"
                aria-label="View billing"
              >
                <Eye className="size-3.5" />
              </Button>
            </div>
          );
        },
      },
    ],
    [navigate]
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
        getRowId={(params) => String(params.data.id)}
        suppressCellFocus={true}
        pagination={true}
        paginationPageSize={25}
        paginationPageSizeSelector={[10, 25, 50, 100]}
        enableCellTextSelection={true}
        animateRows={true}
        loading={isPending}
        onRowDoubleClicked={(e) => {
          if (e.data?.id) {
            navigate(`/auditor/completed-billing/requests/${e.data.id}`);
          }
        }}
      />
    </div>
  );
};

export const AuditorCompletedBillingOverview = () => {
  const { data = [], isPending } = useGetList<any>("auditor/completed-billing", {
    pagination: { page: 1, perPage: 500 },
  });

  return (
    <div className="space-y-4">
      <h2 className="text-2xl font-bold tracking-tight my-2">Completed billing</h2>
      <AuditorCompletedBillingGrid data={data} isPending={isPending} />
    </div>
  );
};
