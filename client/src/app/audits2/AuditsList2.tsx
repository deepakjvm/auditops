import { useCallback, useMemo, useState, useEffect } from "react";
import { Link, useSearchParams } from "react-router";
import { useGetList } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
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
  AlertTriangle,
  Ban,
  CalendarClock,
  CheckCircle2,
  Download,
  ExternalLink,
  Info,
  Loader2,
  RefreshCw,
  RotateCcw,
  Search,
  UserCheck,
  UserPlus,
  Users,
  Upload,
  X,
} from "lucide-react";
import { format, parseISO } from "date-fns";
import { toast } from "sonner";
import { cn } from "@/lib/utils";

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
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";

import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  InternalAuditorCell,
  FreelancerCell,
  isAuditEditable,
  stopCellEvent,
} from "../audits/AuditorAndFreelancerCells";
import { AssignVendorAgentsDialog } from "../audits/AssignVendorAgentsDialog";
import { AssignAuditors, getReassignInitialValues } from "../scheduled/AssignAuditors";
import { RescheduleDialog } from "../assigned/RescheduleDialog";
import { CancelDialog } from "../audits/CancelDialog";
import { ResetToPendingDialog } from "../cancelled/ResetToPendingDialog";
import { getScheduledDaysDiff, isTomorrowOrDayAfter } from "../scheduled/scheduledUtils";
import { apiUrl, httpClient } from "../dataProvider";
import type { Audit } from "../types";

// Register AG Grid Community Modules
ModuleRegistry.registerModules([AllCommunityModule]);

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
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

const isMissedAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (s !== "scheduled") return false;
  const diff = getScheduledDaysDiff(audit.scheduledDate);
  return diff != null && diff <= 0;
};

const isDueAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (s !== "assigned") return false;
  const diff = getScheduledDaysDiff(audit.scheduledDate);
  return diff != null && diff <= 0;
};

const renderStatusBadge = (status?: string | null, isMissed?: boolean) => {
  if (isMissed) {
    return (
      <Badge
        variant="outline"
        className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 font-semibold text-[11px] gap-1"
      >
        <AlertTriangle className="w-3 h-3 text-rose-600" />
        Missed
      </Badge>
    );
  }

  const s = status?.toLowerCase() || "pending";
  switch (s) {
    case "scheduled":
      return (
        <Badge
          variant="outline"
          className="bg-blue-50 text-blue-700 border-blue-300 dark:bg-blue-950/40 dark:text-blue-400 font-medium text-[11px]"
        >
          Unassigned
        </Badge>
      );
    case "assigned":
      return (
        <Badge
          variant="outline"
          className="bg-purple-50 text-purple-700 border-purple-300 dark:bg-purple-950/40 dark:text-purple-400 font-medium text-[11px]"
        >
          Assigned
        </Badge>
      );
    case "in_review":
    case "in-review":
    case "inreview":
      return (
        <Badge
          variant="outline"
          className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 font-medium text-[11px]"
        >
          In Review
        </Badge>
      );
    case "completed":
      return (
        <Badge
          variant="outline"
          className="bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-400 font-medium text-[11px]"
        >
          Completed
        </Badge>
      );
    case "cancelled":
      return (
        <Badge
          variant="outline"
          className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 font-medium text-[11px]"
        >
          Cancelled
        </Badge>
      );
    case "pending":
    default:
      return (
        <Badge
          variant="outline"
          className="bg-yellow-50 text-yellow-800 border-yellow-300 dark:bg-yellow-950/40 dark:text-yellow-400 font-medium text-[11px]"
        >
          Unscheduled
        </Badge>
      );
  }
};

export const AuditsList2 = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();

  // Tab state derived from URL
  const rawStatus = searchParams.get("status") || searchParams.get("tab") || "all";
  const normalizedStatus = useMemo(() => {
    const s = rawStatus.toLowerCase();
    if (s === "unscheduled") return "pending";
    if (s === "unassigned") return "scheduled";
    if (s === "inreview") return "in-review";
    if (["all", "scheduled", "assigned", "in-review", "completed", "pending", "cancelled", "missed", "due", "clients"].includes(s)) {
      return s;
    }
    return "all";
  }, [rawStatus]);

  const [activeTab, setActiveTab] = useState<string>(normalizedStatus);

  useEffect(() => {
    setActiveTab(normalizedStatus);
  }, [normalizedStatus]);

  const handleTabChange = (val: string) => {
    setActiveTab(val);
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.set("status", val);
        return next;
      },
      { replace: true }
    );
  };

  // Filter dropdown states
  const [quickFilterText, setQuickFilterText] = useState("");
  const [clientFilter, setClientFilter] = useState<string>("ALL");
  const [cityFilter, setCityFilter] = useState<string>("ALL");
  const [brandFilter, setBrandFilter] = useState<string>("ALL");

  // Selection state
  const [selectedAudits, setSelectedAudits] = useState<Audit[]>([]);
  const [gridApi, setGridApi] = useState<GridApi<Audit> | null>(null);

  // Modal / Drawer states
  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(null);

  // Assign Auditors Sheet
  const [assignSheetOpen, setAssignSheetOpen] = useState(false);
  const [assignAuditIds, setAssignAuditIds] = useState<(number | string)[]>([]);
  const [isReassign, setIsReassign] = useState(false);
  const [reassignInitialValues, setReassignInitialValues] = useState<any>(undefined);

  // Reschedule / Set Audit Date Dialog
  const [rescheduleDialogOpen, setRescheduleDialogOpen] = useState(false);
  const [rescheduleAuditIds, setRescheduleAuditIds] = useState<(number | string)[]>([]);
  const [rescheduleAuditsList, setRescheduleAuditsList] = useState<Audit[]>([]);
  const [rescheduleResource, setRescheduleResource] = useState<string>("audits/unassigned");

  // Cancel Dialog
  const [cancelDialogOpen, setCancelDialogOpen] = useState(false);
  const [cancelAuditIds, setCancelAuditIds] = useState<(number | string)[]>([]);

  // Reset to Unscheduled Dialog
  const [resetDialogOpen, setResetDialogOpen] = useState(false);
  const [resetAuditIds, setResetAuditIds] = useState<(number | string)[]>([]);

  // Approve Dialog
  const [approveDialogOpen, setApproveDialogOpen] = useState(false);
  const [approveAuditIds, setApproveAuditIds] = useState<(number | string)[]>([]);
  const [isApproving, setIsApproving] = useState(false);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const { data, isPending, refetch } = useGetList<Audit>("audits", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "id", order: "DESC" },
  });

  const [updatingAuditId, setUpdatingAuditId] = useState<number | null>(null);
  const [assigningVendorAudit, setAssigningVendorAudit] = useState<Audit | null>(null);

  const { data: internalAuditorsData = [] } = useGetList("internal-auditors", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: freelancersData = [] } = useGetList("freelancers", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: vendorsData = [] } = useGetList("vendors", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: variablesData = [] } = useGetList("variables", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const handleAssignAudit = useCallback(
    async (auditId: number, payload: any) => {
      setUpdatingAuditId(auditId);
      try {
        await httpClient(`${apiUrl}/audits/${auditId}/assign`, {
          method: "PUT",
          body: JSON.stringify(payload),
        });
        toast.success("Audit assignment updated successfully");
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: ["audits"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/upcoming"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
        ]);
        refetch();
      } catch (error: any) {
        const msg =
          error?.body?.message ||
          error?.message ||
          "Failed to update audit assignment";
        toast.error(msg);
      } finally {
        setUpdatingAuditId(null);
      }
    },
    [queryClient, refetch]
  );

  const onGridReady = useCallback((params: GridReadyEvent<Audit>) => {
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
      setSelectedAudits(rows);
    }
  }, [gridApi]);

  const clearSelection = useCallback(() => {
    gridApi?.deselectAll();
    setSelectedAudits([]);
  }, [gridApi]);

  const exportCsv = useCallback(() => {
    if (gridApi) {
      gridApi.exportDataAsCsv({
        fileName: `audits-${format(new Date(), "yyyy-MM-dd")}.csv`,
      });
    }
  }, [gridApi]);

  const onRowDoubleClicked = useCallback(
    (event: RowDoubleClickedEvent<Audit>) => {
      if (event.data?.id) {
        setSelectedAuditId(event.data.id);
      }
    },
    []
  );

  // Dropdown lists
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
      const c = a.store?.city?.name;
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

  // Tab & summary metrics counts
  const counts = useMemo(() => {
    if (!data) {
      return {
        all: 0,
        pending: 0,
        scheduled: 0,
        assigned: 0,
        inReview: 0,
        completed: 0,
        cancelled: 0,
        missed: 0,
        due: 0,
      };
    }

    let pending = 0;
    let scheduled = 0;
    let assigned = 0;
    let inReview = 0;
    let completed = 0;
    let cancelled = 0;
    let missed = 0;
    let due = 0;

    data.forEach((a) => {
      const s = a.status?.toLowerCase();
      if (s === "pending") pending++;
      else if (s === "scheduled") {
        scheduled++;
        if (isMissedAudit(a)) missed++;
      } else if (s === "assigned") {
        assigned++;
        if (isDueAudit(a)) due++;
      } else if (s === "in_review" || s === "in-review" || s === "inreview") inReview++;
      else if (s === "completed") completed++;
      else if (s === "cancelled") cancelled++;
    });

    return {
      all: data.length,
      pending,
      scheduled,
      assigned,
      inReview,
      completed,
      cancelled,
      missed,
      due,
    };
  }, [data]);

  // Filtered dataset for grid
  const filteredData = useMemo(() => {
    if (!data) return [];

    return data.filter((a) => {
      const s = a.status?.toLowerCase();

      // Tab filter
      if (activeTab === "pending" && s !== "pending") return false;
      if (activeTab === "scheduled" && s !== "scheduled") return false;
      if (activeTab === "assigned" && s !== "assigned") return false;
      if (
        activeTab === "in-review" &&
        s !== "in_review" &&
        s !== "in-review" &&
        s !== "inreview"
      )
        return false;
      if (activeTab === "completed" && s !== "completed") return false;
      if (activeTab === "cancelled" && s !== "cancelled") return false;
      if (activeTab === "missed" && !isMissedAudit(a)) return false;
      if (activeTab === "due" && !isDueAudit(a)) return false;

      // Dropdown filters
      if (clientFilter !== "ALL" && a.store?.brand?.client?.name !== clientFilter) {
        return false;
      }
      if (cityFilter !== "ALL" && a.store?.city?.name !== cityFilter) {
        return false;
      }
      if (brandFilter !== "ALL" && a.store?.brand?.name !== brandFilter) {
        return false;
      }

      return true;
    });
  }, [data, activeTab, clientFilter, cityFilter, brandFilter]);

  // Clients breakdown for "Group by Client" tab
  const clientBreakdown = useMemo(() => {
    if (!data) return [];

    const map = new Map<
      string,
      {
        clientId?: number;
        clientName: string;
        total: number;
        scheduled: number;
        assigned: number;
        inReview: number;
        completed: number;
        pending: number;
        cancelled: number;
        totalStockValue: number;
      }
    >();

    data.forEach((a) => {
      const client = a.store?.brand?.client;
      const clientName = client?.name || "Unknown Client";
      const clientId = client?.id;

      if (!map.has(clientName)) {
        map.set(clientName, {
          clientId,
          clientName,
          total: 0,
          scheduled: 0,
          assigned: 0,
          inReview: 0,
          completed: 0,
          pending: 0,
          cancelled: 0,
          totalStockValue: 0,
        });
      }

      const entry = map.get(clientName)!;
      entry.total++;
      entry.totalStockValue += a.stockValue || 0;

      const s = a.status?.toLowerCase();
      if (s === "pending") entry.pending++;
      else if (s === "scheduled") entry.scheduled++;
      else if (s === "assigned") entry.assigned++;
      else if (s === "in_review" || s === "in-review" || s === "inreview") entry.inReview++;
      else if (s === "completed") entry.completed++;
      else if (s === "cancelled") entry.cancelled++;
    });

    return Array.from(map.values()).sort((a, b) => b.total - a.total);
  }, [data]);

  // Quick Action Handlers
  const handleQuickAssign = (audit: Audit) => {
    const isReassignAction = audit.status?.toLowerCase() === "assigned";
    setAssignAuditIds([audit.id]);
    setIsReassign(isReassignAction);
    setReassignInitialValues(
      isReassignAction ? getReassignInitialValues([audit]) : undefined
    );
    setAssignSheetOpen(true);
  };

  const handleQuickReschedule = (audit: Audit) => {
    setRescheduleAuditIds([audit.id]);
    setRescheduleAuditsList([audit]);
    const s = audit.status?.toLowerCase();
    const res = s === "pending" ? "audits/unscheduled" : s === "assigned" ? "audits/assigned" : "audits/unassigned";
    setRescheduleResource(res);
    setRescheduleDialogOpen(true);
  };

  const handleQuickApprove = (audit: Audit) => {
    setApproveAuditIds([audit.id]);
    setApproveDialogOpen(true);
  };

  const handleQuickReset = (audit: Audit) => {
    setResetAuditIds([audit.id]);
    setResetDialogOpen(true);
  };

  // Bulk Action Handlers
  const handleBulkAssign = () => {
    if (selectedAudits.length === 0) return;
    const ids = selectedAudits.map((a) => a.id);
    const hasAssigned = selectedAudits.some((a) => a.status?.toLowerCase() === "assigned");
    setAssignAuditIds(ids);
    setIsReassign(hasAssigned);
    setReassignInitialValues(
      hasAssigned ? getReassignInitialValues(selectedAudits) : undefined
    );
    setAssignSheetOpen(true);
  };

  const handleBulkReschedule = () => {
    if (selectedAudits.length === 0) return;
    const ids = selectedAudits.map((a) => a.id);
    setRescheduleAuditIds(ids);
    setRescheduleAuditsList(selectedAudits);
    const hasAssigned = selectedAudits.some((a) => a.status?.toLowerCase() === "assigned");
    const hasPending = selectedAudits.some((a) => a.status?.toLowerCase() === "pending");
    const res = hasAssigned ? "audits/assigned" : hasPending ? "audits/unscheduled" : "audits/unassigned";
    setRescheduleResource(res);
    setRescheduleDialogOpen(true);
  };

  const handleBulkCancel = () => {
    if (selectedAudits.length === 0) return;
    const activeIds = selectedAudits
      .filter((a) => a.status?.toLowerCase() !== "cancelled")
      .map((a) => a.id);
    if (activeIds.length === 0) {
      toast.warning("All selected audits are already cancelled.");
      return;
    }
    setCancelAuditIds(activeIds);
    setCancelDialogOpen(true);
  };

  const handleBulkReset = () => {
    if (selectedAudits.length === 0) return;
    const cancelledIds = selectedAudits
      .filter((a) => a.status?.toLowerCase() === "cancelled")
      .map((a) => a.id);
    if (cancelledIds.length === 0) {
      toast.warning("None of the selected audits are cancelled.");
      return;
    }
    setResetAuditIds(cancelledIds);
    setResetDialogOpen(true);
  };

  const handleBulkApprove = () => {
    if (selectedAudits.length === 0) return;
    const inReviewIds = selectedAudits
      .filter((a) => {
        const s = a.status?.toLowerCase();
        return s === "in_review" || s === "in-review" || s === "inreview";
      })
      .map((a) => a.id);
    if (inReviewIds.length === 0) {
      toast.warning("None of the selected audits are In Review.");
      return;
    }
    setApproveAuditIds(inReviewIds);
    setApproveDialogOpen(true);
  };

  const executeApproval = async () => {
    if (approveAuditIds.length === 0) return;
    setIsApproving(true);
    try {
      for (const id of approveAuditIds) {
        await httpClient(`${apiUrl}/audits/in-review/${id}/approve`, {
          method: "POST",
        });
      }
      toast.success(
        approveAuditIds.length === 1
          ? `Audit #${approveAuditIds[0]} approved and moved to Completed.`
          : `${approveAuditIds.length} audits approved and moved to Completed.`
      );
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["audits"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/in-review"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/completed"] }),
      ]);
      refetch();
      clearSelection();
      setApproveDialogOpen(false);
    } catch (err: any) {
      toast.error(err.message || "Failed to approve audit(s)");
    } finally {
      setIsApproving(false);
    }
  };

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const columnDefs = useMemo<ColDef<Audit>[]>(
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
        headerName: "ID",
        field: "id",
        minWidth: 85,
        width: 85,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
      },
      {
        headerName: "Store / Party",
        field: "store.name",
        minWidth: 200,
        flex: 1.3,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data?.store) return <span className="text-muted-foreground">-</span>;
          const store = params.data.store;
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
        valueGetter: (params) => params.data?.store?.brand?.client?.name || "-",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.brand?.name || "-",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 120,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.city?.name || "-",
      },
      {
        headerName: "Status",
        field: "status",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data && isMissedAudit(params.data)) return "Missed";
          const s = params.data?.status?.toLowerCase();
          if (s === "pending") return "Unscheduled";
          if (s === "scheduled") return "Unassigned";
          if (s === "in_review" || s === "in-review" || s === "inreview") return "In Review";
          if (s === "completed") return "Completed";
          if (s === "assigned") return "Assigned";
          if (s === "cancelled") return "Cancelled";
          return s || "Unscheduled";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data) return null;
          const isMissed = isMissedAudit(params.data);
          return (
            <div className="flex items-center h-full">
              {renderStatusBadge(params.data.status, isMissed)}
            </div>
          );
        },
      },
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        minWidth: 150,
        flex: 1.1,
        filter: "agDateColumnFilter",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data?.scheduledDate) return <span className="text-muted-foreground">-</span>;
          const dateStr = formatDate(params.data.scheduledDate);
          const diff = getScheduledDaysDiff(params.data.scheduledDate);
          const isUnassigned = params.data.status?.toLowerCase() === "scheduled";

          if (isUnassigned && diff != null && diff <= 0) {
            return (
              <div className="flex items-center gap-1.5 h-full">
                <span className="font-medium text-rose-700 dark:text-rose-400">{dateStr}</span>
                <Badge variant="destructive" className="text-[10px] h-4 px-1 py-0">
                  Missed
                </Badge>
              </div>
            );
          }

          if (diff === 1 || diff === 2) {
            return (
              <div className="flex items-center gap-1.5 h-full">
                <span className="font-semibold text-amber-900 dark:text-amber-200">{dateStr}</span>
                <Badge
                  variant="outline"
                  className="bg-amber-100/70 text-amber-800 border-amber-300 text-[10px] h-4 px-1 py-0 shrink-0"
                >
                  {diff === 1 ? "Tomorrow" : "Day after"}
                </Badge>
              </div>
            );
          }

          return <span>{dateStr}</span>;
        },
      },
      {
        headerName: "Time",
        minWidth: 120,
        flex: 0.8,
        filter: false,
        valueGetter: (params) => {
          const from = params.data?.timeFrom;
          const to = params.data?.timeTo;
          if (from && to) return `${from} - ${to}`;
          if (from) return from;
          return "-";
        },
      },
      {
        headerName: "Auditor",
        colId: "auditor",
        minWidth: 150,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.assignedEmps && params.data.assignedEmps.length > 0) {
            return params.data.assignedEmps
              .map((e) => e.employee?.name)
              .filter(Boolean)
              .join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => (
          <InternalAuditorCell
            record={params.data}
            auditors={internalAuditorsData}
            onAssign={handleAssignAudit}
            isUpdating={updatingAuditId === params.data?.id}
          />
        ),
      },
      {
        headerName: "Vendor",
        colId: "vendor",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.vendor?.name) return params.data.vendor.name;
          if (params.data?.assignedVendors && params.data.assignedVendors.length > 0) {
            return params.data.assignedVendors
              .map((av) => av.vendor?.name)
              .filter(Boolean)
              .join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const v =
            params.data?.vendor?.name ||
            params.data?.assignedVendors
              ?.map((av) => av.vendor?.name)
              .filter(Boolean)
              .join(", ");
          if (!v) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={v}>{v}</span>;
        },
      },
      {
        headerName: "Agent",
        colId: "agent",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.assignedVars && params.data.assignedVars.length > 0) {
            return params.data.assignedVars
              .map((av) => av.variable?.name)
              .filter(Boolean)
              .join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const agents = params.data?.assignedVars
            ?.map((av) => av.variable?.name)
            .filter(Boolean)
            .join(", ");
          if (!agents) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={agents}>{agents}</span>;
        },
      },
      {
        headerName: "Vendor Agents",
        colId: "vendorAgents",
        minWidth: 175,
        flex: 1.1,
        sortable: false,
        filter: false,
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const record = params.data;
          const editable = isAuditEditable(record);
          const hasVendorsOrAgents = Boolean(
            record?.vendor ||
            (record?.assignedVendors && record.assignedVendors.length > 0) ||
            (record?.assignedVars && record.assignedVars.length > 0)
          );
          return (
            <div
              className="flex items-center h-full"
              onClick={stopCellEvent}
              onDoubleClick={stopCellEvent}
              onMouseDown={stopCellEvent}
              onPointerDown={stopCellEvent}
            >
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={!editable}
                onClick={(e) => {
                  stopCellEvent(e);
                  if (record) {
                    setAssigningVendorAudit(record);
                  }
                }}
                className={cn(
                  "h-7 px-2.5 text-xs font-normal transition-colors cursor-pointer",
                  hasVendorsOrAgents
                    ? "bg-primary/5 hover:bg-primary/15 border-primary/40 text-primary font-medium"
                    : "hover:bg-muted text-muted-foreground"
                )}
                title={
                  !editable
                    ? "Completed, cancelled, or past audits cannot be assigned"
                    : "Update vendors and vendor agents"
                }
              >
                <Users className="size-3 mr-1.5" />
                {hasVendorsOrAgents ? "Update vendor agents" : "Select vendor agents"}
              </Button>
            </div>
          );
        },
      },
      {
        headerName: "Freelancers",
        colId: "freelancer",
        minWidth: 150,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.assignedFreelancers && params.data.assignedFreelancers.length > 0) {
            return params.data.assignedFreelancers
              .map((f) => f.freelancer?.name)
              .filter(Boolean)
              .join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => (
          <FreelancerCell
            record={params.data}
            freelancers={freelancersData}
            onAssign={handleAssignAudit}
            isUpdating={updatingAuditId === params.data?.id}
          />
        ),
      },
      {
        headerName: "Stock Qty",
        field: "stockQty",
        minWidth: 100,
        flex: 0.7,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) => (params.value != null ? String(params.value) : "-"),
      },
      {
        headerName: "Stock Value",
        field: "stockValue",
        minWidth: 120,
        flex: 0.9,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueFormatter: (params) => formatCurrency(params.value),
      },
      {
        headerName: "PI No.",
        field: "proforma.number",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const pi = params.data?.proforma;
          if (!pi?.number) return <span className="text-muted-foreground">-</span>;
          return (
            <Link
              to={`/proformas/${pi.id}/audits`}
              className="text-primary hover:underline font-mono text-xs flex items-center gap-1 h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <span>{pi.number}</span>
              <ExternalLink className="w-3 h-3 text-muted-foreground" />
            </Link>
          );
        },
      },
      {
        headerName: "Actions",
        minWidth: 165,
        width: 165,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data) return null;
          const audit = params.data;
          const s = audit.status?.toLowerCase();
          const isMissed = isMissedAudit(audit);

          let quickBtn = null;
          if (s === "pending") {
            quickBtn = (
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-amber-700 hover:text-amber-800 border-amber-300"
                onClick={(e) => {
                  e.stopPropagation();
                  handleQuickReschedule(audit);
                }}
              >
                <CalendarClock className="w-3 h-3" />
                Set Date
              </Button>
            );
          } else if (isMissed) {
            quickBtn = (
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-rose-700 hover:text-rose-800 border-rose-300"
                onClick={(e) => {
                  e.stopPropagation();
                  handleQuickReschedule(audit);
                }}
              >
                <CalendarClock className="w-3 h-3" />
                Reschedule
              </Button>
            );
          } else if (s === "scheduled") {
            quickBtn = (
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-blue-700 hover:text-blue-800 border-blue-300"
                onClick={(e) => {
                  e.stopPropagation();
                  handleQuickAssign(audit);
                }}
              >
                <UserPlus className="w-3 h-3" />
                Assign
              </Button>
            );
          } else if (s === "assigned") {
            quickBtn = (
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-purple-700 hover:text-purple-800 border-purple-300"
                onClick={(e) => {
                  e.stopPropagation();
                  handleQuickAssign(audit);
                }}
              >
                <UserCheck className="w-3 h-3" />
                Reassign
              </Button>
            );
          } else if (s === "in_review" || s === "in-review" || s === "inreview") {
            quickBtn = (
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-emerald-700 hover:text-emerald-800 border-emerald-300"
                onClick={(e) => {
                  e.stopPropagation();
                  handleQuickApprove(audit);
                }}
              >
                <CheckCircle2 className="w-3 h-3" />
                Approve
              </Button>
            );
          } else if (s === "cancelled") {
            quickBtn = (
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-muted-foreground hover:text-foreground"
                onClick={(e) => {
                  e.stopPropagation();
                  handleQuickReset(audit);
                }}
              >
                <RotateCcw className="w-3 h-3" />
                Reset
              </Button>
            );
          }

          return (
            <div className="flex items-center gap-1 h-full">
              {quickBtn}
              <Button
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-primary hover:text-primary"
                onClick={(e) => {
                  e.stopPropagation();
                  setSelectedAuditId(audit.id);
                }}
              >
                <Info className="w-3 h-3" />
                Details
              </Button>
            </div>
          );
        },
      },
    ],
    [
      internalAuditorsData,
      freelancersData,
      vendorsData,
      variablesData,
      handleAssignAudit,
      updatingAuditId,
    ]
  );

  return (
    <div className="space-y-4">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      {/* Top Metric Cards */}
      <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-8 gap-2.5">
        <div
          onClick={() => handleTabChange("all")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "all"
              ? "border-primary bg-primary/5 shadow-xs"
              : "border-border hover:border-primary/40 bg-card"
          }`}
        >
          <div className="text-xs text-muted-foreground font-medium">All Audits</div>
          <div className="text-xl font-bold mt-1 text-foreground">{counts.all}</div>
        </div>

        <div
          onClick={() => handleTabChange("scheduled")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "scheduled"
              ? "border-blue-500 bg-blue-50/50 dark:bg-blue-950/20 shadow-xs"
              : "border-border hover:border-blue-400 bg-card"
          }`}
        >
          <div className="text-xs text-blue-600 dark:text-blue-400 font-medium">Unassigned</div>
          <div className="text-xl font-bold mt-1 text-blue-700 dark:text-blue-300">
            {counts.scheduled}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("assigned")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "assigned"
              ? "border-purple-500 bg-purple-50/50 dark:bg-purple-950/20 shadow-xs"
              : "border-border hover:border-purple-400 bg-card"
          }`}
        >
          <div className="text-xs text-purple-600 dark:text-purple-400 font-medium">Assigned</div>
          <div className="text-xl font-bold mt-1 text-purple-700 dark:text-purple-300">
            {counts.assigned}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("in-review")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "in-review"
              ? "border-amber-500 bg-amber-50/50 dark:bg-amber-950/20 shadow-xs"
              : "border-border hover:border-amber-400 bg-card"
          }`}
        >
          <div className="text-xs text-amber-600 dark:text-amber-400 font-medium">In Review</div>
          <div className="text-xl font-bold mt-1 text-amber-700 dark:text-amber-300">
            {counts.inReview}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("completed")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "completed"
              ? "border-emerald-500 bg-emerald-50/50 dark:bg-emerald-950/20 shadow-xs"
              : "border-border hover:border-emerald-400 bg-card"
          }`}
        >
          <div className="text-xs text-emerald-600 dark:text-emerald-400 font-medium">Completed</div>
          <div className="text-xl font-bold mt-1 text-emerald-700 dark:text-emerald-300">
            {counts.completed}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("pending")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "pending"
              ? "border-yellow-500 bg-yellow-50/50 dark:bg-yellow-950/20 shadow-xs"
              : "border-border hover:border-yellow-400 bg-card"
          }`}
        >
          <div className="text-xs text-yellow-700 dark:text-yellow-400 font-medium">Unscheduled</div>
          <div className="text-xl font-bold mt-1 text-yellow-800 dark:text-yellow-300">
            {counts.pending}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("cancelled")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "cancelled"
              ? "border-rose-500 bg-rose-50/50 dark:bg-rose-950/20 shadow-xs"
              : "border-border hover:border-rose-400 bg-card"
          }`}
        >
          <div className="text-xs text-rose-600 dark:text-rose-400 font-medium">Cancelled</div>
          <div className="text-xl font-bold mt-1 text-rose-700 dark:text-rose-300">
            {counts.cancelled}
          </div>
        </div>

        <div
          onClick={() => handleTabChange("missed")}
          className={`p-3 rounded-lg border cursor-pointer transition-all ${
            activeTab === "missed"
              ? "border-rose-600 bg-rose-100/60 dark:bg-rose-950/40 shadow-xs"
              : "border-rose-200 hover:border-rose-400 bg-rose-50/30 dark:bg-rose-950/10"
          }`}
        >
          <div className="text-xs text-rose-700 dark:text-rose-400 font-semibold flex items-center gap-1">
            <AlertTriangle className="w-3 h-3 text-rose-600" />
            Missed
          </div>
          <div className="text-xl font-bold mt-1 text-rose-800 dark:text-rose-300">
            {counts.missed}
          </div>
        </div>
      </div>

      {/* Tabs list */}
      <Tabs value={activeTab} onValueChange={handleTabChange}>
        <TabsList className="flex flex-wrap h-auto gap-1">
          <TabsTrigger value="all">All Audits ({counts.all})</TabsTrigger>
          <TabsTrigger value="scheduled">Unassigned ({counts.scheduled})</TabsTrigger>
          <TabsTrigger value="assigned">Assigned ({counts.assigned})</TabsTrigger>
          <TabsTrigger value="in-review">In Review ({counts.inReview})</TabsTrigger>
          <TabsTrigger value="completed">Completed ({counts.completed})</TabsTrigger>
          <TabsTrigger value="pending">Unscheduled ({counts.pending})</TabsTrigger>
          <TabsTrigger value="cancelled">Cancelled ({counts.cancelled})</TabsTrigger>
          <TabsTrigger
            value="missed"
            className="text-rose-600 dark:text-rose-400 gap-1 data-[state=active]:bg-rose-50 data-[state=active]:text-rose-700"
          >
            <AlertTriangle className="h-3.5 w-3.5" />
            Missed ({counts.missed})
          </TabsTrigger>
          <TabsTrigger value="due">Due ({counts.due})</TabsTrigger>
          <TabsTrigger value="clients">Group by Client</TabsTrigger>
        </TabsList>
      </Tabs>

      {/* When clients tab is selected, show Client Breakdown */}
      {activeTab === "clients" ? (
        <div className="rounded-md border bg-card p-4 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-base font-semibold">Audits Breakdown by Client</h3>
              <p className="text-xs text-muted-foreground mt-0.5">
                Summary of audits across lifecycle statuses for each client
              </p>
            </div>
            <Button
              variant="outline"
              size="sm"
              onClick={() => handleTabChange("all")}
              className="text-xs"
            >
              Back to All Audits
            </Button>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-muted/50 border-b text-xs text-muted-foreground font-semibold">
                <tr>
                  <th className="py-2.5 px-3">Client</th>
                  <th className="py-2.5 px-3 text-right">Total</th>
                  <th className="py-2.5 px-3 text-right text-blue-600">Unassigned</th>
                  <th className="py-2.5 px-3 text-right text-purple-600">Assigned</th>
                  <th className="py-2.5 px-3 text-right text-amber-600">In Review</th>
                  <th className="py-2.5 px-3 text-right text-emerald-600">Completed</th>
                  <th className="py-2.5 px-3 text-right text-yellow-700">Unscheduled</th>
                  <th className="py-2.5 px-3 text-right text-rose-600">Cancelled</th>
                  <th className="py-2.5 px-3 text-right">Total Stock Value</th>
                  <th className="py-2.5 px-3 text-center">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {clientBreakdown.map((row) => (
                  <tr key={row.clientName} className="hover:bg-muted/30 transition-colors">
                    <td className="py-2.5 px-3 font-semibold text-foreground">
                      {row.clientName}
                    </td>
                    <td className="py-2.5 px-3 text-right font-bold">{row.total}</td>
                    <td className="py-2.5 px-3 text-right font-medium text-blue-700 dark:text-blue-300">
                      {row.scheduled}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-purple-700 dark:text-purple-300">
                      {row.assigned}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-amber-700 dark:text-amber-300">
                      {row.inReview}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-emerald-700 dark:text-emerald-300">
                      {row.completed}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-yellow-800 dark:text-yellow-300">
                      {row.pending}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium text-rose-700 dark:text-rose-300">
                      {row.cancelled}
                    </td>
                    <td className="py-2.5 px-3 text-right font-medium font-mono">
                      {formatCurrency(row.totalStockValue)}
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
                    <td colSpan={10} className="py-8 text-center text-muted-foreground text-xs">
                      No client data available
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        <>
          {/* Filter Bar & Action buttons */}
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3 pt-1">
            <div className="flex items-center gap-2 flex-wrap">
              {/* Quick filter text */}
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

              {/* Reset filters */}
              {(clientFilter !== "ALL" || cityFilter !== "ALL" || brandFilter !== "ALL") && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-9 text-xs gap-1 text-muted-foreground"
                  onClick={() => {
                    setClientFilter("ALL");
                    setCityFilter("ALL");
                    setBrandFilter("ALL");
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
                asChild
                className="h-9 gap-1.5 text-xs text-primary hover:text-primary font-medium"
              >
                <Link to="/audits/import">
                  <Upload className="w-3.5 h-3.5" />
                  Import audits
                </Link>
              </Button>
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

          {/* Sticky / Floating Bulk Action Toolbar */}
          {selectedAudits.length > 0 && (
            <div className="flex items-center justify-between p-2.5 px-4 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-2 flex-wrap">
              <div className="flex items-center gap-2">
                <Badge variant="default" className="font-semibold text-xs">
                  {selectedAudits.length} Selected
                </Badge>
                <span className="text-xs text-muted-foreground hidden sm:inline">
                  Bulk actions for selected audits:
                </span>
              </div>

              <div className="flex items-center gap-2 flex-wrap">
                <Button
                  variant="outline"
                  size="sm"
                  className="h-8 text-xs gap-1.5 border-blue-300 text-blue-700 hover:text-blue-800 hover:bg-blue-50 dark:hover:bg-blue-950/40"
                  onClick={handleBulkAssign}
                >
                  <UserPlus className="w-3.5 h-3.5" />
                  Assign / Reassign
                </Button>

                <Button
                  variant="outline"
                  size="sm"
                  className="h-8 text-xs gap-1.5 border-purple-300 text-purple-700 hover:text-purple-800 hover:bg-purple-50 dark:hover:bg-purple-950/40"
                  onClick={handleBulkReschedule}
                >
                  <CalendarClock className="w-3.5 h-3.5" />
                  Set / Reschedule Date
                </Button>

                {selectedAudits.some((a) => {
                  const s = a.status?.toLowerCase();
                  return s === "in_review" || s === "in-review" || s === "inreview";
                }) && (
                  <Button
                    variant="outline"
                    size="sm"
                    className="h-8 text-xs gap-1.5 border-emerald-300 text-emerald-700 hover:text-emerald-800 hover:bg-emerald-50 dark:hover:bg-emerald-950/40"
                    onClick={handleBulkApprove}
                  >
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    Approve In-Review
                  </Button>
                )}

                {selectedAudits.some((a) => a.status?.toLowerCase() === "cancelled") && (
                  <Button
                    variant="outline"
                    size="sm"
                    className="h-8 text-xs gap-1.5 text-muted-foreground hover:text-foreground"
                    onClick={handleBulkReset}
                  >
                    <RotateCcw className="w-3.5 h-3.5" />
                    Reset to Unscheduled
                  </Button>
                )}

                {selectedAudits.some((a) => a.status?.toLowerCase() !== "cancelled") && (
                  <Button
                    variant="destructive"
                    size="sm"
                    className="h-8 text-xs gap-1.5"
                    onClick={handleBulkCancel}
                  >
                    <Ban className="w-3.5 h-3.5" />
                    Cancel Selected
                  </Button>
                )}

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

          {/* AG Grid */}
          <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
            <AgGridReact<Audit>
              rowData={filteredData}
              columnDefs={columnDefs}
              defaultColDef={defaultColDef}
              rowSelection={{ mode: "multiRow", headerCheckbox: true }}
              rowClassRules={{
                "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10]": (params) =>
                  isTomorrowOrDayAfter(params.data?.scheduledDate),
                "bg-rose-500/[0.08] hover:bg-rose-500/[0.14] dark:bg-rose-500/[0.10]": (params) =>
                  Boolean(params.data && isMissedAudit(params.data)),
              }}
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
              Tip: Use checkboxes for multi-row operations. Double-click any row to view complete
              details.
            </span>
            <span>
              Showing {filteredData.length} of {data?.length || 0} audit(s)
            </span>
          </div>
        </>
      )}

      {/* Audit Details Sheet */}
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={selectedAuditId !== null}
        onClose={() => {
          setSelectedAuditId(null);
          refetch();
        }}
      />

      {/* Assign / Reassign Auditors Sheet */}
      <Sheet open={assignSheetOpen} onOpenChange={setAssignSheetOpen}>
        <SheetContent side="right" className="w-[520px] sm:w-[650px] sm:max-w-[90vw] overflow-y-auto">
          <SheetHeader className="mb-4">
            <SheetTitle>
              {isReassign ? "Reassign Auditors" : "Assign Auditors"} (
              {assignAuditIds.length} {assignAuditIds.length === 1 ? "audit" : "audits"})
            </SheetTitle>
          </SheetHeader>
          <AssignAuditors
            auditIds={assignAuditIds}
            resource={isReassign ? "audits/assigned" : "audits/unassigned"}
            initialValues={reassignInitialValues}
            onCancel={() => {
              setAssignSheetOpen(false);
              clearSelection();
              refetch();
            }}
          />
        </SheetContent>
      </Sheet>

      {/* Reschedule / Set Audit Date Dialog */}
      <RescheduleDialog
        open={rescheduleDialogOpen}
        onClose={() => setRescheduleDialogOpen(false)}
        auditIds={rescheduleAuditIds}
        audits={rescheduleAuditsList}
        resource={rescheduleResource}
        onSuccess={() => {
          setRescheduleDialogOpen(false);
          clearSelection();
          refetch();
        }}
      />

      {/* Cancel Audits Dialog */}
      <CancelDialog
        open={cancelDialogOpen}
        onClose={() => setCancelDialogOpen(false)}
        type="audit"
        ids={cancelAuditIds}
        onSuccess={() => {
          setCancelDialogOpen(false);
          clearSelection();
          refetch();
        }}
      />

      {/* Reset to Unscheduled Dialog */}
      <ResetToPendingDialog
        open={resetDialogOpen}
        onClose={() => setResetDialogOpen(false)}
        auditIds={resetAuditIds}
        onSuccess={() => {
          setResetDialogOpen(false);
          clearSelection();
          refetch();
        }}
      />

      {/* Approve In-Review Confirmation Dialog */}
      <Dialog open={approveDialogOpen} onOpenChange={setApproveDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Approve In-Review Audit(s)</DialogTitle>
            <DialogDescription>
              Are you sure you want to approve{" "}
              {approveAuditIds.length === 1
                ? `audit #${approveAuditIds[0]}`
                : `${approveAuditIds.length} audits`}
              ? Once approved, they will be moved to Completed status.
            </DialogDescription>
          </DialogHeader>
          <DialogFooter className="gap-2 sm:gap-0">
            <Button
              variant="outline"
              onClick={() => setApproveDialogOpen(false)}
              disabled={isApproving}
            >
              Cancel
            </Button>
            <Button
              onClick={executeApproval}
              disabled={isApproving}
              className="bg-emerald-600 hover:bg-emerald-700 text-white gap-1.5"
            >
              {isApproving && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
              Confirm Approval
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* Assign / Update Vendor Agents Dialog */}
      <AssignVendorAgentsDialog
        audit={assigningVendorAudit}
        open={assigningVendorAudit !== null}
        onClose={() => setAssigningVendorAudit(null)}
        vendors={vendorsData}
        variables={variablesData}
        internalAuditors={internalAuditorsData}
        freelancers={freelancersData}
        onAssign={handleAssignAudit}
        isSaving={updatingAuditId === assigningVendorAudit?.id}
      />
    </div>
  );
};
