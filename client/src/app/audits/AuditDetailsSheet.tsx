import * as React from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  getAuditCity,
  getAuditClientName,
  getAuditBrandName,
  getAuditLocationName,
  isOyoAuditRecord,
} from "@/lib/auditLocation";
import { format, parseISO } from "date-fns";
import { toast } from "sonner";
import {
  Calendar,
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
  Copy,
  RefreshCw,
  Share2,
  Upload,
  Activity,
  Package,
  Save,
  Calculator,
} from "lucide-react";
import { Link } from "react-router";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Input } from "@/components/ui/input";
import { calculateClientBilling, formatCommercialTypeLabel } from "@/lib/clientBilling";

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
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Separator } from "@/components/ui/separator";
import { Skeleton } from "@/components/ui/skeleton";
import { usePermissions } from "ra-core";
import { apiUrl, httpClient } from "../dataProvider";
import { ResetToPendingDialog } from "./ResetToPendingDialog";
import { AuditExecutionModal } from "../auditor/AuditExecutionModal";
import { formatStockistType, formatStoreType } from "@/lib/formatters";
import { isPdfFile } from "@/lib/imageCompression";
import { AuditDetailResponse } from "../types";

interface AuditDetailsSheetProps {
  auditId: number | string | null;
  open: boolean;
  onClose: () => void;
  canReschedule?: boolean;
}

export const AuditDetailsSheet: React.FC<AuditDetailsSheetProps> = ({
  auditId,
  open,
  onClose,
  canReschedule: canRescheduleProp,
}) => {
  const { permissions } = usePermissions();
  const isAuditor = permissions === "ROLE_AUDITOR";
  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" &&
      permissions.includes("ROLE_BUSINESS_HEAD"));
  const canReschedule =
    canRescheduleProp !== undefined
      ? canRescheduleProp
      : !isAuditor && !isBusinessHead && permissions === "ROLE_PROJECT_MANAGER";

  const [resetOpen, setResetOpen] = React.useState(false);
  const [approveOpen, setApproveOpen] = React.useState(false);
  const [approving, setApproving] = React.useState(false);
  const [rejectOpen, setRejectOpen] = React.useState(false);
  const [rejectionReason, setRejectionReason] = React.useState("");
  const [rejecting, setRejecting] = React.useState(false);
  const [executionModalOpen, setExecutionModalOpen] = React.useState(false);
  const [resetActivityOpen, setResetActivityOpen] = React.useState(false);
  const [resettingActivity, setResettingActivity] = React.useState(false);
  const [uploadingDoc, setUploadingDoc] = React.useState(false);

  const canManage =
    !isAuditor && !isBusinessHead && permissions === "ROLE_PROJECT_MANAGER";
  const queryClient = useQueryClient();

  const [editingPhysicalStock, setEditingPhysicalStock] = React.useState(false);
  const [physicalStockQtyInput, setPhysicalStockQtyInput] = React.useState("");
  const [physicalStockValueInput, setPhysicalStockValueInput] =
    React.useState("");
  const [savingPhysicalStock, setSavingPhysicalStock] = React.useState(false);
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

  React.useEffect(() => {
    if (audit) {
      setPhysicalStockQtyInput(
        audit.physicalStockQty != null ? String(audit.physicalStockQty) : "",
      );
      setPhysicalStockValueInput(
        audit.physicalStockValue != null
          ? String(audit.physicalStockValue)
          : "",
      );
    }
  }, [audit?.physicalStockQty, audit?.physicalStockValue]);

  const handleSavePhysicalStock = async () => {
    if (!audit?.id) return;
    try {
      setSavingPhysicalStock(true);
      await httpClient(`${apiUrl}/audits/${audit.id}/physical-stock`, {
        method: "PUT",
        body: JSON.stringify({
          physicalStockQty: physicalStockQtyInput
            ? Number(physicalStockQtyInput)
            : null,
          physicalStockValue: physicalStockValueInput
            ? Number(physicalStockValueInput)
            : null,
        }),
      });
      toast.success("Physical stock count and value updated successfully");
      setEditingPhysicalStock(false);
      refetch();
    } catch (err) {
      toast.error("Failed to update physical stock");
    } finally {
      setSavingPhysicalStock(false);
    }
  };

  const handleVarianceUpload = async (
    e: React.ChangeEvent<HTMLInputElement>,
  ) => {
    const file = e.target.files?.[0];
    if (!file || !audit) return;
    if (file.size > 5 * 1024 * 1024) {
      toast.error(
        `Variance report "${file.name}" exceeds the 5 MB limit. Please upload a file under 5 MB.`,
      );
      e.target.value = "";
      return;
    }
    try {
      setUploadingDoc(true);
      const formData = new FormData();
      formData.append("file", file);
      await httpClient(`${apiUrl}/audits/${audit.id}/variance-report`, {
        method: "POST",
        body: formData,
      });
      toast.success("Variance report updated successfully");
      refetch();
    } catch (err: any) {
      toast.error(err?.message || "Failed to upload variance report");
    } finally {
      setUploadingDoc(false);
      e.target.value = "";
    }
  };

  const handleSignOffUpload = async (
    e: React.ChangeEvent<HTMLInputElement>,
  ) => {
    const file = e.target.files?.[0];
    if (!file || !audit) return;
    if (!isPdfFile(file)) {
      toast.error(
        "Only PDF documents are allowed for the store sign-off copy. Please select a .pdf file.",
      );
      e.target.value = "";
      return;
    }
    try {
      setUploadingDoc(true);
      const formData = new FormData();
      formData.append("file", file);
      await httpClient(`${apiUrl}/audits/${audit.id}/sign-off-copy`, {
        method: "POST",
        body: formData,
      });
      toast.success("Sign-off copy updated successfully");
      refetch();
    } catch (err: any) {
      toast.error(err?.message || "Failed to upload sign-off copy");
    } finally {
      setUploadingDoc(false);
      e.target.value = "";
    }
  };

  const isOyoAudit = isOyoAuditRecord(audit);

  const externalLink = audit?.externalAccessToken
    ? `${window.location.origin}/#/external/audit/${audit.externalAccessToken}`
    : "";

  const copyExternalLink = () => {
    if (!externalLink) return;
    navigator.clipboard.writeText(externalLink);
    toast.success("External auditor link copied to clipboard!");
  };

  const handleResetActivity = async () => {
    if (!audit?.id) return;
    try {
      setResettingActivity(true);
      await httpClient(`${apiUrl}/audits/${audit.id}/reset-activity`, {
        method: "POST",
      });
      toast.success(
        "Activity content reset successfully. A new secure link has been generated.",
      );
      setResetActivityOpen(false);
      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["auditDetails", auditId] });
      refetch();
    } catch (err: unknown) {
      toast.error(
        err instanceof Error ? err.message : "Failed to reset activity content",
      );
    } finally {
      setResettingActivity(false);
    }
  };

  const handleApprove = async () => {
    if (!audit) return;
    setApproving(true);
    try {
      await httpClient(`${apiUrl}/audits/in-review/${audit.id}/approve`, {
        method: "POST",
      });
      toast.success(
        `Audit #${audit.id} approved successfully and moved to Completed.`,
      );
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

  const handleReject = async () => {
    if (!audit) return;
    if (!rejectionReason.trim()) {
      toast.error(
        "Please enter a note explaining why this submission is being rejected.",
      );
      return;
    }
    setRejecting(true);
    try {
      await httpClient(`${apiUrl}/audits/in-review/${audit.id}/reject`, {
        method: "POST",
        body: JSON.stringify({ rejectionReason: rejectionReason.trim() }),
      });
      toast.success(
        `Audit #${audit.id} submission rejected. Auditor has been notified.`,
      );
      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["audits/in-review"] });
      queryClient.invalidateQueries({ queryKey: ["audits/completed"] });
      refetch();
      setRejectOpen(false);
      setRejectionReason("");
    } catch (err: any) {
      toast.error(err.message || "Failed to reject audit");
    } finally {
      setRejecting(false);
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

  const formatTimeRange = (
    timeFrom?: string | null,
    timeTo?: string | null,
  ) => {
    if (!timeFrom && !timeTo) return null;
    const fromStr = timeFrom ? timeFrom.slice(0, 5) : "";
    const toStr = timeTo ? timeTo.slice(0, 5) : "";
    if (fromStr && toStr) {
      const isNextDay = toStr < fromStr;
      return `${fromStr} - ${toStr}${isNextDay ? " (+1 day)" : ""}`;
    }
    return fromStr || toStr;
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
      case "running":
        return (
          <Badge
            variant="outline"
            className="bg-blue-100/80 text-blue-800 border-blue-300 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-800 gap-1.5 font-medium"
          >
            <span className="w-2 h-2 rounded-full bg-blue-600 animate-pulse" />
            Running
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
                <Button
                  variant="outline"
                  size="sm"
                  onClick={onClose}
                  className="mt-4"
                >
                  Close
                </Button>
              </div>
            ) : (
              <>
                {(() => {
                  const clientBilling = calculateClientBilling(
                    audit.store?.brand,
                    audit.store,
                    audit,
                  );

                  return (
                    <Tabs defaultValue="overview" className="w-full">
                      <TabsList
                        className={`grid w-full ${isAuditor ? "grid-cols-4" : "grid-cols-5"}`}
                      >
                        <TabsTrigger value="overview" className="text-xs">
                          Overview
                        </TabsTrigger>
                        <TabsTrigger value="store" className="text-xs">
                          {isOyoAudit ? "Hotel" : "Store & Client"}
                        </TabsTrigger>
                        <TabsTrigger value="team" className="text-xs">
                          Team
                        </TabsTrigger>
                        <TabsTrigger value="activity" className="text-xs">
                          Field Activity
                        </TabsTrigger>
                        {!isAuditor && (
                          <TabsTrigger value="billing" className="text-xs">
                            Client Billing
                          </TabsTrigger>
                        )}
                      </TabsList>

                      {/* Tab 1: Overview */}
                      <TabsContent value="overview" className="space-y-4 pt-1">
                        {/* Quick Summary Grid */}
                        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-muted/40 p-3.5 rounded-lg border">
                          {isOyoAudit ? (
                            <>
                              <div>
                                <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                                  Total Rooms
                                </span>
                                <span className="text-base font-semibold">
                                  {audit.hotel?.roomCnt != null
                                    ? audit.hotel.roomCnt.toLocaleString()
                                    : "-"}
                                </span>
                              </div>
                              <div>
                                <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                                  Hub
                                </span>
                                <span className="text-base font-semibold">
                                  {audit.hotel?.address?.hub || "-"}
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
                                  {audit.stockQty != null
                                    ? audit.stockQty.toLocaleString()
                                    : "-"}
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
                              {audit.endDate &&
                              audit.scheduledDate &&
                              audit.endDate > audit.scheduledDate
                                ? ` - ${formatDate(audit.endDate)}`
                                : ""}
                            </span>
                            {formatTimeRange(audit.timeFrom, audit.timeTo) && (
                              <span className="text-xs text-muted-foreground block font-normal">
                                {formatTimeRange(audit.timeFrom, audit.timeTo)}
                              </span>
                            )}
                          </div>
                          <div>
                            <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                              Commercial
                            </span>
                            <span className="text-base font-semibold">
                              {audit.auditCommercial?.commercialType
                                ? formatCommercialTypeLabel(audit.auditCommercial.commercialType)
                                : audit.commercial || "-"}
                            </span>
                          </div>
                          <div>
                            <span className="text-[11px] font-medium text-muted-foreground uppercase block">
                              Mandays
                            </span>
                            <span className="text-base font-semibold font-mono">
                              {audit.mandays ??
                                (audit.assignedEmps?.length || 0) +
                                  ((audit.assignedAgents || audit.assignedVars)?.length || 0) +
                                  (audit.assignedFreelancers?.length || 0)}
                            </span>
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

                        {/* Audit Note (if present) */}
                        {audit.note && (
                          <div className="rounded-lg border border-amber-500/30 bg-amber-500/5 p-3.5 space-y-1">
                            <div className="flex items-center gap-2 text-xs font-semibold text-amber-700 dark:text-amber-400">
                              <FileText className="h-4 w-4 shrink-0" />
                              <span>Audit Note</span>
                            </div>
                            <p className="text-xs text-foreground/90 whitespace-pre-wrap pl-6">
                              {audit.note}
                            </p>
                          </div>
                        )}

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
                                {audit.proforma?.id ? (
                                  <Link
                                    to={`/proformas?proformaId=${audit.proforma.id}`}
                                    className="font-medium text-primary hover:underline inline-flex items-center gap-1"
                                    title="View Proforma Invoice details"
                                  >
                                    <span>{audit.proforma.number || "-"}</span>
                                    <ExternalLink className="h-3 w-3 text-muted-foreground" />
                                  </Link>
                                ) : (
                                  <span className="font-medium">
                                    {audit.proforma?.number || "-"}
                                  </span>
                                )}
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

                        {/* Section 5: Billing Details (if applicable) */}
                        {audit.billing && (
                          <div className="rounded-lg border border-purple-200 dark:border-purple-900 bg-purple-50/40 dark:bg-purple-950/20 p-4 space-y-3">
                            <div className="flex items-center justify-between">
                              <div className="flex items-center gap-2 text-sm font-semibold text-purple-800 dark:text-purple-400">
                                <ReceiptText className="h-4 w-4" />
                                <span>Billing Details</span>
                              </div>
                              {isAuditor ? (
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
                              ) : (
                                <Button
                                  size="sm"
                                  variant="outline"
                                  className="h-7 text-xs gap-1 text-purple-700 hover:text-purple-800 border-purple-300 hover:bg-purple-50"
                                  asChild
                                >
                                  <Link to={`/audits/billing/${audit.id}`}>
                                    <ExternalLink className="h-3 w-3" />
                                    <span>Review Billing</span>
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
                                    <Badge
                                      variant="outline"
                                      className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium"
                                    >
                                      <CheckCircle2 className="size-3 mr-1 inline" />
                                      Approved
                                    </Badge>
                                  ) : audit.billing.status === "DISPUTED" ? (
                                    <Badge
                                      variant="outline"
                                      className="bg-rose-50 text-rose-700 border-rose-300 font-medium"
                                    >
                                      <AlertCircle className="size-3 mr-1 inline" />
                                      Disputed
                                    </Badge>
                                  ) : (
                                    <Badge
                                      variant="outline"
                                      className="bg-blue-50 text-blue-700 border-blue-300 font-medium"
                                    >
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
                                  Travel:{" "}
                                  {formatCurrency(audit.billing.travelAmount)} |
                                  Stay:{" "}
                                  {formatCurrency(
                                    audit.billing.accommodationAmount,
                                  )}
                                </span>
                              </div>
                              {audit.billing.rejectionReason && (
                                <div className="sm:col-span-3 bg-rose-50 border border-rose-200 p-2.5 rounded text-xs text-rose-800 mt-1">
                                  <strong>Revision / Dispute Reason:</strong>{" "}
                                  {audit.billing.rejectionReason}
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
                                <strong>Reason:</strong>{" "}
                                {audit.cancelled.reason || "Not specified"}
                              </p>
                              {audit.cancelled.date && (
                                <p className="mt-1">
                                  <strong>Date:</strong>{" "}
                                  {formatDate(audit.cancelled.date)}
                                </p>
                              )}
                            </div>
                          </div>
                        )}
                      </TabsContent>

                      {/* Tab 2: Store */}
                      <TabsContent value="store" className="space-y-4 pt-1">
                        {/* Section 1: Store Details */}
                        <div className="rounded-lg border bg-card p-4 space-y-3">
                          <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                            <Building2 className="h-4 w-4" />
                            <span>
                              {isOyoAudit
                                ? "Oyo Hotel & Location Details"
                                : "Store & Location Details"}
                            </span>
                          </div>
                          <Separator />
                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm">
                            {isOyoAudit ? (
                              <>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Oyo Name
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.oyoName || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Hotel Name
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.name || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Code
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.code || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Operator
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.operator || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Total Rooms
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.roomCnt != null
                                      ? audit.hotel.roomCnt
                                      : "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    City & Zone
                                  </span>
                                  <span className="font-medium flex items-center gap-1">
                                    <MapPin className="h-3.5 w-3.5 text-muted-foreground shrink-0" />
                                    {getAuditCity(audit)?.name || "-"} (
                                    {getAuditCity(audit)?.zone || "-"} Zone
                                    {getAuditCity(audit)?.state
                                      ? `, ${getAuditCity(audit)!.state}`
                                      : ""}
                                    )
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Cluster
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.address?.cluster || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Hub
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.address?.hub || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Landmark
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.address?.landmark || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    PIN
                                  </span>
                                  <span className="font-medium">
                                    {audit.hotel?.address?.pin || "-"}
                                  </span>
                                </div>
                                {audit.hotel?.address?.mapLink && (
                                  <div>
                                    <span className="text-xs text-muted-foreground block">
                                      Map Link
                                    </span>
                                    <a
                                      href={
                                        audit.hotel.address.mapLink.startsWith("http")
                                          ? audit.hotel.address.mapLink
                                          : `https://${audit.hotel.address.mapLink}`
                                      }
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
                                  {audit.hotel?.phone ? (
                                    <span className="flex items-center gap-1 font-medium text-xs">
                                      <Phone className="h-3 w-3 text-muted-foreground" />
                                      {audit.hotel.phone}
                                    </span>
                                  ) : (
                                    "-"
                                  )}
                                </div>
                                {audit.hotel?.address?.fullAddress && (
                                  <div className="sm:col-span-2">
                                    <span className="text-xs text-muted-foreground block">
                                      Full Address
                                    </span>
                                    <span className="font-medium text-xs">
                                      {audit.hotel.address.fullAddress}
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
                                  <span className="font-medium">
                                    {audit.store?.name || "-"}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Party Code
                                  </span>
                                  <span className="font-medium">
                                    {audit.store?.code || "-"}
                                  </span>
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
                                    {formatStockistType(
                                      audit.store?.stockistType,
                                    )}
                                  </span>
                                </div>
                                <div>
                                  <span className="text-xs text-muted-foreground block">
                                    Store Type
                                  </span>
                                  <span className="font-medium">
                                    {formatStoreType(audit.store?.storeType)}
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
                                    {!audit.store?.phoneNum &&
                                      !audit.store?.email &&
                                      "-"}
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
                              </>
                            )}
                          </div>
                        </div>
                      </TabsContent>

                      {/* Tab 3: Team */}
                      <TabsContent value="team" className="space-y-4 pt-1">
                        {/* Section 3: Scheduling & Assignment */}
                        <div className="rounded-lg border bg-card p-4 space-y-3">
                          <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                            <Users className="h-4 w-4" />
                            <span>Auditors & Assignment</span>
                          </div>
                          <Separator />
                          <div className="space-y-3 text-sm">
                            <div>
                              <span className="text-xs text-muted-foreground block">
                                Audit Date & Time
                              </span>
                              <span className="font-medium flex items-center gap-1 text-sm">
                                <Calendar className="h-3.5 w-3.5 text-muted-foreground" />
                                {formatDate(audit.scheduledDate)}
                                {audit.endDate &&
                                audit.scheduledDate &&
                                audit.endDate > audit.scheduledDate
                                  ? ` - ${formatDate(audit.endDate)}`
                                  : ""}
                              </span>
                              <div className="flex items-center gap-2 mt-0.5">
                                {formatTimeRange(
                                  audit.timeFrom,
                                  audit.timeTo,
                                ) && (
                                  <span className="text-xs text-muted-foreground flex items-center gap-1">
                                    <Clock className="h-3 w-3" />
                                    {formatTimeRange(
                                      audit.timeFrom,
                                      audit.timeTo,
                                    )}
                                  </span>
                                )}
                                {(() => {
                                  const isNight = Boolean(
                                    (audit.store?.shift &&
                                      String(audit.store.shift)
                                        .toUpperCase()
                                        .includes("NIGHT")) ||
                                    (audit.timeFrom &&
                                      audit.timeTo &&
                                      audit.timeFrom > audit.timeTo),
                                  );
                                  return (
                                    <Badge
                                      variant="outline"
                                      className="text-[10px] font-normal py-0 px-1.5 h-4"
                                    >
                                      {isNight ? "Night Shift" : "Day Shift"}
                                    </Badge>
                                  );
                                })()}
                              </div>
                            </div>

                            {/* Internal Employees */}
                            <div>
                              <span className="text-xs font-medium text-muted-foreground block mb-1">
                                Internal Auditors (
                                {audit.assignedEmps?.length || 0})
                              </span>
                              {audit.assignedEmps &&
                              audit.assignedEmps.length > 0 ? (
                                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                                  {audit.assignedEmps.map(
                                    (ae: any, idx: number) => (
                                      <div
                                        key={ae.id || ae.employee?.id || idx}
                                        className="flex flex-col text-xs p-2 rounded bg-muted/40 border space-y-1"
                                      >
                                        <div>
                                          <span className="font-semibold">
                                            {ae.employee?.name ||
                                              `Auditor #${ae.employee?.id}`}
                                          </span>
                                        </div>
                                        <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                          <span>
                                            {ae.employee?.email || "—"}
                                          </span>
                                          {ae.employee?.phoneNum && (
                                            <span className="flex items-center gap-1">
                                              <Phone className="h-3 w-3" />
                                              {ae.employee.phoneNum}
                                            </span>
                                          )}
                                        </div>
                                      </div>
                                    ),
                                  )}
                                </div>
                              ) : (
                                <span className="text-xs text-muted-foreground italic">
                                  No internal auditors assigned.
                                </span>
                              )}
                            </div>

                            {/* Vendor Details */}
                            {(() => {
                              const vendorAgentsList =
                                audit.assignedAgents ||
                                audit.assignedVars ||
                                [];
                              const derivedVendorsMap = new Map();
                              vendorAgentsList.forEach((av: any) => {
                                const v = av.variable?.vendor;
                                if (v && !derivedVendorsMap.has(v.id)) {
                                  derivedVendorsMap.set(v.id, v);
                                }
                              });
                              const vendorList: any[] =
                                derivedVendorsMap.size > 0
                                  ? Array.from(derivedVendorsMap.values())
                                  : audit.assignedVendors &&
                                      audit.assignedVendors.length > 0
                                    ? audit.assignedVendors.map(
                                        (av: any) => av.vendor ?? av,
                                      )
                                    : audit.vendor
                                      ? [audit.vendor]
                                      : [];

                              return vendorList.length > 0 ? (
                                <div className="space-y-1.5">
                                  <span className="text-xs font-medium text-muted-foreground block">
                                    Vendors ({vendorList.length})
                                  </span>
                                  {vendorList.map((v: any, idx: number) => {
                                    const isNight = Boolean(
                                      (audit.store?.shift &&
                                        String(audit.store.shift)
                                          .toUpperCase()
                                          .includes("NIGHT")) ||
                                        (audit.timeFrom &&
                                          audit.timeTo &&
                                          audit.timeFrom > audit.timeTo),
                                    );
                                    const shiftLabel = isNight
                                      ? "Night Shift"
                                      : "Day Shift";
                                    const unitFee = isNight
                                      ? (v.nightFee ?? v.dayFee ?? v.fee)
                                      : (v.dayFee ?? v.fee);
                                    const agentCount = vendorAgentsList.filter(
                                      (av: any) =>
                                        av.variable?.vendor?.id === v.id,
                                    ).length;
                                    const totalFee =
                                      unitFee != null
                                        ? Number(unitFee) *
                                          (agentCount > 0 ? agentCount : 1)
                                        : null;

                                    return (
                                      <div
                                        key={v.id || idx}
                                        className="bg-muted/30 p-2.5 rounded border text-xs space-y-1.5"
                                      >
                                        <div className="flex items-center justify-between gap-2">
                                          <span className="font-semibold text-foreground flex items-center gap-1.5 text-xs truncate">
                                            <Briefcase className="h-3.5 w-3.5 text-muted-foreground shrink-0" />
                                            Vendor: {v.name}
                                          </span>
                                          {totalFee != null ? (
                                            <Badge
                                              variant="secondary"
                                              className="text-[11px] font-medium gap-1 shrink-0"
                                            >
                                              <span>
                                                ₹
                                                {Number(
                                                  totalFee,
                                                ).toLocaleString("en-IN")}
                                              </span>
                                              <span className="text-[10px] text-muted-foreground font-normal">
                                                ({shiftLabel}
                                                {agentCount > 1
                                                  ? ` × ${agentCount}`
                                                  : ""}
                                                )
                                              </span>
                                            </Badge>
                                          ) : null}
                                        </div>
                                        <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-muted-foreground text-[11px]">
                                          {v.phoneNum && (
                                            <span className="flex items-center gap-1">
                                              <Phone className="h-3 w-3" />
                                              {v.phoneNum}
                                            </span>
                                          )}
                                          {v.email && <span>{v.email}</span>}
                                        </div>
                                      </div>
                                    );
                                  })}
                                </div>
                              ) : (
                                <div className="text-xs text-muted-foreground italic">
                                  No vendor assigned.
                                </div>
                              );
                            })()}

                            {/* Vendor Agents */}
                            {(() => {
                              const vendorAgentsList =
                                audit.assignedAgents ||
                                audit.assignedVars ||
                                [];
                              return (
                                <div>
                                  <span className="text-xs font-medium text-muted-foreground block mb-1">
                                    Vendor Agents ({vendorAgentsList.length})
                                  </span>
                                  {vendorAgentsList.length > 0 ? (
                                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                                      {vendorAgentsList.map(
                                        (av: any, idx: number) => (
                                          <div
                                            key={
                                              av.id || av.variable?.id || idx
                                            }
                                            className="flex flex-col text-xs p-2 rounded bg-muted/40 border space-y-1"
                                          >
                                            <div>
                                              <span className="font-semibold">
                                                {av.variable?.name ||
                                                  `Vendor Agent #${av.variable?.id}`}
                                              </span>
                                            </div>
                                            <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                              <span>
                                                {av.variable?.email || "—"}
                                              </span>
                                              {av.variable?.phoneNum && (
                                                <span className="flex items-center gap-1">
                                                  <Phone className="h-3 w-3" />
                                                  {av.variable.phoneNum}
                                                </span>
                                              )}
                                            </div>
                                          </div>
                                        ),
                                      )}
                                    </div>
                                  ) : (
                                    <span className="text-xs text-muted-foreground italic">
                                      No vendor agents assigned.
                                    </span>
                                  )}
                                </div>
                              );
                            })()}

                            {/* Freelance Auditors */}
                            <div>
                              <span className="text-xs font-medium text-muted-foreground block mb-1">
                                Freelance Auditors (
                                {audit.assignedFreelancers?.length || 0})
                              </span>
                              {audit.assignedFreelancers &&
                              audit.assignedFreelancers.length > 0 ? (
                                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                                  {audit.assignedFreelancers.map(
                                    (af: any, idx: number) => {
                                      const fl = af.freelancer ?? af;
                                      const fee = fl?.fee;
                                      return (
                                        <div
                                          key={af.id || fl?.id || idx}
                                          className="flex flex-col text-xs p-2 rounded bg-muted/40 border space-y-1"
                                        >
                                          <div className="flex items-center justify-between gap-1">
                                            <span className="font-semibold truncate">
                                              {fl?.name ||
                                                `Freelancer #${fl?.id}`}
                                            </span>
                                            {fee != null ? (
                                              <Badge
                                                variant="secondary"
                                                className="text-[10px] font-medium font-mono shrink-0"
                                              >
                                                ₹
                                                {Number(fee).toLocaleString(
                                                  "en-IN",
                                                )}
                                              </Badge>
                                            ) : null}
                                          </div>
                                          <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                                            <span className="truncate">
                                              {fl?.email || "—"}
                                            </span>
                                            {fl?.phoneNum && (
                                              <span className="flex items-center gap-1 shrink-0">
                                                <Phone className="h-3 w-3" />
                                                {fl.phoneNum}
                                              </span>
                                            )}
                                          </div>
                                        </div>
                                      );
                                    },
                                  )}
                                </div>
                              ) : (
                                <span className="text-xs text-muted-foreground italic">
                                  No freelancers assigned.
                                </span>
                              )}
                            </div>
                          </div>
                        </div>

                        {/* Section: External Auditor Access */}
                        {audit.externalAccessToken && (
                          <div className="rounded-lg border bg-card p-4 space-y-3">
                            <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                              <Share2 className="h-4 w-4" />
                              <span>External Auditor Link</span>
                            </div>
                            <Separator />
                            <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2">
                              <div className="flex-1 bg-muted/60 px-3 py-2 rounded-md text-xs font-mono truncate border select-all">
                                {externalLink}
                              </div>
                              <div className="flex items-center gap-2">
                                <Button
                                  variant="outline"
                                  size="sm"
                                  onClick={copyExternalLink}
                                  className="cursor-pointer gap-1.5 text-xs h-8"
                                >
                                  <Copy className="h-3.5 w-3.5" />
                                  Copy Link
                                </Button>
                                <Button
                                  variant="outline"
                                  size="sm"
                                  asChild
                                  className="cursor-pointer gap-1.5 text-xs h-8"
                                >
                                  <a
                                    href={externalLink}
                                    target="_blank"
                                    rel="noreferrer"
                                  >
                                    <ExternalLink className="h-3.5 w-3.5" />
                                    Open
                                  </a>
                                </Button>
                              </div>
                            </div>
                            {canManage && (
                              <div className="pt-1 flex items-center justify-end border-t border-dashed">
                                <Button
                                  variant="ghost"
                                  size="sm"
                                  onClick={() => setResetActivityOpen(true)}
                                  className="h-7 text-xs text-rose-600 hover:text-rose-700 hover:bg-rose-50 cursor-pointer gap-1"
                                >
                                  <RefreshCw className="h-3 w-3" />
                                  Reset Activity Content
                                </Button>
                              </div>
                            )}
                          </div>
                        )}
                      </TabsContent>

                      {/* Tab 4: Field Activity */}
                      <TabsContent value="activity" className="space-y-4 pt-1">
                        {/* Physical Stock Verification */}
                        <div className="p-3.5 rounded-lg border bg-muted/20 space-y-3">
                          <div className="flex items-center justify-between">
                            <div className="flex items-center gap-2">
                              <Package className="h-4 w-4 text-primary" />
                              <div>
                                <span className="text-xs font-semibold text-foreground block">
                                  Physical Stock Verification
                                </span>
                                <span className="text-[11px] text-muted-foreground">
                                  Physically counted stock quantity and monetary
                                  value verified during the audit.
                                </span>
                              </div>
                            </div>
                            {canManage && (
                              <div>
                                {editingPhysicalStock ? (
                                  <div className="flex items-center gap-1.5">
                                    <Button
                                      size="sm"
                                      variant="outline"
                                      onClick={() =>
                                        setEditingPhysicalStock(false)
                                      }
                                      className="h-7 text-xs px-2"
                                      disabled={savingPhysicalStock}
                                    >
                                      Cancel
                                    </Button>
                                    <Button
                                      size="sm"
                                      onClick={handleSavePhysicalStock}
                                      className="h-7 text-xs px-2 gap-1"
                                      disabled={savingPhysicalStock}
                                    >
                                      {savingPhysicalStock ? (
                                        <Loader2 className="h-3 w-3 animate-spin" />
                                      ) : (
                                        <Save className="h-3 w-3" />
                                      )}
                                      Save
                                    </Button>
                                  </div>
                                ) : (
                                  <Button
                                    size="sm"
                                    variant="outline"
                                    onClick={() =>
                                      setEditingPhysicalStock(true)
                                    }
                                    className="h-7 text-xs px-2"
                                  >
                                    Edit Stock Count
                                  </Button>
                                )}
                              </div>
                            )}
                          </div>

                          {editingPhysicalStock ? (
                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
                              <div className="space-y-1">
                                <Label
                                  htmlFor="ps-qty"
                                  className="text-xs font-semibold"
                                >
                                  Physical Stock Qty (pcs)
                                </Label>
                                <Input
                                  id="ps-qty"
                                  type="number"
                                  min="0"
                                  placeholder="e.g. 1500"
                                  value={physicalStockQtyInput}
                                  onChange={(e) =>
                                    setPhysicalStockQtyInput(e.target.value)
                                  }
                                  className="h-8 text-xs"
                                />
                              </div>
                              <div className="space-y-1">
                                <Label
                                  htmlFor="ps-val"
                                  className="text-xs font-semibold"
                                >
                                  Physical Stock Value (₹)
                                </Label>
                                <Input
                                  id="ps-val"
                                  type="number"
                                  step="0.01"
                                  min="0"
                                  placeholder="e.g. 750000"
                                  value={physicalStockValueInput}
                                  onChange={(e) =>
                                    setPhysicalStockValueInput(e.target.value)
                                  }
                                  className="h-8 text-xs"
                                />
                              </div>
                            </div>
                          ) : (
                            <div className="grid grid-cols-2 gap-3 pt-1">
                              <div className="bg-background/80 p-2.5 rounded border">
                                <span className="text-[11px] text-muted-foreground block">
                                  Physical Stock Qty
                                </span>
                                <span className="text-sm font-semibold text-foreground">
                                  {audit.physicalStockQty != null
                                    ? `${audit.physicalStockQty.toLocaleString()} pcs`
                                    : "Not counted yet"}
                                </span>
                              </div>
                              <div className="bg-background/80 p-2.5 rounded border">
                                <span className="text-[11px] text-muted-foreground block">
                                  Physical Stock Value
                                </span>
                                <span className="text-sm font-semibold text-foreground">
                                  {audit.physicalStockValue != null
                                    ? formatCurrency(audit.physicalStockValue)
                                    : "Not valued yet"}
                                </span>
                              </div>
                            </div>
                          )}
                        </div>
                        {/* Section: Field Activity */}
                        <div
                          className={`rounded-lg border p-4 space-y-3 ${
                            audit.completed?.status === "REJECTED"
                              ? "border-rose-200 dark:border-rose-900 bg-rose-50/40 dark:bg-rose-950/20"
                              : audit.completed?.status === "APPROVED"
                                ? "border-emerald-200 dark:border-emerald-900 bg-emerald-50/40 dark:bg-emerald-950/20"
                                : "bg-card"
                          }`}
                        >
                          <div className="flex items-center justify-between">
                            <div
                              className={`flex items-center gap-2 text-sm font-semibold ${
                                audit.completed?.status === "REJECTED"
                                  ? "text-rose-800 dark:text-rose-400"
                                  : audit.completed?.status === "APPROVED"
                                    ? "text-emerald-800 dark:text-emerald-400"
                                    : "text-primary"
                              }`}
                            >
                              {audit.completed?.status === "REJECTED" ? (
                                <XCircle className="h-4 w-4 text-rose-600" />
                              ) : audit.completed?.status === "APPROVED" ? (
                                <ShieldCheck className="h-4 w-4" />
                              ) : (
                                <Activity className="h-4 w-4" />
                              )}
                              <span>Field Activity</span>
                            </div>
                            {audit.completed && (
                              <Badge
                                variant="outline"
                                className={
                                  audit.completed.status === "REJECTED"
                                    ? "bg-rose-100 text-rose-800 border-rose-300 font-medium text-xs"
                                    : audit.completed.status === "IN_REVIEW"
                                      ? "bg-amber-100 text-amber-800 border-amber-300 font-medium text-xs"
                                      : "bg-emerald-100 text-emerald-800 border-emerald-300 font-medium text-xs"
                                }
                              >
                                {audit.completed.status === "REJECTED"
                                  ? "Rejected"
                                  : audit.completed.status === "IN_REVIEW"
                                    ? "Awaiting Approval"
                                    : "Approved"}
                              </Badge>
                            )}
                          </div>

                          {/* Rejection Note Banner */}
                          {audit.completed?.status === "REJECTED" && (
                            <div className="bg-rose-100/80 dark:bg-rose-900/40 border border-rose-300 dark:border-rose-800 p-3 rounded-md text-xs space-y-1.5">
                              <div className="font-semibold text-rose-900 dark:text-rose-200 flex items-center justify-between">
                                <span className="flex items-center gap-1.5">
                                  <AlertTriangle className="h-3.5 w-3.5 text-rose-600" />
                                  PM Rejection Feedback / Reason:
                                </span>
                                {(audit.completed.rejectedByName ||
                                  audit.completed.rejectedBy) && (
                                  <span className="text-[11px] font-normal text-rose-700 dark:text-rose-300">
                                    by{" "}
                                    {audit.completed.rejectedByName ||
                                      audit.completed.rejectedBy}
                                  </span>
                                )}
                              </div>
                              {audit.completed.rejectionReason && (
                                <p className="text-foreground whitespace-pre-wrap bg-white/90 dark:bg-black/50 p-2.5 rounded border border-rose-200 dark:border-rose-900 font-mono text-xs">
                                  {audit.completed.rejectionReason}
                                </p>
                              )}
                              {audit.completed.rejectedAt && (
                                <div className="text-[10px] text-muted-foreground pt-0.5 text-right">
                                  Rejected on{" "}
                                  {formatDate(audit.completed.rejectedAt)}
                                </div>
                              )}
                            </div>
                          )}

                          <Separator />

                          {/* Buttons: Check-in and Check-out selfies & QC Media */}
                          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                            <Button
                              variant="outline"
                              size="sm"
                              className="h-9 justify-between text-xs font-medium text-emerald-700 dark:text-emerald-400 border-emerald-200/80 hover:bg-emerald-50 dark:hover:bg-emerald-950/30"
                              asChild
                            >
                              <Link to={`/audits/${audit.id}/selfies`}>
                                <span className="flex items-center gap-1.5 truncate">
                                  <Camera className="h-3.5 w-3.5 shrink-0" />
                                  <span className="truncate">
                                    Check-in and Check-out selfies
                                  </span>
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
                              <Link to={`/audits/${audit.id}/qc-media`}>
                                <span className="flex items-center gap-1.5 truncate">
                                  <Video className="h-3.5 w-3.5 shrink-0" />
                                  <span className="truncate">QC Media</span>
                                </span>
                                <ExternalLink className="h-3 w-3 opacity-60 shrink-0" />
                              </Link>
                            </Button>
                          </div>

                          <Separator />

                          {/* Documents: Variance Report and Sign-off copy */}
                          <div className="space-y-2.5">
                            {/* Variance Report Row */}
                            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 p-2.5 rounded-lg border bg-white/60 dark:bg-black/20 text-xs">
                              <div className="flex items-center gap-2">
                                <FileSpreadsheet className="h-4 w-4 text-emerald-600 shrink-0" />
                                <div>
                                  <span className="font-medium text-foreground block">
                                    Variance Report
                                  </span>
                                  {audit.completed?.varianceReportUrl ? (
                                    <span className="text-[11px] text-muted-foreground flex items-center gap-1">
                                      Uploaded
                                      {audit.completed
                                        .varianceReportUploadedAt && (
                                        <span>
                                          •{" "}
                                          {formatDate(
                                            audit.completed
                                              .varianceReportUploadedAt,
                                          )}
                                        </span>
                                      )}
                                    </span>
                                  ) : (
                                    <span className="text-[11px] text-muted-foreground italic">
                                      Not uploaded yet
                                    </span>
                                  )}
                                </div>
                              </div>
                              <div className="flex items-center gap-2">
                                {audit.completed?.varianceReportUrl && (
                                  <Button
                                    variant="outline"
                                    size="sm"
                                    className="h-7 text-xs gap-1"
                                    asChild
                                  >
                                    <a
                                      href={
                                        audit.completed.varianceReportUrl.startsWith(
                                          "http",
                                        ) &&
                                        (audit.completed.varianceReportUrl.includes(
                                          "X-Amz-Signature",
                                        ) ||
                                          audit.completed.varianceReportUrl.includes(
                                            "X-Amz-Credential",
                                          ))
                                          ? audit.completed.varianceReportUrl
                                          : `${apiUrl}/audits/${audit.id}/variance-report`
                                      }
                                      target="_blank"
                                      rel="noopener noreferrer"
                                    >
                                      <ExternalLink className="h-3.5 w-3.5" />
                                      View
                                    </a>
                                  </Button>
                                )}
                                {canManage && (
                                  <div>
                                    <input
                                      type="file"
                                      id={`variance-upload-${audit.id}`}
                                      className="hidden"
                                      accept=".xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel"
                                      onChange={handleVarianceUpload}
                                      disabled={uploadingDoc}
                                    />
                                    <Button
                                      variant="outline"
                                      size="sm"
                                      className="h-7 text-xs gap-1 cursor-pointer"
                                      onClick={() =>
                                        document
                                          .getElementById(
                                            `variance-upload-${audit.id}`,
                                          )
                                          ?.click()
                                      }
                                      disabled={uploadingDoc}
                                    >
                                      {uploadingDoc ? (
                                        <Loader2 className="h-3 w-3 animate-spin" />
                                      ) : (
                                        <Upload className="h-3 w-3" />
                                      )}
                                      {audit.completed?.varianceReportUrl
                                        ? "Change"
                                        : "Upload"}
                                    </Button>
                                  </div>
                                )}
                              </div>
                            </div>

                            {/* Sign-off copy Row */}
                            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 p-2.5 rounded-lg border bg-white/60 dark:bg-black/20 text-xs">
                              <div className="flex items-center gap-2">
                                <FileCheck className="h-4 w-4 text-emerald-600 shrink-0" />
                                <div>
                                  <span className="font-medium text-foreground block">
                                    Sign-off copy
                                  </span>
                                  {audit.completed?.signOffCopyUrl ? (
                                    <span className="text-[11px] text-muted-foreground flex items-center gap-1">
                                      Uploaded
                                      {audit.completed
                                        .signOffCopyUploadedAt && (
                                        <span>
                                          •{" "}
                                          {formatDate(
                                            audit.completed
                                              .signOffCopyUploadedAt,
                                          )}
                                        </span>
                                      )}
                                    </span>
                                  ) : (
                                    <span className="text-[11px] text-muted-foreground italic">
                                      Not uploaded yet
                                    </span>
                                  )}
                                </div>
                              </div>
                              <div className="flex items-center gap-2">
                                {audit.completed?.signOffCopyUrl && (
                                  <Button
                                    variant="outline"
                                    size="sm"
                                    className="h-7 text-xs gap-1"
                                    asChild
                                  >
                                    <a
                                      href={
                                        audit.completed.signOffCopyUrl.startsWith(
                                          "http",
                                        ) &&
                                        (audit.completed.signOffCopyUrl.includes(
                                          "X-Amz-Signature",
                                        ) ||
                                          audit.completed.signOffCopyUrl.includes(
                                            "X-Amz-Credential",
                                          ))
                                          ? audit.completed.signOffCopyUrl
                                          : `${apiUrl}/audits/${audit.id}/sign-off-copy`
                                      }
                                      target="_blank"
                                      rel="noopener noreferrer"
                                    >
                                      <ExternalLink className="h-3.5 w-3.5" />
                                      View
                                    </a>
                                  </Button>
                                )}
                                {canManage && (
                                  <div>
                                    <input
                                      type="file"
                                      id={`signoff-upload-${audit.id}`}
                                      className="hidden"
                                      accept=".pdf,application/pdf"
                                      onChange={handleSignOffUpload}
                                      disabled={uploadingDoc}
                                    />
                                    <Button
                                      variant="outline"
                                      size="sm"
                                      className="h-7 text-xs gap-1 cursor-pointer"
                                      onClick={() =>
                                        document
                                          .getElementById(
                                            `signoff-upload-${audit.id}`,
                                          )
                                          ?.click()
                                      }
                                      disabled={uploadingDoc}
                                    >
                                      {uploadingDoc ? (
                                        <Loader2 className="h-3 w-3 animate-spin" />
                                      ) : (
                                        <Upload className="h-3 w-3" />
                                      )}
                                      {audit.completed?.signOffCopyUrl
                                        ? "Change"
                                        : "Upload"}
                                    </Button>
                                  </div>
                                )}
                              </div>
                            </div>

                            {audit.completed?.notes && (
                              <div className="bg-white/60 dark:bg-black/20 p-2.5 rounded border border-emerald-200/60 text-xs mt-1">
                                <span className="text-muted-foreground block font-medium mb-0.5">
                                  Auditor Field Remarks / Notes:
                                </span>
                                <span className="italic text-foreground">
                                  "{audit.completed.notes}"
                                </span>
                              </div>
                            )}

                            {audit.completed?.submittedAt && (
                              <div className="text-[11px] text-muted-foreground pt-1 flex items-center justify-between">
                                <span>Submitted Date:</span>
                                <span className="font-medium text-foreground">
                                  {formatDate(audit.completed.submittedAt)}
                                </span>
                              </div>
                            )}
                          </div>

                          {/* Approve & Reject Buttons in Field Activity Section */}
                          {canManage &&
                            !audit.cancelled &&
                            audit.completed?.status !== "APPROVED" && (
                              <div className="pt-2 flex items-center justify-end gap-2 border-t">
                                {audit.canRejectFieldActivity &&
                                  audit.completed?.status !== "REJECTED" && (
                                    <Button
                                      variant="outline"
                                      size="sm"
                                      onClick={() => {
                                        setRejectionReason("");
                                        setRejectOpen(true);
                                      }}
                                      className="cursor-pointer gap-1.5 text-rose-600 hover:text-rose-700 hover:bg-rose-50 border-rose-300 dark:border-rose-800"
                                    >
                                      <XCircle className="h-4 w-4" />
                                      Reject field activity
                                    </Button>
                                  )}
                                <Button
                                  variant="default"
                                  size="sm"
                                  onClick={() => setApproveOpen(true)}
                                  className="cursor-pointer gap-1.5 bg-emerald-600 hover:bg-emerald-700 text-white"
                                >
                                  <CheckCircle2 className="h-4 w-4" />
                                  Approve field activity
                                </Button>
                              </div>
                            )}
                        </div>
                      </TabsContent>

                      {/* Tab 5: Client Billing */}
                      {!isAuditor && (
                        <TabsContent value="billing" className="space-y-4 pt-1">
                          <div className="rounded-lg border bg-card p-4 space-y-4">
                            <div className="flex items-center justify-between">
                              <div className="flex items-center gap-2 text-sm font-semibold text-primary">
                                <ReceiptText className="h-4 w-4" />
                                <span>Client Billing Calculation</span>
                              </div>
                              <Badge
                                variant="outline"
                                className="text-xs font-medium"
                              >
                                {formatCommercialTypeLabel(clientBilling.commercialType || null)}
                              </Badge>
                            </div>
                            <Separator />

                            {/* Big Highlight Amount Box */}
                            <div className="bg-gradient-to-r from-primary/10 via-primary/5 to-transparent p-4 rounded-lg border flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                              <div>
                                <span className="text-xs font-medium text-muted-foreground uppercase tracking-wider block">
                                  Amount to be billed to client
                                </span>
                                <span className="text-2xl font-bold text-foreground">
                                  {clientBilling.amount != null
                                    ? formatCurrency(clientBilling.amount)
                                    : "—"}
                                </span>
                                <p className="text-xs text-muted-foreground mt-0.5">
                                  {clientBilling.formulaDescription}
                                </p>
                              </div>
                              <div className="text-left sm:text-right space-y-0.5">
                                <span className="text-[11px] text-muted-foreground block">
                                  Client:{" "}
                                  <strong className="text-foreground">
                                    {getAuditClientName(audit) || "—"}
                                  </strong>
                                </span>
                                <span className="text-[11px] text-muted-foreground block">
                                  Brand:{" "}
                                  <strong className="text-foreground">
                                    {getAuditBrandName(audit) || "—"}
                                  </strong>
                                </span>
                                <span className="text-[11px] text-muted-foreground block">
                                  Location:{" "}
                                  <strong className="text-foreground">
                                    {getAuditCity(audit)?.name || "—"} (
                                    {clientBilling.isMetro
                                      ? "Metro"
                                      : "Non-Metro"}
                                    )
                                  </strong>
                                </span>
                              </div>
                            </div>

                            {/* Breakdown Cards */}
                            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
                              <div className="p-3 bg-muted/30 rounded border space-y-1">
                                <span className="text-muted-foreground block">
                                  Commercial Model
                                </span>
                                <span className="font-semibold text-foreground">
                                  {formatCommercialTypeLabel(clientBilling.commercialType)}
                                </span>
                                <p className="text-[10px] text-muted-foreground">
                                  {(audit.auditCommercial?.commercialNo || audit.store?.brand?.commercialNo)
                                    ? `Commercial #${audit.auditCommercial?.commercialNo || audit.store?.brand?.commercialNo}`
                                    : "Standard agreement"}
                                </p>
                              </div>

                              <div className="p-3 bg-muted/30 rounded border space-y-1">
                                <span className="text-muted-foreground block">
                                  Quantity Used
                                </span>
                                <span className="font-semibold text-foreground">
                                  {clientBilling.baseQuantity != null
                                    ? `${clientBilling.baseQuantity.toLocaleString()} pcs`
                                    : "N/A"}
                                </span>
                                <p className="text-[10px] text-muted-foreground">
                                  {clientBilling.quantityType === "physical"
                                    ? "From Physical Stock Count"
                                    : "No physical quantity"}
                                </p>
                              </div>

                              <div className="p-3 bg-muted/30 rounded border space-y-1">
                                <span className="text-muted-foreground block">
                                  City Classification
                                </span>
                                <span className="font-semibold text-foreground">
                                  {clientBilling.isMetro
                                    ? "Metro Rate"
                                    : "Non-Metro Rate"}
                                </span>
                                <p className="text-[10px] text-muted-foreground">
                                  {getAuditCity(audit)?.name ||
                                    "Unspecified city"}
                                </p>
                              </div>
                            </div>

                            {/* Detailed Explanation */}
                            <div className="p-3 rounded border bg-card/60 space-y-1.5 text-xs">
                              <span className="font-semibold text-foreground flex items-center gap-1.5">
                                <Calculator className="h-3.5 w-3.5 text-primary" />
                                Billing Explanation
                              </span>
                              <p className="text-muted-foreground leading-relaxed">
                                {clientBilling.explanation}
                              </p>
                            </div>
                          </div>
                        </TabsContent>
                      )}
                    </Tabs>
                  );
                })()}
              </>
            )}
          </div>
          <SheetFooter className="p-4 border-t bg-muted/10 flex flex-row items-center justify-end gap-2">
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
            {isAuditor && audit && audit.completed?.status === "REJECTED" && (
              <Button
                variant="default"
                onClick={() => setExecutionModalOpen(true)}
                className="cursor-pointer gap-1.5 bg-rose-600 hover:bg-rose-700 text-white"
              >
                <RotateCcw className="h-4 w-4" />
                Fix & Resubmit Report
              </Button>
            )}
            <Button
              variant="outline"
              onClick={onClose}
              className="cursor-pointer"
            >
              Close
            </Button>
          </SheetFooter>
        </SheetContent>
      </Sheet>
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
                {getAuditLocationName(audit)})?
                <br />
                <br />
                Once approved, the audit will transition to{" "}
                <strong>Completed audits</strong>, and will be available for
                billing by the assigned auditors.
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
      {canReschedule && audit && (
        <Dialog
          open={rejectOpen}
          onOpenChange={(isOpen: boolean) => {
            if (!isOpen) {
              setRejectOpen(false);
              setRejectionReason("");
            }
          }}
        >
          <DialogContent>
            <DialogHeader>
              <DialogTitle className="flex items-center gap-2 text-rose-700">
                <XCircle className="h-5 w-5" />
                Reject Audit Submission
              </DialogTitle>
              <DialogDescription>
                Provide feedback explaining why the submission for Audit #
                {audit.id} ({getAuditLocationName(audit)}) is being rejected. The auditor
                will see this note to fix what was sent.
              </DialogDescription>
            </DialogHeader>
            <div className="space-y-2 py-2">
              <Label
                htmlFor="rejectionReason"
                className="text-xs font-semibold"
              >
                Rejection Note / Reason{" "}
                <span className="text-destructive">*</span>
              </Label>
              <Textarea
                id="rejectionReason"
                rows={4}
                value={rejectionReason}
                onChange={(e) => setRejectionReason(e.target.value)}
                placeholder="e.g. Store manager sign-off stamp is illegible, stock count variance is missing explanation, please re-upload..."
                className="text-xs resize-none"
              />
            </div>
            <DialogFooter className="flex gap-2 justify-end">
              <Button
                variant="outline"
                onClick={() => {
                  setRejectOpen(false);
                  setRejectionReason("");
                }}
                disabled={rejecting}
              >
                Cancel
              </Button>
              <Button
                variant="destructive"
                onClick={() => handleReject()}
                disabled={rejecting || !rejectionReason.trim()}
                className="gap-1.5"
              >
                {rejecting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    Rejecting...
                  </>
                ) : (
                  <>
                    <XCircle className="h-4 w-4" />
                    Reject Submission
                  </>
                )}
              </Button>
            </DialogFooter>
          </DialogContent>
        </Dialog>
      )}
      {executionModalOpen && audit && (
        <AuditExecutionModal
          audit={audit}
          isOpen={executionModalOpen}
          onClose={() => setExecutionModalOpen(false)}
          onCompleted={() => {
            setExecutionModalOpen(false);
            queryClient.invalidateQueries({ queryKey: ["audits"] });
            queryClient.invalidateQueries({ queryKey: ["audits/in-review"] });
            queryClient.invalidateQueries({ queryKey: ["audits/completed"] });
            refetch();
          }}
        />
      )}
      {resetActivityOpen && audit && (
        <Dialog open={resetActivityOpen} onOpenChange={setResetActivityOpen}>
          <DialogContent className="sm:max-w-md">
            <DialogHeader>
              <DialogTitle className="flex items-center gap-2 text-rose-600">
                <AlertTriangle className="h-5 w-5" />
                Reset Activity Content & Link
              </DialogTitle>
              <DialogDescription className="text-xs text-muted-foreground pt-1">
                Are you sure you want to reset all activity content for this
                audit? This action cannot be undone.
              </DialogDescription>
            </DialogHeader>
            <div className="space-y-2 text-xs text-slate-700 bg-rose-50/60 p-3 rounded-md border border-rose-200">
              <p className="font-semibold text-rose-900">What will happen:</p>
              <ul className="list-disc list-inside space-y-1 text-rose-800">
                <li>
                  All uploaded check-in and check-out selfies will be
                  permanently deleted.
                </li>
                <li>
                  All quality check photos and walkthrough videos will be
                  deleted.
                </li>
                <li>
                  Any submitted sign-off copies and variance reports will be
                  deleted.
                </li>
                <li>
                  A new secure external link will be generated, immediately
                  invalidating the previous link.
                </li>
              </ul>
            </div>
            <DialogFooter className="gap-2 sm:gap-0">
              <Button
                variant="outline"
                onClick={() => setResetActivityOpen(false)}
                disabled={resettingActivity}
                className="cursor-pointer"
              >
                Cancel
              </Button>
              <Button
                variant="destructive"
                onClick={handleResetActivity}
                disabled={resettingActivity}
                className="cursor-pointer gap-1.5"
              >
                {resettingActivity ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    Resetting...
                  </>
                ) : (
                  <>
                    <RefreshCw className="h-4 w-4" />
                    Confirm Reset Content
                  </>
                )}
              </Button>
            </DialogFooter>
          </DialogContent>
        </Dialog>
      )}
    </>
  );
};
