import { useMemo } from "react";
import { Link } from "react-router";
import type { ColDef, ICellRendererParams, ValueGetterParams } from "ag-grid-community";
import { format } from "date-fns";
import { AlertTriangle, ExternalLink, Eye, FileEdit, XCircle } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { apiUrl } from "../dataProvider";
import type { Audit } from "../types";
import { agDateFilterParams } from "@/lib/agGridDateFilter";
import {
  getAuditBrandName,
  getAuditCityName,
  getAuditClientName,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";

export const downloadUpdateTemplate = async (auditIds: number | number[], isOyo?: boolean) => {
  const idsParam = Array.isArray(auditIds) ? auditIds.join(",") : auditIds;
  try {
    const token = localStorage.getItem("token");
    const headers: Record<string, string> = {};
    if (token) headers["Authorization"] = `Bearer ${token}`;
    const query = `ids=${idsParam}${isOyo ? "&isOyo=true" : ""}`;
    const res = await fetch(`${apiUrl}/audits/export-update-template?${query}`, { headers });
    if (!res.ok) throw new Error("Failed to download update template");
    const blob = await res.blob();
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    const contentDisposition = res.headers.get("content-disposition");
    let filename = isOyo
      ? `oyo_audits_update_${Array.isArray(auditIds) ? "selected" : auditIds}.xlsx`
      : `audits_update_${Array.isArray(auditIds) ? "selected" : auditIds}.xlsx`;
    if (contentDisposition) {
      const match = contentDisposition.match(/filename="?([^"]+)"?/);
      if (match && match[1]) filename = match[1];
    }
    link.setAttribute("download", filename);
    document.body.appendChild(link);
    link.click();
    link.parentNode?.removeChild(link);
    window.URL.revokeObjectURL(url);
  } catch (err) {
    console.error("Failed to download update template:", err);
  }
};

export const formatAuditDateDisplay = (scheduledDate?: string, endDate?: string) => {
  if (!scheduledDate) return "-";
  if (endDate && endDate > scheduledDate) {
    return `${format(new Date(scheduledDate), "dd MMM")} - ${format(new Date(endDate), "dd MMM yyyy")}`;
  }
  return format(new Date(scheduledDate), "dd MMM yyyy");
};

export const formatCurrency = (val: number | null | undefined) => {
  if (val == null) return "-";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};

/**
 * Returns true when an audit has at least one assigned employee, vendor, variable agent, or freelancer.
 */
export const hasAuditAssignee = (audit: Audit): boolean => {
  if (audit.assignedEmps && audit.assignedEmps.length > 0) return true;
  const agents = audit.assignedAgents || audit.assignedVars;
  if (agents && agents.length > 0) return true;
  if (audit.assignedFreelancers && audit.assignedFreelancers.length > 0) return true;
  if (audit.vendors && audit.vendors.length > 0) return true;
  if (audit.vendor) return true;
  if (audit.assignedAt) return true;
  return false;
};

export const isMissedAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review" ||
    s === "running" ||
    hasAuditAssignee(audit)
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

  if (audit.endDate && audit.endDate > audit.scheduledDate) {
    if (todayStr < audit.endDate) {
      return false;
    }
    if (todayStr === audit.endDate) {
      return normTo ? nowTimeStr >= normTo : false;
    }
    return true;
  }

  if (audit.scheduledDate === todayStr) {
    if (normTo) {
      if (isNightShift) {
        return false;
      }
      return nowTimeStr >= normTo;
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
      return (
        <Badge
          variant="outline"
          className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 font-medium text-[11px] px-1.5 py-0"
        >
          Unassigned
        </Badge>
      );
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
          className="bg-blue-100/80 text-blue-800 border-blue-300 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-800 font-medium text-[11px] px-1.5 py-0"
        >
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
  handleUpdateAuditDate?: (auditId: number, dateStr: string, reason?: string) => Promise<void>;
  updatingDateAuditId?: number | null;
  openAuditDetails: (id: number | string) => void;
  openAuditUpdate?: (id: number | string) => void;
}

export const useAuditColumnDefs = ({
  isOyo = false,
  isBusinessHead = false,
  handleUpdateAuditDate,
  updatingDateAuditId = null,
  openAuditDetails,
  openAuditUpdate,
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
          headerName: "Date added",
          field: "createdAt",
          minWidth: 125,
          width: 130,
          filter: "agDateColumnFilter",
          filterParams: agDateFilterParams,
          comparator: (valueA: any, valueB: any, nodeA: any, nodeB: any) => {
            const strA = valueA || "";
            const strB = valueB || "";
            if (strA !== strB) {
              return strA.localeCompare(strB);
            }
            const idA = nodeA?.data?.id ?? 0;
            const idB = nodeB?.data?.id ?? 0;
            return idA - idB;
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const val = params.data?.createdAt;
            if (!val) return <span className="text-muted-foreground">-</span>;
            try {
              const [y, m, d] = val.split("-").map(Number);
              if (y && m && d) {
                return <span>{format(new Date(y, m - 1, d), "dd MMM yyyy")}</span>;
              }
              return <span>{format(new Date(val), "dd MMM yyyy")}</span>;
            } catch {
              return <span>{val}</span>;
            }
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
          field: "hotel.code",
          minWidth: 110,
          width: 125,
          filter: "agTextColumnFilter",
          valueGetter: (params) => getAuditLocationCode(params.data) || "-",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const code = getAuditLocationCode(params.data);
            if (!code) return <span className="text-muted-foreground">-</span>;
            return <span className="font-mono text-xs text-foreground">{code}</span>;
          },
        },
        {
          headerName: "Oyo Name",
          field: "hotel.oyoName",
          minWidth: 170,
          flex: 1.2,
          filter: "agTextColumnFilter",
          valueGetter: (params) => getAuditLocationName(params.data) || "-",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const name = getAuditLocationName(params.data);
            const code = getAuditLocationCode(params.data);
            if (!name && !code) return <span className="text-muted-foreground">-</span>;
            return (
              <div className="flex items-center gap-1.5 truncate h-full">
                <span className="text-foreground truncate">{name || "-"}</span>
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
          headerName: "Hotel Name",
          field: "hotel.name",
          minWidth: 150,
          flex: 1.1,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.name || "-",
        },
        {
          headerName: "Operator",
          field: "hotel.operator",
          minWidth: 120,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.operator || "-",
        },
        {
          headerName: "Total Rooms",
          field: "hotel.roomCnt",
          minWidth: 105,
          flex: 0.7,
          type: "numericColumn",
          filter: "agNumberColumnFilter",
          valueFormatter: (params) => (params.value != null ? String(params.value) : "-"),
        },
        {
          headerName: "City",
          field: "hotel.address.city.name",
          minWidth: 120,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => getAuditCityName(params.data) || "-",
        },
        {
          headerName: "Cluster",
          field: "hotel.address.cluster",
          minWidth: 110,
          flex: 0.8,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.address?.cluster || "-",
        },
        {
          headerName: "Hub",
          field: "hotel.address.hub",
          minWidth: 110,
          flex: 0.8,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.address?.hub || "-",
        },
        {
          headerName: "Landmark",
          field: "hotel.address.landmark",
          minWidth: 130,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.address?.landmark || "-",
        },
        {
          headerName: "Address",
          field: "hotel.address.fullAddress",
          minWidth: 180,
          flex: 1.2,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.address?.fullAddress || "-",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const addr = params.data?.hotel?.address?.fullAddress;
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
          field: "hotel.address.pin",
          minWidth: 95,
          flex: 0.6,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.address?.pin || "-",
        },
        {
          headerName: "Map Link",
          field: "hotel.address.mapLink",
          minWidth: 110,
          flex: 0.8,
          filter: false,
          sortable: false,
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const link = params.data?.hotel?.address?.mapLink;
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
          field: "hotel.phone",
          minWidth: 120,
          flex: 0.8,
          filter: "agTextColumnFilter",
          valueGetter: (params) => params.data?.hotel?.phone || params.data?.store?.phoneNum || "-",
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
            if (s === "unassigned") return "Unassigned";
            if (s === "pending") return "Pending";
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
          minWidth: 165,
          flex: 1.0,
          filter: "agDateColumnFilter",
          filterParams: agDateFilterParams,
          sort: "desc",
          comparator: (valueA: any, valueB: any, nodeA: any, nodeB: any) => {
            const strA = valueA || "";
            const strB = valueB || "";
            if (strA !== strB) {
              return strA.localeCompare(strB);
            }
            const idA = nodeA?.data?.id ?? 0;
            const idB = nodeB?.data?.id ?? 0;
            return idA - idB;
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => (
            <span>
              {formatAuditDateDisplay(params.data?.scheduledDate, params.data?.endDate)}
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
            const emps =
              params.data?.assignedEmps?.length ??
              params.data?.internalEmployees?.length ??
              0;
            const vars = (params.data?.assignedAgents || params.data?.assignedVars)?.length ?? 0;
            const free =
              params.data?.assignedFreelancers?.length ??
              params.data?.freelancers?.length ??
              0;
            return params.data?.mandays != null ? params.data.mandays : emps + vars + free;
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const val = params.value ?? 0;
            return <span className="text-xs font-mono">{val}</span>;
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
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const val = params.value;
            if (!val || val === "-") return <span className="text-muted-foreground">-</span>;
            return <span className="text-xs truncate" title={val}>{val}</span>;
          },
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
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const val = params.value;
            if (!val || val === "-") return <span className="text-muted-foreground">-</span>;
            return <span className="text-xs truncate" title={val}>{val}</span>;
          },
        },
        {
          headerName: "Vendors",
          colId: "vendor",
          minWidth: 130,
          flex: 0.9,
          filter: "agTextColumnFilter",
          valueGetter: (params) => {
            if (params.data?.vendors && params.data.vendors.length > 0) {
              const names = params.data.vendors.map((v: any) => v?.name).filter(Boolean);
              if (names.length > 0) return names.join(", ");
            }
            const agentList = params.data?.assignedAgents || params.data?.assignedVars;
            if (agentList && agentList.length > 0) {
              const names = agentList
                .map((av: any) => av.variable?.vendor?.name)
                .filter(Boolean)
                .filter((n: string, i: number, arr: string[]) => arr.indexOf(n) === i);
              if (names.length > 0) return names.join(", ");
            }
            if (params.data?.vendor?.name) return params.data.vendor.name;
            return "-";
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const agentList = params.data?.assignedAgents || params.data?.assignedVars;
            const v =
              (params.data?.vendors && params.data.vendors.length > 0
                ? params.data.vendors.map((vend: any) => vend?.name).filter(Boolean).join(", ")
                : "") ||
              (agentList && agentList.length > 0
                ? agentList
                    .map((av: any) => av.variable?.vendor?.name)
                    .filter(Boolean)
                    .filter((n: string, i: number, arr: string[]) => arr.indexOf(n) === i)
                    .join(", ")
                : "") ||
              params.data?.vendor?.name;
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
            const agentList = params.data?.assignedAgents || params.data?.assignedVars;
            if (agentList && agentList.length > 0) {
              const names = agentList
                .map((av: any) => av.variable?.name || av.name)
                .filter(Boolean);
            if (names.length > 0) return names.join(", ");
            }
            return "-";
          },
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            const agentList = params.data?.assignedAgents || params.data?.assignedVars;
            const agents = agentList
              ?.map((av: any) => av.variable?.name || av.name)
              .filter(Boolean)
              .join(", ");
            if (!agents) return <span className="text-muted-foreground">-</span>;
            return <span className="truncate" title={agents}>{agents}</span>;
          },
        },
        {
          headerName: "Actions",
          minWidth: 95,
          width: 95,
          sortable: false,
          filter: false,
          pinned: "right",
          cellRenderer: (params: ICellRendererParams<Audit>) => {
            if (!params.data) return null;
            const audit = params.data;

            return (
              <div className="flex items-center justify-center gap-1.5 h-full">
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

                {!isBusinessHead && (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    className="h-7 w-7 p-0 text-primary hover:text-primary cursor-pointer"
                    onClick={(e) => {
                      e.stopPropagation();
                      if (openAuditUpdate) {
                        openAuditUpdate(audit.id);
                      } else {
                        downloadUpdateTemplate(audit.id, isOyo);
                      }
                    }}
                    title="Update audit details"
                    aria-label="Update audit details"
                  >
                    <FileEdit className="size-3.5" />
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
        headerName: "Audit ID",
        field: "id",
        minWidth: 95,
        width: 95,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        pinned: "left",
      },
      {
        headerName: "Date added",
        field: "createdAt",
        minWidth: 125,
        width: 130,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        comparator: (valueA: any, valueB: any, nodeA: any, nodeB: any) => {
          const strA = valueA || "";
          const strB = valueB || "";
          if (strA !== strB) {
            return strA.localeCompare(strB);
          }
          const idA = nodeA?.data?.id ?? 0;
          const idB = nodeB?.data?.id ?? 0;
          return idA - idB;
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const val = params.data?.createdAt;
          if (!val) return <span className="text-muted-foreground">-</span>;
          try {
            const [y, m, d] = val.split("-").map(Number);
            if (y && m && d) {
              return <span>{format(new Date(y, m - 1, d), "dd MMM yyyy")}</span>;
            }
            return <span>{format(new Date(val), "dd MMM yyyy")}</span>;
          } catch {
            return <span>{val}</span>;
          }
        },
      },
      {
        headerName: "Party Code",
        field: "store.code",
        minWidth: 120,
        width: 130,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditLocationCode(params.data) || "-",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const code = getAuditLocationCode(params.data);
          if (!code) return <span className="text-muted-foreground">-</span>;
          return <span className="font-mono text-xs text-foreground">{code}</span>;
        },
      },
      {
        headerName: "Party",
        field: "store.name",
        minWidth: 180,
        flex: 1.3,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditLocationName(params.data) || "-",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const name = getAuditLocationName(params.data);
          if (!name) return <span className="text-muted-foreground">-</span>;
          return (
            <div className="flex items-center truncate h-full">
              <span className="text-foreground truncate">{name}</span>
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
        valueGetter: (params) => getAuditClientName(params.data) || "-",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditBrandName(params.data) || "-",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 120,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditCityName(params.data) || "-",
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
          if (s === "unassigned") return "Unassigned";
          if (s === "pending") return "Pending";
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
        minWidth: 165,
        flex: 1.0,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        sort: "desc",
        comparator: (valueA: any, valueB: any, nodeA: any, nodeB: any) => {
          const strA = valueA || "";
          const strB = valueB || "";
          if (strA !== strB) {
            return strA.localeCompare(strB);
          }
          const idA = nodeA?.data?.id ?? 0;
          const idB = nodeB?.data?.id ?? 0;
          return idA - idB;
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => (
          <span>
            {formatAuditDateDisplay(params.data?.scheduledDate, params.data?.endDate)}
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
          const emps =
            params.data?.assignedEmps?.length ??
            params.data?.internalEmployees?.length ??
            0;
          const vars = (params.data?.assignedAgents || params.data?.assignedVars)?.length ?? 0;
          const free =
            params.data?.assignedFreelancers?.length ??
            params.data?.freelancers?.length ??
            0;
          return params.data?.mandays != null ? params.data.mandays : emps + vars + free;
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const val = params.value ?? 0;
          return <span className="text-xs font-mono">{val}</span>;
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
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const val = params.value;
          if (!val || val === "-") return <span className="text-muted-foreground">-</span>;
          return <span className="text-xs truncate" title={val}>{val}</span>;
        },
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
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const val = params.value;
          if (!val || val === "-") return <span className="text-muted-foreground">-</span>;
          return <span className="text-xs truncate" title={val}>{val}</span>;
        },
      },
      {
        headerName: "Vendor",
        colId: "vendor",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          if (params.data?.vendors && params.data.vendors.length > 0) {
            const names = params.data.vendors.map((v: any) => v?.name).filter(Boolean);
            if (names.length > 0) return names.join(", ");
          }
          const agentList = params.data?.assignedAgents || params.data?.assignedVars;
          if (agentList && agentList.length > 0) {
            const names = agentList
              .map((av: any) => av.variable?.vendor?.name)
              .filter(Boolean)
              .filter((n: string, i: number, arr: string[]) => arr.indexOf(n) === i);
            if (names.length > 0) return names.join(", ");
          }
          if (params.data?.vendor?.name) return params.data.vendor.name;
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const agentList = params.data?.assignedAgents || params.data?.assignedVars;
          const v =
            (params.data?.vendors && params.data.vendors.length > 0
              ? params.data.vendors.map((vend: any) => vend?.name).filter(Boolean).join(", ")
              : "") ||
            (agentList && agentList.length > 0
              ? agentList
                  .map((av: any) => av.variable?.vendor?.name)
                  .filter(Boolean)
                  .filter((n: string, i: number, arr: string[]) => arr.indexOf(n) === i)
                  .join(", ")
              : "") ||
            params.data?.vendor?.name;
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
          const agentList = params.data?.assignedAgents || params.data?.assignedVars;
          if (agentList && agentList.length > 0) {
            const names = agentList
              .map((av: any) => av.variable?.name || av.name)
              .filter(Boolean);
            if (names.length > 0) return names.join(", ");
          }
          return "-";
        },
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          const agentList = params.data?.assignedAgents || params.data?.assignedVars;
          const agents = agentList
            ?.map((av: any) => av.variable?.name || av.name)
            .filter(Boolean)
            .join(", ");
          if (!agents) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={agents}>{agents}</span>;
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
        minWidth: 95,
        width: 95,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams<Audit>) => {
          if (!params.data) return null;
          const audit = params.data;

          return (
            <div className="flex items-center justify-center gap-1.5 h-full">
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

              {!isBusinessHead && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 w-7 p-0 text-primary hover:text-primary cursor-pointer"
                  onClick={(e) => {
                    e.stopPropagation();
                    if (openAuditUpdate) {
                      openAuditUpdate(audit.id);
                    } else {
                      downloadUpdateTemplate(audit.id, isOyo);
                    }
                  }}
                  title="Update audit details"
                  aria-label="Update audit details"
                >
                  <FileEdit className="size-3.5" />
                </Button>
              )}
            </div>
          );
        },
      },
    ];
  }, [
    isOyo,
    isBusinessHead,
    handleUpdateAuditDate,
    updatingDateAuditId,
    openAuditDetails,
    openAuditUpdate,
  ]);
};
