import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { ListBase, useGetList, useListContext } from "ra-core";
import type { RaRecord } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  CellClickedEvent,
  CellDoubleClickedEvent,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import { useTheme } from "@/components/admin/use-theme";
import { Card, CardContent } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Calendar, Info, Users } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  InternalAuditorCell,
  FreelancerCell,
  isAuditEditable,
  stopCellEvent,
} from "../audits/AuditorAndFreelancerCells";
import { AssignVendorAgentsDialog } from "../audits/AssignVendorAgentsDialog";
import { apiUrl, httpClient } from "../dataProvider";
import { toast } from "sonner";
import { cn } from "@/lib/utils";

ModuleRegistry.registerModules([AllCommunityModule]);

interface UpcomingAudit extends RaRecord {
  scheduledDate?: string;
  storeCode?: string;
  store?: string;
  city?: string;
  client?: string;
  internalEmployees?: string[];
  employees?: string[];
  vendor?: string | null;
  vendorId?: number | null;
  vendorIds?: number[];
  vendors?: string[];
  agent?: string | null;
  agentId?: number | null;
  agentIds?: number[];
  freelancer?: string | null;
  freelancers?: string[];
  freelancerIds?: number[];
  status?: string;
}

interface AuditsOverviewProps {
  dateRange?: DateRange;
  pmId?: number;
}

const isAuditUnassigned = (record?: UpcomingAudit | null) => {
  if (!record) return false;
  if (record.status === "scheduled" || record.status === "unassigned") return true;
  if (record.status === "completed") return false;
  const hasEmployees =
    (Array.isArray(record.internalEmployees) && record.internalEmployees.length > 0) ||
    (Array.isArray(record.employees) && record.employees.length > 0);
  const hasVendor = typeof record.vendor === "string" && record.vendor.trim() !== "";
  const hasFreelancer =
    (Array.isArray(record.freelancers) && record.freelancers.length > 0) ||
    (typeof record.freelancer === "string" && record.freelancer.trim() !== "");
  const hasAgent = typeof record.agent === "string" && record.agent.trim() !== "";
  return !hasEmployees && !hasVendor && !hasFreelancer && !hasAgent;
};

const AuditsHeader = ({ dateRange }: { dateRange?: DateRange }) => {
  const { total, isPending } = useListContext();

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
}: {
  onSelectAudit: (id: number) => void;
}) => {
  const { data, isPending } = useListContext<UpcomingAudit>();
  const queryClient = useQueryClient();
  const [updatingAuditId, setUpdatingAuditId] = useState<number | null>(null);
  const [assigningAudit, setAssigningAudit] = useState<UpcomingAudit | null>(null);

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
  });

  const handleAssign = useCallback(
    async (auditId: number, payload: any) => {
      setUpdatingAuditId(auditId);
      try {
        await httpClient(`${apiUrl}/audits/${auditId}/assign`, {
          method: "PUT",
          body: JSON.stringify(payload),
        });
        toast.success("Audit assignment updated successfully");
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: ["audits/upcoming"] }),
          queryClient.invalidateQueries({ queryKey: ["audits"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
        ]);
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
    [queryClient]
  );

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

  const columnDefs = useMemo<ColDef<UpcomingAudit>[]>(
    () => [
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        minWidth: 125,
        flex: 0.8,
        valueFormatter: (params) => {
          if (!params.value) return "-";
          try {
            return format(new Date(params.value), "MMM dd, yyyy");
          } catch {
            return String(params.value);
          }
        },
      },
      {
        headerName: "Party Code",
        field: "storeCode",
        minWidth: 120,
        flex: 0.8,
        valueGetter: (params) => params.data?.storeCode || "-",
      },
      {
        headerName: "Party name",
        field: "store",
        minWidth: 160,
        flex: 1.1,
        cellClass: "font-medium",
      },
      {
        headerName: "City",
        field: "city",
        minWidth: 100,
        flex: 0.7,
      },
      {
        headerName: "Client",
        field: "client",
        minWidth: 110,
        flex: 0.8,
      },
      {
        headerName: "Auditor",
        field: "internalEmployees",
        colId: "auditor",
        minWidth: 150,
        flex: 1.0,
        valueGetter: (params) => {
          const record = params.data;
          if (!record) return "-";
          const emps =
            record.internalEmployees?.join(", ") ||
            record.employees?.join(", ");
          if (emps) return emps;
          if (record.status === "completed") return "Completed";
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => (
          <InternalAuditorCell
            record={params.data}
            auditors={internalAuditorsData}
            onAssign={handleAssign}
            isUpdating={updatingAuditId === params.data?.id}
          />
        ),
      },
      {
        headerName: "Vendor",
        field: "vendor",
        colId: "vendor",
        minWidth: 140,
        flex: 0.9,
        valueGetter: (params) => params.data?.vendor || "-",
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const vendorStr = params.data?.vendor;
          if (!vendorStr) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={vendorStr}>{vendorStr}</span>;
        },
      },
      {
        headerName: "Vendor agents",
        field: "agent",
        colId: "agent",
        minWidth: 140,
        flex: 0.9,
        valueGetter: (params) => params.data?.agent || "-",
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const agentStr = params.data?.agent;
          if (!agentStr) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={agentStr}>{agentStr}</span>;
        },
      },
      {
        headerName: "Freelancers",
        field: "freelancer",
        colId: "freelancer",
        minWidth: 150,
        flex: 1.0,
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => (
          <FreelancerCell
            record={params.data}
            freelancers={freelancersData}
            onAssign={handleAssign}
            isUpdating={updatingAuditId === params.data?.id}
          />
        ),
      },
      {
        headerName: "Status",
        field: "status",
        minWidth: 110,
        flex: 0.7,
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const record = params.data;
          if (!record) return null;
          if (record.status === "completed") {
            return (
              <div className="flex items-center h-full">
                <Badge
                  variant="outline"
                  className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800 text-[11px] font-medium px-1.5 py-0"
                >
                  Completed
                </Badge>
              </div>
            );
          }
          if (
            record.status === "assigned" ||
            (!isAuditUnassigned(record) && record.status !== "scheduled" && record.status !== "unassigned")
          ) {
            return (
              <div className="flex items-center h-full">
                <Badge
                  variant="outline"
                  className="bg-indigo-100/80 text-indigo-800 border-indigo-300 dark:bg-indigo-950/60 dark:text-indigo-300 dark:border-indigo-800 text-[11px] font-medium px-1.5 py-0"
                >
                  Assigned
                </Badge>
              </div>
            );
          }
          if (record.status === "pending") {
            return (
              <div className="flex items-center h-full">
                <Badge
                  variant="outline"
                  className="bg-yellow-50 text-yellow-800 border-yellow-300 dark:bg-yellow-950/40 dark:text-yellow-400 text-[11px] font-medium px-1.5 py-0"
                >
                  Unscheduled
                </Badge>
              </div>
            );
          }
          return (
            <div className="flex items-center h-full">
              <Badge
                variant="outline"
                className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium px-1.5 py-0"
              >
                Unassigned
              </Badge>
            </div>
          );
        },
      },
      {
        headerName: "Select vendor agents",
        colId: "selectVendorAgents",
        minWidth: 195,
        flex: 1.1,
        sortable: false,
        filter: false,
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const record = params.data;
          const editable = isAuditEditable(record);
          const hasVendorsOrAgents = Boolean(
            record?.vendor ||
            record?.agent ||
            (record?.vendorIds && record.vendorIds.length > 0) ||
            (record?.agentIds && record.agentIds.length > 0)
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
                    setAssigningAudit(record);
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
        headerName: "Actions",
        colId: "actions",
        minWidth: 120,
        width: 130,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          if (!params.data?.id) return null;
          const auditId = Number(params.data.id);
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
                onClick={(e) => {
                  stopCellEvent(e);
                  onSelectAudit(auditId);
                }}
                className="h-7 px-2.5 text-xs font-normal gap-1.5 text-primary hover:text-primary cursor-pointer"
                title="View audit details"
              >
                <Info className="size-3.5" />
                Details
              </Button>
            </div>
          );
        },
      },
    ],
    [
      freelancersData,
      internalAuditorsData,
      handleAssign,
      updatingAuditId,
      onSelectAudit,
    ]
  );

  const rowClassRules = useMemo(
    () => ({
      "bg-amber-50/70 hover:bg-amber-100/70 dark:bg-amber-950/30 dark:hover:bg-amber-950/50 border-l-4 border-l-amber-500 font-medium cursor-pointer":
        (params: { data?: UpcomingAudit }) => isAuditUnassigned(params.data),
      "hover:bg-emerald-50/50 dark:hover:bg-emerald-950/20 border-l-4 border-l-emerald-500 cursor-pointer":
        (params: { data?: UpcomingAudit }) => params.data?.status === "completed",
      "hover:bg-muted/50 border-l-4 border-l-indigo-400 cursor-pointer":
        (params: { data?: UpcomingAudit }) =>
          Boolean(params.data && params.data.status !== "completed" && !isAuditUnassigned(params.data)),
    }),
    []
  );

  const handleCellClick = useCallback(
    (event: CellClickedEvent<UpcomingAudit> | CellDoubleClickedEvent<UpcomingAudit>) => {
      const colId = event.column?.getColId() || event.colDef?.field;
      if (
        colId === "actions" ||
        colId === "selectVendorAgents" ||
        colId === "freelancer" ||
        colId === "auditor" ||
        colId === "internalEmployees"
      ) {
        return;
      }
      const target = event.event?.target as HTMLElement | null;
      if (
        target?.closest(
          'button, [role="combobox"], [data-slot="popover"], [data-slot="popover-content"], [data-radix-popper-content-wrapper], [data-slot="command"], [data-slot="dialog"], input, [tabindex]'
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
      <div className={`w-full h-[400px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<UpcomingAudit>
          rowData={data || []}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          suppressCellFocus={true}
          rowClassRules={rowClassRules}
          loading={isPending}
          pagination={true}
          paginationPageSize={20}
          paginationPageSizeSelector={[10, 20, 50, 100]}
          enableCellTextSelection={true}
          animateRows={true}
          onCellClicked={handleCellClick}
          onCellDoubleClicked={handleCellClick}
        />
      </div>

      <AssignVendorAgentsDialog
        audit={assigningAudit}
        open={!!assigningAudit}
        onClose={() => setAssigningAudit(null)}
        vendors={vendorsData}
        variables={variablesData}
        internalAuditors={internalAuditorsData}
        freelancers={freelancersData}
        onAssign={handleAssign}
        isSaving={updatingAuditId === assigningAudit?.id}
      />
    </>
  );
};

export const AuditsOverview = ({ dateRange, pmId }: AuditsOverviewProps) => {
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
  }, [urlAuditId]);

  const openAuditDetails = useCallback((id: number | string | null) => {
    if (id == null) return;
    const numId = Number(id);
    setSelectedAuditId(numId);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set("auditId", String(id));
      return next;
    });
  }, [setSearchParams]);

  const closeAuditDetails = useCallback(() => {
    setSelectedAuditId(null);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.delete("auditId");
      return next;
    }, { replace: true });
  }, [setSearchParams]);

  const filter = useMemo(() => {
    const filterObj: Record<string, unknown> = {};
    if (dateRange?.from) {
      filterObj.dateRange = {
        from: format(dateRange.from, "yyyy-MM-dd"),
        to: format(dateRange.to ?? dateRange.from, "yyyy-MM-dd"),
      };
    }
    if (pmId) {
      filterObj.pmId = pmId;
    }
    return Object.keys(filterObj).length > 0 ? filterObj : undefined;
  }, [dateRange, pmId]);

  return (
    <Card>
      <CardContent>
        <ListBase
          key={filter ? JSON.stringify(filter) : "pending-audits"}
          resource="audits/pending-audits"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "scheduledDate", order: "ASC" }}
        >
          <AuditsHeader dateRange={dateRange} />
          <AuditsOverviewGrid onSelectAudit={openAuditDetails} />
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
