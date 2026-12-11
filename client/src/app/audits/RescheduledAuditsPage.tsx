import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { useGetList, useDataProvider, usePermissions } from "ra-core";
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
  CalendarClock,
  Download,
  Eye,
  Filter,
  Info,
  Loader2,
  RefreshCw,
  X,
} from "lucide-react";
import { format, parseISO } from "date-fns";
import { exportRescheduledAuditsCsv, fetchAllListRecords } from "@/lib/exportUtils";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";
import { cn } from "@/lib/utils";

import { Breadcrumb } from "@/components/admin";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { AuditDetailsSheet } from "./AuditDetailsSheet";
import type { AuditRescheduling } from "../types";

// Register AG Grid Community Modules
ModuleRegistry.registerModules([AllCommunityModule]);

const formatDate = (val: string | null | undefined, formatStr = "dd MMM yyyy") => {
  if (!val) return "-";
  try {
    return format(parseISO(val), formatStr);
  } catch {
    return String(val);
  }
};

const renderStatusBadge = (status?: string | null) => {
  if (!status) return <span className="text-muted-foreground">-</span>;
  const s = status.toLowerCase();
  switch (s) {
    case "completed":
      return (
        <Badge
          variant="outline"
          className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800 text-[11px] font-medium px-1.5 py-0"
        >
          Completed
        </Badge>
      );
    case "in_review":
    case "in-review":
    case "inreview":
      return (
        <Badge
          variant="outline"
          className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 text-[11px] font-medium px-1.5 py-0"
        >
          In Review
        </Badge>
      );
    case "pending":
      return (
        <Badge
          variant="outline"
          className="bg-indigo-100/80 text-indigo-800 border-indigo-300 dark:bg-indigo-950/60 dark:text-indigo-300 dark:border-indigo-800 text-[11px] font-medium px-1.5 py-0"
        >
          Pending
        </Badge>
      );
    case "unassigned":
      return (
        <Badge
          variant="outline"
          className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium px-1.5 py-0"
        >
          Unassigned
        </Badge>
      );
    case "cancelled":
      return (
        <Badge
          variant="outline"
          className="bg-violet-50 text-violet-700 border-violet-300 dark:bg-violet-950/40 dark:text-violet-300 dark:border-violet-800 text-[11px] font-medium px-1.5 py-0"
        >
          Rescheduled
        </Badge>
      );
    case "unscheduled":
      return (
        <Badge
          variant="outline"
          className="bg-yellow-50 text-yellow-800 border-yellow-300 dark:bg-yellow-950/40 dark:text-yellow-400 text-[11px] font-medium px-1.5 py-0"
        >
          Unscheduled
        </Badge>
      );
    default:
      return (
        <Badge variant="outline" className="text-[11px] font-medium px-1.5 py-0">
          {status}
        </Badge>
      );
  }
};

export const RescheduledAuditsPage = () => {
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";
  const [searchParams, setSearchParams] = useSearchParams();
  const rawStatus = searchParams.get("status") || searchParams.get("tab");
  const rawFilter = searchParams.get("filter");

  const urlFilter = useMemo<Record<string, any> | null>(() => {
    if (!rawFilter) return null;
    try {
      return JSON.parse(rawFilter);
    } catch {
      return null;
    }
  }, [rawFilter]);

  const isPendingFilter = (rawStatus || urlFilter?.status || "").toLowerCase() === "pending";

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const [gridApi, setGridApi] = useState<GridApi<AuditRescheduling> | null>(null);
  const { gridFilters, syncGridFilters } = useServerGridFilters({ debounceMs: 200 });
  const { sort, syncGridSort } = useServerGridSort({ field: "id", order: "DESC" });

  const rawAuditId = searchParams.get("auditId");
  const urlAuditId = useMemo(() => {
    if (!rawAuditId) return null;
    const parsed = Number(rawAuditId);
    return !isNaN(parsed) ? parsed : null;
  }, [rawAuditId]);

  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(() => urlAuditId);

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

  const rawIsOyo = searchParams.get("isOyo");

  const reschedulingFilter = useMemo(() => {
    const f: Record<string, any> = {};
    if (isPendingFilter) {
      f.status = "pending";
    }
    if (urlFilter?.pmId) {
      f.pmId = urlFilter.pmId;
    }
    if (urlFilter?.dateRange) {
      f.dateRange = urlFilter.dateRange;
    }
    if (rawIsOyo === "true" || rawIsOyo === "false") {
      f.isOyo = rawIsOyo === "true";
    } else if (urlFilter?.isOyo !== undefined) {
      f.isOyo = Boolean(urlFilter.isOyo);
    }
    if (gridFilters) {
      f.gridFilters = gridFilters;
    }
    return Object.keys(f).length > 0 ? f : undefined;
  }, [isPendingFilter, urlFilter, rawIsOyo, gridFilters]);

  const { data: projectManagers = [] } = useGetList(
    "project-managers",
    {
      pagination: { page: 1, perPage: 100 },
      sort: { field: "name", order: "ASC" },
    },
    {
      staleTime: 5 * 60_000,
    }
  );

  const dataProvider = useDataProvider();

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    50,
    JSON.stringify({ reschedulingFilter: reschedulingFilter ?? {}, sort })
  );

  const { data = [], total, isPending, isFetching, refetch } = useGetList<AuditRescheduling>(
    "audits/reschedulings",
    {
      pagination: { page, perPage },
      sort,
      filter: reschedulingFilter,
    }
  );

  const closeAuditDetails = useCallback(() => {
    setSelectedAuditId(null);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.delete("auditId");
      return next;
    }, { replace: true });
    refetch();
  }, [setSearchParams, refetch]);

  const togglePendingFilter = useCallback(() => {
    const next = new URLSearchParams(searchParams);
    if (isPendingFilter) {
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
      next.set("status", "pending");
      if (urlFilter) {
        const updated = { ...urlFilter, status: "pending" };
        next.set("filter", JSON.stringify(updated));
      }
    }
    setSearchParams(next);
  }, [isPendingFilter, searchParams, setSearchParams, urlFilter]);

  const onGridReady = useCallback((params: GridReadyEvent<AuditRescheduling>) => {
    setGridApi(params.api);
  }, []);

  const onRowDoubleClicked = useCallback(
    (event: RowDoubleClickedEvent<AuditRescheduling>) => {
      if (event.data?.auditId) {
        openAuditDetails(event.data.auditId);
      }
    },
    [openAuditDetails]
  );

  const applyClientFilters = useCallback(
    (items: AuditRescheduling[]) => {
      if (!isPendingFilter) return items;
      return items.filter((r) => {
        const s = r.currentStatus?.toLowerCase();
        return s !== "completed" && s !== "cancelled";
      });
    },
    [isPendingFilter]
  );

  // Client-side quick filter
  const filteredData = useMemo(() => {
    if (!data) return [];
    return applyClientFilters(data);
  }, [data, applyClientFilters]);

  const exportCsv = useCallback(async () => {
    const rowsToExport: AuditRescheduling[] = [];
    if (total != null && data.length >= total && gridApi) {
      gridApi.forEachNodeAfterFilterAndSort((node) => {
        if (node.data) {
          rowsToExport.push(node.data);
        }
      });
    } else {
      const allItems = await fetchAllListRecords<AuditRescheduling>(
        dataProvider,
        "audits/reschedulings",
        {
          sort,
          filter: reschedulingFilter,
        }
      );
      rowsToExport.push(...applyClientFilters(allItems));
    }
    exportRescheduledAuditsCsv(rowsToExport);
  }, [gridApi, total, data.length, dataProvider, reschedulingFilter, sort, applyClientFilters]);

  const columnDefs = useMemo<ColDef<AuditRescheduling>[]>(
    () => [
      {
        field: "auditId",
        headerName: "Audit ID",
        width: 110,
        filter: "agNumberColumnFilter",
        pinned: "left",
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const auditId = params.data?.auditId;
          if (!auditId) return "-";
          return (
            <button
              type="button"
              onClick={() => openAuditDetails(auditId)}
              className="text-primary hover:underline font-semibold flex items-center gap-1 cursor-pointer"
              title="Click to view audit details"
            >
              #{auditId}
            </button>
          );
        },
      },
      {
        field: "storeName",
        headerName: "Party",
        width: 190,
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const name = params.data?.storeName || "-";
          const addr = params.data?.address;
          return (
            <div className="truncate" title={addr ? `${name} - ${addr}` : name}>
              <span className="font-medium text-foreground">{name}</span>
            </div>
          );
        },
      },
      {
        field: "storeCode",
        headerName: "Party Code",
        width: 120,
        valueGetter: (params) => params.data?.storeCode || "-",
      },
      {
        field: "cityName",
        headerName: "City",
        width: 130,
        valueGetter: (params) => params.data?.cityName || "-",
      },
      {
        field: "clientName",
        headerName: "Client",
        width: 150,
        valueGetter: (params) => params.data?.clientName || "-",
      },
      {
        field: "brandName",
        headerName: "Brand",
        width: 130,
        valueGetter: (params) => params.data?.brandName || "-",
      },
      {
        field: "previousDate",
        headerName: "Previous Audit Date",
        width: 165,
        filter: "agDateColumnFilter",
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const prev = params.data?.previousDate;
          if (!prev) return <span className="text-muted-foreground">-</span>;
          return (
            <span className="text-muted-foreground line-through decoration-muted-foreground/60">
              {formatDate(prev)}
            </span>
          );
        },
      },
      {
        field: "newDate",
        headerName: "Rescheduled Date",
        width: 175,
        filter: "agDateColumnFilter",
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const next = params.data?.newDate;
          if (!next) return <span className="text-muted-foreground">-</span>;
          return (
            <span className="font-semibold text-primary flex items-center gap-1">
              <CalendarClock className="w-3.5 h-3.5 text-primary shrink-0" />
              {formatDate(next)}
            </span>
          );
        },
      },
      {
        field: "reason",
        headerName: "Reason for Rescheduling",
        flex: 1,
        minWidth: 240,
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const reason = params.data?.reason;
          if (!reason) return <span className="text-muted-foreground italic">No reason provided</span>;
          return (
            <div
              className="text-xs text-foreground bg-muted/30 px-2 py-1 rounded border border-muted/50 truncate"
              title={reason}
            >
              "{reason}"
            </div>
          );
        },
      },
      {
        field: "rescheduledByName",
        headerName: "Rescheduled By",
        width: 170,
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const name = params.data?.rescheduledByName || "System";
          const email = params.data?.rescheduledByEmail;
          return (
            <div className="truncate text-xs" title={email ? `${name} (${email})` : name}>
              <span className="font-medium text-foreground">{name}</span>
            </div>
          );
        },
      },
      {
        field: "rescheduledAt",
        headerName: "Rescheduled At",
        width: 175,
        filter: "agDateColumnFilter",
        valueFormatter: (params) => formatDate(params.value, "dd MMM yyyy, hh:mm a"),
      },
      {
        field: "currentStatus",
        headerName: "Current Status",
        width: 135,
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          return renderStatusBadge(params.data?.currentStatus);
        },
      },
      {
        headerName: "Action",
        width: 90,
        pinned: "right",
        sortable: false,
        filter: false,
        cellRenderer: (params: ICellRendererParams<AuditRescheduling>) => {
          const auditId = params.data?.auditId;
          if (!auditId) return null;
          return (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
              onClick={() => openAuditDetails(auditId)}
              title="View Audit Details"
            >
              <Eye className="w-4 h-4" />
            </Button>
          );
        },
      },
    ],
    [openAuditDetails]
  );

  return (
    <div className="space-y-4 p-4 md:p-6 max-w-full">
      {/* Breadcrumb Navigation */}
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/audits">Audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Rescheduled</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      {/* Header and Toolbar */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl md:text-2xl font-bold tracking-tight flex items-center gap-2">
            <CalendarClock className="h-6 w-6 text-primary" />
            Rescheduled Audits
          </h1>
          <p className="text-xs md:text-sm text-muted-foreground mt-0.5">
            Complete history of rescheduled audits, former dates, new dates, and reasons.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={() => refetch()}
            disabled={isPending || isFetching}
            className="cursor-pointer"
          >
            <RefreshCw
              className={`h-4 w-4 mr-1.5 ${isPending || isFetching ? "animate-spin" : ""}`}
            />
            Refresh
          </Button>
          <Button
            variant="outline"
            size="sm"
            onClick={exportCsv}
            disabled={filteredData.length === 0}
            className="cursor-pointer"
          >
            <Download className="h-4 w-4 mr-1.5" />
            Export
          </Button>
        </div>
      </div>

      {/* Filter & Summary Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-muted/20 p-2.5 rounded-lg border">
        <div className="flex items-center gap-2 flex-1 w-full sm:w-auto">
          {isBusinessHead && (
            <Select
              value={urlFilter?.pmId ? String(urlFilter.pmId) : "all"}
              onValueChange={(val) => {
                const nextPmId = val === "all" ? undefined : Number(val);
                setSearchParams((prev) => {
                  const next = new URLSearchParams(prev);
                  const currentFilter = urlFilter ? { ...urlFilter } : {};
                  if (nextPmId) {
                    currentFilter.pmId = nextPmId;
                  } else {
                    delete currentFilter.pmId;
                  }
                  if (Object.keys(currentFilter).length > 0) {
                    next.set("filter", JSON.stringify(currentFilter));
                  } else {
                    next.delete("filter");
                  }
                  return next;
                });
              }}
            >
              <SelectTrigger className="w-[190px] h-9 text-xs shrink-0">
                <SelectValue placeholder="All Project Managers" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="all">All Project Managers</SelectItem>
                {projectManagers.map((pm: any) => (
                  <SelectItem key={pm.id} value={String(pm.id)}>
                    {pm.name || pm.email}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          )}
          <Button
            variant={isPendingFilter ? "secondary" : "outline"}
            size="sm"
            onClick={togglePendingFilter}
            className={cn(
              "h-9 text-xs gap-1.5 cursor-pointer shrink-0",
              isPendingFilter
                ? "border-primary/40 bg-primary/10 text-primary font-medium"
                : ""
            )}
          >
            <Filter className="w-3.5 h-3.5" />
            {isPendingFilter ? "Pending Audits Only" : "Filter: Pending Audits"}
            {isPendingFilter && <X className="w-3.5 h-3.5 ml-1" />}
          </Button>
        </div>

        <div className="flex items-center gap-2 text-xs text-muted-foreground">
          <Info className="h-4 w-4 text-primary shrink-0" />
          <span>
            Showing <strong className="text-foreground">{filteredData.length}</strong> of{" "}
            <strong className="text-foreground">{total ?? data.length}</strong> rescheduling event(s)
          </span>
        </div>
      </div>

      {/* AG Grid Container */}
      <div className="border rounded-lg overflow-hidden bg-card shadow-sm">
        <div
          className={`${gridThemeClass} w-full`}
          style={{ height: "calc(100vh - 270px)", minHeight: "420px" }}
        >
          {isPending ? (
            <div className="h-full flex flex-col items-center justify-center gap-2 text-muted-foreground py-20">
              <Loader2 className="w-8 h-8 animate-spin text-primary" />
              <p className="text-sm">Loading rescheduling history...</p>
            </div>
          ) : (
            <AgGridReact<AuditRescheduling>
              rowData={filteredData}
              columnDefs={columnDefs}
              onGridReady={onGridReady}
              onFilterChanged={(e) => syncGridFilters(e.api)}
              onSortChanged={(e) => syncGridSort(e.api)}
              onRowDoubleClicked={onRowDoubleClicked}
              pagination={false}
              enableFilterHandlers={true}
              filterHandlers={SERVER_FILTER_HANDLERS}
              defaultColDef={{
                sortable: true,
                resizable: true,
                filter: "agTextColumnFilter",
                comparator: SERVER_SORT_COMPARATOR,
              }}
              rowSelection="single"
              animateRows={false}
              suppressCellFocus={true}
              overlayNoRowsTemplate={`<div class="p-8 text-center text-muted-foreground text-sm">No rescheduled audits found</div>`}
            />
          )}
        </div>
        <ServerPaginationBar
          page={page}
          perPage={perPage}
          total={total}
          itemCount={filteredData.length}
          pageSizeOptions={[25, 50, 100]}
          onPageChange={setPage}
          onPerPageChange={handlePerPageChange}
          isLoading={isPending || isFetching}
          itemLabel="rescheduled audit(s)"
          className="border-x-0 border-b-0 border-t rounded-none"
        />
      </div>

      {/* Audit Details Sheet */}
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={selectedAuditId !== null}
        onClose={closeAuditDetails}
      />
    </div>
  );
};
