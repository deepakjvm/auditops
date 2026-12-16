import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { getAuditCity } from "@/lib/auditLocation";
import { Link, useSearchParams } from "react-router";
import { useDataProvider, useGetIdentity, useGetList, usePermissions } from "ra-core";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  GridApi,
  GridReadyEvent,
  ModuleRegistry,
  RowDoubleClickedEvent,
} from "ag-grid-community";
import {
  Building2,
  CalendarCheck,
  CalendarDays,
  CalendarOff,
  Check,
  CheckCircle2,
  ChevronsUpDown,
  Clock,
  Download,
  FileEdit,
  Filter,
  RefreshCw,
  Trash2,
  UserPlus,
  Users,
  Upload,
  X,
} from "lucide-react";
import { addDays, format, parseISO, subDays } from "date-fns";
import { exportAuditsCsv, fetchAllListRecords } from "@/lib/exportUtils";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";
import { toast } from "sonner";
import { cn } from "@/lib/utils";

import { Breadcrumb } from "@/components/admin";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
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

import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AuditUpdateSheet } from "../audits/AuditUpdateSheet";
import { AuditFieldActivitySheet } from "../audits/AuditFieldActivitySheet";
import { DeleteAuditDialog } from "../audits/DeleteAuditDialog";
import { getScheduledDaysDiff, isTomorrowOrDayAfter } from "../audits/scheduledUtils";
import { CardWithIcon } from "../dashboard/CardWithIcon";
import { apiUrl, httpClient } from "../dataProvider";
import { formatStoreType } from "@/lib/formatters";
import type { Audit } from "../types";
import {
  useAuditColumnDefs,
  hasAuditAssignee,
  isMissedAudit,
  downloadUpdateTemplate,
} from "./useAuditColumnDefs";
import {
  areDateModelsEquivalent,
  areTextModelsEquivalent,
  getDesiredScheduledDateGridFilter,
  getDesiredStatusGridFilter,
  normalizeStatusKeyForGrid,
  resolveDateRangeFromGridModel,
  resolveEntityIdFromTextModel,
  resolveStatusFromGridModel,
} from "./auditGridFilterSync";

// Register AG Grid Community Modules
ModuleRegistry.registerModules([AllCommunityModule]);

const isAuditUnassigned = (a: Audit): boolean => {
  const s = a.status?.toLowerCase();
  if (
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review"
  ) {
    return false;
  }
  return !hasAuditAssignee(a);
};

const isAuditToday = (a: Audit, todayStr: string): boolean => {
  const s = a.status?.toLowerCase();
  if (s === "cancelled" || s === "completed") return false;
  return a.scheduledDate === todayStr;
};

const isDueAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (
    !hasAuditAssignee(audit) ||
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review"
  ) {
    return false;
  }
  const diff = getScheduledDaysDiff(audit.scheduledDate);
  return diff != null && diff <= 0;
};

const isDeletableAudit = (
  audit?: Audit | { status?: string | null; completed?: any } | null
): boolean => {
  if (!audit) return false;
  if ("completed" in audit && audit.completed) return false;
  const s = audit.status?.toLowerCase().trim();
  return s !== "completed";
};

export interface AuditsList2Props {
  forceIsOyo?: boolean;
}

export const AuditsList2 = ({ forceIsOyo }: AuditsList2Props) => {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const { data: identity } = useGetIdentity();
  const { permissions } = usePermissions();
  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    identity?.role === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));

  const rawStatus = searchParams.get("status") || searchParams.get("tab");
  const rawProformaId = searchParams.get("proformaId") || searchParams.get("pi");
  const rawPmId = searchParams.get("pmId");
  const rawClientId = searchParams.get("clientId");
  const rawIsOyo = searchParams.get("isOyo");
  const rawFilter = searchParams.get("filter");
  const rawIdParam = searchParams.get("id");
  const rawNeedsAttention = searchParams.get("needsAttention");

  const urlFilter = useMemo<Record<string, any> | null>(() => {
    if (!rawFilter) return null;
    try {
      return JSON.parse(rawFilter);
    } catch {
      return null;
    }
  }, [rawFilter]);

  const isOyo =
    forceIsOyo !== undefined
      ? forceIsOyo
      : Boolean(identity?.isOyo) || rawIsOyo === "true" || Boolean(urlFilter?.isOyo);

  const targetAuditId = useMemo(() => {
    if (rawIdParam && !isNaN(Number(rawIdParam))) {
      return Number(rawIdParam);
    }
    if (urlFilter?.id && !isNaN(Number(urlFilter.id))) {
      return Number(urlFilter.id);
    }
    if (urlFilter?.auditId && !isNaN(Number(urlFilter.auditId))) {
      return Number(urlFilter.auditId);
    }
    return null;
  }, [rawIdParam, urlFilter]);

  // Selection state
  const [selectedAudits, setSelectedAudits] = useState<Audit[]>([]);
  const [gridApi, setGridApi] = useState<GridApi<Audit> | null>(null);
  const [displayedRows, setDisplayedRows] = useState<Audit[] | null>(null);
  const [hasGridAuditorFilter, setHasGridAuditorFilter] = useState(false);
  const isSyncingToGridRef = useRef(false);
  const { gridFilters, syncGridFilters, resetGridFilters } = useServerGridFilters({
    debounceMs: 200,
  });
  const { sort, syncGridSort } = useServerGridSort({
    field: "scheduledDate",
    order: "DESC",
  });

  // Modal / Drawer states
  const rawAuditId = searchParams.get("auditId");
  const urlAuditId = useMemo(() => {
    if (!rawAuditId) return null;
    const parsed = Number(rawAuditId);
    return !isNaN(parsed) ? parsed : null;
  }, [rawAuditId]);

  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(() => urlAuditId);
  const [updateSheetAuditId, setUpdateSheetAuditId] = useState<number | null>(null);
  const [fieldActivityAuditId, setFieldActivityAuditId] = useState<number | null>(null);

  useEffect(() => {
    if (urlAuditId) {
      if (urlAuditId !== selectedAuditId) {
        setSelectedAuditId(urlAuditId);
      }
    } else if (selectedAuditId !== null && !urlAuditId) {
      setSelectedAuditId(null);
    }
  }, [urlAuditId]);

  const openAuditDetails = useCallback((id: number | string) => {
    const numId = Number(id);
    setSelectedAuditId(numId);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set("auditId", String(id));
      return next;
    });
  }, [setSearchParams]);

  const openAuditUpdate = useCallback((id: number | string) => {
    setUpdateSheetAuditId(Number(id));
  }, []);

  const openFieldActivity = useCallback((id: number | string) => {
    setFieldActivityAuditId(Number(id));
  }, []);

  // Delete Dialog
  const [deleteDialogOpen, setDeleteDialogOpen] = useState(false);
  const [deleteAuditIds, setDeleteAuditIds] = useState<(number | string)[]>([]);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const dataProvider = useDataProvider();
  const activeStatusKey = (rawStatus || urlFilter?.status || "").toLowerCase().trim();

  const auditFilter = useMemo(() => {
    const f: Record<string, any> = {};
    if (targetAuditId != null) {
      f.id = targetAuditId;
    }
    if (rawNeedsAttention) {
      f.needsAttention = rawNeedsAttention;
    }
    if (forceIsOyo !== undefined) {
      f.isOyo = forceIsOyo;
    } else if (rawIsOyo === "true" || rawIsOyo === "false") {
      f.isOyo = rawIsOyo === "true";
    } else if (urlFilter?.isOyo !== undefined) {
      f.isOyo = Boolean(urlFilter.isOyo);
    } else if (isBusinessHead) {
      f.isOyo = false;
    }
    if (rawProformaId) {
      f.proformaId = Number(rawProformaId);
    } else if (urlFilter?.proformaId) {
      f.proformaId = Number(urlFilter.proformaId);
    }
    if (rawPmId) {
      f.pmId = Number(rawPmId);
    } else if (urlFilter?.pmId) {
      f.pmId = Number(urlFilter.pmId);
    }
    if (rawClientId) {
      f.clientId = Number(rawClientId);
    } else if (urlFilter?.clientId) {
      f.clientId = Number(urlFilter.clientId);
    }
    if (urlFilter?.zone) {
      f.zone = String(urlFilter.zone).trim();
    }
    if (urlFilter?.employeeId) {
      f.employeeId = Number(urlFilter.employeeId);
    }
    if (!isOyo && urlFilter?.storeType) {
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
  }, [
    targetAuditId,
    rawNeedsAttention,
    rawIsOyo,
    rawProformaId,
    rawPmId,
    rawClientId,
    urlFilter,
    isOyo,
    forceIsOyo,
    isBusinessHead,
  ]);

  const effectiveFilter = useMemo(() => {
    if (!gridFilters) return auditFilter;
    return {
      ...auditFilter,
      gridFilters,
    };
  }, [auditFilter, gridFilters]);

  const listFilter = useMemo(() => {
    if (!activeStatusKey || activeStatusKey === "all") {
      return effectiveFilter;
    }
    return {
      ...effectiveFilter,
      status: activeStatusKey,
    };
  }, [effectiveFilter, activeStatusKey]);

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    50,
    JSON.stringify({ listFilter, sort })
  );

  const { data, total, isPending, isFetching, refetch: refetchList } = useGetList<Audit>("audits", {
    pagination: { page, perPage },
    sort,
    filter: listFilter,
  });

  const kpisQueryString = useMemo(() => {
    const params = new URLSearchParams();
    if (Object.keys(effectiveFilter).length > 0) {
      params.set("filter", JSON.stringify(effectiveFilter));
    }
    if (effectiveFilter.pmId != null) {
      params.set("pmId", String(effectiveFilter.pmId));
    }
    if (effectiveFilter.isOyo !== undefined) {
      params.set("isOyo", String(effectiveFilter.isOyo));
    }
    const qs = params.toString();
    return qs ? `?${qs}` : "";
  }, [effectiveFilter]);

  const { data: kpisData, refetch: refetchKpis } = useQuery({
    queryKey: ["auditsKpis", auditFilter],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/audits/kpis${kpisQueryString}`);
      return json as {
        pendingCount: number;
        unscheduledCount: number;
        unassignedCount: number;
        todayCount: number;
        tomorrowCount: number;
        completedCount: number;
      };
    },
  });

  const refetch = useCallback(() => {
    refetchList();
    refetchKpis();
  }, [refetchList, refetchKpis]);

  const closeAuditDetails = useCallback(() => {
    setSelectedAuditId(null);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.delete("auditId");
      return next;
    }, { replace: true });
    refetch();
  }, [setSearchParams, refetch]);

  const { data: projectManagersData = [] } = useGetList(
    "project-managers",
    {
      pagination: { page: 1, perPage: 100 },
    },
    { enabled: isBusinessHead }
  );

  const visibleProjectManagers = useMemo(() => {
    if (!projectManagersData?.length) return [];
    return projectManagersData.filter((pm: any) =>
      isOyo ? Boolean(pm.isOyo) : !Boolean(pm.isOyo)
    );
  }, [projectManagersData, isOyo]);

  const { data: clientsData = [] } = useGetList(
    "clients",
    {
      pagination: { page: 1, perPage: 1000 },
      sort: { field: "name", order: "ASC" },
      filter: !isBusinessHead ? { managedByMe: true } : {},
    },
    { enabled: !isOyo }
  );

  const visibleClients = useMemo(() => {
    if (isBusinessHead) return clientsData;
    const map = new Map<number, any>();
    for (const c of clientsData) {
      if (c && c.id) map.set(c.id, c);
    }
    if (data && Array.isArray(data)) {
      for (const a of data) {
        const client = a.store?.brand?.client || a.proforma?.client;
        if (client && client.id && !map.has(client.id)) {
          map.set(client.id, client);
        }
      }
    }
    return Array.from(map.values()).sort((a, b) =>
      (a.name || "").localeCompare(b.name || "")
    );
  }, [isBusinessHead, clientsData, data]);

  const activePmId = rawPmId ? Number(rawPmId) : urlFilter?.pmId ? Number(urlFilter.pmId) : null;

  const resolvedPmLabel = useMemo<string | null | undefined>(() => {
    if (!activePmId) return null;
    const match = projectManagersData?.find((p: any) => p.id === activePmId);
    return match ? match.name || match.email || undefined : undefined;
  }, [projectManagersData, activePmId]);

  const activePmName = useMemo(() => {
    if (!activePmId) return null;
    return resolvedPmLabel || `PM #${activePmId}`;
  }, [activePmId, resolvedPmLabel]);

  const activeClientId = rawClientId
    ? Number(rawClientId)
    : urlFilter?.clientId
      ? Number(urlFilter.clientId)
      : null;

  const resolvedClientName = useMemo<string | null | undefined>(() => {
    if (!activeClientId) return null;
    const match =
      visibleClients?.find((c: any) => c.id === activeClientId) ||
      clientsData?.find((c: any) => c.id === activeClientId);
    return match?.name || undefined;
  }, [visibleClients, clientsData, activeClientId]);

  const activeClientName = useMemo(() => {
    if (!activeClientId) return null;
    return resolvedClientName || `Client #${activeClientId}`;
  }, [activeClientId, resolvedClientName]);



  const [displayedDynamicFilters, setDisplayedDynamicFilters] = useState<Record<string, boolean>>(() => {
    const init: Record<string, boolean> = {};
    if (urlFilter?.zone) init.zone = true;
    if (urlFilter?.employeeId) init.employeeId = true;
    if (!isOyo && urlFilter?.storeType) init.storeType = true;
    return init;
  });

  const [clientComboOpen, setClientComboOpen] = useState(false);
  const [auditorComboOpen, setAuditorComboOpen] = useState(false);

  const isAuditorFilterNeeded = Boolean(
    displayedDynamicFilters.employeeId ||
      urlFilter?.employeeId ||
      auditorComboOpen ||
      hasGridAuditorFilter
  );

  const { data: internalAuditorsData = [] } = useGetList(
    "internal-auditors",
    {
      pagination: { page: 1, perPage: 1000 },
      sort: { field: "name", order: "ASC" },
      filter: { includePms: true },
    },
    {
      enabled: isAuditorFilterNeeded,
      staleTime: 5 * 60_000,
    }
  );

  const activeAuditorId = urlFilter?.employeeId ? Number(urlFilter.employeeId) : null;

  const resolvedAuditorName = useMemo<string | null | undefined>(() => {
    if (!activeAuditorId) return null;
    const match = internalAuditorsData?.find((ia: any) => ia.id === activeAuditorId);
    return match?.name || undefined;
  }, [internalAuditorsData, activeAuditorId]);

  const activeAuditorName = useMemo(() => {
    if (!activeAuditorId) return null;
    return resolvedAuditorName || `Auditor #${activeAuditorId}`;
  }, [activeAuditorId, resolvedAuditorName]);

  const zoneChoices = useMemo(() => {
    const defaults = ["North", "South", "East", "West", "Central", "North East"];
    const set = new Set(defaults);
    if (data) {
      data.forEach((a) => {
        const z = getAuditCity(a)?.zone;
        if (z && z.trim()) {
          set.add(z.trim());
        }
      });
    }
    return Array.from(set).map((name) => ({ id: name, name }));
  }, [data]);

  const storeTypeChoices = useMemo(
    () => [
      { id: "STORE", name: "Store" },
      { id: "DISTRIBUTOR", name: "Distributor" },
      { id: "WAREHOUSE", name: "Warehouse" },
    ],
    []
  );

  useEffect(() => {
    if (!urlFilter) return;
    setDisplayedDynamicFilters((prev) => {
      let changed = false;
      const next = { ...prev };
      const keys = isOyo ? ["zone", "employeeId"] : ["zone", "employeeId", "storeType"];
      for (const k of keys) {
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


  const [updatingDateAuditId, setUpdatingDateAuditId] = useState<number | null>(null);

  const handleUpdateAuditDate = useCallback(
    async (auditId: number, dateStr: string, reason?: string) => {
      if (isBusinessHead) {
        toast.error("Business Heads have view-only access to audits");
        return;
      }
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
          queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/reschedulings"] }),
          queryClient.invalidateQueries({ queryKey: ["reschedulings"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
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
      const api = event.api;

      // Skip writing AG Grid models back to URL when updates originated from top filter -> grid sync
      if (!isSyncingToGridRef.current) {
        const idFilterModel = api.getColumnFilterModel("id") as { filter?: number | string } | null;
        const auditorFilterModel = api.getColumnFilterModel("auditor");
        setHasGridAuditorFilter(Boolean(auditorFilterModel));

        const statusModel = api.getColumnFilterModel("status");
        const clientModel = !isOyo ? api.getColumnFilterModel("store.brand.client.name") : undefined;
        const pmModel = isBusinessHead ? api.getColumnFilterModel("pm") : undefined;
        const schedModel = api.getColumnFilterModel("scheduledDate");

        const resolvedStatus =
          rawNeedsAttention === "unscheduled7Days" && !activeStatusKey
            ? undefined
            : resolveStatusFromGridModel(statusModel);

        const clientList = visibleClients?.length ? visibleClients : clientsData;
        const resolvedClientId = !isOyo
          ? resolveEntityIdFromTextModel(
              clientModel,
              clientList,
              (c: any) => [c?.name],
              (c: any) => c?.id
            )
          : undefined;

        const resolvedPmId = isBusinessHead
          ? resolveEntityIdFromTextModel(
              pmModel,
              projectManagersData,
              (p: any) => [p?.name, p?.email],
              (p: any) => p?.id
            )
          : undefined;

        const resolvedAuditorId = internalAuditorsData.length
          ? resolveEntityIdFromTextModel(
              auditorFilterModel,
              internalAuditorsData,
              (ia: any) => [ia?.name],
              (ia: any) => ia?.id
            )
          : auditorFilterModel === null
            ? null
            : undefined;

        const allowSchedSync =
          rawNeedsAttention !== "unassigned2Days" && activeStatusKey !== "today";
        const resolvedSchedRange = allowSchedSync
          ? resolveDateRangeFromGridModel(schedModel)
          : undefined;

        let nextClearedNeedsAttention = false;
        if (rawNeedsAttention === "unassigned2Days") {
          const mandaysModel = api.getColumnFilterModel("mandays");
          if (!schedModel && !mandaysModel) {
            nextClearedNeedsAttention = true;
          }
        } else if (rawNeedsAttention === "unscheduled7Days") {
          const createdModel = api.getColumnFilterModel("createdAt");
          if (!statusModel && !createdModel) {
            nextClearedNeedsAttention = true;
          }
        }

        const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");

        setSearchParams(
          (prev) => {
            const next = new URLSearchParams(prev);
            let changed = false;

            let filterObj: Record<string, any> = {};
            let filterObjChanged = false;
            try {
              const rawF = next.get("filter");
              if (rawF) filterObj = JSON.parse(rawF);
            } catch {}

            // Sync AG Grid id column filter back to URL
            const currentUrlId = next.get("id");
            if (!idFilterModel && currentUrlId) {
              next.delete("id");
              changed = true;
            } else if (
              idFilterModel &&
              idFilterModel.filter != null &&
              String(idFilterModel.filter) !== currentUrlId
            ) {
              next.set("id", String(idFilterModel.filter));
              changed = true;
            }

            if (nextClearedNeedsAttention && next.has("needsAttention")) {
              next.delete("needsAttention");
              changed = true;
            }

            // Sync Status column filter
            const currentTopStatus = normalizeStatusKeyForGrid(
              next.get("status") || next.get("tab") || filterObj.status
            );
            if (resolvedStatus === null) {
              if (currentTopStatus && getDesiredStatusGridFilter(currentTopStatus) !== null) {
                next.delete("status");
                next.delete("tab");
                if (filterObj.status !== undefined) {
                  delete filterObj.status;
                  filterObjChanged = true;
                }
                changed = true;
              }
            } else if (resolvedStatus && resolvedStatus !== currentTopStatus) {
              next.set("status", resolvedStatus);
              next.delete("tab");
              if (filterObj.status !== undefined) {
                filterObj.status = resolvedStatus;
                filterObjChanged = true;
              }
              changed = true;
            }

            // Sync Client column filter (!isOyo)
            if (!isOyo) {
              const currentClientId =
                next.get("clientId") ||
                (filterObj.clientId != null ? String(filterObj.clientId) : "");
              if (resolvedClientId === null) {
                if (currentClientId) {
                  next.delete("clientId");
                  if (filterObj.clientId !== undefined) {
                    delete filterObj.clientId;
                    filterObjChanged = true;
                  }
                  changed = true;
                }
              } else if (resolvedClientId && resolvedClientId !== currentClientId) {
                next.set("clientId", resolvedClientId);
                if (filterObj.clientId !== undefined) {
                  filterObj.clientId = Number(resolvedClientId);
                  filterObjChanged = true;
                }
                changed = true;
              }
            }

            // Sync PM column filter (isBusinessHead)
            if (isBusinessHead) {
              const currentPmId =
                next.get("pmId") || (filterObj.pmId != null ? String(filterObj.pmId) : "");
              if (resolvedPmId === null) {
                if (currentPmId) {
                  next.delete("pmId");
                  if (filterObj.pmId !== undefined) {
                    delete filterObj.pmId;
                    filterObjChanged = true;
                  }
                  changed = true;
                }
              } else if (resolvedPmId && resolvedPmId !== currentPmId) {
                next.set("pmId", resolvedPmId);
                if (filterObj.pmId !== undefined) {
                  filterObj.pmId = Number(resolvedPmId);
                  filterObjChanged = true;
                }
                changed = true;
              }
            }

            // Sync Internal Auditor column filter
            const currentEmployeeId =
              filterObj.employeeId != null ? String(filterObj.employeeId) : "";
            if (resolvedAuditorId === null) {
              if (currentEmployeeId) {
                delete filterObj.employeeId;
                filterObjChanged = true;
                changed = true;
              }
            } else if (resolvedAuditorId && resolvedAuditorId !== currentEmployeeId) {
              filterObj.employeeId = Number(resolvedAuditorId);
              filterObjChanged = true;
              changed = true;
            }

            // Sync Audit Date column filter
            const currentRange = filterObj.scheduledDateRange || filterObj.dateRange;
            const currentRangeFrom = currentRange?.from || undefined;
            const currentRangeTo = currentRange?.to || undefined;
            const latestTopStatus = normalizeStatusKeyForGrid(
              next.get("status") || next.get("tab") || filterObj.status
            );
            if (resolvedSchedRange === null) {
              if (
                filterObj.scheduledDateRange !== undefined ||
                filterObj.dateRange !== undefined
              ) {
                delete filterObj.scheduledDateRange;
                delete filterObj.dateRange;
                filterObjChanged = true;
                changed = true;
              }
              if (latestTopStatus === "tomorrow") {
                next.delete("status");
                next.delete("tab");
                if (filterObj.status !== undefined) {
                  delete filterObj.status;
                  filterObjChanged = true;
                }
                changed = true;
              }
            } else if (resolvedSchedRange !== undefined) {
              const matchesTomorrow =
                latestTopStatus === "tomorrow" &&
                resolvedSchedRange.from === tomorrowStr &&
                resolvedSchedRange.to === tomorrowStr;
              if (!matchesTomorrow) {
                if (latestTopStatus === "tomorrow") {
                  next.delete("status");
                  next.delete("tab");
                  if (filterObj.status !== undefined) {
                    delete filterObj.status;
                    filterObjChanged = true;
                  }
                  changed = true;
                }
                if (
                  resolvedSchedRange.from !== currentRangeFrom ||
                  resolvedSchedRange.to !== currentRangeTo ||
                  filterObj.dateRange !== undefined
                ) {
                  filterObj.scheduledDateRange = resolvedSchedRange;
                  delete filterObj.dateRange;
                  filterObjChanged = true;
                  changed = true;
                }
              }
            }

            if (filterObjChanged) {
              if (Object.keys(filterObj).length > 0) {
                next.set("filter", JSON.stringify(filterObj));
              } else {
                next.delete("filter");
              }
            }

            return changed ? next : prev;
          },
          { replace: true }
        );
        syncGridFilters(api);
      }

      if (!api.isAnyFilterPresent()) {
        setDisplayedRows(null);
        setSelectedAudits(api.getSelectedRows());
        return;
      }
      const rows: Audit[] = [];
      const visibleIds = new Set<number | string>();
      api.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rows.push(node.data);
          if (node.data.id != null) {
            visibleIds.add(node.data.id);
          }
        }
      });

      // Deselect any selected rows that are no longer displayed due to active filter
      api.forEachNode((node) => {
        if (node.isSelected() && node.data?.id != null && !visibleIds.has(node.data.id)) {
          node.setSelected(false);
        }
      });

      setDisplayedRows((prev) => {
        if (prev && prev.length === rows.length && prev.every((r, i) => r.id === rows[i].id)) {
          return prev;
        }
        return rows;
      });

      const visibleSelected: Audit[] = [];
      api.forEachNodeAfterFilterAndSort((node) => {
        if (node.isSelected() && node.data) {
          visibleSelected.push(node.data);
        }
      });
      setSelectedAudits(visibleSelected);
    },
    [
      setSearchParams,
      isOyo,
      isBusinessHead,
      rawNeedsAttention,
      activeStatusKey,
      visibleClients,
      clientsData,
      projectManagersData,
      internalAuditorsData,
    ]
  );

  const onGridReady = useCallback(
    (params: GridReadyEvent<Audit>) => {
      setGridApi(params.api);
      if (rawNeedsAttention === "unassigned2Days") {
        const now = new Date();
        const scheduledFrom = format(addDays(now, 1), "yyyy-MM-dd");
        const scheduledTo = format(addDays(now, 2), "yyyy-MM-dd");
        params.api.setFilterModel({
          scheduledDate: {
            filterType: "date",
            type: "inRange",
            dateFrom: scheduledFrom,
            dateTo: scheduledTo,
          },
          mandays: {
            filterType: "number",
            type: "equals",
            filter: 0,
          },
        });
        params.api.onFilterChanged();
      } else if (rawNeedsAttention === "unscheduled7Days") {
        const now = new Date();
        const pendingTo = format(subDays(now, 7), "yyyy-MM-dd");
        params.api.setFilterModel({
          status: {
            filterType: "text",
            type: "equals",
            filter: "Unscheduled",
          },
          createdAt: {
            filterType: "date",
            type: "lessThan",
            dateFrom: pendingTo,
          },
        });
        params.api.onFilterChanged();
      } else if (targetAuditId != null) {
        params.api
          .setColumnFilterModel("id", {
            filterType: "number",
            type: "equals",
            filter: targetAuditId,
          })
          .then(() => {
            params.api.onFilterChanged();
          });
      }
    },
    [targetAuditId, rawNeedsAttention]
  );

  // Synchronize targetAuditId from URL into AG Grid's "id" column filter
  useEffect(() => {
    if (!gridApi) return;
    if (targetAuditId != null) {
      const currentModel = gridApi.getColumnFilterModel("id") as { filter?: number | string } | null;
      if (!currentModel || Number(currentModel.filter) !== targetAuditId) {
        gridApi
          .setColumnFilterModel("id", {
            filterType: "number",
            type: "equals",
            filter: targetAuditId,
          })
          .then(() => {
            gridApi.onFilterChanged();
          });
      }
    } else {
      const currentModel = gridApi.getColumnFilterModel("id");
      if (currentModel && !rawIdParam && !urlFilter?.id && !urlFilter?.auditId) {
        gridApi.setColumnFilterModel("id", null).then(() => {
          gridApi.onFilterChanged();
        });
      }
    }
  }, [gridApi, targetAuditId, rawIdParam, urlFilter, data]);

  // Synchronize rawNeedsAttention from URL into AG Grid's filter model
  useEffect(() => {
    if (!gridApi) return;
    if (rawNeedsAttention === "unassigned2Days") {
      const now = new Date();
      const scheduledFrom = format(addDays(now, 1), "yyyy-MM-dd");
      const scheduledTo = format(addDays(now, 2), "yyyy-MM-dd");
      const currentModel = gridApi.getFilterModel() || {};
      const sched = currentModel.scheduledDate;
      const mand = currentModel.mandays;
      if (
        !sched ||
        sched.dateFrom !== scheduledFrom ||
        sched.dateTo !== scheduledTo ||
        !mand ||
        mand.filter !== 0
      ) {
        gridApi.setFilterModel({
          ...currentModel,
          scheduledDate: {
            filterType: "date",
            type: "inRange",
            dateFrom: scheduledFrom,
            dateTo: scheduledTo,
          },
          mandays: {
            filterType: "number",
            type: "equals",
            filter: 0,
          },
        });
        gridApi.onFilterChanged();
      }
    } else if (rawNeedsAttention === "unscheduled7Days") {
      const now = new Date();
      const pendingTo = format(subDays(now, 7), "yyyy-MM-dd");
      const currentModel = gridApi.getFilterModel() || {};
      const st = currentModel.status;
      const cr = currentModel.createdAt;
      if (
        !st ||
        st.filter !== "Unscheduled" ||
        !cr ||
        cr.dateFrom !== pendingTo
      ) {
        gridApi.setFilterModel({
          ...currentModel,
          status: {
            filterType: "text",
            type: "equals",
            filter: "Unscheduled",
          },
          createdAt: {
            filterType: "date",
            type: "lessThan",
            dateFrom: pendingTo,
          },
        });
        gridApi.onFilterChanged();
      }
    }
  }, [gridApi, rawNeedsAttention, data]);

  const activeSchedRange = urlFilter?.scheduledDateRange || urlFilter?.dateRange || null;
  const activeSchedRangeKey = activeSchedRange
    ? `${activeSchedRange.from || ""}|${activeSchedRange.to || ""}`
    : "";

  // Resolve lazy-loaded AG Grid Internal Auditor filter once internalAuditorsData finishes fetching
  useEffect(() => {
    if (
      isSyncingToGridRef.current ||
      !gridApi ||
      !hasGridAuditorFilter ||
      internalAuditorsData.length === 0 ||
      activeAuditorId != null
    ) {
      return;
    }
    const auditorModel = gridApi.getColumnFilterModel("auditor");
    const resolvedId = resolveEntityIdFromTextModel(
      auditorModel,
      internalAuditorsData,
      (ia: any) => [ia?.name],
      (ia: any) => ia?.id
    );
    if (resolvedId) {
      updateUrlFilter("employeeId", Number(resolvedId));
    }
  }, [gridApi, hasGridAuditorFilter, internalAuditorsData, activeAuditorId, updateUrlFilter]);

  // Synchronize top/URL filters into matching AG Grid column filters
  useEffect(() => {
    if (!gridApi) return;

    const tasks: Promise<void>[] = [];
    const queueColFilter = (colId: string, model: any) => {
      tasks.push(Promise.resolve(gridApi.setColumnFilterModel(colId, model)));
    };

    // 1. Status column (leave untouched while unscheduled7Days attention preset owns it)
    if (!(rawNeedsAttention === "unscheduled7Days" && !activeStatusKey)) {
      const desiredStatus = getDesiredStatusGridFilter(activeStatusKey);
      const currentStatus = gridApi.getColumnFilterModel("status");
      const resolvedStatus = resolveStatusFromGridModel(currentStatus);
      const normalizedActive = normalizeStatusKeyForGrid(activeStatusKey);
      if (desiredStatus != null) {
        if (
          resolvedStatus !== normalizedActive &&
          !areTextModelsEquivalent(currentStatus, desiredStatus)
        ) {
          queueColFilter("status", desiredStatus);
        }
      } else if (currentStatus != null && resolvedStatus != null) {
        queueColFilter("status", null);
      }
    }

    // 2. Client, PM, Internal Auditor entity columns
    const clientItems = visibleClients?.length ? visibleClients : clientsData;
    const entitySyncSpecs: Array<{
      enabled: boolean;
      colId: string;
      targetId: number | null;
      resolvedLabel: string | null | undefined;
      matchType: "equals" | "contains";
      items: any[];
      getLabels: (item: any) => Array<string | null | undefined>;
    }> = [
      {
        enabled: !isOyo,
        colId: "store.brand.client.name",
        targetId: activeClientId,
        resolvedLabel: resolvedClientName,
        matchType: "equals",
        items: clientItems,
        getLabels: (c: any) => [c?.name],
      },
      {
        enabled: isBusinessHead,
        colId: "pm",
        targetId: activePmId,
        resolvedLabel: resolvedPmLabel,
        matchType: "equals",
        items: projectManagersData,
        getLabels: (p: any) => [p?.name, p?.email],
      },
      {
        enabled: true,
        colId: "auditor",
        targetId: activeAuditorId,
        resolvedLabel: resolvedAuditorName,
        matchType: "contains",
        items: internalAuditorsData,
        getLabels: (ia: any) => [ia?.name],
      },
    ];

    for (const spec of entitySyncSpecs) {
      if (!spec.enabled) continue;
      const currentModel = gridApi.getColumnFilterModel(spec.colId);
      const resolvedGridId = spec.items.length
        ? resolveEntityIdFromTextModel(
            currentModel,
            spec.items,
            spec.getLabels,
            (item: any) => item?.id
          )
        : currentModel === null
          ? null
          : undefined;

      if (spec.targetId != null) {
        if (!spec.resolvedLabel) continue;
        const desiredModel = {
          filterType: "text",
          type: spec.matchType,
          filter: spec.resolvedLabel,
        };
        if (
          resolvedGridId !== String(spec.targetId) &&
          !areTextModelsEquivalent(currentModel, desiredModel)
        ) {
          queueColFilter(spec.colId, desiredModel);
        }
      } else if (currentModel != null && resolvedGridId != null) {
        queueColFilter(spec.colId, null);
      }
    }

    // 3. Audit Date column (leave untouched for Today KPI card and unassigned2Days preset)
    if (rawNeedsAttention !== "unassigned2Days" && activeStatusKey !== "today") {
      const desiredSched = getDesiredScheduledDateGridFilter(activeStatusKey, activeSchedRange);
      const currentSched = gridApi.getColumnFilterModel("scheduledDate");
      if (desiredSched != null) {
        if (!areDateModelsEquivalent(currentSched, desiredSched)) {
          queueColFilter("scheduledDate", desiredSched);
        }
      } else if (currentSched != null && resolveDateRangeFromGridModel(currentSched) != null) {
        queueColFilter("scheduledDate", null);
      }
    }

    if (tasks.length === 0) return;

    let cancelled = false;
    const applyGridSync = async () => {
      isSyncingToGridRef.current = true;
      try {
        await Promise.all(tasks);
        if (!cancelled) {
          gridApi.onFilterChanged();
        }
      } finally {
        isSyncingToGridRef.current = false;
        if (!cancelled) {
          syncGridFilters(gridApi, true);
        }
      }
    };
    void applyGridSync();

    return () => {
      cancelled = true;
      isSyncingToGridRef.current = false;
    };
  }, [
    gridApi,
    isOyo,
    isBusinessHead,
    rawNeedsAttention,
    activeStatusKey,
    activeClientId,
    resolvedClientName,
    activePmId,
    resolvedPmLabel,
    activeAuditorId,
    resolvedAuditorName,
    activeSchedRangeKey,
  ]);

  const onSelectionChanged = useCallback(() => {
    if (gridApi) {
      if (gridApi.isAnyFilterPresent()) {
        const visibleSelected: Audit[] = [];
        gridApi.forEachNodeAfterFilterAndSort((node) => {
          if (node.isSelected() && node.data) {
            visibleSelected.push(node.data);
          }
        });
        setSelectedAudits(visibleSelected);
      } else {
        setSelectedAudits(gridApi.getSelectedRows());
      }
    }
  }, [gridApi]);

  const clearSelection = useCallback(() => {
    gridApi?.deselectAll();
    setSelectedAudits([]);
  }, [gridApi]);

  const onRowDoubleClicked = useCallback(
    (event: RowDoubleClickedEvent<Audit>) => {
      if (event.data?.id) {
        openAuditDetails(event.data.id);
      }
    },
    [openAuditDetails]
  );

  // Scope-filtered dataset (respects Proforma ID, PM, Date Ranges, but NOT status & NOT pagination)
  const scopeFilteredData = useMemo(() => {
    if (!data) return [];
    if (targetAuditId != null) return data;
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
    const targetClientId = rawClientId
      ? Number(rawClientId)
      : urlFilter?.clientId
        ? Number(urlFilter.clientId)
        : null;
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
        const z = getAuditCity(a)?.zone?.trim().toLowerCase();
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
    const targetStoreType = !isOyo && urlFilter?.storeType ? String(urlFilter.storeType).trim().toLowerCase() : null;
    if (targetStoreType) {
      list = list.filter((a) => {
        const st = a.store?.storeType ? String(a.store.storeType).trim().toLowerCase() : "";
        return st === targetStoreType;
      });
    }

    return list;
  }, [data, rawProformaId, rawPmId, rawClientId, rawStatus, urlFilter, targetAuditId]);

  // Filtered dataset for grid (further filtered by status tab, if active)
  const filteredData = useMemo(() => {
    if (targetAuditId != null) return scopeFilteredData;

    const sParam = (rawStatus || urlFilter?.status || "").toLowerCase().trim();
    if (!sParam || sParam === "all") return scopeFilteredData;

    const targetStatus =
      sParam === "inreview" || sParam === "in_review"
        ? "in-review"
        : sParam;

    const todayStr = format(new Date(), "yyyy-MM-dd");
    const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");
    const schedRange = urlFilter?.scheduledDateRange || urlFilter?.dateRange;

    return scopeFilteredData.filter((a) => {
      const s = a.status?.toLowerCase();
      if (targetStatus === "running") return s === "running";
      if (targetStatus === "pending") {
        return s !== "completed" && s !== "cancelled";
      }
      if (targetStatus === "unscheduled") {
        return s === "unscheduled" || (!a.scheduledDate && s !== "cancelled" && s !== "completed");
      }
      if (targetStatus === "unassigned") {
        return isAuditUnassigned(a);
      }
      if (targetStatus === "today") {
        return isAuditToday(a, todayStr);
      }
      if (targetStatus === "rescheduled") {
        return Boolean(a.isRescheduled || (a.rescheduledCount && a.rescheduledCount > 0));
      }
      if (targetStatus === "tomorrow") {
        return a.scheduledDate === tomorrowStr && s !== "cancelled" && s !== "completed";
      }
      if (targetStatus === "due") {
        if (schedRange?.from && schedRange?.to && schedRange.from === todayStr && schedRange.to === todayStr) {
          return (
            hasAuditAssignee(a) &&
            s !== "completed" &&
            s !== "cancelled" &&
            s !== "in_review" &&
            s !== "in-review" &&
            a.scheduledDate === todayStr
          );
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
  }, [scopeFilteredData, rawStatus, urlFilter, targetAuditId]);

  const activeRows = displayedRows ?? filteredData;

  const exportCsv = useCallback(async () => {
    const rowsToExport: Audit[] = [];
    if (selectedAudits.length > 0) {
      rowsToExport.push(...selectedAudits);
    } else if (total != null && (data?.length ?? 0) >= total && gridApi) {
      gridApi.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rowsToExport.push(node.data);
        }
      });
    } else {
      const allAudits = await fetchAllListRecords<Audit>(dataProvider, "audits", {
        sort,
        filter: listFilter,
      });
      if (activeStatusKey === "running") {
        rowsToExport.push(
          ...allAudits.filter((a) => a.status?.toLowerCase() === "running")
        );
      } else {
        rowsToExport.push(...allAudits);
      }
    }
    exportAuditsCsv(rowsToExport, isOyo);
  }, [
    gridApi,
    selectedAudits,
    total,
    data?.length,
    dataProvider,
    listFilter,
    sort,
    activeStatusKey,
    isOyo,
  ]);

  // KPI card counts come from the backend /audits/kpis DB aggregate query (independent of pagination).
  const pendingCount = kpisData?.pendingCount ?? 0;
  const unscheduledCount = kpisData?.unscheduledCount ?? 0;
  const unassignedCount = kpisData?.unassignedCount ?? 0;
  const todayCount = kpisData?.todayCount ?? 0;
  const tomorrowCount = kpisData?.tomorrowCount ?? 0;
  const completedCount = kpisData?.completedCount ?? 0;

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
      if (current === statusKey.toLowerCase()) {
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
    if (s === "unassigned") return "unassigned";
    if (s === "running") return "running";
    if (s === "missed") return "missed";
    if (s === "pending") return "pending";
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

  const dropdownClientValue = useMemo(() => {
    const clientId = rawClientId || urlFilter?.clientId;
    return clientId ? String(clientId) : "all";
  }, [rawClientId, urlFilter?.clientId]);

  const handleClientDropdownChange = useCallback(
    (val: string) => {
      const next = new URLSearchParams(searchParams);
      if (val === "all") {
        next.delete("clientId");
        if (urlFilter?.clientId) {
          const updated = { ...urlFilter };
          delete updated.clientId;
          if (Object.keys(updated).length > 0) {
            next.set("filter", JSON.stringify(updated));
          } else {
            next.delete("filter");
          }
        }
      } else {
        next.set("clientId", val);
        if (urlFilter?.clientId) {
          const updated = { ...urlFilter, clientId: Number(val) };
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
    isSyncingToGridRef.current = true;
    try {
      gridApi?.setFilterModel(null);
      gridApi?.onFilterChanged();
    } finally {
      isSyncingToGridRef.current = false;
    }
    resetGridFilters();
    setHasGridAuditorFilter(false);
    setDisplayedDynamicFilters({});
    if (forceIsOyo === undefined && isBusinessHead && isOyo) {
      setSearchParams({ isOyo: "true" });
    } else {
      setSearchParams({});
    }
  }, [gridApi, setSearchParams, forceIsOyo, isBusinessHead, isOyo, resetGridFilters]);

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

  const clearNeedsAttentionFilter = useCallback(() => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.delete("needsAttention");
        return next;
      },
      { replace: true }
    );
    if (gridApi) {
      isSyncingToGridRef.current = true;
      Promise.all([
        gridApi.setColumnFilterModel("scheduledDate", null),
        gridApi.setColumnFilterModel("mandays", null),
        gridApi.setColumnFilterModel("createdAt", null),
        gridApi.setColumnFilterModel("status", null),
      ])
        .then(() => {
          gridApi.onFilterChanged();
        })
        .finally(() => {
          isSyncingToGridRef.current = false;
          syncGridFilters(gridApi, true);
        });
    }
  }, [gridApi, setSearchParams, syncGridFilters]);

  const hasActiveFilter = Boolean(
    targetAuditId != null ||
    gridFilters != null ||
    rawNeedsAttention ||
    rawProformaId ||
    urlFilter?.proformaId ||
    (rawStatus && rawStatus.toLowerCase() !== "all") ||
    rawPmId ||
    urlFilter?.pmId ||
    (!isOyo && urlFilter?.clientId) ||
    urlFilter?.zone ||
    urlFilter?.employeeId ||
    (!isOyo && urlFilter?.storeType) ||
    urlFilter?.scheduledDateRange ||
    urlFilter?.dateRange ||
    urlFilter?.createdDateRange ||
    (urlFilter?.status && urlFilter.status.toLowerCase() !== "all")
  );

  // Bulk Delete Action Handler (non-completed audits)
  const handleBulkDelete = () => {
    if (isBusinessHead) {
      toast.error("Business Heads have view-only access to audits");
      return;
    }
    const deletableIds = selectedAudits.filter(isDeletableAudit).map((a) => a.id);
    if (deletableIds.length === 0) return;
    setDeleteAuditIds(deletableIds);
    setDeleteDialogOpen(true);
  };

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: "agTextColumnFilter",
      resizable: true,
      comparator: SERVER_SORT_COMPARATOR,
    }),
    []
  );

  const columnDefs = useAuditColumnDefs({
    isOyo,
    isBusinessHead,
    handleUpdateAuditDate,
    updatingDateAuditId,
    openAuditDetails,
    openAuditUpdate,
    openFieldActivity,
  });

  return (
    <div className="space-y-4">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            {isBusinessHead ? (isOyo ? "Oyo Audits" : "Retail Audits") : "Audits"}
          </Breadcrumb.PageItem>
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
            activeStatusKey === "pending" ? "ring-2 ring-indigo-500/50 shadow-md" : ""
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
            activeStatusKey === "unassigned" ? "ring-2 ring-sky-500/50 shadow-md" : ""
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

            {targetAuditId != null && (
              <Badge variant="secondary" className="gap-1 font-normal font-mono">
                Audit ID: #{targetAuditId}
                <X
                  className="w-3 h-3 cursor-pointer hover:text-foreground"
                  onClick={() => {
                    gridApi?.setColumnFilterModel("id", null).then(() => {
                      gridApi?.onFilterChanged();
                    });
                    setSearchParams(
                      (prev) => {
                        const next = new URLSearchParams(prev);
                        next.delete("id");
                        return next;
                      },
                      { replace: true }
                    );
                  }}
                />
              </Badge>
            )}

            {rawNeedsAttention && (
              <Badge variant="secondary" className="gap-1 font-normal bg-amber-50 text-amber-900 border-amber-200 dark:bg-amber-950/30 dark:text-amber-200 dark:border-amber-900">
                Needs Attention: {
                  rawNeedsAttention === "unassigned2Days"
                    ? "Next 2 days unassigned"
                    : rawNeedsAttention === "unscheduled7Days"
                      ? "Unscheduled > 7 days"
                      : rawNeedsAttention
                }
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={clearNeedsAttentionFilter} />
              </Badge>
            )}

            {activeStatusKey && activeStatusKey !== "all" && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Status: {
                  activeStatusKey === "pending"
                    ? "Pending"
                    : activeStatusKey === "in-review" ||
                        activeStatusKey === "in_review" ||
                        activeStatusKey === "inreview"
                      ? "In-review"
                      : activeStatusKey.charAt(0).toUpperCase() + activeStatusKey.slice(1)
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

            {!isOyo && urlFilter?.clientId && (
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

            {!isOyo && urlFilter?.storeType && (
              <Badge variant="secondary" className="gap-1 font-normal">
                Store Type: {formatStoreType(urlFilter.storeType)}
                <X className="w-3 h-3 cursor-pointer hover:text-foreground" onClick={() => removeDynamicFilter("storeType")} />
              </Badge>
            )}

            <span className="text-muted-foreground ml-1">
              Showing {activeRows.length} of {total ?? data?.length ?? 0} audit(s)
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
                <SelectItem value="running">Running</SelectItem>
                <SelectItem value="missed">Missed</SelectItem>
                <SelectItem value="pending">Pending</SelectItem>
                <SelectItem value="in-review">In-review</SelectItem>
                <SelectItem value="completed">Completed</SelectItem>
                <SelectItem value="cancelled">Cancelled</SelectItem>
              </SelectContent>
            </Select>
          </div>

          {!isOyo && (
            <div className="flex items-center gap-2">
              <div className="flex items-center gap-1.5 text-xs font-medium text-muted-foreground">
                <Building2 className="w-3.5 h-3.5 text-muted-foreground" />
                <span>Client:</span>
              </div>
              <Popover open={clientComboOpen} onOpenChange={setClientComboOpen}>
                <PopoverTrigger asChild>
                  <Button
                    variant="outline"
                    role="combobox"
                    size="sm"
                    className="w-[180px] h-9 text-xs justify-between font-normal cursor-pointer"
                  >
                    <span className="truncate">{activeClientName || "All Clients"}</span>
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
                            handleClientDropdownChange("all");
                            setClientComboOpen(false);
                          }}
                          className="text-xs cursor-pointer"
                        >
                          <Check
                            className={cn(
                              "mr-2 h-3.5 w-3.5",
                              dropdownClientValue === "all" ? "opacity-100" : "opacity-0"
                            )}
                          />
                          All Clients
                        </CommandItem>
                        {visibleClients.map((c: any) => (
                          <CommandItem
                            key={c.id}
                            value={`${c.name}__${c.id}`}
                            onSelect={() => {
                              handleClientDropdownChange(String(c.id));
                              setClientComboOpen(false);
                            }}
                            className="text-xs cursor-pointer"
                          >
                            <Check
                              className={cn(
                                "mr-2 h-3.5 w-3.5",
                                dropdownClientValue === String(c.id) ? "opacity-100" : "opacity-0"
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
              {dropdownClientValue !== "all" && (
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-7 w-7 p-0 text-muted-foreground hover:text-foreground rounded-full -ml-1 cursor-pointer"
                  onClick={() => handleClientDropdownChange("all")}
                  title="Clear client filter"
                >
                  <X className="h-3 w-3" />
                </Button>
              )}
            </div>
          )}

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
                  {visibleProjectManagers.map((pm: any) => (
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
              {!isOyo && (
                <DropdownMenuItem
                  className="text-xs flex items-center justify-between cursor-pointer"
                  onClick={() => toggleDynamicFilter("storeType")}
                >
                  <span>Store Type</span>
                  {displayedDynamicFilters.storeType && <Check className="h-3.5 w-3.5 text-primary" />}
                </DropdownMenuItem>
              )}
            </DropdownMenuContent>
          </DropdownMenu>
        </div>

        <div className="flex items-center gap-2">
          {!isBusinessHead && (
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
          )}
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
      </div>

      {hasAnyDynamicFilterDisplayed && (
        <div className="flex flex-wrap items-center gap-2.5 p-2 px-3 bg-muted/30 border border-border/60 rounded-lg text-xs shadow-2xs">
          <span className="text-xs font-semibold text-muted-foreground mr-1">Active Filters:</span>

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

          {!isOyo && displayedDynamicFilters.storeType && (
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

          {/* Selection Toolbar */}
          {selectedAudits.length > 0 && (
            <div className="flex items-center justify-between p-2.5 px-4 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-2 flex-wrap">
              <div className="flex items-center gap-2">
                <Badge variant="default" className="font-semibold text-xs">
                  {selectedAudits.length} Selected
                </Badge>
                {selectedAudits.some(isDeletableAudit) && (
                  <span className="text-xs text-muted-foreground hidden sm:inline">
                    {selectedAudits.filter(isDeletableAudit).length} audit(s) eligible for deletion
                  </span>
                )}
              </div>

              <div className="flex items-center gap-2">
                {!isBusinessHead && (
                  <Button
                    variant="outline"
                    size="sm"
                    className="h-8 text-xs gap-1.5 border-primary/40 text-primary hover:bg-primary/10 cursor-pointer"
                    onClick={() => downloadUpdateTemplate(selectedAudits.map((a) => a.id), isOyo)}
                    title="Download Excel update template for all selected audits"
                  >
                    <FileEdit className="w-3.5 h-3.5" />
                    Update ({selectedAudits.length})
                  </Button>
                )}

                {!isBusinessHead && (
                  <Button
                    variant="destructive"
                    size="sm"
                    className="h-8 text-xs gap-1.5 cursor-pointer"
                    disabled={!selectedAudits.some(isDeletableAudit)}
                    onClick={handleBulkDelete}
                    title={
                      selectedAudits.some(isDeletableAudit)
                        ? `Delete ${selectedAudits.filter(isDeletableAudit).length} selected audit(s)`
                        : "Completed audits cannot be deleted"
                    }
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    Delete {selectedAudits.filter(isDeletableAudit).length > 0 ? `(${selectedAudits.filter(isDeletableAudit).length})` : ""}
                  </Button>
                )}

                <Button
                  variant="ghost"
                  size="sm"
                  className="h-8 text-xs text-muted-foreground hover:text-foreground cursor-pointer"
                  onClick={clearSelection}
                >
                  <X className="w-3.5 h-3.5 mr-1" />
                  Deselect ({selectedAudits.length})
                </Button>
              </div>
            </div>
          )}

          {/* AG Grid */}
          <div>
            <div className={`w-full h-[620px] rounded-t-md border shadow-xs ${gridThemeClass}`}>
              <AgGridReact<Audit>
                rowData={filteredData}
                columnDefs={columnDefs}
                defaultColDef={defaultColDef}
                suppressCellFocus={true}
                rowSelection={{ mode: "multiRow", headerCheckbox: true, selectAll: "filtered" }}
                selectionColumnDef={{ pinned: "left", width: 50, minWidth: 50, maxWidth: 50 }}
                rowClassRules={{
                  "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10]": (params) =>
                    isTomorrowOrDayAfter(params.data?.scheduledDate),
                  "bg-rose-500/[0.08] hover:bg-rose-500/[0.14] dark:bg-rose-500/[0.10]": (params) =>
                    Boolean(params.data && isMissedAudit(params.data)),
                }}
                pagination={false}
                enableFilterHandlers={true}
                filterHandlers={SERVER_FILTER_HANDLERS}
                enableCellTextSelection={true}
                animateRows={true}
                loading={isPending || isFetching}
                onGridReady={onGridReady}
                onFilterChanged={handleFilterChanged}
                onSortChanged={(e) => syncGridSort(e.api)}
                onSelectionChanged={onSelectionChanged}
                onRowDoubleClicked={onRowDoubleClicked}
              />
            </div>
            <ServerPaginationBar
              page={page}
              perPage={perPage}
              total={total}
              itemCount={activeRows.length}
              pageSizeOptions={[10, 20, 50, 100]}
              onPageChange={setPage}
              onPerPageChange={handlePerPageChange}
              isLoading={isPending || isFetching}
              itemLabel="audit(s)"
            />
          </div>

          <div className="flex items-center justify-between text-xs text-muted-foreground pt-1 pb-4">
            <span>
              Hold shift and use mouse scroll to scroll horizontally without using the scroll bar
            </span>
          </div>

      {/* Audit Details Sheet */}
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={selectedAuditId !== null}
        onClose={closeAuditDetails}
      />

      {/* Audit Update Sheet */}
      <AuditUpdateSheet
        auditId={updateSheetAuditId}
        open={updateSheetAuditId !== null}
        onClose={() => setUpdateSheetAuditId(null)}
        onSuccess={() => {
          setUpdateSheetAuditId(null);
          refetch();
        }}
      />

      {/* Field Activity Sheet */}
      <AuditFieldActivitySheet
        auditId={fieldActivityAuditId}
        open={fieldActivityAuditId !== null}
        onClose={() => setFieldActivityAuditId(null)}
        onSuccess={() => {
          refetch();
        }}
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
