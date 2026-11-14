import { useMemo } from "react";
import { Link } from "react-router";
import type { ColDef, ICellRendererParams, ValueGetterParams } from "ag-grid-community";
import { format } from "date-fns";
import { AlertTriangle, ExternalLink, Eye, Users, XCircle } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { AuditDateCell } from "../audits/AuditDateCell";
import {
  InternalAuditorCell,
  FreelancerCell,
  isAuditEditable,
  stopCellEvent,
} from "../audits/AuditorAndFreelancerCells";
import type { Audit } from "../types";

export const formatCurrency = (val: number | null | undefined) => {
  if (val == null) return "-";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};

export const isMissedAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review" ||
    s === "assigned" ||
    s === "running"
  ) {
    return false;
  }
  if (!audit.scheduledDate) return false;
  const now = new Date();
  const todayStr = format(now, "yyyy-MM-dd");
  const yesterday = new Date(now);
  yesterday.setDate(yesterday.getDate() - 1);
  const yesterdayStr = format(yesterday, "yyyy-MM-dd");
  const nowTimeStr = format(now, "HH:mm:ss");

  const timeFrom = audit.timeFrom ? String(audit.timeFrom).trim() : null;
  const timeTo = audit.timeTo ? String(audit.timeTo).trim() : null;
  const normTime = (t: string) => (t.length === 5 ? `${t}:00` : t);
  const normFrom = timeFrom ? normTime(timeFrom) : null;
  const normTo = timeTo ? normTime(timeTo) : null;

  const shift = audit.store?.shift;
  const isNightShift =
    normFrom && normTo
      ? normTo < normFrom
      : shift === "NIGHT_SHIFT" || (shift && String(shift).toLowerCase().includes("night"));

  if (audit.scheduledDate > todayStr) {
    return false;
  }

  if (audit.scheduledDate === todayStr) {
    if (normTo) {
      if (isNightShift) {
        return false;
      }
      return nowTimeStr >= normTo;
    }
    if (normFrom) {
      return nowTimeStr >= normFrom;
    }
    return false;
  }

  if (audit.scheduledDate === yesterdayStr) {
    if (isNightShift && normTo) {
      return nowTimeStr >= normTo;
    }
    return true;
  }

  return true;
};

export const renderStatusBadge = (
  status?: string | null,
  isMissed?: boolean,
  completedStatus?: string | null
) => {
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

  if (completedStatus === "REJECTED") {
    return (
      <Badge
        variant="outline"
        className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 font-medium text-[11px] px-1.5 py-0 gap-1"
      >
        <XCircle className="w-3 h-3 text-rose-600" />
        Rejected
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
    case "running":
      return (
        <Badge
          variant="outline"
          className="bg-blue-100/80 text-blue-800 border-blue-300 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-800 font-medium text-[11px] px-1.5 py-0 gap-1"
        >
          <span className="w-1.5 h-1.5 rounded-full bg-blue-600 animate-pulse shrink-0" />
          Running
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

export interface UseAuditColumnDefsOptions {
  isOyo?: boolean;
  isBusinessHead?: boolean;
  internalAuditorsData?: any[];
  freelancersData?: any[];
  handleAssignAudit: (auditId: number, payload: any) => Promise<void>;
  updatingAuditId?: number | null;
  handleUpdateAuditDate?: (auditId: number, dateStr: string, reason?: string) => Promise<void>;
  updatingDateAuditId?: number | null;
  setAssigningVendorAudit: (audit: Audit) => void;
  openAuditDetails: (id: number | string) => void;
}

export const useAuditColumnDefs = ({
  isOyo = false,
  isBusinessHead = false,
  internalAuditorsData = [],
  freelancersData = [],
  handleAssignAudit,
  updatingAuditId = null,
  handleUpdateAuditDate,
  updatingDateAuditId = null,
  setAssigningVendorAudit,
  openAuditDetails,
}: UseAuditColumnDefsOptions): ColDef<Audit>[] => {
  return useMemo<ColDef<Audit>[]>(() => {
    if (isOyo) {
      return [
        {
          headerName: "Audit ID",
          field: "id",
          minWidth: 95,
          width: 95,
          type: "numericColumn",
          filter: "agNumberColumnFilter",
          pinned: "left",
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
          headerName: "PI Amount",
          field: "proforma.amount",
          minWidth: 120,
          flex: 0.9,
          type: "numericColumn",
          filter: "agNumberColumnFilter",
          valueGetter: (params) => params.data?.proforma?.amount ?? null,
          valueFormatter: (params) => formatCurrency(params.value),
        },
        {
          headerName: "Code",
          field: "store.code",
          minWidth: 110,
          width: 125,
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
        {
          headerName: "Landmark",
          field: "store.landmark",
          minWidth: 130,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.landmark || "-",
        },
        {
          headerName: "Address",
          field: "store.address",
          minWidth: 180,
          flex: 1.2,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.address || "-",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const addr = params.data?.store?.address;
            if (!addr) return <span className="text-muted-foreground">-</span>;
            return (
              <span className="truncate block" title={addr}>
                {addr}
              </span>
            );
          },
        },
        {
          headerName: "PIN",
          field: "store.pin",
          minWidth: 95,
          flex: 0.6,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.pin || "-",
        },
        {
          headerName: "Map Link",
          field: "store.mapLink",
          minWidth: 110,
          flex: 0.8,
          filter: false,
          sortable: false,
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const link = params.data?.store?.mapLink;
            if (!link) return <span className="text-muted-foreground">-</span>;
            const href = link.startsWith("http") ? link : `https://${link}`;
            return (
              <a
                href={href}
                target="_blank"
                rel="noopener noreferrer"
                className="text-primary hover:underline flex items-center gap-1 text-xs h-full"
                onClick={(e) => e.stopPropagation()}
              >
                <span>View Map</span>
                <ExternalLink className="size-3 text-muted-foreground" />
              </a>
            );
          },
        },
        {
          headerName: "Phone",
          field: "store.phoneNum",
          minWidth: 120,
          flex: 0.8,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.store?.phoneNum || "-",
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
            if (s === "running") return "Running";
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
                {renderStatusBadge(params.data.status, isMissed, params.data.completed?.status)}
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
          cellRenderer: (params: ICellRendererParams<Audit>) =>
            !isBusinessHead && handleUpdateAuditDate ? (
              <AuditDateCell
                record={params.data}
                onUpdateDate={handleUpdateAuditDate}
                isUpdating={updatingDateAuditId === params.data?.id}
              />
            ) : (
              <span>
                {params.data?.scheduledDate
                  ? format(new Date(params.data.scheduledDate), "dd MMM yyyy")
                  : "-"}
              </span>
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
          headerName: "Commercial",
          field: "commercial",
          minWidth: 120,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.commercial || "-",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const val = params.data?.commercial;
            if (!val) return <span className="text-muted-foreground">-</span>;
            return <span className="font-medium text-xs">{val}</span>;
          },
        },
        {
          headerName: "Mandays",
          colId: "mandays",
          minWidth: 95,
          flex: 0.7,
          type: "numericColumn",
          filter: "agNumberColumnFilter",
          valueGetter: (params) => {
            if (params.data?.mandays != null) return params.data.mandays;
            const emps =
              params.data?.assignedEmps?.length ??
              (params.data?.internalEmployees?.length ?? (params.data?.completed?.employee ? 1 : 0));
            const vars = params.data?.assignedVars?.length ?? 0;
            const free =
              params.data?.assignedFreelancers?.length ??
              (params.data?.freelancers?.length ?? (params.data?.freelancer ? 1 : 0));
            return emps + vars + free;
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const val = params.value ?? 0;
            return <span className="font-semibold text-xs font-mono">{val}</span>;
          },
        },
        {
          headerName: "Internal Auditors",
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
              disabled={isBusinessHead}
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
              disabled={isBusinessHead}
            />
          ),
        },
        {
          headerName: "Vendors",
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
                  disabled={!editable || isBusinessHead}
                  onClick={(e) => {
                    stopCellEvent(e);
                    if (record && !isBusinessHead) {
                      setAssigningVendorAudit(record);
                    }
                  }}
                  className={cn(
                    "h-7 px-2.5 text-xs font-normal transition-colors cursor-pointer",
                    hasVendorsOrAgents
                      ? "bg-primary/5 hover:bg-primary/15 border-primary/40 text-primary font-medium"
                      : "hover:bg-muted text-muted-foreground",
                    isBusinessHead && "opacity-50 cursor-not-allowed"
                  )}
                  title={
                    isBusinessHead
                      ? "Business Heads have view-only access to audits"
                      : !editable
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
          minWidth: 70,
          width: 75,
          sortable: false,
          filter: false,
          pinned: "right",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            if (!params.data) return null;
            const audit = params.data;

            return (
              <div className="flex items-center justify-center h-full">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 w-7 p-0 text-primary hover:text-primary cursor-pointer"
                  onClick={(e) => {
                    e.stopPropagation();
                    openAuditDetails(audit.id);
                  }}
                  title="View audit details"
                  aria-label="View audit details"
                >
                  <Eye className="size-3.5" />
                </Button>
              </div>
            );
          },
        },
      ];
    }

    return [
      {
        headerName: "Audit ID",
        field: "id",
        minWidth: 95,
        width: 95,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        pinned: "left",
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
          if (s === "running") return "Running";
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
              {renderStatusBadge(params.data.status, isMissed, params.data.completed?.status)}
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
        cellRenderer: (params: ICellRendererParams<Audit>) =>
          !isBusinessHead && handleUpdateAuditDate ? (
            <AuditDateCell
              record={params.data}
              onUpdateDate={handleUpdateAuditDate}
              isUpdating={updatingDateAuditId === params.data?.id}
            />
          ) : (
            <span>
              {params.data?.scheduledDate
                ? format(new Date(params.data.scheduledDate), "dd MMM yyyy")
                : "-"}
            </span>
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
        headerName: "Commercial",
        field: "commercial",
        minWidth: 120,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.commercial || "-",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const val = params.data?.commercial;
          if (!val) return <span className="text-muted-foreground">-</span>;
          return <span className="font-medium text-xs">{val}</span>;
        },
      },
      {
        headerName: "Mandays",
        colId: "mandays",
        minWidth: 95,
        flex: 0.7,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueGetter: (params) => {
          if (params.data?.mandays != null) return params.data.mandays;
          const emps =
            params.data?.assignedEmps?.length ??
            (params.data?.internalEmployees?.length ?? (params.data?.completed?.employee ? 1 : 0));
          const vars = params.data?.assignedVars?.length ?? 0;
          const free =
            params.data?.assignedFreelancers?.length ??
            (params.data?.freelancers?.length ?? (params.data?.freelancer ? 1 : 0));
          return emps + vars + free;
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const val = params.value ?? 0;
          return <span className="font-semibold text-xs font-mono">{val}</span>;
        },
      },
      {
        headerName: "Internal Auditors",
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
            disabled={isBusinessHead}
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
            disabled={isBusinessHead}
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
                disabled={!editable || isBusinessHead}
                onClick={(e) => {
                  stopCellEvent(e);
                  if (record && !isBusinessHead) {
                    setAssigningVendorAudit(record);
                  }
                }}
                className={cn(
                  "h-7 px-2.5 text-xs font-normal transition-colors cursor-pointer",
                  hasVendorsOrAgents
                    ? "bg-primary/5 hover:bg-primary/15 border-primary/40 text-primary font-medium"
                    : "hover:bg-muted text-muted-foreground",
                  isBusinessHead && "opacity-50 cursor-not-allowed"
                )}
                title={
                  isBusinessHead
                    ? "Business Heads have view-only access to audits"
                    : !editable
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
        minWidth: 70,
        width: 75,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data) return null;
          const audit = params.data;

          return (
            <div className="flex items-center justify-center h-full">
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-7 w-7 p-0 text-primary hover:text-primary cursor-pointer"
                onClick={(e) => {
                  e.stopPropagation();
                  openAuditDetails(audit.id);
                }}
                title="View audit details"
                aria-label="View audit details"
              >
                <Eye className="size-3.5" />
              </Button>
            </div>
          );
        },
      },
    ];
  }, [
    isOyo,
    isBusinessHead,
    internalAuditorsData,
    freelancersData,
    handleAssignAudit,
    updatingAuditId,
    handleUpdateAuditDate,
    updatingDateAuditId,
    setAssigningVendorAudit,
    openAuditDetails,
  ]);
};
