import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { useGetIdentity, useGetList, usePermissions } from "ra-core";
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
  ValueGetterParams,
} from "ag-grid-community";
import {
  AlertTriangle,
  Ban,
  CalendarCheck,
  CalendarClock,
  CalendarDays,
  CalendarOff,
  Check,
  CheckCircle2,
  ChevronsUpDown,
  Clock,
  Download,
  ExternalLink,
  Filter,
  Info,
  Loader2,
  RefreshCw,
  RotateCcw,
  Trash2,
  UserPlus,
  Users,
  Upload,
  X,
} from "lucide-react";
import { addDays, format, parseISO, subDays } from "date-fns";
import { toast } from "sonner";
import { cn } from "@/lib/utils";

import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";

import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AuditDateCell } from "../audits/AuditDateCell";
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
import { DeleteAuditDialog } from "../audits/DeleteAuditDialog";
import { ResetToPendingDialog } from "../cancelled/ResetToPendingDialog";
import { getScheduledDaysDiff, isTomorrowOrDayAfter } from "../scheduled/scheduledUtils";
import { CardWithIcon } from "../dashboard/CardWithIcon";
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

const isMissedAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review" ||
    s === "assigned"
  ) {
    return false;
  }
  if (!audit.scheduledDate) return false;
  const todayStr = format(new Date(), "yyyy-MM-dd");
  if (audit.scheduledDate < todayStr) return true;
  if (audit.scheduledDate === todayStr && audit.timeFrom) {
    const nowTimeStr = format(new Date(), "HH:mm:ss");
    return nowTimeStr >= audit.timeFrom;
  }
  return s === "missed";
};

const isAuditUnassigned = (a: Audit): boolean => {
  const s = a.status?.toLowerCase();
  if (
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review" ||
    s === "assigned"
  ) {
    return false;
  }
  if (a.vendor) return false;
  if (a.assignedEmps && a.assignedEmps.length > 0) return false;
  if (a.assignedVars && a.assignedVars.length > 0) return false;
  if (a.assignedFreelancers && a.assignedFreelancers.length > 0) return false;
  if (a.assignedVendors && a.assignedVendors.length > 0) return false;
  return true;
};

const isAuditToday = (a: Audit, todayStr: string, yesterdayStr: string): boolean => {
  const s = a.status?.toLowerCase();
  if (s === "cancelled" || s === "completed") return false;
  if (a.scheduledDate === todayStr) return true;
  if (a.scheduledDate === yesterdayStr) {
    const shift = a.store?.shift;
    const isNightShift =
      shift === "NIGHT_SHIFT" ||
      (shift && String(shift).toLowerCase().includes("night")) ||
      Boolean(a.timeFrom && a.timeTo && a.timeTo < a.timeFrom);
    if (isNightShift) return true;
  }
  return false;
};

const isDueAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (s !== "assigned") return false;
  const diff = getScheduledDaysDiff(audit.scheduledDate);
  return diff != null && diff <= 0;
};

const isPendingAudit = (audit?: Audit | { status?: string | null } | null): boolean => {
  if (!audit) return false;
  const s = audit.status?.toLowerCase().trim();
  return s === "pending" || s === "assigned";
};

const renderStatusBadge = (status?: string | null, isMissed?: boolean) => {
  if (isMissed) {
    return (
      <Badge
        variant="outline"
        className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 font-semibold text-[11px] gap-1 px-1.5 py-0"
      >
        <AlertTriangle className="w-3 h-3 text-rose-600 shrink-0" />
        Missed
      </Badge>
    );
  }

  const s = status?.toLowerCase() || "pending";
  switch (s) {
    case "unassigned":
    case "scheduled":
      return (
        <Badge
          variant="outline"
          className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 font-medium text-[11px] px-1.5 py-0"
        >
          Unassigned
        </Badge>
      );
    case "assigned":
    case "pending":
      return (
        <Badge
          variant="outline"
          className="bg-indigo-100/80 text-indigo-800 border-indigo-300 dark:bg-indigo-950/60 dark:text-indigo-300 dark:border-indigo-800 font-medium text-[11px] px-1.5 py-0"
        >
          Pending
        </Badge>
      );
    case "in_review":
    case "in-review":
    case "inreview":
      return (
        <Badge
          variant="outline"
          className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 font-medium text-[11px] px-1.5 py-0"
        >
          In Review
        </Badge>
      );
    case "completed":
      return (
        <Badge
          variant="outline"
          className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800 font-medium text-[11px] px-1.5 py-0"
        >
          Completed
        </Badge>
      );
    case "cancelled":
      return (
        <Badge
          variant="outline"
          className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 font-medium text-[11px] px-1.5 py-0"
        >
          Cancelled
        </Badge>
      );
    case "unscheduled":
    default:
      return (
        <Badge
          variant="outline"
          className="bg-yellow-50 text-yellow-800 border-yellow-300 dark:bg-yellow-950/40 dark:text-yellow-400 font-medium text-[11px] px-1.5 py-0"
        >
          Unscheduled
        </Badge>
      );
  }
};

export const AuditsList2 = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const { data: identity } = useGetIdentity();
  const { permissions } = usePermissions();
  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    identity?.role === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));
  const isOyo = Boolean(identity?.isOyo);

  const rawStatus = searchParams.get("status") || searchParams.get("tab");
  const rawProformaId = searchParams.get("proformaId") || searchParams.get("pi");
  const rawPmId = searchParams.get("pmId");
  const rawFilter = searchParams.get("filter");

  const urlFilter = useMemo<Record<string, any> | null>(() => {
    if (!rawFilter) return null;
    try {
      return JSON.parse(rawFilter);
    } catch {
      return null;
    }
  }, [rawFilter]);

  // Selection state
  const [selectedAudits, setSelectedAudits] = useState<Audit[]>([]);
  const [gridApi, setGridApi] = useState<GridApi<Audit> | null>(null);
  const [displayedRows, setDisplayedRows] = useState<Audit[] | null>(null);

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

  // Delete Dialog
  const [deleteDialogOpen, setDeleteDialogOpen] = useState(false);
  const [deleteAuditIds, setDeleteAuditIds] = useState<(number | string)[]>([]);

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

  const auditFilter = useMemo(() => {
    const f: Record<string, any> = {};
    if (rawProformaId) {
      f.proformaId = Number(rawProformaId);
    } else if (urlFilter?.proformaId) {
      f.proformaId = Number(urlFilter.proformaId);
    }
    // Note: status is intentionally filtered client-side so that all statuses remain
    // available for KPI cards and switching tabs/cards is instant without re-fetch.
    if (rawPmId) {
      f.pmId = Number(rawPmId);
    } else if (urlFilter?.pmId) {
      f.pmId = Number(urlFilter.pmId);
    }
    if (urlFilter?.clientId) {
      f.clientId = Number(urlFilter.clientId);
    }
    if (urlFilter?.zone) {
      f.zone = String(urlFilter.zone).trim();
    }
    if (urlFilter?.employeeId) {
      f.employeeId = Number(urlFilter.employeeId);
    }
    if (urlFilter?.storeType) {
      f.storeType = String(urlFilter.storeType).trim();
    }
    if (urlFilter?.scheduledDateRange) {
      f.scheduledDateRange = urlFilter.scheduledDateRange;
    }
    if (urlFilter?.dateRange) {
      f.dateRange = urlFilter.dateRange;
    }
    if (urlFilter?.createdDateRange) {
      f.createdDateRange = urlFilter.createdDateRange;
    }
    return f;
  }, [rawProformaId, rawPmId, urlFilter]);

  const { data, isPending, refetch } = useGetList<Audit>("audits", {
    pagination: { page: 1, perPage: 50000 },
    sort: { field: "id", order: "DESC" },
    filter: auditFilter,
  });

  const { data: projectManagersData = [] } = useGetList("project-managers", {
    pagination: { page: 1, perPage: 100 },
  });

  const { data: clientsData = [] } = useGetList("clients", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const activePmName = useMemo(() => {
    const targetPmId = rawPmId ? Number(rawPmId) : urlFilter?.pmId ? Number(urlFilter.pmId) : null;
    if (!targetPmId) return null;
    const match = projectManagersData?.find((p: any) => p.id === targetPmId);
    return match?.name || match?.email || `PM #${targetPmId}`;
  }, [projectManagersData, rawPmId, urlFilter?.pmId]);

  const activeClientName = useMemo(() => {
    const targetClientId = urlFilter?.clientId ? Number(urlFilter.clientId) : null;
    if (!targetClientId) return null;
    const match = clientsData?.find((c: any) => c.id === targetClientId);
    return match?.name || `Client #${targetClientId}`;
  }, [clientsData, urlFilter?.clientId]);

  const [updatingAuditId, setUpdatingAuditId] = useState<number | null>(null);
  const [assigningVendorAudit, setAssigningVendorAudit] = useState<Audit | null>(null);

  const { data: internalAuditorsData = [] } = useGetList("internal-auditors", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const activeAuditorName = useMemo(() => {
    const targetAuditorId = urlFilter?.employeeId ? Number(urlFilter.employeeId) : null;
    if (!targetAuditorId) return null;
    const match = internalAuditorsData?.find((ia: any) => ia.id === targetAuditorId);
    return match?.name || `Auditor #${targetAuditorId}`;
  }, [internalAuditorsData, urlFilter?.employeeId]);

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

  const zoneChoices = useMemo(() => {
    const defaults = ["North", "South", "East", "West", "Central", "North East"];
    const set = new Set(defaults);
    if (data) {
      data.forEach((a) => {
        const z = a.store?.city?.zone;
        if (z && z.trim()) {
          set.add(z.trim());
        }
      });
    }
    return Array.from(set).map((name) => ({ id: name, name }));
  }, [data]);

  const storeTypeChoices = useMemo(() => {
    const defaults = [
      "Inventory physical",
      "Fixed asset physical verification",
      "Store scanning",
      "Warehouse scanning",
      "Distributor",
      "Dark store",
      "Super stock",
      "Fixed asset physical tag",
      "Mart",
      "Oyo",
    ];
    const set = new Set(defaults);
    if (data) {
      data.forEach((a) => {
        const stName = a.store?.storeType?.name;
        if (stName && stName.trim()) {
          set.add(stName.trim());
        }
      });
    }
    return Array.from(set).map((name) => ({ id: name, name }));
  }, [data]);

  const [displayedDynamicFilters, setDisplayedDynamicFilters] = useState<Record<string, boolean>>(() => {
    const init: Record<string, boolean> = {};
    if (urlFilter?.clientId) init.clientId = true;
    if (urlFilter?.zone) init.zone = true;
    if (urlFilter?.employeeId) init.employeeId = true;
    if (urlFilter?.storeType) init.storeType = true;
    return init;
  });

  const [clientComboOpen, setClientComboOpen] = useState(false);
  const [auditorComboOpen, setAuditorComboOpen] = useState(false);

  useEffect(() => {
    if (!urlFilter) return;
    setDisplayedDynamicFilters((prev) => {
      let changed = false;
      const next = { ...prev };
      for (const k of ["clientId", "zone", "employeeId", "storeType"]) {
        if (urlFilter[k] !== undefined && urlFilter[k] !== null && urlFilter[k] !== "" && !next[k]) {
          next[k] = true;
          changed = true;
        }
      }
      return changed ? next : prev;
    });
  }, [urlFilter]);

  const updateUrlFilter = useCallback(
    (key: string, value: any) => {
      setSearchParams(
        (prev) => {
          const next = new URLSearchParams(prev);
          let current: Record<string, any> = {};
          try {
            const raw = next.get("filter");
            if (raw) current = JSON.parse(raw);
          } catch {}

          if (value === undefined || value === null || value === "" || value === "all") {
            delete current[key];
          } else {
            current[key] = value;
          }

          if (Object.keys(current).length > 0) {
            next.set("filter", JSON.stringify(current));
          } else {
            next.delete("filter");
          }
          return next;
        },
        { replace: true }
      );
    },
    [setSearchParams]
  );

  const removeDynamicFilter = useCallback(
    (key: string) => {
      setDisplayedDynamicFilters((prev) => {
        const next = { ...prev };
        delete next[key];
        return next;
      });
      updateUrlFilter(key, null);
    },
    [updateUrlFilter]
  );

  const toggleDynamicFilter = useCallback(
    (key: string) => {
      if (displayedDynamicFilters[key]) {
        removeDynamicFilter(key);
      } else {
        setDisplayedDynamicFilters((prev) => ({ ...prev, [key]: true }));
      }
    },
    [displayedDynamicFilters, removeDynamicFilter]
  );

  const hasAnyDynamicFilterDisplayed = useMemo(
    () => Object.values(displayedDynamicFilters).some(Boolean),
    [displayedDynamicFilters]
  );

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

  const [updatingDateAuditId, setUpdatingDateAuditId] = useState<number | null>(null);

  const handleUpdateAuditDate = useCallback(
    async (auditId: number, dateStr: string, reason?: string) => {
      setUpdatingDateAuditId(auditId);
      try {
        await httpClient(`${apiUrl}/audits/${auditId}`, {
          method: "PUT",
          body: JSON.stringify({
            scheduledDate: dateStr,
            ...(reason ? { reason: reason.trim() } : {}),
          }),
        });
        toast.success(`Audit date updated to ${format(parseISO(dateStr), "dd MMM yyyy")}`);
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: ["audits"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/upcoming"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/reschedulings"] }),
          queryClient.invalidateQueries({ queryKey: ["reschedulings"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
        ]);
        refetch();
      } catch (error: any) {
        const msg =
          error?.body?.message ||
          error?.message ||
          "Failed to update audit date";
        toast.error(msg);
      } finally {
        setUpdatingDateAuditId(null);
      }
    },
    [queryClient, refetch]
  );

  const handleFilterChanged = useCallback(
    (event: { api: GridApi<Audit> }) => {
      if (!event.api.isAnyFilterPresent()) {
        setDisplayedRows(null);
        return;
      }
      const rows: Audit[] = [];
      event.api.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rows.push(node.data);
        }
      });
      setDisplayedRows((prev) => {
        if (prev && prev.length === rows.length && prev.every((r, i) => r.id === rows[i].id)) {
          return prev;
        }
        return rows;
      });
    },
    []
  );

  const onGridReady = useCallback((params: GridReadyEvent<Audit>) => {
    setGridApi(params.api);
  }, []);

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

  // Scope-filtered dataset (respects Proforma ID, PM, Date Ranges, but NOT status & NOT pagination)
  const scopeFilteredData = useMemo(() => {
    if (!data) return [];
    let list = data;

    // Filter by Proforma ID
    const targetProformaId = rawProformaId
      ? Number(rawProformaId)
      : urlFilter?.proformaId
        ? Number(urlFilter.proformaId)
        : null;
    if (targetProformaId) {
      list = list.filter((a) => a.proforma?.id === targetProformaId);
    }

    // Filter by PM ID
    const targetPmId = rawPmId ? Number(rawPmId) : urlFilter?.pmId ? Number(urlFilter.pmId) : null;
    if (targetPmId) {
      list = list.filter((a) => a.proforma?.projectManager?.id === targetPmId);
    }

    // Filter by Scheduled Date Range
    const schedRange = urlFilter?.scheduledDateRange || urlFilter?.dateRange;
    if (schedRange && (schedRange.from || schedRange.to)) {
      const activeStatus = (rawStatus || urlFilter?.status || "").toLowerCase().trim();
      list = list.filter((a) => {
        if (!a.scheduledDate) return false;
        if (activeStatus === "today") return true;
        if (schedRange.from && a.scheduledDate < schedRange.from) return false;
        if (schedRange.to && a.scheduledDate > schedRange.to) return false;
        return true;
      });
    }

    // Filter by Created Date Range
    const createdRange = urlFilter?.createdDateRange;
    if (createdRange && (createdRange.from || createdRange.to)) {
      list = list.filter((a) => {
        const creationDate = a.proforma?.creationDate;
        if (!creationDate) return false;
        if (createdRange.from && creationDate < createdRange.from) return false;
        if (createdRange.to && creationDate > createdRange.to) return false;
        return true;
      });
    }

    // Filter by Client ID
    const targetClientId = urlFilter?.clientId ? Number(urlFilter.clientId) : null;
    if (targetClientId) {
      list = list.filter((a) => {
        const clientA = a.proforma?.client?.id;
        const clientB = a.store?.brand?.client?.id;
        return clientA === targetClientId || clientB === targetClientId;
      });
    }

    // Filter by Zone
    const targetZone = urlFilter?.zone ? String(urlFilter.zone).trim().toLowerCase() : null;
    if (targetZone) {
      list = list.filter((a) => {
        const z = a.store?.city?.zone?.trim().toLowerCase();
        return z === targetZone;
      });
    }

    // Filter by Internal Auditor (employeeId)
    const targetEmployeeId = urlFilter?.employeeId ? Number(urlFilter.employeeId) : null;
    if (targetEmployeeId) {
      list = list.filter((a) => {
        if (a.completed?.employee?.id === targetEmployeeId) return true;
        if (a.completed?.internalAuditor?.id === targetEmployeeId) return true;
        if (a.assignedEmps?.some((ae: any) => (ae.employee?.id ?? ae.id) === targetEmployeeId)) return true;
        if (a.internalEmployees?.some((ie: any) => ie.id === targetEmployeeId)) return true;
        return false;
      });
    }

    // Filter by Store Type
    const targetStoreType = urlFilter?.storeType ? String(urlFilter.storeType).trim().toLowerCase() : null;
    if (targetStoreType) {
      list = list.filter((a) => {
        const st = a.store?.storeType?.name?.trim().toLowerCase();
        return st === targetStoreType;
      });
    }

    return list;
  }, [data, rawProformaId, rawPmId, rawStatus, urlFilter]);

  // Filtered dataset for grid (further filtered by status tab, if active)
  const filteredData = useMemo(() => {
    const sParam = (rawStatus || urlFilter?.status || "").toLowerCase().trim();
    if (!sParam || sParam === "all") return scopeFilteredData;

    const targetStatus =
      sParam === "scheduled"
        ? "unassigned"
        : sParam === "inreview" || sParam === "in_review"
          ? "in-review"
          : sParam === "assigned"
            ? "pending"
            : sParam;

    const todayStr = format(new Date(), "yyyy-MM-dd");
    const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");
    const yesterdayStr = format(subDays(new Date(), 1), "yyyy-MM-dd");
    const schedRange = urlFilter?.scheduledDateRange || urlFilter?.dateRange;

    return scopeFilteredData.filter((a) => {
      const s = a.status?.toLowerCase();
      if (targetStatus === "pending") {
        return s !== "completed" && s !== "cancelled";
      }
      if (targetStatus === "unscheduled") {
        return s === "unscheduled" || (!a.scheduledDate && s !== "cancelled" && s !== "completed");
      }
      if (targetStatus === "unassigned" || targetStatus === "scheduled") {
        return isAuditUnassigned(a);
      }
      if (targetStatus === "assigned") return s !== "completed" && s !== "cancelled";
      if (targetStatus === "today") {
        return isAuditToday(a, todayStr, yesterdayStr);
      }
      if (targetStatus === "rescheduled") {
        return Boolean(a.isRescheduled || (a.rescheduledCount && a.rescheduledCount > 0));
      }
      if (targetStatus === "tomorrow") {
        return a.scheduledDate === tomorrowStr && s !== "cancelled" && s !== "completed";
      }
      if (targetStatus === "due") {
        if (schedRange?.from && schedRange?.to && schedRange.from === todayStr && schedRange.to === todayStr) {
          return s === "assigned" && a.scheduledDate === todayStr;
        }
        return isDueAudit(a);
      }
      if (targetStatus === "in-review")
        return s === "in_review" || s === "in-review" || s === "inreview";
      if (targetStatus === "completed") return s === "completed";
      if (targetStatus === "cancelled") return s === "cancelled";
      if (targetStatus === "missed") return isMissedAudit(a) || s === "missed";
      return true;
    });
  }, [scopeFilteredData, rawStatus, urlFilter]);

  const activeRows = displayedRows ?? filteredData;

  const todayDateStr = useMemo(() => format(new Date(), "yyyy-MM-dd"), []);
  const tomorrowDateStr = useMemo(() => format(addDays(new Date(), 1), "yyyy-MM-dd"), []);
  const yesterdayDateStr = useMemo(() => format(subDays(new Date(), 1), "yyyy-MM-dd"), []);

  const activeStatusKey = (rawStatus || urlFilter?.status || "").toLowerCase().trim();

  // All KPI card counts strictly follow the active filters (activeRows), not pagination.
  const pendingCount = useMemo(() => {
    return activeRows.filter((a) => {
      const s = a.status?.toLowerCase();
      return s !== "completed" && s !== "cancelled";
    }).length;
  }, [activeRows]);

  const unscheduledCount = useMemo(() => {
    return activeRows.filter((a) => {
      const s = a.status?.toLowerCase();
      return s === "unscheduled" || (!a.scheduledDate && s !== "cancelled" && s !== "completed");
    }).length;
  }, [activeRows]);

  const unassignedCount = useMemo(() => {
    return activeRows.filter(isAuditUnassigned).length;
  }, [activeRows]);

  const todayCount = useMemo(() => {
    return activeRows.filter((a) => isAuditToday(a, todayDateStr, yesterdayDateStr)).length;
  }, [activeRows, todayDateStr, yesterdayDateStr]);

  const tomorrowCount = useMemo(() => {
    return activeRows.filter((a) => {
      const s = a.status?.toLowerCase();
      return a.scheduledDate === tomorrowDateStr && s !== "cancelled" && s !== "completed";
    }).length;
  }, [activeRows, tomorrowDateStr]);

  const completedCount = useMemo(() => {
    return activeRows.filter((a) => {
      const s = a.status?.toLowerCase();
      return s === "completed";
    }).length;
  }, [activeRows]);

  const handleCardClick = useCallback(
    (statusKey: string) => {
      const next = new URLSearchParams(searchParams);
      const current = (
        searchParams.get("status") ||
        searchParams.get("tab") ||
        urlFilter?.status ||
        ""
      )
        .toLowerCase()
        .trim();
      if (
        current === statusKey.toLowerCase() ||
        (statusKey === "unassigned" && current === "scheduled")
      ) {
        // Toggle off
        next.delete("status");
        next.delete("tab");
        if (urlFilter?.status) {
          const updated = { ...urlFilter };
          delete updated.status;
          if (Object.keys(updated).length > 0) {
            next.set("filter", JSON.stringify(updated));
          } else {
            next.delete("filter");
          }
        }
      } else {
        next.set("status", statusKey);
        next.delete("tab");
        if (urlFilter?.status) {
          const updated = { ...urlFilter, status: statusKey };
          next.set("filter", JSON.stringify(updated));
        }
      }
      setSearchParams(next);
    },
    [searchParams, setSearchParams, urlFilter]
  );

  const dropdownStatusValue = useMemo(() => {
    const s = (rawStatus || urlFilter?.status || "").toLowerCase().trim();
    if (s === "unscheduled") return "unscheduled";
    if (s === "unassigned" || s === "scheduled") return "unassigned";
    if (s === "missed") return "missed";
    if (s === "pending" || s === "assigned") return "pending";
    if (s === "in-review" || s === "in_review" || s === "inreview") return "in-review";
    if (s === "completed") return "completed";
    if (s === "cancelled") return "cancelled";
    return "all";
  }, [rawStatus, urlFilter]);

  const handleStatusDropdownChange = useCallback(
    (val: string) => {
      const next = new URLSearchParams(searchParams);
      if (val === "all") {
        next.delete("status");
        next.delete("tab");
        if (urlFilter?.status) {
          const updated = { ...urlFilter };
          delete updated.status;
          if (Object.keys(updated).length > 0) {
            next.set("filter", JSON.stringify(updated));
          } else {
            next.delete("filter");
          }
        }
      } else {
        next.set("status", val);
        next.delete("tab");
        if (urlFilter?.status) {
          const updated = { ...urlFilter, status: val };
          next.set("filter", JSON.stringify(updated));
        }
      }
      setSearchParams(next);
    },
    [searchParams, setSearchParams, urlFilter]
  );

  const dropdownPmValue = useMemo(() => {
    const pmId = rawPmId || urlFilter?.pmId;
    return pmId ? String(pmId) : "all";
  }, [rawPmId, urlFilter?.pmId]);

  const handlePmDropdownChange = useCallback(
    (val: string) => {
      const next = new URLSearchParams(searchParams);
      if (val === "all") {
        next.delete("pmId");
        if (urlFilter?.pmId) {
          const updated = { ...urlFilter };
          delete updated.pmId;
          if (Object.keys(updated).length > 0) {
            next.set("filter", JSON.stringify(updated));
          } else {
            next.delete("filter");
          }
        }
      } else {
        next.set("pmId", val);
        if (urlFilter?.pmId) {
          const updated = { ...urlFilter, pmId: Number(val) };
          next.set("filter", JSON.stringify(updated));
        }
      }
      setSearchParams(next);
    },
    [searchParams, setSearchParams, urlFilter]
  );

  const activeProformaNum = useMemo(() => {
    const targetProformaId = rawProformaId || urlFilter?.proformaId;
    if (!targetProformaId) return null;
    const match = data?.find((a) => String(a.proforma?.id) === String(targetProformaId));
    return match?.proforma?.proformaNum || targetProformaId;
  }, [data, rawProformaId, urlFilter?.proformaId]);

  const clearAllFilters = useCallback(() => {
    setDisplayedDynamicFilters({});
    setSearchParams({});
  }, [setSearchParams]);

  const clearProformaFilter = useCallback(() => {
    const next = new URLSearchParams(searchParams);
    next.delete("proformaId");
    next.delete("pi");
    if (urlFilter?.proformaId) {
      const updated = { ...urlFilter };
      delete updated.proformaId;
      if (Object.keys(updated).length > 0) {
        next.set("filter", JSON.stringify(updated));
      } else {
        next.delete("filter");
      }
    }
    setSearchParams(next);
  }, [searchParams, setSearchParams, urlFilter]);

  const clearStatusFilter = useCallback(() => {
    const next = new URLSearchParams(searchParams);
    next.delete("status");
    next.delete("tab");
    if (urlFilter?.status) {
      const updated = { ...urlFilter };
      delete updated.status;
      if (Object.keys(updated).length > 0) {
        next.set("filter", JSON.stringify(updated));
      } else {
        next.delete("filter");
      }
    }
    setSearchParams(next);
  }, [searchParams, setSearchParams, urlFilter]);

  const clearPmFilter = useCallback(() => {
    const next = new URLSearchParams(searchParams);
    next.delete("pmId");
    if (urlFilter?.pmId) {
      const updated = { ...urlFilter };
      delete updated.pmId;
      if (Object.keys(updated).length > 0) {
        next.set("filter", JSON.stringify(updated));
      } else {
        next.delete("filter");
      }
    }
    setSearchParams(next);
  }, [searchParams, setSearchParams, urlFilter]);

  const clearDateRangeFilter = useCallback(() => {
    const next = new URLSearchParams(searchParams);
    if (urlFilter) {
      const updated = { ...urlFilter };
      delete updated.scheduledDateRange;
      delete updated.dateRange;
      delete updated.createdDateRange;
      if (Object.keys(updated).length > 0) {
        next.set("filter", JSON.stringify(updated));
      } else {
        next.delete("filter");
      }
    }
    setSearchParams(next);
  }, [searchParams, setSearchParams, urlFilter]);

  const hasActiveFilter = Boolean(
    rawProformaId ||
    urlFilter?.proformaId ||
    (rawStatus && rawStatus.toLowerCase() !== "all") ||
    rawPmId ||
    urlFilter?.pmId ||
    urlFilter?.clientId ||
    urlFilter?.zone ||
    urlFilter?.employeeId ||
    urlFilter?.storeType ||
    urlFilter?.scheduledDateRange ||
    urlFilter?.dateRange ||
    urlFilter?.createdDateRange ||
    (urlFilter?.status && urlFilter.status.toLowerCase() !== "all")
  );

  // Quick Action Handlers
  const handleQuickApprove = (audit: Audit) => {
    setApproveAuditIds([audit.id]);
    setApproveDialogOpen(true);
  };

  const handleQuickReset = (audit: Audit) => {
    setResetAuditIds([audit.id]);
    setResetDialogOpen(true);
  };

  const handleQuickDelete = (audit: Audit) => {
    if (!isPendingAudit(audit)) return;
    setDeleteAuditIds([audit.id]);
    setDeleteDialogOpen(true);
  };

  const handleBulkDelete = () => {
    const pending = selectedAudits.filter(isPendingAudit);
    if (pending.length === 0) return;
    setDeleteAuditIds(pending.map((a) => a.id));
    setDeleteDialogOpen(true);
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

  const columnDefs = useMemo<ColDef<Audit>[]>(() => {
    if (isOyo) {
      return [
        {
          headerName: "ID",
          field: "id",
          minWidth: 80,
          width: 80,
          type: "numericColumn",
          filter: "agNumberColumnFilter",
        },
        {
          headerName: "Party Code",
          field: "store.code",
          minWidth: 120,
          width: 130,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.code || "-",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const code = params.data?.store?.code;
            if (!code) return <span className="text-muted-foreground">-</span>;
            return (
              <span className="font-mono text-xs font-medium text-foreground px-1.5 py-0.5 rounded bg-muted">
                {code}
              </span>
            );
          },
        },
        {
          headerName: "Oyo Name",
          field: "store.name",
          minWidth: 170,
          flex: 1.2,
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
          headerName: "Hotel Name",
          field: "store.hotelName",
          minWidth: 150,
          flex: 1.1,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.hotelName || "-",
        },
        {
          headerName: "Operator",
          field: "store.operator",
          minWidth: 120,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.operator || "-",
        },
        {
          headerName: "Total Rooms",
          field: "store.totalRooms",
          minWidth: 105,
          flex: 0.7,
          type: "numericColumn",
          filter: "agNumberColumnFilter",
          valueFormatter: (params) => (params.value != null ? String(params.value) : "-"),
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
          headerName: "Cluster",
          field: "store.cluster",
          minWidth: 110,
          flex: 0.8,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.cluster || "-",
        },
        {
          headerName: "Hub",
          field: "store.hub",
          minWidth: 110,
          flex: 0.8,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.hub || "-",
        },
        ...(isBusinessHead
          ? [
              {
                headerName: "PM",
                field: "proforma.projectManager.name",
                colId: "pm",
                minWidth: 140,
                flex: 0.9,
                filter: "agTextColumnFilter",
                valueGetter: (params: ValueGetterParams<Audit>) =>
                  params.data?.proforma?.projectManager?.name ||
                  params.data?.projectManagerName ||
                  params.data?.proforma?.projectManager?.email ||
                  "-",
                cellRenderer: (params: ICellRendererParams<Audit>) => {
                  const pm = params.data?.proforma?.projectManager;
                  const name = pm?.name || params.data?.projectManagerName;
                  const email = pm?.email;
                  if (!name && !email) return <span className="text-muted-foreground">-</span>;
                  return (
                    <div className="flex flex-col justify-center h-full truncate">
                      <span className="font-medium truncate">{name || email}</span>
                      {name && email && (
                        <span className="text-[10px] text-muted-foreground truncate">{email}</span>
                      )}
                    </div>
                  );
                },
              },
            ]
          : []),
        {
          headerName: "Status",
          field: "status",
          minWidth: 140,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => {
            if (params.data && isMissedAudit(params.data)) return "Missed";
            const s = params.data?.status?.toLowerCase();
            if (s === "unassigned" || s === "scheduled") return "Unassigned";
            if (s === "assigned" || s === "pending") return "Pending";
            if (s === "in_review" || s === "in-review" || s === "inreview") return "In Review";
            if (s === "completed") return "Completed";
            if (s === "cancelled") return "Cancelled";
            if (s === "unscheduled") return "Unscheduled";
            return s ? s.charAt(0).toUpperCase() + s.slice(1) : "Unscheduled";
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
          minWidth: 195,
          flex: 1.1,
          filter: "agDateColumnFilter",
          cellRenderer: (params: ICellRendererParams<Audit>) => (
            <AuditDateCell
              record={params.data}
              onUpdateDate={handleUpdateAuditDate}
              isUpdating={updatingDateAuditId === params.data?.id}
            />
          ),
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
          minWidth: 160,
          flex: 1.0,
          filter: "agTextColumnFilter",
          valueGetter: (params) => {
            if (params.data?.assignedEmps && params.data.assignedEmps.length > 0) {
              const names = params.data.assignedEmps
                .map((e: any) => e.employee?.name || e.internalAuditor?.name || e.name)
                .filter(Boolean);
              if (names.length > 0) return names.join(", ");
            }
            if (params.data?.internalEmployees && params.data.internalEmployees.length > 0) {
              return params.data.internalEmployees.join(", ");
            }
            if (params.data?.completed?.employee?.name) {
              return params.data.completed.employee.name;
            }
            if (params.data?.completed?.internalAuditor?.name) {
              return params.data.completed.internalAuditor.name;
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
          headerName: "Freelancers",
          colId: "freelancer",
          minWidth: 160,
          flex: 1.0,
          filter: "agTextColumnFilter",
          valueGetter: (params) => {
            if (params.data?.assignedFreelancers && params.data.assignedFreelancers.length > 0) {
              const names = params.data.assignedFreelancers
                .map((f: any) => f.freelancer?.name || f.name)
                .filter(Boolean);
              if (names.length > 0) return names.join(", ");
            }
            if (Array.isArray(params.data?.freelancers) && params.data.freelancers.length > 0) {
              return params.data.freelancers.join(", ");
            }
            if (typeof params.data?.freelancer === "string" && params.data.freelancer) {
              return params.data.freelancer;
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
          headerName: "Vendor",
          colId: "vendor",
          minWidth: 130,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => {
            if (params.data?.vendor?.name) return params.data.vendor.name;
            if (params.data?.assignedVendors && params.data.assignedVendors.length > 0) {
              const names = params.data.assignedVendors
                .map((av: any) => av.vendor?.name || av.name)
                .filter(Boolean);
              if (names.length > 0) return names.join(", ");
            }
            return "-";
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const v =
              params.data?.vendor?.name ||
              params.data?.assignedVendors
                ?.map((av: any) => av.vendor?.name || av.name)
                .filter(Boolean)
                .join(", ");
            if (!v) return <span className="text-muted-foreground">-</span>;
            return <span className="truncate" title={v}>{v}</span>;
          },
        },
        {
          headerName: "Vendor agents",
          colId: "agent",
          minWidth: 130,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => {
            if (params.data?.assignedVars && params.data.assignedVars.length > 0) {
              const names = params.data.assignedVars
                .map((av: any) => av.variable?.name || av.name)
                .filter(Boolean);
              if (names.length > 0) return names.join(", ");
            }
            return "-";
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const agents = params.data?.assignedVars
              ?.map((av: any) => av.variable?.name || av.name)
              .filter(Boolean)
              .join(", ");
            if (!agents) return <span className="text-muted-foreground">-</span>;
            return <span className="truncate" title={agents}>{agents}</span>;
          },
        },
        {
          headerName: "Select vendor agents",
          colId: "vendorAgents",
          minWidth: 195,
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
                to={`/audits?proformaId=${pi.id}`}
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
          minWidth: 185,
          width: 195,
          sortable: false,
          filter: false,
          pinned: "right",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            if (!params.data) return null;
            const audit = params.data;
            const s = audit.status?.toLowerCase();

            let quickBtn = null;
            if (s === "in_review" || s === "in-review" || s === "inreview") {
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
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 text-[11px] px-2 gap-1 text-primary hover:text-primary cursor-pointer"
                  onClick={(e) => {
                    e.stopPropagation();
                    setSelectedAuditId(audit.id);
                  }}
                  title="View audit details"
                >
                  <Info className="w-3 h-3" />
                  Details
                </Button>
                {isPendingAudit(audit) && (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    className="h-7 text-[11px] px-2 gap-1 text-destructive hover:text-destructive hover:bg-destructive/10 cursor-pointer"
                    onClick={(e) => {
                      e.stopPropagation();
                      handleQuickDelete(audit);
                    }}
                    title="Delete audit"
                  >
                    <Trash2 className="w-3 h-3" />
                  </Button>
                )}
              </div>
            );
          },
        },
      ];
    }
    return [
      {
        headerName: "ID",
        field: "id",
        minWidth: 85,
        width: 85,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
      },
      {
        headerName: "Party Code",
        field: "store.code",
        minWidth: 120,
        width: 130,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.code || "-",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const code = params.data?.store?.code;
          if (!code) return <span className="text-muted-foreground">-</span>;
          return (
            <span className="font-mono text-xs font-medium text-foreground px-1.5 py-0.5 rounded bg-muted">
              {code}
            </span>
          );
        },
      },
      {
        headerName: "Party",
        field: "store.name",
        minWidth: 180,
        flex: 1.3,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data?.store) return <span className="text-muted-foreground">-</span>;
          const store = params.data.store;
          return (
            <div className="flex items-center truncate h-full">
              <span className="font-semibold text-foreground truncate">{store.name}</span>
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
      ...(isBusinessHead
        ? [
            {
              headerName: "PM",
              field: "proforma.projectManager.name",
              colId: "pm",
              minWidth: 140,
              flex: 0.9,
              filter: "agTextColumnFilter",
              valueGetter: (params: ValueGetterParams<Audit>) =>
                params.data?.proforma?.projectManager?.name ||
                params.data?.projectManagerName ||
                params.data?.proforma?.projectManager?.email ||
                "-",
              cellRenderer: (params: ICellRendererParams<Audit>) => {
                const pm = params.data?.proforma?.projectManager;
                const name = pm?.name || params.data?.projectManagerName;
                const email = pm?.email;
                if (!name && !email) return <span className="text-muted-foreground">-</span>;
                return (
                  <div className="flex flex-col justify-center h-full truncate">
                    <span className="font-medium truncate">{name || email}</span>
                    {name && email && (
                      <span className="text-[10px] text-muted-foreground truncate">{email}</span>
                    )}
                  </div>
                );
              },
            },
          ]
        : []),
      {
        headerName: "Status",
        field: "status",
        minWidth: 140,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data && isMissedAudit(params.data)) return "Missed";
          const s = params.data?.status?.toLowerCase();
          if (s === "unassigned" || s === "scheduled") return "Unassigned";
          if (s === "assigned" || s === "pending") return "Pending";
          if (s === "in_review" || s === "in-review" || s === "inreview") return "In Review";
          if (s === "completed") return "Completed";
          if (s === "cancelled") return "Cancelled";
          if (s === "unscheduled") return "Unscheduled";
          return s ? s.charAt(0).toUpperCase() + s.slice(1) : "Unscheduled";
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
        minWidth: 195,
        flex: 1.1,
        filter: "agDateColumnFilter",
        cellRenderer: (params: ICellRendererParams<Audit>) => (
          <AuditDateCell
            record={params.data}
            onUpdateDate={handleUpdateAuditDate}
            isUpdating={updatingDateAuditId === params.data?.id}
          />
        ),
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
        minWidth: 160,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.assignedEmps && params.data.assignedEmps.length > 0) {
            const names = params.data.assignedEmps
              .map((e: any) => e.employee?.name || e.internalAuditor?.name || e.name)
              .filter(Boolean);
            if (names.length > 0) return names.join(", ");
          }
          if (params.data?.internalEmployees && params.data.internalEmployees.length > 0) {
            return params.data.internalEmployees.join(", ");
          }
          if (params.data?.completed?.employee?.name) {
            return params.data.completed.employee.name;
          }
          if (params.data?.completed?.internalAuditor?.name) {
            return params.data.completed.internalAuditor.name;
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
        headerName: "Freelancers",
        colId: "freelancer",
        minWidth: 160,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.assignedFreelancers && params.data.assignedFreelancers.length > 0) {
            const names = params.data.assignedFreelancers
              .map((f: any) => f.freelancer?.name || f.name)
              .filter(Boolean);
            if (names.length > 0) return names.join(", ");
          }
          if (Array.isArray(params.data?.freelancers) && params.data.freelancers.length > 0) {
            return params.data.freelancers.join(", ");
          }
          if (typeof params.data?.freelancer === "string" && params.data.freelancer) {
            return params.data.freelancer;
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
        headerName: "Vendor",
        colId: "vendor",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.vendor?.name) return params.data.vendor.name;
          if (params.data?.assignedVendors && params.data.assignedVendors.length > 0) {
            const names = params.data.assignedVendors
              .map((av: any) => av.vendor?.name || av.name)
              .filter(Boolean);
            if (names.length > 0) return names.join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const v =
            params.data?.vendor?.name ||
            params.data?.assignedVendors
              ?.map((av: any) => av.vendor?.name || av.name)
              .filter(Boolean)
              .join(", ");
          if (!v) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={v}>{v}</span>;
        },
      },
      {
        headerName: "Vendor agents",
        colId: "agent",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.assignedVars && params.data.assignedVars.length > 0) {
            const names = params.data.assignedVars
              .map((av: any) => av.variable?.name || av.name)
              .filter(Boolean);
            if (names.length > 0) return names.join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const agents = params.data?.assignedVars
            ?.map((av: any) => av.variable?.name || av.name)
            .filter(Boolean)
            .join(", ");
          if (!agents) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={agents}>{agents}</span>;
        },
      },
      {
        headerName: "Select vendor agents",
        colId: "vendorAgents",
        minWidth: 195,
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
              to={`/audits?proformaId=${pi.id}`}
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
        minWidth: 185,
        width: 195,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data) return null;
          const audit = params.data;
          const s = audit.status?.toLowerCase();

          let quickBtn = null;
          if (s === "in_review" || s === "in-review" || s === "inreview") {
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
                type="button"
                variant="outline"
                size="sm"
                className="h-7 text-[11px] px-2 gap-1 text-primary hover:text-primary cursor-pointer"
                onClick={(e) => {
                  e.stopPropagation();
                  setSelectedAuditId(audit.id);
                }}
                title="View audit details"
              >
                <Info className="w-3 h-3" />
                Details
              </Button>
              {isPendingAudit(audit) && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 text-[11px] px-2 gap-1 text-destructive hover:text-destructive hover:bg-destructive/10 cursor-pointer"
                  onClick={(e) => {
                    e.stopPropagation();
                    handleQuickDelete(audit);
                  }}
                  title="Delete audit"
                >
                  <Trash2 className="w-3 h-3" />
                </Button>
              )}
            </div>
          );
        },
      },
    ];
  },
  [
    isOyo,
    isBusinessHead,
    internalAuditorsData,
    freelancersData,
    vendorsData,
    variablesData,
    handleAssignAudit,
    updatingAuditId,
    handleUpdateAuditDate,
    updatingDateAuditId,
    handleQuickDelete,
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

      {/* Audit KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4">
        <CardWithIcon
          to="#"
          onClick={() => handleCardClick("pending")}
          icon={Clock}
          title="Pending"
          subtitle={pendingCount}
          iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
          iconColorClass="text-indigo-600 dark:text-indigo-400"
          borderAccentClass={cn(
            "hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500 cursor-pointer",
            activeStatusKey === "pending" || activeStatusKey === "assigned" ? "ring-2 ring-indigo-500/50 shadow-md" : ""
          )}
        />
        <CardWithIcon
          to="#"
          onClick={() => handleCardClick("unscheduled")}
          icon={CalendarOff}
          title="Unscheduled"
          subtitle={unscheduledCount}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass={cn(
            "hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500 cursor-pointer",
            activeStatusKey === "unscheduled" ? "ring-2 ring-amber-500/50 shadow-md" : ""
          )}
        />
        <CardWithIcon
          to="#"
          onClick={() => handleCardClick("unassigned")}
          icon={UserPlus}
          title="Unassigned"
          subtitle={unassignedCount}
          iconBgClass="bg-sky-100 dark:bg-sky-950/60"
          iconColorClass="text-sky-600 dark:text-sky-400"
          borderAccentClass={cn(
            "hover:border-sky-400 dark:hover:border-sky-600 border-t-2 border-t-sky-500 cursor-pointer",
            activeStatusKey === "unassigned" || activeStatusKey === "scheduled"
              ? "ring-2 ring-sky-500/50 shadow-md"
              : ""
          )}
        />
        <CardWithIcon
          to="#"
          onClick={() => handleCardClick("today")}
          icon={CalendarCheck}
          title="Today"
          subtitle={todayCount}
          iconBgClass="bg-purple-100 dark:bg-purple-950/60"
          iconColorClass="text-purple-600 dark:text-purple-400"
          borderAccentClass={cn(
            "hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500 cursor-pointer",
            activeStatusKey === "today" ? "ring-2 ring-purple-500/50 shadow-md" : ""
          )}
        />
        <CardWithIcon
          to="#"
          onClick={() => handleCardClick("tomorrow")}
          icon={CalendarDays}
          title="Tomorrow"
          subtitle={tomorrowCount}
          iconBgClass="bg-blue-100 dark:bg-blue-950/60"
          iconColorClass="text-blue-600 dark:text-blue-400"
          borderAccentClass={cn(
            "hover:border-blue-400 dark:hover:border-blue-600 border-t-2 border-t-blue-500 cursor-pointer",
            activeStatusKey === "tomorrow" ? "ring-2 ring-blue-500/50 shadow-md" : ""
          )}
        />
        <CardWithIcon
          to="#"
          onClick={() => handleCardClick("completed")}
          icon={CheckCircle2}
          title="Completed"
          subtitle={completedCount}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass={cn(
            "hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500 cursor-pointer",
            activeStatusKey === "completed" ? "ring-2 ring-emerald-500/50 shadow-md" : ""
          )}
        />
      </div>

      {hasActiveFilter && (
        <div className="flex flex-wrap items-center justify-between p-3 px-4 bg-primary/5 border border-primary/20 rounded-lg text-xs shadow-2xs gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant="outline" className="bg-primary/10 text-primary border-primary/30 font-semibold">
              Filter Active
            </Badge>

            {rawStatus && rawStatus.toLowerCase() !== "all" && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Status: {
                  rawStatus.toLowerCase() === "assigned" || rawStatus.toLowerCase() === "pending"
                    ? "Pending"
                    : rawStatus.toLowerCase() === "in-review" || rawStatus.toLowerCase() === "in_review"
                      ? "In-review"
                      : rawStatus.charAt(0).toUpperCase() + rawStatus.slice(1)
                }
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={clearStatusFilter} />
              </Badge>
            )}

            {activePmName && (
              <Badge variant="secondary" className="gap-1 font-normal">
                PM: {activePmName}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={clearPmFilter} />
              </Badge>
            )}

            {(urlFilter?.scheduledDateRange || urlFilter?.dateRange) && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Scheduled: {(urlFilter.scheduledDateRange || urlFilter.dateRange).from}
                {(urlFilter.scheduledDateRange || urlFilter.dateRange).to &&
                (urlFilter.scheduledDateRange || urlFilter.dateRange).to !== (urlFilter.scheduledDateRange || urlFilter.dateRange).from
                  ? ` to ${(urlFilter.scheduledDateRange || urlFilter.dateRange).to}`
                  : ""}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={clearDateRangeFilter} />
              </Badge>
            )}

            {urlFilter?.createdDateRange && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Created {urlFilter.createdDateRange.to ? `before: ${urlFilter.createdDateRange.to}` : ""}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={clearDateRangeFilter} />
              </Badge>
            )}

            {(rawProformaId || urlFilter?.proformaId) && (
              <Badge variant="secondary" className="gap-1 font-normal font-mono">
                PI: #{activeProformaNum}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={clearProformaFilter} />
              </Badge>
            )}

            {urlFilter?.clientId && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Client: {activeClientName}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={() => removeDynamicFilter("clientId")} />
              </Badge>
            )}

            {urlFilter?.zone && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Zone: {urlFilter.zone}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={() => removeDynamicFilter("zone")} />
              </Badge>
            )}

            {urlFilter?.employeeId && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Auditor: {activeAuditorName}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={() => removeDynamicFilter("employeeId")} />
              </Badge>
            )}

            {urlFilter?.storeType && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Store Type: {urlFilter.storeType}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={() => removeDynamicFilter("storeType")} />
              </Badge>
            )}

            <span className="text-muted-foreground ml-1">
              Showing {activeRows.length} of {data?.length || 0} audit(s)
            </span>
          </div>

          <Button
            variant="ghost"
            size="sm"
            className="h-7 text-xs text-muted-foreground hover:text-foreground gap-1"
            onClick={clearAllFilters}
          >
            <X className="w-3.5 h-3.5" />
            Clear all filters
          </Button>
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-2">
            <div className="flex items-center gap-1.5 text-xs font-medium text-muted-foreground">
              <Filter className="w-3.5 h-3.5 text-muted-foreground" />
              <span>Status:</span>
            </div>
            <Select
              value={dropdownStatusValue}
              onValueChange={handleStatusDropdownChange}
            >
              <SelectTrigger className="w-[160px] h-9 text-xs">
                <SelectValue placeholder="All Statuses" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="all">All</SelectItem>
                <SelectItem value="unscheduled">Unscheduled</SelectItem>
                <SelectItem value="unassigned">Unassigned</SelectItem>
                <SelectItem value="missed">Missed</SelectItem>
                <SelectItem value="pending">Pending</SelectItem>
                <SelectItem value="in-review">In-review</SelectItem>
                <SelectItem value="completed">Completed</SelectItem>
                <SelectItem value="cancelled">Cancelled</SelectItem>
              </SelectContent>
            </Select>
          </div>

          {isBusinessHead && (
            <div className="flex items-center gap-2">
              <div className="flex items-center gap-1.5 text-xs font-medium text-muted-foreground">
                <Users className="w-3.5 h-3.5 text-muted-foreground" />
                <span>PM:</span>
              </div>
              <Select
                value={dropdownPmValue}
                onValueChange={handlePmDropdownChange}
              >
                <SelectTrigger className="w-[170px] h-9 text-xs">
                  <SelectValue placeholder="All PMs" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All PMs</SelectItem>
                  {projectManagersData.map((pm: any) => (
                    <SelectItem key={pm.id} value={String(pm.id)}>
                      {pm.name || pm.email || `PM #${pm.id}`}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          )}

          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <Button variant="outline" size="sm" className="h-9 gap-1.5 text-xs cursor-pointer">
                <Filter className="h-3.5 w-3.5 text-muted-foreground" />
                <span>Add filter</span>
              </Button>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="start" className="w-48">
              <DropdownMenuItem
                className="text-xs flex items-center justify-between cursor-pointer"
                onClick={() => toggleDynamicFilter("clientId")}
              >
                <span>Client</span>
                {displayedDynamicFilters.clientId && <Check className="h-3.5 w-3.5 text-primary" />}
              </DropdownMenuItem>
              <DropdownMenuItem
                className="text-xs flex items-center justify-between cursor-pointer"
                onClick={() => toggleDynamicFilter("zone")}
              >
                <span>Zone</span>
                {displayedDynamicFilters.zone && <Check className="h-3.5 w-3.5 text-primary" />}
              </DropdownMenuItem>
              <DropdownMenuItem
                className="text-xs flex items-center justify-between cursor-pointer"
                onClick={() => toggleDynamicFilter("employeeId")}
              >
                <span>Internal Auditor</span>
                {displayedDynamicFilters.employeeId && <Check className="h-3.5 w-3.5 text-primary" />}
              </DropdownMenuItem>
              <DropdownMenuItem
                className="text-xs flex items-center justify-between cursor-pointer"
                onClick={() => toggleDynamicFilter("storeType")}
              >
                <span>Store Type</span>
                {displayedDynamicFilters.storeType && <Check className="h-3.5 w-3.5 text-primary" />}
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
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

      {hasAnyDynamicFilterDisplayed && (
        <div className="flex flex-wrap items-center gap-2.5 p-2 px-3 bg-muted/30 border border-border/60 rounded-lg text-xs shadow-2xs">
          <span className="text-xs font-semibold text-muted-foreground mr-1">Active Filters:</span>

          {displayedDynamicFilters.clientId && (
            <div className="flex items-center gap-1.5 bg-background pl-2.5 pr-1 py-1 rounded-md border border-border shadow-2xs">
              <span className="text-xs text-muted-foreground font-medium">Client:</span>
              <Popover open={clientComboOpen} onOpenChange={setClientComboOpen}>
                <PopoverTrigger asChild>
                  <Button
                    variant="outline"
                    role="combobox"
                    size="sm"
                    className="w-[180px] h-7 text-xs justify-between font-normal"
                  >
                    <span className="truncate">{activeClientName || "All clients"}</span>
                    <ChevronsUpDown className="ml-1 h-3 w-3 shrink-0 opacity-50" />
                  </Button>
                </PopoverTrigger>
                <PopoverContent className="w-[220px] p-0" align="start">
                  <Command>
                    <CommandInput placeholder="Search client..." className="h-8 text-xs" />
                    <CommandList className="max-h-56">
                      <CommandEmpty>No client found.</CommandEmpty>
                      <CommandGroup>
                        <CommandItem
                          value="__all__"
                          onSelect={() => {
                            updateUrlFilter("clientId", null);
                            setClientComboOpen(false);
                          }}
                          className="text-xs cursor-pointer"
                        >
                          <Check className={cn("mr-2 h-3.5 w-3.5", !urlFilter?.clientId ? "opacity-100" : "opacity-0")} />
                          All Clients
                        </CommandItem>
                        {clientsData.map((c: any) => (
                          <CommandItem
                            key={c.id}
                            value={`${c.name}__${c.id}`}
                            onSelect={() => {
                              updateUrlFilter("clientId", c.id);
                              setClientComboOpen(false);
                            }}
                            className="text-xs cursor-pointer"
                          >
                            <Check
                              className={cn(
                                "mr-2 h-3.5 w-3.5",
                                Number(urlFilter?.clientId) === c.id ? "opacity-100" : "opacity-0"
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
              <Button
                variant="ghost"
                size="sm"
                className="h-6 w-6 p-0 text-muted-foreground hover:text-foreground rounded-full"
                onClick={() => removeDynamicFilter("clientId")}
                title="Remove client filter"
              >
                <X className="h-3 w-3" />
              </Button>
            </div>
          )}

          {displayedDynamicFilters.zone && (
            <div className="flex items-center gap-1.5 bg-background pl-2.5 pr-1 py-1 rounded-md border border-border shadow-2xs">
              <span className="text-xs text-muted-foreground font-medium">Zone:</span>
              <Select
                value={urlFilter?.zone || "all"}
                onValueChange={(val) => updateUrlFilter("zone", val === "all" ? null : val)}
              >
                <SelectTrigger className="w-[140px] h-7 text-xs">
                  <SelectValue placeholder="All Zones" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All Zones</SelectItem>
                  {zoneChoices.map((z) => (
                    <SelectItem key={z.id} value={z.id}>
                      {z.name}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Button
                variant="ghost"
                size="sm"
                className="h-6 w-6 p-0 text-muted-foreground hover:text-foreground rounded-full"
                onClick={() => removeDynamicFilter("zone")}
                title="Remove zone filter"
              >
                <X className="h-3 w-3" />
              </Button>
            </div>
          )}

          {displayedDynamicFilters.employeeId && (
            <div className="flex items-center gap-1.5 bg-background pl-2.5 pr-1 py-1 rounded-md border border-border shadow-2xs">
              <span className="text-xs text-muted-foreground font-medium">Auditor:</span>
              <Popover open={auditorComboOpen} onOpenChange={setAuditorComboOpen}>
                <PopoverTrigger asChild>
                  <Button
                    variant="outline"
                    role="combobox"
                    size="sm"
                    className="w-[180px] h-7 text-xs justify-between font-normal"
                  >
                    <span className="truncate">{activeAuditorName || "All auditors"}</span>
                    <ChevronsUpDown className="ml-1 h-3 w-3 shrink-0 opacity-50" />
                  </Button>
                </PopoverTrigger>
                <PopoverContent className="w-[220px] p-0" align="start">
                  <Command>
                    <CommandInput placeholder="Search auditor..." className="h-8 text-xs" />
                    <CommandList className="max-h-56">
                      <CommandEmpty>No auditor found.</CommandEmpty>
                      <CommandGroup>
                        <CommandItem
                          value="__all__"
                          onSelect={() => {
                            updateUrlFilter("employeeId", null);
                            setAuditorComboOpen(false);
                          }}
                          className="text-xs cursor-pointer"
                        >
                          <Check className={cn("mr-2 h-3.5 w-3.5", !urlFilter?.employeeId ? "opacity-100" : "opacity-0")} />
                          All Auditors
                        </CommandItem>
                        {internalAuditorsData.map((aud: any) => (
                          <CommandItem
                            key={aud.id}
                            value={`${aud.name} ${aud.employeeCode || ""}__${aud.id}`}
                            onSelect={() => {
                              updateUrlFilter("employeeId", aud.id);
                              setAuditorComboOpen(false);
                            }}
                            className="text-xs cursor-pointer"
                          >
                            <Check
                              className={cn(
                                "mr-2 h-3.5 w-3.5",
                                Number(urlFilter?.employeeId) === aud.id ? "opacity-100" : "opacity-0"
                              )}
                            />
                            <span className="truncate">{aud.name}</span>
                          </CommandItem>
                        ))}
                      </CommandGroup>
                    </CommandList>
                  </Command>
                </PopoverContent>
              </Popover>
              <Button
                variant="ghost"
                size="sm"
                className="h-6 w-6 p-0 text-muted-foreground hover:text-foreground rounded-full"
                onClick={() => removeDynamicFilter("employeeId")}
                title="Remove auditor filter"
              >
                <X className="h-3 w-3" />
              </Button>
            </div>
          )}

          {displayedDynamicFilters.storeType && (
            <div className="flex items-center gap-1.5 bg-background pl-2.5 pr-1 py-1 rounded-md border border-border shadow-2xs">
              <span className="text-xs text-muted-foreground font-medium">Store Type:</span>
              <Select
                value={urlFilter?.storeType || "all"}
                onValueChange={(val) => updateUrlFilter("storeType", val === "all" ? null : val)}
              >
                <SelectTrigger className="w-[170px] h-7 text-xs">
                  <SelectValue placeholder="All Store Types" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All Store Types</SelectItem>
                  {storeTypeChoices.map((st) => (
                    <SelectItem key={st.id} value={st.id}>
                      {st.name}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Button
                variant="ghost"
                size="sm"
                className="h-6 w-6 p-0 text-muted-foreground hover:text-foreground rounded-full"
                onClick={() => removeDynamicFilter("storeType")}
                title="Remove store type filter"
              >
                <X className="h-3 w-3" />
              </Button>
            </div>
          )}
        </div>
      )}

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
                    variant="outline"
                    size="sm"
                    className="h-8 text-xs gap-1.5 border-rose-300 text-rose-700 hover:text-rose-800 hover:bg-rose-50 dark:hover:bg-rose-950/40"
                    onClick={handleBulkCancel}
                  >
                    <Ban className="w-3.5 h-3.5" />
                    Cancel Selected
                  </Button>
                )}

                {selectedAudits.some(isPendingAudit) && (
                  <Button
                    variant="destructive"
                    size="sm"
                    className="h-8 text-xs gap-1.5"
                    onClick={handleBulkDelete}
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    Delete Selected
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
              suppressCellFocus={true}
              rowSelection={{ mode: "multiRow", headerCheckbox: true }}
              rowClassRules={{
                "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10]": (params) =>
                  isTomorrowOrDayAfter(params.data?.scheduledDate),
                "bg-rose-500/[0.08] hover:bg-rose-500/[0.14] dark:bg-rose-500/[0.10]": (params) =>
                  Boolean(params.data && isMissedAudit(params.data)),
              }}
              pagination={true}
              paginationPageSize={50}
              paginationPageSizeSelector={[10, 20, 50, 100]}
              enableCellTextSelection={true}
              animateRows={true}
              loading={isPending}
              onGridReady={onGridReady}
              onFilterChanged={handleFilterChanged}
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
              Showing {activeRows.length} of {data?.length || 0} audit(s)
            </span>
          </div>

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

      {/* Delete Audit Confirmation Dialog */}
      <DeleteAuditDialog
        open={deleteDialogOpen}
        onClose={() => setDeleteDialogOpen(false)}
        ids={deleteAuditIds}
        onSuccess={() => {
          setDeleteDialogOpen(false);
          clearSelection();
          refetch();
        }}
      />
    </div>
  );
};
