import { useCallback, useMemo, useState } from "react";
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
  AlertCircle,
  CheckCircle2,
  Clock,
  Download,
  ExternalLink,
  Eye,
  FileClock,
  RefreshCw,
} from "lucide-react";
import { format, parseISO } from "date-fns";
import { exportBillingCsv, fetchAllListRecords } from "@/lib/exportUtils";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";
import { getAuditBrandName, getAuditCityName, getAuditClientName, getAuditLocationCode, getAuditLocationName } from "@/lib/auditLocation";
import { agDateFilterParams } from "@/lib/agGridDateFilter";

import { Breadcrumb } from "@/components/admin";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";

// Register AG Grid Community Modules
ModuleRegistry.registerModules([AllCommunityModule]);

export interface BillingAuditItem {
  id: number;
  stockQty?: number;
  stockVal?: number;
  scheduledDate?: string;
  store?: {
    id?: number;
    name?: string;
    code?: string;
    city?: { id?: number; name?: string };
    brand?: {
      id?: number;
      name?: string;
      client?: {
        id?: number;
        name?: string;
        contactPerson?: string;
        regionalBizMgr?: string;
        rbmNum?: string;
        rbmEmail?: string;
      };
    };
  };
  city?: { id?: number; name?: string };
  vendor?: { id?: number; name?: string };
  completed?: { id?: number; submittedAt?: string; approvedAt?: string };
  cancelled?: any;
  assignedEmps?: Array<{ employee?: { id?: number; name?: string; email?: string; phoneNum?: string } }>;
  assignedAgents?: Array<{ variable?: { id?: number; name?: string; phoneNum?: string } }>;
  assignedVars?: Array<{ variable?: { id?: number; name?: string; phoneNum?: string } }>;
  billing?: {
    id?: number;
    status?: string; // NOT_SUBMITTED, PENDING_APPROVAL, DISPUTED, APPROVED
    disputeStatus?: string; // SENT_TO_AUDITOR, RESPONDED_BY_AUDITOR
    totalAmount?: number;
    travelAmount?: number;
    accommodationAmount?: number;
    otherAmount?: number;
    notes?: string;
    submittedAt?: string;
    approvedAt?: string;
    disputedAt?: string;
    lastInteractionAt?: string;
    itemsCount?: number;
    disputedItemsCount?: number;
    rejectionReason?: string;
    approvedBy?: { id?: number; name?: string };
    reviewDate?: string;
  };
}

const formatCurrency = (val: number | string | null | undefined) => {
  const num = Number(val);
  if (!num || isNaN(num)) return "₹0";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(num);
};

const formatDate = (val: string | null | undefined) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    try {
      return format(new Date(val), "dd MMM yyyy");
    } catch {
      return String(val);
    }
  }
};

interface BillingListProps {
  initialClientId?: string | number;
  hideBreadcrumb?: boolean;
}

export const BillingList = ({ initialClientId, hideBreadcrumb = false }: BillingListProps) => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  // Normalize tab/status param if provided via URL (e.g. deep link)
  const rawTab = searchParams.get("tab") || searchParams.get("status");
  const normalizedTab = useMemo(() => {
    if (!rawTab) return "all";
    const t = rawTab.toLowerCase();
    if (t === "overview") return "pending";
    if (t === "not-received" || t === "notsubmitted" || t === "not_submitted") return "not-received";
    if (t === "disputed" || t === "disputes") return "disputed";
    if (t === "approved" || t === "completed") return "approved";
    return t;
  }, [rawTab]);

  // AG Grid API
  const [gridApi, setGridApi] = useState<GridApi<BillingAuditItem> | null>(null);
  const { gridFilters, syncGridFilters } = useServerGridFilters({ debounceMs: 200 });
  const { sort, syncGridSort } = useServerGridSort({ field: "id", order: "DESC" });

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const dataProvider = useDataProvider();

  const billingFilter = useMemo(() => {
    const f: Record<string, any> = {};
    if (initialClientId) {
      f.clientId = Number(initialClientId);
    }
    if (normalizedTab && normalizedTab !== "all") {
      if (normalizedTab === "pending") f.billingStatus = "PENDING_APPROVAL";
      else if (normalizedTab === "disputed") f.billingStatus = "DISPUTED";
      else if (normalizedTab === "not-received") f.billingStatus = "NOT_SUBMITTED";
      else if (normalizedTab === "approved") f.billingStatus = "APPROVED";
    }
    if (gridFilters) {
      f.gridFilters = gridFilters;
    }
    return Object.keys(f).length > 0 ? f : undefined;
  }, [initialClientId, normalizedTab, gridFilters]);

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    20,
    JSON.stringify({ billingFilter: billingFilter ?? {}, sort })
  );

  // Fetch billing audits
  const { data, total, isPending, isFetching, refetch } = useGetList<BillingAuditItem>("billing", {
    pagination: { page, perPage },
    sort,
    filter: billingFilter,
  });

  const applyBillingFilters = useCallback(
    (items: BillingAuditItem[]) => {
      return items.filter((item) => {
        if (initialClientId && String(item.store?.brand?.client?.id) !== String(initialClientId)) {
          return false;
        }
        if (!normalizedTab || normalizedTab === "all") return true;

        const billingStatus = item.billing?.status?.toUpperCase() || "NOT_SUBMITTED";
        if (normalizedTab === "pending" && billingStatus !== "PENDING_APPROVAL") return false;
        if (normalizedTab === "disputed" && billingStatus !== "DISPUTED") return false;
        if (normalizedTab === "not-received" && billingStatus !== "NOT_SUBMITTED") return false;
        if (normalizedTab === "approved" && billingStatus !== "APPROVED") return false;

        return true;
      });
    },
    [initialClientId, normalizedTab]
  );

  // Filter dataset for AG Grid
  const filteredData = useMemo(() => {
    if (!data) return [];
    return applyBillingFilters(data);
  }, [data, applyBillingFilters]);

  // Grid callbacks
  const onGridReady = useCallback((params: GridReadyEvent<BillingAuditItem>) => {
    setGridApi(params.api);
  }, []);

  const onRowDoubleClicked = useCallback(
    (event: RowDoubleClickedEvent<BillingAuditItem>) => {
      if (event.data?.id) {
        navigate(`/billing/${event.data.id}`);
      }
    },
    [navigate]
  );

  const exportCsv = useCallback(async () => {
    const rowsToExport: BillingAuditItem[] = [];
    if (total != null && (data?.length ?? 0) >= total && gridApi) {
      gridApi.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rowsToExport.push(node.data);
        }
      });
    } else {
      const allItems = await fetchAllListRecords<BillingAuditItem>(dataProvider, "billing", {
        sort,
        filter: billingFilter,
      });
      rowsToExport.push(...applyBillingFilters(allItems));
    }
    exportBillingCsv(rowsToExport);
  }, [gridApi, total, data?.length, dataProvider, billingFilter, sort, applyBillingFilters]);

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: "agTextColumnFilter",
      resizable: true,
      comparator: SERVER_SORT_COMPARATOR,
    }),
    []
  );

  // AG Grid Column Definitions
  const columnDefs = useMemo<ColDef<BillingAuditItem>[]>(
    () => [
      {
        headerName: "Audit #",
        field: "id",
        minWidth: 95,
        width: 100,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        pinned: "left",
        cellRenderer: (params: ICellRendererParams<BillingAuditItem>) => (
          <span className="font-semibold font-mono text-xs">#{params.value}</span>
        ),
      },
      {
        headerName: "Billing Status",
        field: "billing.status",
        minWidth: 165,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const s = params.data?.billing?.status?.toUpperCase();
          if (s === "APPROVED") return "Approved";
          if (s === "DISPUTED") return "Disputed";
          if (s === "PENDING_APPROVAL") return "Pending PM Review";
          return "Not Submitted";
        },
        cellRenderer: (params: ICellRendererParams<BillingAuditItem>) => {
          const billing = params.data?.billing;
          const status = billing?.status?.toUpperCase() || "NOT_SUBMITTED";

          if (status === "APPROVED") {
            return (
              <Badge
                variant="outline"
                className="bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-300 font-medium text-xs gap-1 py-0.5"
              >
                <CheckCircle2 className="size-3 text-emerald-600 dark:text-emerald-400" />
                Approved
              </Badge>
            );
          }

          if (status === "DISPUTED") {
            const isResponded = billing?.disputeStatus === "RESPONDED_BY_AUDITOR";
            return (
              <Badge
                variant="outline"
                className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-300 font-medium text-xs gap-1 py-0.5"
                title={isResponded ? "Auditor has re-submitted bills" : "Waiting for auditor review"}
              >
                <AlertCircle className="size-3 text-rose-600 dark:text-rose-400" />
                {isResponded ? "Disputed (Responded)" : "Disputed"}
              </Badge>
            );
          }

          if (status === "PENDING_APPROVAL") {
            return (
              <Badge
                variant="outline"
                className="bg-blue-50 text-blue-700 border-blue-300 dark:bg-blue-950/40 dark:text-blue-300 font-medium text-xs gap-1 py-0.5"
              >
                <Clock className="size-3 text-blue-600 dark:text-blue-400" />
                Pending Review
              </Badge>
            );
          }

          return (
            <Badge
              variant="outline"
              className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-300 font-medium text-xs gap-1 py-0.5"
            >
              <FileClock className="size-3 text-amber-600 dark:text-amber-400" />
              Not Submitted
            </Badge>
          );
        },
      },
      {
        headerName: "Party",
        field: "store.name",
        minWidth: 200,
        flex: 1.3,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditLocationName(params.data) || "",
        cellRenderer: (params: ICellRendererParams<BillingAuditItem>) => {
          const name = getAuditLocationName(params.data);
          const code = getAuditLocationCode(params.data);
          if (!name) return <span className="text-muted-foreground">—</span>;
          return (
            <div className="flex items-center gap-1.5 truncate h-full">
              <span className="font-semibold text-foreground truncate">{name}</span>
              {code && (
                <span className="text-[11px] text-muted-foreground shrink-0 font-mono">
                  ({code})
                </span>
              )}
            </div>
          );
        },
      },
      {
        headerName: "Client",
        field: "store.brand.client.name",
        minWidth: 150,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditClientName(params.data) || "—",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditBrandName(params.data) || "—",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 120,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditCityName(params.data) || params.data?.city?.name || "—",
      },
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        minWidth: 125,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Completed Date",
        field: "completed.approvedAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueGetter: (params) =>
          params.data?.completed?.approvedAt || params.data?.completed?.submittedAt || null,
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Received Date",
        field: "billing.submittedAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Approval Date",
        field: "billing.approvedAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Assigned Auditor",
        colId: "assignedAuditor",
        minWidth: 170,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const emp = params.data?.assignedEmps?.[0]?.employee;
          const vVar = (params.data?.assignedAgents || params.data?.assignedVars)?.[0]?.variable;
          const vendor = params.data?.vendor;
          if (emp) return `${emp.name} (Internal)`;
          if (vVar) return `${vVar.name} (${vendor?.name || "Vendor Agent"})`;
          if (vendor) return vendor.name;
          return "—";
        },
      },
      {
        headerName: "Amount",
        field: "billing.totalAmount",
        minWidth: 135,
        flex: 0.95,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        cellRenderer: (params: ICellRendererParams<BillingAuditItem>) => {
          const billing = params.data?.billing;
          const status = billing?.status?.toUpperCase();
          const amt = Number(billing?.totalAmount) || 0;
          const itemsCount = billing?.itemsCount ?? 0;

          if (!billing || status === "NOT_SUBMITTED") {
            return <span className="text-xs text-muted-foreground">—</span>;
          }

          let colorClass = "text-foreground";
          if (status === "APPROVED") colorClass = "text-emerald-700 dark:text-emerald-400";
          else if (status === "DISPUTED") colorClass = "text-rose-700 dark:text-rose-400";
          else if (status === "PENDING_APPROVAL") colorClass = "text-blue-700 dark:text-blue-400";

          return (
            <div className="flex flex-col text-xs font-semibold">
              <span className={colorClass}>{formatCurrency(amt)}</span>
              <span className="text-[10px] text-muted-foreground font-normal">
                {itemsCount > 0 ? `${itemsCount} bill${itemsCount !== 1 ? "s" : ""}` : "No bills"}
              </span>
            </div>
          );
        },
      },
      {
        headerName: "Actions",
        minWidth: 165,
        width: 170,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<BillingAuditItem>) => {
          if (!params.data) return null;
          const record = params.data;
          const status = record.billing?.status?.toUpperCase() || "NOT_SUBMITTED";

          if (status === "PENDING_APPROVAL") {
            return (
              <Button
                size="sm"
                className="h-7 text-xs gap-1 shadow-xs"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate(`/billing/${record.id}`);
                }}
              >
                <ExternalLink className="size-3" />
                <span>Review Claim</span>
              </Button>
            );
          }

          if (status === "DISPUTED") {
            return (
              <Button
                size="sm"
                variant="outline"
                className="h-7 text-xs gap-1 text-rose-700 border-rose-300 hover:bg-rose-50 dark:hover:bg-rose-950/40"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate(`/billing/${record.id}`);
                }}
              >
                <AlertCircle className="size-3 text-rose-600" />
                <span>Review Dispute</span>
              </Button>
            );
          }

          return (
            <Button
              size="sm"
              variant="outline"
              className="h-7 text-xs gap-1"
              onClick={(e) => {
                e.stopPropagation();
                navigate(`/billing/${record.id}`);
              }}
            >
              <Eye className="size-3" />
              <span>View Details</span>
            </Button>
          );
        },
      },
    ],
    [navigate]
  );

  return (
    <div className="space-y-4">
      {!hideBreadcrumb && (
        <Breadcrumb>
          <Breadcrumb.Item>
            <Link to="/">Home</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Breadcrumb.PageItem>Billing</Breadcrumb.PageItem>
          </Breadcrumb.Item>
        </Breadcrumb>
      )}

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

          {/* AG Grid Table */}
          <div>
            <div className={`w-full h-[620px] rounded-t-md border shadow-xs ${gridThemeClass}`}>
              <AgGridReact<BillingAuditItem>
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
                onFilterChanged={(e) => syncGridFilters(e.api)}
                onSortChanged={(e) => syncGridSort(e.api)}
                onRowDoubleClicked={onRowDoubleClicked}
              />
            </div>
            <ServerPaginationBar
              page={page}
              perPage={perPage}
              total={total}
              itemCount={filteredData.length}
              pageSizeOptions={[10, 20, 50, 100]}
              onPageChange={setPage}
              onPerPageChange={handlePerPageChange}
              isLoading={isPending || isFetching}
              itemLabel="billing item(s)"
            />
          </div>

          <div className="flex items-center justify-between text-xs text-muted-foreground pt-1 pb-4">
            <span>
              Tip: Double-click any row to view full billing details and audit receipts.
            </span>
          </div>
    </div>
  );
};
