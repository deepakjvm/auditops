import * as React from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { differenceInCalendarDays, format, parseISO } from "date-fns";
import { toast } from "sonner";
import {
  Calendar,
  CalendarClock,
  CheckCircle2,
  Clock,
  AlertTriangle,
  UserCheck,
  XCircle,
  Building2,
  MapPin,
  Phone,
  Mail,
  FileText,
  User,
  Users,
  Briefcase,
  ShieldCheck,
  FileCheck,
  FileSpreadsheet,
  ExternalLink,
  ReceiptText,
  AlertCircle,
  RotateCcw,
  Loader2,
  Camera,
  Video,
  Trash2,
} from "lucide-react";
import { Link } from "react-router";

import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetDescription,
  SheetFooter,
} from "@/components/ui/sheet";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
  DialogFooter,
} from "@/components/ui/dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Separator } from "@/components/ui/separator";
import { Skeleton } from "@/components/ui/skeleton";
import { usePermissions } from "ra-core";
import { apiUrl, httpClient } from "../dataProvider";
import { RescheduleDialog } from "../assigned/RescheduleDialog";
import { CancelDialog } from "./CancelDialog";
import { ResetToPendingDialog } from "../cancelled/ResetToPendingDialog";
import { DeleteAuditDialog } from "./DeleteAuditDialog";
import { AssignAuditors, getReassignInitialValues } from "../scheduled/AssignAuditors";
import { formatStockistType } from "@/lib/formatters";
import { AuditDetailResponse } from "../types";

interface AuditDetailsSheetProps {
  auditId: number | string | null;
  open: boolean;
  onClose: () => void;
  canReschedule?: boolean;
}

const AuditorPresenceLinks: React.FC<{
  auditId?: number | string | null;
  onNavigate?: () => void;
}> = ({ auditId, onNavigate }) => {
  if (!auditId) return null;
  return (
    <div className="mt-2 pt-2 border-t border-muted/60 flex items-center justify-between text-[11px] gap-2">
      <Link
        to={`/audits/${auditId}/selfies?type=checkin`}
        onClick={onNavigate}
        className="inline-flex items-center gap-1 text-emerald-700 dark:text-emerald-400 hover:underline font-medium"
        title="View Check-in Selfies"
      >
        <Camera className="h-3 w-3" />
        <span>Check-in Selfies</span>
        <ExternalLink className="h-2.5 w-2.5 opacity-60" />
      </Link>
      <Link
        to={`/audits/${auditId}/selfies?type=checkout`}
        onClick={onNavigate}
        className="inline-flex items-center gap-1 text-purple-700 dark:text-purple-400 hover:underline font-medium"
        title="View Check-out Selfies"
      >
        <Camera className="h-3 w-3" />
        <span>Check-out Selfies</span>
        <ExternalLink className="h-2.5 w-2.5 opacity-60" />
      </Link>
    </div>
  );
};

export const AuditDetailsSheet: React.FC<AuditDetailsSheetProps> = ({
  auditId,
  open,
  onClose,
  canReschedule: canRescheduleProp,
}) => {
  const { permissions } = usePermissions();
  const isAuditor = permissions === "ROLE_AUDITOR";
  const canReschedule =
    canRescheduleProp !== undefined
      ? canRescheduleProp
      : !isAuditor && (permissions === "ROLE_PROJECT_MANAGER" || permissions === "ROLE_BUSINESS_HEAD");

  const [rescheduleOpen, setRescheduleOpen] = React.useState(false);
  const [cancelOpen, setCancelOpen] = React.useState(false);
  const [deleteOpen, setDeleteOpen] = React.useState(false);
  const [resetOpen, setResetOpen] = React.useState(false);
  const [reassignOpen, setReassignOpen] = React.useState(false);
  const [approveOpen, setApproveOpen] = React.useState(false);
  const [approving, setApproving] = React.useState(false);
  const queryClient = useQueryClient();
  const {
    data: audit,
    isLoading,
    isError,
    refetch,
  } = useQuery<AuditDetailResponse | null>({
    queryKey: ["auditDetails", auditId],
    queryFn: async () => {
      if (!auditId) return null;
      const response = await httpClient(`${apiUrl}/audits/${auditId}`);
      return response.json;
    },
    enabled: !!auditId && open,
  });

  const isOyoAudit = Boolean(
    audit?.store?.totalRooms != null ||
    audit?.store?.hotelName ||
    audit?.store?.cluster ||
    audit?.store?.hub ||
    audit?.store?.pin ||
    audit?.store?.mapLink ||
    audit?.store?.brand?.name === "OYO" ||
    audit?.store?.brand?.client?.name === "OYO"
  );

  const handleApprove = async () => {
    if (!audit) return;
    setApproving(true);
    try {
      await httpClient(`${apiUrl}/audits/in-review/${audit.id}/approve`, {
        method: "POST",
      });
      toast.success(`Audit #${audit.id} approved successfully and moved to Completed.`);
      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["audits/in-review"] });
      queryClient.invalidateQueries({ queryKey: ["audits/completed"] });
      refetch();
      setApproveOpen(false);
    } catch (err: any) {
      toast.error(err.message || "Failed to approve audit");
    } finally {
      setApproving(false);
    }
  };

  const formatDate = (dateStr?: string | null) => {
    if (!dateStr) return "-";
    try {
      return format(parseISO(dateStr), "dd MMM yyyy");
    } catch {
      return dateStr;
    }
  };

  const formatTimeRange = (timeFrom?: string | null, timeTo?: string | null) => {
    if (!timeFrom && !timeTo) return null;
    const fromStr = timeFrom ? timeFrom.slice(0, 5) : "";
    const toStr = timeTo ? timeTo.slice(0, 5) : "";
    if (fromStr && toStr) {
      const isNextDay = toStr < fromStr;
      return `${fromStr} - ${toStr}${isNextDay ? " (+1 day)" : ""}`;
    }
    return fromStr || toStr;
  };

  const formatDateTime = (dateTimeStr?: string | null) => {
    if (!dateTimeStr) return "-";
    try {
      return format(parseISO(dateTimeStr), "dd MMM yyyy, hh:mm a");
    } catch {
      return dateTimeStr;
    }
  };

  const formatCurrency = (amount?: number | null) => {
    if (amount === undefined || amount === null) return "-";
    return `₹${Number(amount).toLocaleString("en-IN")}`;
  };

  const renderStatusBadge = (status?: string) => {
    const s = (status || "").toLowerCase();
    switch (s) {
      case "pending":
        return (
          <Badge
            variant="outline"
            className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 gap-1.5 font-medium"
          >
            <Clock className="h-3.5 w-3.5" />
            Unscheduled
          </Badge>
        );
      case "unassigned":
      case "scheduled":
        return (
          <Badge
            variant="outline"
            className="bg-blue-50 text-blue-700 border-blue-300 dark:bg-blue-950/40 dark:text-blue-400 gap-1.5 font-medium"
          >
            <Calendar className="h-3.5 w-3.5" />
            Unassigned
          </Badge>
        );
      case "missed":
        return (
          <Badge
            variant="outline"
            className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1.5 font-medium"
          >
            <AlertTriangle className="h-3.5 w-3.5" />
            Missed Schedule
          </Badge>
        );
      case "assigned":
      case "pending":
        return (
          <Badge
            variant="outline"
            className="bg-indigo-50 text-indigo-700 border-indigo-300 dark:bg-indigo-950/40 dark:text-indigo-400 gap-1.5 font-medium"
          >
            <UserCheck className="h-3.5 w-3.5" />
            Pending
          </Badge>
        );
      case "in_review":
      case "in-review":
      case "inreview":
        return (
          <Badge
            variant="outline"
            className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 gap-1.5 font-medium"
          >
            <Clock className="h-3.5 w-3.5" />
            In Review
          </Badge>
        );
      case "completed":
        return (
          <Badge
            variant="outline"
            className="bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-400 gap-1.5 font-medium"
          >
            <CheckCircle2 className="h-3.5 w-3.5" />
            Completed
          </Badge>
        );
      case "cancelled":
        return (
          <Badge
            variant="outline"
            className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1.5 font-medium"
          >
            <XCircle className="h-3.5 w-3.5" />
            Cancelled
          </Badge>
        );
      default:
        return (
          <Badge variant="secondary" className="capitalize">
            {status || "Unknown"}
          </Badge>
        );
    }
  };

  return (
    <>
      <Sheet open={open} onOpenChange={(isOpen) => !isOpen && onClose()}>
      <SheetContent
        side="right"
        className="sm:max-w-xl md:max-w-2xl w-full flex flex-col p-0 overflow-hidden"
      >
        {/* Header */}
        <SheetHeader className="p-6 pb-4 border-b bg-muted/20">
          <div className="flex items-center justify-between gap-2 pr-6">
            <span className="text-xs font-semibold tracking-wider text-muted-foreground uppercase">
              Audit #{auditId}
            </span>
            {renderStatusBadge(audit?.status)}
          </div>
          <SheetTitle className="text-xl font-bold mt-1 text-left line-clamp-1">
            {isLoading ? (
              <Skeleton className="h-6 w-48" />
            ) : (
              audit?.store?.name || "Audit Details"
            )}
          </SheetTitle>
          <SheetDescription className="text-left text-xs text-muted-foreground flex items-center gap-1.5 mt-0.5">
            {isLoading ? (
              <Skeleton className="h-4 w-64" />
            ) : (
              <>
                <span>Party Code: {audit?.store?.code || "-"}</span>
                <span>•</span>
                <span>
                  {audit?.store?.city?.name || "-"} (
                  {audit?.store?.city?.zone || "-"} Zone)
                </span>
              </>
            )}
          </SheetDescription>
        </SheetHeader>

        {/* Body Content */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">
          {isLoading ? (
            <div className="space-y-4">
              <Skeleton className="h-24 w-full" />
              <Skeleton className="h-32 w-full" />
              <Skeleton className="h-28 w-full" />
            </div>
          ) : isError || !audit ? (
            <div className="text-center py-12 text-muted-foreground">
              <p>Failed to load audit details.</p>
              <Button variant="outline" size="sm" onClick={onClose} className="mt-4">
                Close
              </Button>
            </div>
          ) : (
            <>
              {/* Quick Summary Grid */}
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-muted/40 p-3.5 rounded-lg border">
                {isOyoAudit ? (
                  <>
                    <div>
                      <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                        Total Rooms
                      </span>
                      <span className="text-base font-semibold">
                        {audit.store?.totalRooms != null ? audit.store.totalRooms.toLocaleString() : "-"}
                      </span>
                    </div>
                    <div>
                      <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                        Hub
                      </span>
                      <span className="text-base font-semibold">
                        {audit.store?.hub || "-"}
                      </span>
                    </div>
                  </>
                ) : (
                  <>
                    <div>
                      <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                        Stock Qty (SOH)
                      </span>
                      <span className="text-base font-semibold">
                        {audit.stockQty != null ? audit.stockQty.toLocaleString() : "-"}
                      </span>
                    </div>
                    <div>
                      <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                        Stock Value
                      </span>
                      <span className="text-base font-semibold">
                        {formatCurrency(audit.stockValue)}
                      </span>
                    </div>
                  </>
                )}
                <div>
                  <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                    Audit Date
                  </span>
                  <span className="text-base font-semibold">
                    {formatDate(audit.scheduledDate)}
                  </span>
                  {formatTimeRange(audit.timeFrom, audit.timeTo) && (
                    <span className="text-xs text-muted-foreground block font-normal">
                      {formatTimeRange(audit.timeFrom, audit.timeTo)}
                    </span>
                  )}
                </div>
                {!isAuditor ? (
                  <div>
                    <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                      Requested On
                    </span>
                    <span className="text-base font-semibold">
                      {formatDate(audit.proforma?.creationDate)}
                    </span>
                  </div>
                ) : (
                  <div>
                    <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                      Assigned On
                    </span>
                    <span className="text-base font-semibold">
                      {formatDate(audit.assignedAt)}
                    </span>
                  </div>
                )}
              </div>

              {/* Section 1: Store Details */}
              <div className="rounded-lg border bg-card p-4 space-y-3">
                <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                  <Building2 className="h-4 w-4" />
                  <span>{isOyoAudit ? "Oyo Hotel & Location Details" : "Store & Location Details"}</span>
                </div>
                <Separator />
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm">
                  {isOyoAudit ? (
                    <>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Oyo Name
                        </span>
                        <span className="font-medium">{audit.store?.name || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Hotel Name
                        </span>
                        <span className="font-medium">{audit.store?.hotelName || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Code
                        </span>
                        <span className="font-medium">{audit.store?.code || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Operator
                        </span>
                        <span className="font-medium">{audit.store?.operator || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Total Rooms
                        </span>
                        <span className="font-medium">
                          {audit.store?.totalRooms != null ? audit.store.totalRooms : "-"}
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          City & Zone
                        </span>
                        <span className="font-medium flex items-center gap-1">
                          <MapPin className="h-3.5 w-3.5 text-muted-foreground shrink-0" />
                          {audit.store?.city?.name || "-"} (
                          {audit.store?.city?.zone || "-"} Zone
                          {audit.store?.city?.state
                            ? `, ${audit.store.city.state}`
                            : ""}
                          )
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Cluster
                        </span>
                        <span className="font-medium">{audit.store?.cluster || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Hub
                        </span>
                        <span className="font-medium">{audit.store?.hub || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Landmark
                        </span>
                        <span className="font-medium">{audit.store?.landmark || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          PIN
                        </span>
                        <span className="font-medium">{audit.store?.pin || "-"}</span>
                      </div>
                      {audit.store?.mapLink && (
                        <div>
                          <span className="text-xs text-muted-foreground block">
                            Map Link
                          </span>
                          <a
                            href={audit.store.mapLink.startsWith("http") ? audit.store.mapLink : `https://${audit.store.mapLink}`}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="font-medium text-xs text-primary hover:underline inline-flex items-center gap-1"
                          >
                            <span>Open Map</span>
                            <ExternalLink className="h-3 w-3" />
                          </a>
                        </div>
                      )}
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Contact Phone
                        </span>
                        {audit.store?.phoneNum ? (
                          <span className="flex items-center gap-1 font-medium text-xs">
                            <Phone className="h-3 w-3 text-muted-foreground" />
                            {audit.store.phoneNum}
                          </span>
                        ) : (
                          "-"
                        )}
                      </div>
                      {audit.store?.address && (
                        <div className="sm:col-span-2">
                          <span className="text-xs text-muted-foreground block">
                            Full Address
                          </span>
                          <span className="font-medium text-xs">
                            {audit.store.address}
                          </span>
                        </div>
                      )}
                    </>
                  ) : (
                    <>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Party / Store Name
                        </span>
                        <span className="font-medium">{audit.store?.name || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Party Code
                        </span>
                        <span className="font-medium">{audit.store?.code || "-"}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Client
                        </span>
                        <span className="font-medium">
                          {audit.store?.brand?.client?.name || "-"}
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Brand
                        </span>
                        <span className="font-medium">
                          {audit.store?.brand?.name || "-"}
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Stockist Type
                        </span>
                        <span className="font-medium">
                          {formatStockistType(audit.store?.stockistType)}
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Store Type
                        </span>
                        <span className="font-medium">
                          {audit.store?.storeType?.name || "-"}
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          City & Zone
                        </span>
                        <span className="font-medium flex items-center gap-1">
                          <MapPin className="h-3.5 w-3.5 text-muted-foreground shrink-0" />
                          {audit.store?.city?.name || "-"} (
                          {audit.store?.city?.zone || "-"} Zone
                          {audit.store?.city?.state
                            ? `, ${audit.store.city.state}`
                            : ""}
                          )
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Store Contact
                        </span>
                        <div className="space-y-0.5">
                          {audit.store?.phoneNum && (
                            <span className="flex items-center gap-1 font-medium text-xs">
                              <Phone className="h-3 w-3 text-muted-foreground" />
                              {audit.store.phoneNum}
                            </span>
                          )}
                          {audit.store?.email && (
                            <span className="flex items-center gap-1 font-medium text-xs text-muted-foreground">
                              <Mail className="h-3 w-3" />
                              {audit.store.email}
                            </span>
                          )}
                          {!audit.store?.phoneNum && !audit.store?.email && "-"}
                        </div>
                      </div>
                      {audit.store?.address && (
                        <div className="sm:col-span-2">
                          <span className="text-xs text-muted-foreground block">
                            Full Address
                          </span>
                          <span className="font-medium text-xs">
                            {audit.store.address}
                          </span>
                        </div>
                      )}
                      {audit.store?.brand?.client?.regionalBizMgr && (
                        <div className="sm:col-span-2 bg-muted/30 p-2.5 rounded border text-xs flex justify-between items-center">
                          <div>
                            <span className="text-muted-foreground block">
                              Regional Business Manager (RBM)
                            </span>
                            <span className="font-semibold text-foreground">
                              {audit.store.brand.client.regionalBizMgr}
                            </span>
                          </div>
                          {audit.store.brand.client.rbmNum && (
                            <div className="text-right">
                              <span className="text-muted-foreground block">
                                RBM Contact
                              </span>
                              <span className="font-medium flex items-center gap-1">
                                <Phone className="h-3 w-3 text-muted-foreground" />
                                {audit.store.brand.client.rbmNum}
                              </span>
                            </div>
                          )}
                        </div>
                      )}
                    </>
                  )}
                </div>
              </div>

              {/* Section 2: Proforma Invoice Details (Hidden for Auditor) */}
              {!isAuditor ? (
                <div className="rounded-lg border bg-card p-4 space-y-3">
                  <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                    <FileText className="h-4 w-4" />
                    <span>Proforma Invoice Details</span>
                  </div>
                  <Separator />
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm">
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        PI Number
                      </span>
                      <span className="font-medium">
                        {audit.proforma?.number || "-"}
                      </span>
                    </div>
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Requested On
                      </span>
                      <span className="font-medium">
                        {formatDate(audit.proforma?.creationDate)}
                      </span>
                    </div>
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Invoice Amount
                      </span>
                      <span className="font-medium">
                        {formatCurrency(audit.proforma?.amount)}
                      </span>
                    </div>
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        GST
                      </span>
                      <span className="font-medium">
                        {formatCurrency(audit.proforma?.gst)}
                      </span>
                    </div>
                    {audit.proforma?.projectManager && (
                      <div className="sm:col-span-2 bg-muted/30 p-2.5 rounded border text-xs flex justify-between items-center">
                        <div>
                          <span className="text-muted-foreground block">
                            Project Manager
                          </span>
                          <span className="font-semibold text-foreground flex items-center gap-1">
                            <User className="h-3 w-3 text-muted-foreground" />
                            {audit.proforma.projectManager.name}
                          </span>
                        </div>
                        {audit.proforma.projectManager.email && (
                          <div className="text-right">
                            <span className="text-muted-foreground block">
                              Email
                            </span>
                            <span className="font-medium">
                              {audit.proforma.projectManager.email}
                            </span>
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                </div>
              ) : (
                audit.proforma?.projectManager && (
                  <div className="rounded-lg border bg-card p-4 space-y-3">
                    <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                      <User className="h-4 w-4" />
                      <span>Project Manager</span>
                    </div>
                    <Separator />
                    <div className="bg-muted/30 p-2.5 rounded border text-xs flex justify-between items-center">
                      <div>
                        <span className="text-muted-foreground block">
                          Project Manager
                        </span>
                        <span className="font-semibold text-foreground flex items-center gap-1">
                          <User className="h-3 w-3 text-muted-foreground" />
                          {audit.proforma.projectManager.name}
                        </span>
                      </div>
                      {audit.proforma.projectManager.email && (
                        <div className="text-right">
                          <span className="text-muted-foreground block">
                            Email
                          </span>
                          <span className="font-medium">
                            {audit.proforma.projectManager.email}
                          </span>
                        </div>
                      )}
                    </div>
                  </div>
                )
              )}

              {/* Section 3: Scheduling & Assignment */}
              <div className="rounded-lg border bg-card p-4 space-y-3">
                <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                  <Users className="h-4 w-4" />
                  <span>Auditors & Assignment</span>
                </div>
                <Separator />
                <div className="space-y-3 text-sm">
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Audit Date & Time
                      </span>
                      <span className="font-medium flex items-center gap-1 text-sm">
                        <Calendar className="h-3.5 w-3.5 text-muted-foreground" />
                        {formatDate(audit.scheduledDate)}
                      </span>
                      {formatTimeRange(audit.timeFrom, audit.timeTo) && (
                        <span className="text-xs text-muted-foreground flex items-center gap-1 mt-0.5">
                          <Clock className="h-3 w-3" />
                          {formatTimeRange(audit.timeFrom, audit.timeTo)}
                        </span>
                      )}
                    </div>
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Assigned Timestamp
                      </span>
                      <span className="font-medium text-xs">
                        {formatDateTime(audit.assignedAt)}
                      </span>
                    </div>
                  </div>

                  {/* Vendor Details */}
                  {((audit.assignedVendors && audit.assignedVendors.length > 0) || audit.vendor) ? (
                    <div className="space-y-1.5">
                      <span className="text-xs font-medium text-muted-foreground block">
                        Vendor Partners ({(audit.assignedVendors?.length || (audit.vendor ? 1 : 0))})
                      </span>
                      {(audit.assignedVendors && audit.assignedVendors.length > 0
                        ? audit.assignedVendors.map((av: any) => av.vendor ?? av)
                        : audit.vendor ? [audit.vendor] : []
                      ).map((v: any, idx: number) => (
                        <div key={v.id || idx} className="bg-muted/30 p-2.5 rounded border text-xs space-y-1">
                          <div className="flex items-center justify-between">
                            <span className="font-semibold text-foreground flex items-center gap-1.5 text-xs">
                              <Briefcase className="h-3.5 w-3.5 text-muted-foreground" />
                              Vendor: {v.name}
                            </span>
                            {v.phoneNum && (
                              <span className="text-muted-foreground flex items-center gap-1">
                                <Phone className="h-3 w-3" />
                                {v.phoneNum}
                              </span>
                            )}
                          </div>
                          {v.email && (
                            <span className="text-muted-foreground block">
                              {v.email}
                            </span>
                          )}
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="text-xs text-muted-foreground italic">
                      No vendor assigned.
                    </div>
                  )}

                    {/* Internal Employees */}
                    <div>
                      <span className="text-xs font-medium text-muted-foreground block mb-1">
                        Internal Auditors ({audit.assignedEmps?.length || 0})
                      </span>
                      {audit.assignedEmps && audit.assignedEmps.length > 0 ? (
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                          {audit.assignedEmps.map((ae: any, idx: number) => (
                            <div
                              key={ae.id || ae.employee?.id || idx}
                              className="flex flex-col text-xs p-2 rounded bg-muted/40 border space-y-1"
                            >
                              <div className="flex items-center justify-between">
                                <span className="font-semibold">
                                  {ae.employee?.name || `Auditor #${ae.employee?.id}`}
                                </span>
                                <Badge variant="outline" className="text-[10px] bg-sky-50 text-sky-700 border-sky-300 dark:bg-sky-950/40 dark:text-sky-400">
                                  Internal Auditor
                                </Badge>
                              </div>
                              <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                <span>{ae.employee?.email || "—"}</span>
                                {ae.employee?.phoneNum && (
                                  <span className="flex items-center gap-1">
                                    <Phone className="h-3 w-3" />
                                    {ae.employee.phoneNum}
                                  </span>
                                )}
                              </div>
                              <AuditorPresenceLinks
                                auditId={audit.id}
                                onNavigate={onClose}
                              />
                            </div>
                          ))}
                        </div>
                      ) : (
                        <span className="text-xs text-muted-foreground italic">
                          No internal auditors assigned.
                        </span>
                      )}
                    </div>

                    {/* Freelance Auditors */}
                    <div>
                      <span className="text-xs font-medium text-muted-foreground block mb-1">
                        Freelance Auditors ({audit.assignedFreelancers?.length || 0})
                      </span>
                      {audit.assignedFreelancers && audit.assignedFreelancers.length > 0 ? (
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                          {audit.assignedFreelancers.map((af: any, idx: number) => (
                            <div
                              key={af.id || af.freelancer?.id || idx}
                              className="flex flex-col text-xs p-2 rounded bg-muted/40 border space-y-1"
                            >
                              <div className="flex items-center justify-between">
                                <span className="font-semibold">
                                  {af.freelancer?.name || `Freelancer #${af.freelancer?.id}`}
                                </span>
                                <Badge variant="outline" className="text-[10px] bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400">
                                  Freelancer
                                </Badge>
                              </div>
                              <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                <span>{af.freelancer?.email || "—"}</span>
                                {af.freelancer?.phoneNum && (
                                  <span className="flex items-center gap-1">
                                    <Phone className="h-3 w-3" />
                                    {af.freelancer.phoneNum}
                                  </span>
                                )}
                              </div>
                              <AuditorPresenceLinks
                                auditId={audit.id}
                                onNavigate={onClose}
                              />
                            </div>
                          ))}
                        </div>
                      ) : (
                        <span className="text-xs text-muted-foreground italic">
                          No freelancers assigned.
                        </span>
                      )}
                    </div>

                    {/* Vendor Agents */}
                    <div>
                      <span className="text-xs font-medium text-muted-foreground block mb-1">
                        Vendor Agents ({audit.assignedVars?.length || 0})
                      </span>
                      {audit.assignedVars && audit.assignedVars.length > 0 ? (
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                          {audit.assignedVars.map((av: any, idx: number) => (
                            <div
                              key={av.id || av.variable?.id || idx}
                              className="flex flex-col text-xs p-2 rounded bg-muted/40 border space-y-1"
                            >
                              <div className="flex items-center justify-between">
                                <span className="font-semibold">
                                  {av.variable?.name || `Vendor Agent #${av.variable?.id}`}
                                </span>
                                <Badge variant="outline" className="text-[10px] bg-purple-50 text-purple-700 border-purple-300 dark:bg-purple-950/40 dark:text-purple-400">
                                  Vendor Agent
                                </Badge>
                              </div>
                              <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                <span>{av.variable?.email || "—"}</span>
                                {av.variable?.phoneNum && (
                                  <span className="flex items-center gap-1">
                                    <Phone className="h-3 w-3" />
                                    {av.variable.phoneNum}
                                  </span>
                                )}
                              </div>
                              <AuditorPresenceLinks
                                auditId={audit.id}
                                onNavigate={onClose}
                              />
                            </div>
                          ))}
                        </div>
                      ) : (
                        <span className="text-xs text-muted-foreground italic">
                          No vendor agents assigned.
                        </span>
                      )}
                    </div>
                  </div>
                </div>

                {/* Section: Field Selfies & QC Verification */}
                <div className="rounded-lg border bg-card p-4 space-y-3">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                      <Camera className="h-4 w-4" />
                      <span>Field Verification & QC Media</span>
                    </div>
                  </div>
                  <Separator />
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      className="h-9 justify-between text-xs font-medium text-emerald-700 dark:text-emerald-400 border-emerald-200/80 hover:bg-emerald-50 dark:hover:bg-emerald-950/30"
                      asChild
                    >
                      <Link to={`/audits/${audit.id}/selfies?type=checkin`} onClick={onClose}>
                        <span className="flex items-center gap-1.5 truncate">
                          <Camera className="h-3.5 w-3.5 shrink-0" />
                          <span className="truncate">Check-in Selfies</span>
                        </span>
                        <ExternalLink className="h-3 w-3 opacity-60 shrink-0" />
                      </Link>
                    </Button>

                    <Button
                      variant="outline"
                      size="sm"
                      className="h-9 justify-between text-xs font-medium text-purple-700 dark:text-purple-400 border-purple-200/80 hover:bg-purple-50 dark:hover:bg-purple-950/30"
                      asChild
                    >
                      <Link to={`/audits/${audit.id}/selfies?type=checkout`} onClick={onClose}>
                        <span className="flex items-center gap-1.5 truncate">
                          <Camera className="h-3.5 w-3.5 shrink-0" />
                          <span className="truncate">Check-out Selfies</span>
                        </span>
                        <ExternalLink className="h-3 w-3 opacity-60 shrink-0" />
                      </Link>
                    </Button>

                    <Button
                      variant="outline"
                      size="sm"
                      className="h-9 justify-between text-xs font-medium text-blue-700 dark:text-blue-400 border-blue-200/80 hover:bg-blue-50 dark:hover:bg-blue-950/30"
                      asChild
                    >
                      <Link to={`/audits/${audit.id}/qc-media`} onClick={onClose}>
                        <span className="flex items-center gap-1.5 truncate">
                          <Video className="h-3.5 w-3.5 shrink-0" />
                          <span className="truncate">QC Media Page</span>
                        </span>
                        <ExternalLink className="h-3 w-3 opacity-60 shrink-0" />
                      </Link>
                    </Button>
                  </div>
                </div>

                {/* Section 4: Completed Details (if applicable) */}
                {audit.completed && (
                  <div className="rounded-lg border border-emerald-200 dark:border-emerald-900 bg-emerald-50/40 dark:bg-emerald-950/20 p-4 space-y-3">
                    <div className="flex items-center gap-2 text-sm font-semibold text-emerald-800 dark:text-emerald-400">
                      <ShieldCheck className="h-4 w-4" />
                      <span>Audit Completion Details</span>
                    </div>
                    <Separator className="bg-emerald-200 dark:bg-emerald-900" />
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm">
                      <div>
                        <span className="text-xs text-muted-foreground block">
                          Completed Date
                        </span>
                        <span className="font-semibold text-emerald-900 dark:text-emerald-300">
                          {formatDate(audit.completed.date)}
                        </span>
                      </div>
                      {audit.completed.notes && (
                        <div className="sm:col-span-2 bg-white/60 dark:bg-black/20 p-2.5 rounded border border-emerald-200/60 text-xs mt-1">
                          <span className="text-muted-foreground block font-medium mb-0.5">
                            Auditor Field Remarks / Notes:
                          </span>
                          <span className="italic text-foreground">
                            "{audit.completed.notes}"
                          </span>
                        </div>
                      )}
                      {audit.completed.varianceReportUrl && (
                        <div className="sm:col-span-2 flex items-center justify-between bg-white/60 dark:bg-black/20 p-2.5 rounded border border-emerald-200/60 text-xs mt-1">
                          <span className="font-medium text-foreground flex items-center gap-1.5">
                            <FileSpreadsheet className="h-4 w-4 text-emerald-600" />
                            Variance Report:
                          </span>
                          <a
                            href={
                              audit.completed.varianceReportUrl.startsWith("http") &&
                              (audit.completed.varianceReportUrl.includes("X-Amz-Signature") ||
                               audit.completed.varianceReportUrl.includes("X-Amz-Credential"))
                                ? audit.completed.varianceReportUrl
                                : `${apiUrl}/audits/${audit.id}/variance-report`
                            }
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex items-center gap-1 text-primary hover:underline font-medium"
                          >
                            <ExternalLink className="h-3.5 w-3.5" />
                            View Document
                          </a>
                        </div>
                      )}
                      {audit.completed.signOffCopyUrl && (
                        <div className="sm:col-span-2 flex items-center justify-between bg-white/60 dark:bg-black/20 p-2.5 rounded border border-emerald-200/60 text-xs mt-1">
                          <span className="font-medium text-foreground flex items-center gap-1.5">
                            <FileCheck className="h-4 w-4 text-emerald-600" />
                            Store Manager Sign-off Copy:
                          </span>
                          <a
                            href={
                              audit.completed.signOffCopyUrl.startsWith("http") &&
                              (audit.completed.signOffCopyUrl.includes("X-Amz-Signature") ||
                               audit.completed.signOffCopyUrl.includes("X-Amz-Credential"))
                                ? audit.completed.signOffCopyUrl
                                : `${apiUrl}/audits/${audit.id}/sign-off-copy`
                            }
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex items-center gap-1 text-primary hover:underline font-medium"
                          >
                            <ExternalLink className="h-3.5 w-3.5" />
                            View Document
                          </a>
                        </div>
                      )}
                      {audit.completed.employee && (
                        <div className="sm:col-span-3 flex items-center gap-2 bg-white/60 dark:bg-black/20 p-2.5 rounded border border-emerald-200/60 text-xs mt-1">
                          <User className="h-4 w-4 text-emerald-600 shrink-0" />
                          <span className="text-foreground">
                            <strong>Submitted By:</strong> {audit.completed.employee.name} {audit.completed.employee.email ? `(${audit.completed.employee.email})` : ""}
                          </span>
                        </div>
                      )}
                    </div>
                  </div>
                )}

              {/* Section 5: Billing Details (if applicable) */}
              {audit.billing && (
                <div className="rounded-lg border border-purple-200 dark:border-purple-900 bg-purple-50/40 dark:bg-purple-950/20 p-4 space-y-3">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2 text-sm font-semibold text-purple-800 dark:text-purple-400">
                      <ReceiptText className="h-4 w-4" />
                      <span>Billing Details</span>
                    </div>
                    {isAuditor && (
                      <Button
                        size="sm"
                        variant="outline"
                        className="h-7 text-xs gap-1 text-purple-700 hover:text-purple-800 border-purple-300 hover:bg-purple-50"
                        asChild
                      >
                        <Link to={`/auditor/billing/${audit.id}`}>
                          <ExternalLink className="h-3 w-3" />
                          <span>View Billing</span>
                        </Link>
                      </Button>
                    )}
                  </div>
                  <Separator className="bg-purple-200 dark:bg-purple-900" />
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm">
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Billing Status
                      </span>
                      <div className="mt-0.5">
                        {audit.billing.status === "APPROVED" ? (
                          <Badge variant="outline" className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium">
                            <CheckCircle2 className="size-3 mr-1 inline" />
                            Approved
                          </Badge>
                        ) : audit.billing.status === "DISPUTED" ? (
                          <Badge variant="outline" className="bg-rose-50 text-rose-700 border-rose-300 font-medium">
                            <AlertCircle className="size-3 mr-1 inline" />
                            Disputed
                          </Badge>
                        ) : (
                          <Badge variant="outline" className="bg-blue-50 text-blue-700 border-blue-300 font-medium">
                            <Clock className="size-3 mr-1 inline" />
                            {audit.billing.status || "In Review"}
                          </Badge>
                        )}
                      </div>
                    </div>
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Total Amount
                      </span>
                      <span className="font-semibold text-foreground">
                        {formatCurrency(audit.billing.totalAmount)}
                      </span>
                    </div>
                    <div>
                      <span className="text-xs text-muted-foreground block">
                        Expense Breakdown
                      </span>
                      <span className="text-xs text-muted-foreground">
                        Travel: {formatCurrency(audit.billing.travelAmount)} | Stay: {formatCurrency(audit.billing.accommodationAmount)}
                      </span>
                    </div>
                    {audit.billing.rejectionReason && (
                      <div className="sm:col-span-3 bg-rose-50 border border-rose-200 p-2.5 rounded text-xs text-rose-800 mt-1">
                        <strong>Revision / Dispute Reason:</strong> {audit.billing.rejectionReason}
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* Section 6: Cancelled Details (if applicable) */}
              {audit.cancelled && (
                <div className="rounded-lg border border-rose-200 dark:border-rose-900 bg-rose-50/40 dark:bg-rose-950/20 p-4 space-y-2">
                  <div className="flex items-center gap-2 text-sm font-semibold text-rose-800 dark:text-rose-400">
                    <XCircle className="h-4 w-4" />
                    <span>Audit Cancelled</span>
                  </div>
                  <div className="text-xs text-rose-900 dark:text-rose-300">
                    <p>
                      <strong>Reason:</strong> {audit.cancelled.reason || "Not specified"}
                    </p>
                    {audit.cancelled.date && (
                      <p className="mt-1">
                        <strong>Date:</strong> {formatDate(audit.cancelled.date)}
                      </p>
                    )}
                  </div>
                </div>
              )}
            </>
          )}
        </div>

        {/* Footer */}
        <SheetFooter className="p-4 border-t bg-muted/10 flex flex-row items-center justify-end gap-2">
          {canReschedule && audit && !audit.completed && !audit.cancelled && !audit.scheduledDate && (
            <Button
              variant="default"
              onClick={() => setRescheduleOpen(true)}
              className="cursor-pointer gap-1.5 bg-amber-600 hover:bg-amber-700 text-white"
            >
              <CalendarClock className="h-4 w-4" />
              Set audit date
            </Button>
          )}
          {canReschedule &&
            audit &&
            !audit.completed &&
            !audit.cancelled &&
            audit.scheduledDate &&
            differenceInCalendarDays(parseISO(audit.scheduledDate), new Date()) > 0 &&
            !((audit.assignedEmps?.length ?? 0) > 0 ||
              (audit.assignedVars?.length ?? 0) > 0 ||
              audit.vendor ||
              (audit.assignedFreelancers?.length ?? 0) > 0 ||
              audit.status?.toLowerCase() === "assigned") && (
              <Button
                variant="default"
                onClick={() => setReassignOpen(true)}
                className="cursor-pointer gap-1.5 bg-sky-600 hover:bg-sky-700 text-white"
              >
                <UserCheck className="h-4 w-4" />
                Assign auditors
              </Button>
            )}
          {canReschedule &&
            audit &&
            !audit.completed &&
            !audit.cancelled &&
            audit.scheduledDate &&
            differenceInCalendarDays(parseISO(audit.scheduledDate), new Date()) > 0 &&
            ((audit.assignedEmps?.length ?? 0) > 0 ||
              (audit.assignedVars?.length ?? 0) > 0 ||
              audit.vendor ||
              (audit.assignedFreelancers?.length ?? 0) > 0 ||
              audit.status?.toLowerCase() === "assigned") && (
              <Button
                variant="outline"
                onClick={() => setReassignOpen(true)}
                className="cursor-pointer gap-1.5"
              >
                <UserCheck className="h-4 w-4" />
                Reassign auditors
              </Button>
            )}
          {canReschedule && audit && !audit.completed && !audit.cancelled && audit.scheduledDate && (
            <Button
              variant="outline"
              onClick={() => setRescheduleOpen(true)}
              className="cursor-pointer gap-1.5"
            >
              <CalendarClock className="h-4 w-4" />
              Reschedule audit
            </Button>
          )}
          {canReschedule && audit && !audit.completed && !audit.cancelled && (
            <Button
              variant="outline"
              onClick={() => setCancelOpen(true)}
              className="cursor-pointer gap-1.5 text-destructive hover:bg-destructive/10 hover:text-destructive"
            >
              <XCircle className="h-4 w-4" />
              Cancel audit
            </Button>
          )}
          {canReschedule && audit && audit.cancelled && (
            <Button
              variant="outline"
              onClick={() => setResetOpen(true)}
              className="cursor-pointer gap-1.5 text-primary hover:bg-primary/10"
            >
              <RotateCcw className="h-4 w-4" />
              Reset to unscheduled
            </Button>
          )}
          {canReschedule &&
            audit &&
            (audit.status?.toLowerCase() === "pending" ||
              audit.status?.toLowerCase() === "assigned") && (
              <Button
                variant="outline"
                onClick={() => setDeleteOpen(true)}
                className="cursor-pointer gap-1.5 text-destructive hover:bg-destructive/10 hover:text-destructive"
              >
                <Trash2 className="h-4 w-4" />
                Delete audit
              </Button>
            )}
          {canReschedule &&
            audit &&
            (audit.status?.toLowerCase() === "in_review" ||
              audit.status?.toLowerCase() === "in-review" ||
              audit.completed?.status === "IN_REVIEW") && (
              <Button
                variant="default"
                onClick={() => setApproveOpen(true)}
                className="cursor-pointer gap-1.5 bg-emerald-600 hover:bg-emerald-700 text-white"
              >
                <CheckCircle2 className="h-4 w-4" />
                Approve audit
              </Button>
            )}
          <Button variant="outline" onClick={onClose} className="cursor-pointer">
            Close
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
    {reassignOpen && audit && (
      <Sheet
        open={reassignOpen}
        onOpenChange={(isOpen) => {
          if (!isOpen) setReassignOpen(false);
        }}
      >
        <SheetContent side="right" className="w-full sm:max-w-md p-0 flex flex-col z-[60]">
          <SheetHeader className="p-4 border-b">
            <SheetTitle className="text-lg font-semibold">
              Reassign auditors
            </SheetTitle>
          </SheetHeader>
          <div className="p-4 flex-1 overflow-y-auto">
            <AssignAuditors
              resource="audits/assigned"
              auditIds={[audit.id]}
              initialValues={getReassignInitialValues([audit])}
              submitLabel="Reassign"
              onCancel={() => setReassignOpen(false)}
            />
          </div>
        </SheetContent>
      </Sheet>
    )}
    {canReschedule && (
      <RescheduleDialog
        open={rescheduleOpen}
        onClose={() => setRescheduleOpen(false)}
        audit={audit}
        onSuccess={() => {
          setRescheduleOpen(false);
          onClose();
        }}
      />
    )}
    {cancelOpen && audit && (
      <CancelDialog
        open={cancelOpen}
        onClose={() => setCancelOpen(false)}
        type="audit"
        ids={[audit.id]}
        onSuccess={() => {
          setCancelOpen(false);
          onClose();
        }}
      />
    )}
    {resetOpen && audit && (
      <ResetToPendingDialog
        open={resetOpen}
        onClose={() => setResetOpen(false)}
        auditIds={[audit.id]}
        onSuccess={() => {
          setResetOpen(false);
          onClose();
        }}
      />
    )}
    {canReschedule && audit && (
      <Dialog
        open={approveOpen}
        onOpenChange={(isOpen: boolean) => {
          if (!isOpen) setApproveOpen(false);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <CheckCircle2 className="h-5 w-5 text-emerald-600" />
              Approve Audit Completion
            </DialogTitle>
            <DialogDescription>
              Are you sure you want to approve Audit #{audit.id} (
              {audit.store?.name})?
              <br />
              <br />
              Once approved, the audit will transition to <strong>Completed audits</strong>,
              and will be available for billing by the assigned auditors.
            </DialogDescription>
          </DialogHeader>
          <DialogFooter className="flex gap-2 justify-end">
            <Button
              variant="outline"
              onClick={() => setApproveOpen(false)}
              disabled={approving}
            >
              Cancel
            </Button>
            <Button
              onClick={() => handleApprove()}
              disabled={approving}
              className="bg-emerald-600 hover:bg-emerald-700 text-white gap-1.5"
            >
              {approving ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  Approving...
                </>
              ) : (
                <>
                  <CheckCircle2 className="h-4 w-4" />
                  Approve Audit
                </>
              )}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    )}
    {deleteOpen && audit && (
      <DeleteAuditDialog
        open={deleteOpen}
        onClose={() => setDeleteOpen(false)}
        ids={[audit.id]}
        onSuccess={() => {
          setDeleteOpen(false);
          onClose();
        }}
      />
    )}
  </>
  );
};
