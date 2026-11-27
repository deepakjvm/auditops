import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { ListBase, useGetIdentity, useGetList, useListContext, usePermissions } from "ra-core";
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
import { Card, CardContent } from "@/components/ui/card";
import { Calendar, FileEdit, X } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import type { DateRange } from "react-day-picker";
import { format, parseISO } from "date-fns";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { AuditUpdateSheet } from "../audits/AuditUpdateSheet";
import { AssignVendorAgentsDialog } from "../audits/AssignVendorAgentsDialog";
import { apiUrl, httpClient } from "../dataProvider";
import { toast } from "sonner";
import type { Audit } from "../types";
import { isTomorrowOrDayAfter } from "../audits/scheduledUtils";
import { isMissedAudit, useAuditColumnDefs, downloadUpdateTemplate } from "../audits2/useAuditColumnDefs";

ModuleRegistry.registerModules([AllCommunityModule]);

interface AuditsOverviewProps {
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const AuditsHeader = ({ dateRange }: { dateRange?: DateRange }) => {
  const { total, isPending } = useListContext<Audit>();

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
  onSelectAudit,
  isOyo: isOyoProp,
}: {
  onSelectAudit: (id: number | string) => void;
  isOyo?: boolean;
}) => {
  const { data, isPending, refetch } = useListContext<Audit>();
  const queryClient = useQueryClient();
  const { data: identity } = useGetIdentity();
  const { permissions } = usePermissions();

  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    identity?.role === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));
  const isOyo = isOyoProp !== undefined ? isOyoProp : Boolean(identity?.isOyo);

  const [updatingAuditId, setUpdatingAuditId] = useState<number | null>(null);
  const [updatingDateAuditId, setUpdatingDateAuditId] = useState<number | null>(null);
  const [assigningVendorAudit, setAssigningVendorAudit] = useState<Audit | null>(null);
  const [updateSheetAuditId, setUpdateSheetAuditId] = useState<number | null>(null);
  const [selectedAudits, setSelectedAudits] = useState<Audit[]>([]);
  const [gridApi, setGridApi] = useState<any>(null);

  const handleFilterChanged = useCallback((event: { api: any }) => {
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
  }, []);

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

  const { data: vendorsData = [] } = useGetList("vendors", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: variablesData = [] } = useGetList("variables", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: freelancersData = [] } = useGetList("freelancers", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: internalAuditorsData = [] } = useGetList("internal-auditors", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
    filter: { includePms: true },
  });

  const handleAssignAudit = useCallback(
    async (auditId: number, payload: any) => {
      if (isBusinessHead) {
        toast.error("Business Heads have view-only access to audits");
        return;
      }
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
          queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["pendingCnt"] }),
        ]);
        refetch?.();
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
          queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/reschedulings"] }),
          queryClient.invalidateQueries({ queryKey: ["reschedulings"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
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
    internalAuditorsData,
    freelancersData,
    handleAssignAudit,
    updatingAuditId,
    handleUpdateAuditDate,
    updatingDateAuditId,
    setAssigningVendorAudit,
    openAuditDetails: onSelectAudit,
    openAuditUpdate: (id) => setUpdateSheetAuditId(Number(id)),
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
      filter: true,
      resizable: true,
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

      <div className={`w-full h-[400px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<Audit>
          rowData={data || []}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          suppressCellFocus={true}
          rowSelection={{ mode: "multiRow", headerCheckbox: true, selectAll: "filtered" }}
          selectionColumnDef={{ pinned: "left", width: 50, minWidth: 50, maxWidth: 50 }}
          rowClassRules={rowClassRules}
          loading={isPending}
          pagination={true}
          paginationPageSize={20}
          paginationPageSizeSelector={[10, 20, 50, 100]}
          enableCellTextSelection={true}
          animateRows={true}
          onGridReady={(params) => setGridApi(params.api)}
          onFilterChanged={handleFilterChanged}
          onSelectionChanged={onSelectionChanged}
          onCellClicked={handleCellClick}
          onCellDoubleClicked={handleCellClick}
        />
      </div>

      <AssignVendorAgentsDialog
        audit={assigningVendorAudit}
        open={!!assigningVendorAudit}
        onClose={() => setAssigningVendorAudit(null)}
        vendors={vendorsData}
        variables={variablesData}
        internalAuditors={internalAuditorsData}
        freelancers={freelancersData}
        onAssign={handleAssignAudit}
        isSaving={updatingAuditId === assigningVendorAudit?.id}
      />

      <AuditUpdateSheet
        auditId={updateSheetAuditId}
        open={updateSheetAuditId !== null}
        onClose={() => setUpdateSheetAuditId(null)}
        onSuccess={() => {
          setUpdateSheetAuditId(null);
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
    return filterObj;
  }, [dateRange, pmId, isOyoProp]);

  return (
    <Card>
      <CardContent>
        <ListBase
          key={filter ? JSON.stringify(filter) : "pending-audits"}
          resource="audits"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "scheduledDate", order: "DESC" }}
        >
          <AuditsHeader dateRange={dateRange} />
          <AuditsOverviewGrid onSelectAudit={openAuditDetails} isOyo={isOyoProp} />
        </ListBase>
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
