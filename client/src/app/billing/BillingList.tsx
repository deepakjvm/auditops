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
  AlertCircle,
  CheckCircle2,
  Clock,
  Download,
  ExternalLink,
  Eye,
  FileClock,
  FileText,
  IndianRupee,
  RefreshCw,
  Search,
  ShieldAlert,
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
import { apiUrl, httpClient } from "../dataProvider";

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
  completed?: { id?: number; date?: string };
  cancelled?: any;
  assignedEmps?: Array<{ employee?: { id?: number; name?: string; email?: string; phoneNum?: string } }>;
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

export interface ClientBillingBreakdown {
  clientId?: number;
  clientName: string;
  rbm?: string;
  rbmNum?: string;
  total: number;
  pendingApproval: number;
  disputed: number;
  notSubmitted: number;
  approved: number;
  totalClaimAmount: number;
  totalApprovedAmount: number;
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
  const [searchParams, setSearchParams] = useSearchParams();

  // Normalize tab param
  const rawTab = searchParams.get("tab") || searchParams.get("status") || "all";
  const normalizedTab = useMemo(() => {
    const t = rawTab.toLowerCase();
    if (t === "overview") return "pending";
    if (t === "not-received" || t === "notsubmitted" || t === "not_submitted") return "not-received";
    if (t === "disputed" || t === "disputes") return "disputed";
    if (t === "approved" || t === "completed") return "approved";
    if (t === "clients" || t === "by-client") return "clients";
    return "all";
  }, [rawTab]);

  const [activeTab, setActiveTab] = useState<string>(normalizedTab);

  useEffect(() => {
    setActiveTab(normalizedTab);
  }, [normalizedTab]);

  const handleTabChange = (val: string) => {
    setActiveTab(val);
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        if (val === "all") {
          next.delete("tab");
          next.delete("status");
        } else {
          next.set("tab", val);
          next.delete("status");
        }
        return next;
      },
      { replace: true }
    );
  };

  // Filter toolbar states
  const [quickFilterText, setQuickFilterText] = useState("");
  const [clientFilter, setClientFilter] = useState<string>("ALL");
  const [cityFilter, setCityFilter] = useState<string>("ALL");
  const [brandFilter, setBrandFilter] = useState<string>("ALL");
  const [disputePhaseFilter, setDisputePhaseFilter] = useState<"ALL" | "SENT_TO_AUDITOR" | "RESPONDED_BY_AUDITOR">("ALL");

  // AG Grid API
  const [gridApi, setGridApi] = useState<GridApi<BillingAuditItem> | null>(null);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  // Fetch billing audits
  const { data, isPending, refetch } = useGetList<BillingAuditItem>("billing", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "id", order: "DESC" },
  });

  // Fetch server aggregates for comprehensive metrics
  const { data: serverAggregates } = useQuery({
    queryKey: ["pm", "billing", "aggregates"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/audits/billing/aggregates`);
      return json as {
        clientsCount: number;
        auditsCount: number;
        pendingApprovalCount: number;
        disputedCount: number;
        disputedSentCount?: number;
        disputedRespondedCount?: number;
        notSubmittedCount: number;
        approvedCount?: number;
        totalClaimAmount: number;
        totalApprovedAmount?: number;
      };
    },
    staleTime: 10000,
  });

  // Setup initial client filter if prop provided
  useEffect(() => {
    if (initialClientId && data && data.length > 0) {
      const match = data.find((a) => String(a.store?.brand?.client?.id) === String(initialClientId));
      if (match?.store?.brand?.client?.name) {
        setClientFilter(match.store.brand.client.name);
      }
    }
  }, [initialClientId, data]);

  // Dropdown options
  const clientOptions = useMemo(() => {
    if (!data) return [];
    const set = new Set<string>();
    data.forEach((a) => {
      const c = a.store?.brand?.client?.name;
      if (c) set.add(c);
    });
    return Array.from(set).sort();
  }, [data]);

  const cityOptions = useMemo(() => {
    if (!data) return [];
    const set = new Set<string>();
    data.forEach((a) => {
      const c = a.store?.city?.name || a.city?.name;
      if (c) set.add(c);
    });
    return Array.from(set).sort();
  }, [data]);

  const brandOptions = useMemo(() => {
    if (!data) return [];
    const set = new Set<string>();
    data.forEach((a) => {
      const b = a.store?.brand?.name;
      if (b) set.add(b);
    });
    return Array.from(set).sort();
  }, [data]);

  // Calculated counts & totals from current data
  const counts = useMemo(() => {
    if (!data) {
      return {
        all: serverAggregates?.auditsCount || 0,
        pending: serverAggregates?.pendingApprovalCount || 0,
        disputed: serverAggregates?.disputedCount || 0,
        notSubmitted: serverAggregates?.notSubmittedCount || 0,
        approved: serverAggregates?.approvedCount || 0,
        totalClaimAmount: serverAggregates?.totalClaimAmount || 0,
        totalApprovedAmount: serverAggregates?.totalApprovedAmount || 0,
      };
    }

    let pending = 0;
    let disputed = 0;
    let notSubmitted = 0;
    let approved = 0;
    let totalClaimAmount = 0;
    let totalApprovedAmount = 0;

    data.forEach((item) => {
      const status = item.billing?.status?.toUpperCase() || "NOT_SUBMITTED";
      const amt = Number(item.billing?.totalAmount) || 0;

      if (status === "APPROVED") {
        approved++;
        totalApprovedAmount += amt;
      } else if (status === "PENDING_APPROVAL") {
        pending++;
        totalClaimAmount += amt;
      } else if (status === "DISPUTED") {
        disputed++;
        totalClaimAmount += amt;
      } else {
        notSubmitted++;
      }
    });

    return {
      all: data.length,
      pending,
      disputed,
      notSubmitted,
      approved,
      totalClaimAmount: totalClaimAmount || serverAggregates?.totalClaimAmount || 0,
      totalApprovedAmount: totalApprovedAmount || serverAggregates?.totalApprovedAmount || 0,
    };
  }, [data, serverAggregates]);

  // Filter dataset for AG Grid
  const filteredData = useMemo(() => {
    if (!data) return [];

    return data.filter((item) => {
      const billingStatus = item.billing?.status?.toUpperCase() || "NOT_SUBMITTED";

      // Tab filter
      if (activeTab === "pending" && billingStatus !== "PENDING_APPROVAL") return false;
      if (activeTab === "disputed") {
        if (billingStatus !== "DISPUTED") return false;
        if (disputePhaseFilter === "SENT_TO_AUDITOR") {
          const ds = item.billing?.disputeStatus?.toUpperCase();
          if (ds && ds !== "SENT_TO_AUDITOR") return false;
        }
        if (disputePhaseFilter === "RESPONDED_BY_AUDITOR") {
          const ds = item.billing?.disputeStatus?.toUpperCase();
          if (ds !== "RESPONDED_BY_AUDITOR") return false;
        }
      }
      if (activeTab === "not-received" && billingStatus !== "NOT_SUBMITTED") return false;
      if (activeTab === "approved" && billingStatus !== "APPROVED") return false;

      // Dropdown filters
      if (clientFilter !== "ALL" && item.store?.brand?.client?.name !== clientFilter) {
        return false;
      }
      if (cityFilter !== "ALL") {
        const c = item.store?.city?.name || item.city?.name;
        if (c !== cityFilter) return false;
      }
      if (brandFilter !== "ALL" && item.store?.brand?.name !== brandFilter) {
        return false;
      }

      return true;
    });
  }, [data, activeTab, disputePhaseFilter, clientFilter, cityFilter, brandFilter]);

  // Clients breakdown for "Group by Client" tab
  const clientBreakdown = useMemo<ClientBillingBreakdown[]>(() => {
    if (!data) return [];

    const map = new Map<string, ClientBillingBreakdown>();

    data.forEach((item) => {
      const client = item.store?.brand?.client;
      const clientName = client?.name || "Unknown Client";
      const clientId = client?.id;

      if (!map.has(clientName)) {
        map.set(clientName, {
          clientId,
          clientName,
          rbm: client?.regionalBizMgr,
          rbmNum: client?.rbmNum,
          total: 0,
          pendingApproval: 0,
          disputed: 0,
          notSubmitted: 0,
          approved: 0,
          totalClaimAmount: 0,
          totalApprovedAmount: 0,
        });
      }

      const entry = map.get(clientName)!;
      entry.total++;

      const status = item.billing?.status?.toUpperCase() || "NOT_SUBMITTED";
      const amt = Number(item.billing?.totalAmount) || 0;

      if (status === "APPROVED") {
        entry.approved++;
        entry.totalApprovedAmount += amt;
      } else if (status === "PENDING_APPROVAL") {
        entry.pendingApproval++;
        entry.totalClaimAmount += amt;
      } else if (status === "DISPUTED") {
        entry.disputed++;
        entry.totalClaimAmount += amt;
      } else {
        entry.notSubmitted++;
      }
    });

    return Array.from(map.values()).sort((a, b) => b.total - a.total);
  }, [data]);

  // Grid callbacks
  const onGridReady = useCallback((params: GridReadyEvent<BillingAuditItem>) => {
    setGridApi(params.api);
  }, []);

  const onQuickFilterChanged = useCallback(
    (e: React.ChangeEvent<HTMLInputElement>) => {
      const val = e.target.value;
      setQuickFilterText(val);
      gridApi?.setGridOption("quickFilterText", val);
    },
    [gridApi]
  );

  const onRowDoubleClicked = useCallback(
    (event: RowDoubleClickedEvent<BillingAuditItem>) => {
      if (event.data?.id) {
        navigate(`/billing/${event.data.id}`);
      }
    },
    [navigate]
  );

  const exportCsv = useCallback(() => {
    if (gridApi) {
      gridApi.exportDataAsCsv({
        fileName: `billing-audits-${format(new Date(), "yyyy-MM-dd")}.csv`,
      });
    }
  }, [gridApi]);

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  // AG Grid Column Definitions
  const columnDefs = useMemo<ColDef<BillingAuditItem>[]>(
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
        headerName: "Audit #",
        field: "id",
        minWidth: 90,
        width: 90,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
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
        headerName: "Store / Party",
        field: "store.name",
        minWidth: 200,
        flex: 1.3,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<BillingAuditItem>) => {
          const store = params.data?.store;
          if (!store) return <span className="text-muted-foreground">—</span>;
          return (
            <div className="flex items-center gap-1.5 truncate h-full">
              <span className="font-semibold text-foreground truncate">{store.name}</span>
              {store.code && (
                <span className="text-[11px] text-muted-foreground shrink-0 font-mono">
                  ({store.code})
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
        valueGetter: (params) => params.data?.store?.brand?.client?.name || "—",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.brand?.name || "—",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 120,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.city?.name || params.data?.city?.name || "—",
      },
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        minWidth: 125,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Completed Date",
        field: "completed.date",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Received Date",
        field: "billing.submittedAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Approval Date",
        field: "billing.approvedAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDate(params.value),
      },
      {
        headerName: "Assigned Auditor",
        minWidth: 170,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const emp = params.data?.assignedEmps?.[0]?.employee;
          const vVar = params.data?.assignedVars?.[0]?.variable;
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
        minWidth: 145,
        width: 145,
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

      {/* Top Metric Cards */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2.5">
        <div
          onClick={() => handleTabChange("all")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "all"
              ? "border-primary bg-primary/5 shadow-xs"
              : "border-border hover:border-primary/40 bg-card"
          }`}
        >
          <div className="text-xs text-muted-foreground font-medium flex items-center gap-1">
            <FileText className="size-3.5 text-muted-foreground" />
            All Billing
          </div>
          <div className="text-xl font-bold mt-1 text-foreground">{counts.all}</div>
        </div>

        <div
          onClick={() => handleTabChange("pending")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "pending"
              ? "border-blue-500 bg-blue-50/50 dark:bg-blue-950/20 shadow-xs"
              : "border-border hover:border-blue-400 bg-card"
          }`}
        >
          <div className="text-xs text-blue-600 dark:text-blue-400 font-medium flex items-center gap-1">
            <Clock className="size-3.5 text-blue-600 dark:text-blue-400" />
            Pending Review
          </div>
          <div className="text-xl font-bold mt-1 text-blue-700 dark:text-blue-300">
            {counts.pending}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("disputed")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "disputed"
              ? "border-rose-500 bg-rose-50/50 dark:bg-rose-950/20 shadow-xs"
              : "border-border hover:border-rose-400 bg-card"
          }`}
        >
          <div className="text-xs text-rose-600 dark:text-rose-400 font-medium flex items-center gap-1">
            <AlertCircle className="size-3.5 text-rose-600 dark:text-rose-400" />
            Disputed Claims
          </div>
          <div className="text-xl font-bold mt-1 text-rose-700 dark:text-rose-300">
            {counts.disputed}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("not-received")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "not-received"
              ? "border-amber-500 bg-amber-50/50 dark:bg-amber-950/20 shadow-xs"
              : "border-border hover:border-amber-400 bg-card"
          }`}
        >
          <div className="text-xs text-amber-600 dark:text-amber-400 font-medium flex items-center gap-1">
            <FileClock className="size-3.5 text-amber-600 dark:text-amber-400" />
            Not Received
          </div>
          <div className="text-xl font-bold mt-1 text-amber-700 dark:text-amber-300">
            {counts.notSubmitted}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("approved")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "approved"
              ? "border-emerald-500 bg-emerald-50/50 dark:bg-emerald-950/20 shadow-xs"
              : "border-border hover:border-emerald-400 bg-card"
          }`}
        >
          <div className="text-xs text-emerald-600 dark:text-emerald-400 font-medium flex items-center gap-1">
            <CheckCircle2 className="size-3.5 text-emerald-600 dark:text-emerald-400" />
            Approved
          </div>
          <div className="text-xl font-bold mt-1 text-emerald-700 dark:text-emerald-300">
            {counts.approved}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("approved")}
          className="p-3 rounded-lg border border-border hover:border-violet-400 bg-card cursor-pointer transition-all"
        >
          <div className="text-xs text-violet-600 dark:text-violet-400 font-medium flex items-center gap-1">
            <IndianRupee className="size-3.5 text-violet-600 dark:text-violet-400" />
            Approved Total
          </div>
          <div className="text-base font-bold mt-1 text-violet-700 dark:text-violet-300 truncate">
            {formatCurrency(counts.totalApprovedAmount)}
          </div>
        </div>
      </div>

      {/* Tabs navigation */}
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList className="flex flex-wrap h-auto gap-1">
          <TabsTrigger value="all">All ({counts.all})</TabsTrigger>
          <TabsTrigger value="pending">Pending PM Review ({counts.pending})</TabsTrigger>
          <TabsTrigger value="disputed" className="gap-1.5 font-medium">
            <span>Disputed</span>
            {counts.disputed > 0 && (
              <Badge
                variant="destructive"
                className="px-1.5 py-0 text-[10px] font-bold rounded-full h-4 min-w-4 flex items-center justify-center bg-rose-600 text-white border-none"
              >
                {counts.disputed}
              </Badge>
            )}
          </TabsTrigger>
          <TabsTrigger value="not-received">Not Received ({counts.notSubmitted})</TabsTrigger>
          <TabsTrigger value="approved">Approved ({counts.approved})</TabsTrigger>
          <TabsTrigger value="clients">Group by Client</TabsTrigger>
        </TabsList>
      </Tabs>

      {/* When "Group by Client" tab is selected, show Client Breakdown */}
      {activeTab === "clients" ? (
        <div className="rounded-md border bg-card p-4 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-base font-semibold">Billing Breakdown by Client</h3>
              <p className="text-xs text-muted-foreground mt-0.5">
                Overview of billing reimbursement items and statuses across clients
              </p>
            </div>
            <Button
              variant="outline"
              size="sm"
              onClick={() => handleTabChange("all")}
              className="text-xs"
            >
              Back to All Billing
            </Button>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-muted/50 border-b text-xs text-muted-foreground font-semibold">
                <tr>
                  <th className="py-2.5 px-3">Client</th>
                  <th className="py-2.5 px-3 text-right">Total Audits</th>
                  <th className="py-2.5 px-3 text-right text-blue-600">Pending Review</th>
                  <th className="py-2.5 px-3 text-right text-rose-600">Disputed</th>
                  <th className="py-2.5 px-3 text-right text-amber-600">Not Received</th>
                  <th className="py-2.5 px-3 text-right text-emerald-600">Approved</th>
                  <th className="py-2.5 px-3 text-right">Active Claims</th>
                  <th className="py-2.5 px-3 text-right">Approved Amount</th>
                  <th className="py-2.5 px-3 text-center">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {clientBreakdown.map((row) => (
                  <tr key={row.clientName} className="hover:bg-muted/30 transition-colors">
                    <td className="py-2.5 px-3">
                      <div className="font-semibold text-foreground">{row.clientName}</div>
                      {row.rbm && (
                        <div className="text-[11px] text-muted-foreground">
                          RBM: {row.rbm} {row.rbmNum ? `(${row.rbmNum})` : ""}
                        </div>
                      )}
                    </td>
                    <td className="py-2.5 px-3 text-right font-bold">{row.total}</td>
                    <td className="py-2.5 px-3 text-right font-medium text-blue-700 dark:text-blue-300">
                      {row.pendingApproval}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-rose-700 dark:text-rose-300">
                      {row.disputed}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-amber-700 dark:text-amber-300">
                      {row.notSubmitted}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-emerald-700 dark:text-emerald-300">
                      {row.approved}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium font-mono text-xs">
                      {formatCurrency(row.totalClaimAmount)}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium font-mono text-xs text-emerald-700 dark:text-emerald-300">
                      {formatCurrency(row.totalApprovedAmount)}
                    </td>
                    <td className="py-2.5 px-3 text-center">
                      <Button
                        variant="outline"
                        size="sm"
                        className="h-7 text-xs px-2 text-primary"
                        onClick={() => {
                          setClientFilter(row.clientName);
                          handleTabChange("all");
                        }}
                      >
                        Filter Audits
                      </Button>
                    </td>
                  </tr>
                ))}
                {clientBreakdown.length === 0 && (
                  <tr>
                    <td colSpan={9} className="py-8 text-center text-muted-foreground text-xs">
                      No client billing records available
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        <>
          {/* Informational banners for specific tabs */}
          {activeTab === "not-received" && (
            <div className="p-3 bg-amber-50/70 dark:bg-amber-950/30 border border-amber-200 dark:border-amber-900 rounded-lg flex items-center justify-between text-xs text-amber-900 dark:text-amber-200">
              <div className="flex items-center gap-2">
                <FileClock className="size-4 shrink-0 text-amber-600 dark:text-amber-400" />
                <span>
                  These audits are execution-completed on site, but the assigned auditor has not yet submitted their reimbursement claim.
                </span>
              </div>
            </div>
          )}

          {activeTab === "disputed" && (
            <div className="bg-rose-50/70 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-900 rounded-lg p-3 text-rose-900 dark:text-rose-200 flex items-start gap-3">
              <ShieldAlert className="size-5 text-rose-600 mt-0.5 shrink-0" />
              <div className="text-xs space-y-1">
                <p className="font-semibold text-sm">Disputed Auditor Reimbursement Claims</p>
                <p className="text-rose-700 dark:text-rose-300">
                  Track claims sent back to auditors for clarification and those re-submitted with auditor responses.
                </p>
              </div>
            </div>
          )}

          {/* Filter Bar */}
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3 pt-1">
            <div className="flex items-center gap-2 flex-wrap">
              {/* Quick filter text */}
              <div className="relative w-56 sm:w-64">
                <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground pointer-events-none" />
                <Input
                  placeholder="Search store, client, amount..."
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

              {/* City dropdown */}
              <Select value={cityFilter} onValueChange={setCityFilter}>
                <SelectTrigger className="w-36 h-9 text-xs">
                  <SelectValue placeholder="All Cities" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">All Cities</SelectItem>
                  {cityOptions.map((c) => (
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

              {/* Disputed phase sub-filters */}
              {activeTab === "disputed" && (
                <div className="flex items-center border rounded-md p-0.5 bg-muted/30">
                  <Button
                    size="sm"
                    variant={disputePhaseFilter === "ALL" ? "default" : "ghost"}
                    className="h-7 text-[11px] px-2.5"
                    onClick={() => setDisputePhaseFilter("ALL")}
                  >
                    All Disputed
                  </Button>
                  <Button
                    size="sm"
                    variant={disputePhaseFilter === "SENT_TO_AUDITOR" ? "default" : "ghost"}
                    className="h-7 text-[11px] px-2.5"
                    onClick={() => setDisputePhaseFilter("SENT_TO_AUDITOR")}
                  >
                    Sent to Auditor
                  </Button>
                  <Button
                    size="sm"
                    variant={disputePhaseFilter === "RESPONDED_BY_AUDITOR" ? "default" : "ghost"}
                    className="h-7 text-[11px] px-2.5"
                    onClick={() => setDisputePhaseFilter("RESPONDED_BY_AUDITOR")}
                  >
                    Responded
                  </Button>
                </div>
              )}

              {/* Reset filters */}
              {(clientFilter !== "ALL" ||
                cityFilter !== "ALL" ||
                brandFilter !== "ALL" ||
                (activeTab === "disputed" && disputePhaseFilter !== "ALL") ||
                quickFilterText) && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-9 text-xs gap-1 text-muted-foreground"
                  onClick={() => {
                    setClientFilter("ALL");
                    setCityFilter("ALL");
                    setBrandFilter("ALL");
                    setDisputePhaseFilter("ALL");
                    setQuickFilterText("");
                    gridApi?.setGridOption("quickFilterText", "");
                  }}
                >
                  <X className="w-3 h-3" />
                  Reset Filters
                </Button>
              )}
            </div>

            <div className="flex items-center gap-2">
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
          </div>

          {/* AG Grid Table */}
          <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
            <AgGridReact<BillingAuditItem>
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
              onRowDoubleClicked={onRowDoubleClicked}
            />
          </div>

          <div className="flex items-center justify-between text-xs text-muted-foreground pt-1 pb-4">
            <span>
              Tip: Double-click any row to view full billing details and audit receipts.
            </span>
            <span>
              Showing {filteredData.length} of {data?.length || 0} billing item(s)
            </span>
          </div>
        </>
      )}
    </div>
  );
};
