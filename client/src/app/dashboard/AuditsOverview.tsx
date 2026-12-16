import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { useGetIdentity, useGetList, usePermissions } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  CellClickedEvent,
  CellDoubleClickedEvent,
  ColDef,
  ModuleRegistry,
} from "ag-grid-community";
import { useTheme } from "@/components/admin/use-theme";
import { ServerPaginationBar, useServerPagination } from "@/components/ServerPaginationBar";
import { Card, CardContent } from "@/components/ui/card";
import { Calendar, FileEdit, X } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import type { DateRange } from "react-day-picker";
import { format, parseISO } from "date-fns";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AuditUpdateSheet } from "../audits/AuditUpdateSheet";
import { AuditFieldActivitySheet } from "../audits/AuditFieldActivitySheet";
import { apiUrl, httpClient } from "../dataProvider";
import { toast } from "sonner";
import type { Audit } from "../types";
import { isTomorrowOrDayAfter } from "../audits/scheduledUtils";
import { isMissedAudit, useAuditColumnDefs, downloadUpdateTemplate } from "../audits2/useAuditColumnDefs";
import {
  SERVER_FILTER_HANDLERS,
  SERVER_SORT_COMPARATOR,
  useServerGridFilters,
  useServerGridSort,
} from "@/lib/agGridServerFilter";

ModuleRegistry.registerModules([AllCommunityModule]);

interface AuditsOverviewProps {
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const AuditsHeader = ({
  dateRange,
  total,
  isPending,
}: {
  dateRange?: DateRange;
  total?: number;
  isPending: boolean;
}) => {

  return (
    <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
      <div className="flex items-center gap-2">
        <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400">
          <Calendar className="size-5" />
        </div>
        <h2 className="text-xl font-semibold">
          {dateRange?.from ? "Audits" : "Pending Audits"}
        </h2>
        {!isPending && total !== undefined && (
          <Badge variant="outline" className="text-xs font-medium">
            {total}
          </Badge>
        )}
      </div>
      <div className="flex items-center gap-2">
        {dateRange?.from && (
          <Badge variant="secondary" className="text-xs font-normal">
            {format(dateRange.from, "MMM d, yyyy")}
            {dateRange.to &&
            format(dateRange.from, "yyyy-MM-dd") !== format(dateRange.to, "yyyy-MM-dd")
              ? ` - ${format(dateRange.to, "MMM d, yyyy")}`
              : ""}
          </Badge>
        )}
      </div>
    </div>
  );
};

const AuditsOverviewGrid = ({
  data,
  isPending,
  refetch,
  onSelectAudit,
  onGridFilterChanged,
  onGridSortChanged,
  isOyo: isOyoProp,
}: {
  data: Audit[];
  isPending: boolean;
  refetch?: () => void;
  onSelectAudit: (id: number | string) => void;
  onGridFilterChanged?: (api: any) => void;
  onGridSortChanged?: (api: any) => void;
  isOyo?: boolean;
}) => {
  const queryClient = useQueryClient();
  const { data: identity } = useGetIdentity();
  const { permissions } = usePermissions();

  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    identity?.role === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));
  const isOyo = isOyoProp !== undefined ? isOyoProp : Boolean(identity?.isOyo);

  const [updatingDateAuditId, setUpdatingDateAuditId] = useState<number | null>(null);
  const [updateSheetAuditId, setUpdateSheetAuditId] = useState<number | null>(null);
  const [fieldActivityAuditId, setFieldActivityAuditId] = useState<number | null>(null);
  const [selectedAudits, setSelectedAudits] = useState<Audit[]>([]);
  const [gridApi, setGridApi] = useState<any>(null);

  const handleFilterChanged = useCallback(
    (event: { api: any }) => {
      onGridFilterChanged?.(event.api);
      const api = event.api;
      if (!api.isAnyFilterPresent()) {
        setSelectedAudits(api.getSelectedRows());
        return;
      }
      const visibleIds = new Set<number | string>();
      api.forEachNodeAfterFilterAndSort((node: any) => {
        if (node.data?.id != null) {
          visibleIds.add(node.data.id);
        }
      });

      // Deselect any selected rows that are no longer displayed due to active filter
      api.forEachNode((node: any) => {
        if (node.isSelected() && node.data?.id != null && !visibleIds.has(node.data.id)) {
          node.setSelected(false);
        }
      });

      const visibleSelected: Audit[] = [];
      api.forEachNodeAfterFilterAndSort((node: any) => {
        if (node.isSelected() && node.data) {
          visibleSelected.push(node.data);
        }
      });
      setSelectedAudits(visibleSelected);
    },
    [onGridFilterChanged]
  );

  const onSelectionChanged = useCallback(() => {
    if (gridApi) {
      if (gridApi.isAnyFilterPresent()) {
        const visibleSelected: Audit[] = [];
        gridApi.forEachNodeAfterFilterAndSort((node: any) => {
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
          queryClient.invalidateQueries({ queryKey: ["pendingCnt"] }),
        ]);
        refetch?.();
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

  const columnDefs = useAuditColumnDefs({
    isOyo,
    isBusinessHead,
    handleUpdateAuditDate,
    updatingDateAuditId,
    openAuditDetails: onSelectAudit,
    openAuditUpdate: (id) => setUpdateSheetAuditId(Number(id)),
    openFieldActivity: (id) => setFieldActivityAuditId(Number(id)),
  });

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
      filter: "agTextColumnFilter",
      resizable: true,
      comparator: SERVER_SORT_COMPARATOR,
    }),
    []
  );

  const rowClassRules = useMemo(
    () => ({
      "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10]": (params: { data?: Audit }) =>
        isTomorrowOrDayAfter(params.data?.scheduledDate),
      "bg-rose-500/[0.08] hover:bg-rose-500/[0.14] dark:bg-rose-500/[0.10]": (params: { data?: Audit }) =>
        Boolean(params.data && isMissedAudit(params.data)),
    }),
    []
  );

  const handleCellClick = useCallback(
    (event: CellClickedEvent<Audit> | CellDoubleClickedEvent<Audit>) => {
      const colId = event.column?.getColId() || event.colDef?.field;
      if (
        colId === "actions" ||
        colId === "selectVendorAgents" ||
        colId === "vendorAgents" ||
        colId === "freelancer" ||
        colId === "auditor" ||
        colId === "internalEmployees" ||
        colId === "scheduledDate"
      ) {
        return;
      }
      const target = event.event?.target as HTMLElement | null;
      if (
        target?.closest(
          'button, [role="combobox"], [data-slot="popover"], [data-slot="popover-content"], [data-radix-popper-content-wrapper], [data-slot="command"], [data-slot="dialog"], input, [tabindex], a'
        )
      ) {
        return;
      }
      if (event.data?.id) {
        onSelectAudit(Number(event.data.id));
      }
    },
    [onSelectAudit]
  );

  return (
    <>
      {selectedAudits.length > 0 && (
        <div className="flex items-center justify-between p-2.5 px-4 mb-3 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-2 flex-wrap">
          <div className="flex items-center gap-2">
            <Badge variant="default" className="font-semibold text-xs">
              {selectedAudits.length} Selected
            </Badge>
            <span className="text-xs text-muted-foreground hidden sm:inline">
              Selected pending audit(s)
            </span>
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

            <Button
              variant="ghost"
              size="sm"
              className="h-8 text-xs text-muted-foreground hover:text-foreground cursor-pointer"
              onClick={() => {
                gridApi?.deselectAll();
                setSelectedAudits([]);
              }}
            >
              <X className="w-3.5 h-3.5 mr-1" />
              Deselect ({selectedAudits.length})
            </Button>
          </div>
        </div>
      )}

      <div className={`w-full h-[400px] rounded-t-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<Audit>
          rowData={data || []}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          suppressCellFocus={true}
          rowSelection={{ mode: "multiRow", headerCheckbox: true, selectAll: "filtered" }}
          selectionColumnDef={{ pinned: "left", width: 50, minWidth: 50, maxWidth: 50 }}
          rowClassRules={rowClassRules}
          loading={isPending}
          pagination={false}
          enableFilterHandlers={true}
          filterHandlers={SERVER_FILTER_HANDLERS}
          enableCellTextSelection={true}
          animateRows={true}
          onGridReady={(params) => setGridApi(params.api)}
          onFilterChanged={handleFilterChanged}
          onSortChanged={(e) => onGridSortChanged?.(e.api)}
          onSelectionChanged={onSelectionChanged}
          onCellClicked={handleCellClick}
          onCellDoubleClicked={handleCellClick}
        />
      </div>

      <AuditUpdateSheet
        auditId={updateSheetAuditId}
        open={updateSheetAuditId !== null}
        onClose={() => setUpdateSheetAuditId(null)}
        onSuccess={() => {
          setUpdateSheetAuditId(null);
          refetch?.();
        }}
      />

      <AuditFieldActivitySheet
        auditId={fieldActivityAuditId}
        open={fieldActivityAuditId !== null}
        onClose={() => setFieldActivityAuditId(null)}
        onSuccess={() => {
          refetch?.();
        }}
      />
    </>
  );
};

export const AuditsOverview = ({ dateRange, pmId, isOyo: isOyoProp }: AuditsOverviewProps) => {
  const [searchParams, setSearchParams] = useSearchParams();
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
  }, [urlAuditId, selectedAuditId]);

  const openAuditDetails = useCallback(
    (id: number | string | null) => {
      if (id == null) return;
      const numId = Number(id);
      setSelectedAuditId(numId);
      setSearchParams((prev) => {
        const next = new URLSearchParams(prev);
        next.set("auditId", String(id));
        return next;
      });
    },
    [setSearchParams]
  );

  const closeAuditDetails = useCallback(() => {
    setSelectedAuditId(null);
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.delete("auditId");
        return next;
      },
      { replace: true }
    );
  }, [setSearchParams]);

  const { gridFilters, syncGridFilters } = useServerGridFilters({ debounceMs: 200 });
  const { sort, syncGridSort } = useServerGridSort({ field: "scheduledDate", order: "DESC" });

  const filter = useMemo(() => {
    const filterObj: Record<string, unknown> = {
      status: "pending",
    };
    if (isOyoProp !== undefined) {
      filterObj.isOyo = isOyoProp;
    }
    if (dateRange?.from) {
      filterObj.dateRange = {
        from: format(dateRange.from, "yyyy-MM-dd"),
        to: format(dateRange.to ?? dateRange.from, "yyyy-MM-dd"),
      };
    }
    if (pmId) {
      filterObj.pmId = pmId;
    }
    if (gridFilters) {
      filterObj.gridFilters = gridFilters;
    }
    return filterObj;
  }, [dateRange, pmId, isOyoProp, gridFilters]);

  const { page, perPage, setPage, handlePerPageChange } = useServerPagination(
    50,
    JSON.stringify({ filter, sort })
  );

  const { data = [], total, isPending, isFetching, refetch } = useGetList<Audit>("audits", {
    pagination: { page, perPage },
    sort,
    filter,
  });

  return (
    <Card>
      <CardContent>
        <AuditsHeader dateRange={dateRange} total={total} isPending={isPending} />
        <AuditsOverviewGrid
          data={data}
          isPending={isPending || isFetching}
          refetch={refetch}
          onSelectAudit={openAuditDetails}
          onGridFilterChanged={syncGridFilters}
          onGridSortChanged={syncGridSort}
          isOyo={isOyoProp}
        />
        <ServerPaginationBar
          page={page}
          perPage={perPage}
          total={total}
          itemCount={data.length}
          pageSizeOptions={[20, 50, 100]}
          onPageChange={setPage}
          onPerPageChange={handlePerPageChange}
          isLoading={isPending || isFetching}
          itemLabel="audit(s)"
        />
      </CardContent>
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={closeAuditDetails}
      />
    </Card>
  );
};

export default AuditsOverview;
