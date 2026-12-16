import * as React from "react";
import { Link } from "react-router";
import { useQueryClient } from "@tanstack/react-query";
import { format, parseISO } from "date-fns";
import { toast } from "sonner";
import {
  Activity,
  AlertTriangle,
  Camera,
  CheckCircle2,
  ExternalLink,
  FileCheck,
  FileSpreadsheet,
  Loader2,
  Package,
  Save,
  ShieldCheck,
  Upload,
  Video,
  XCircle,
} from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Separator } from "@/components/ui/separator";
import { Textarea } from "@/components/ui/textarea";
import { getAuditLocationName } from "@/lib/auditLocation";
import { isPdfFile } from "@/lib/imageCompression";
import { apiUrl, httpClient } from "../dataProvider";
import { AuditDetailResponse } from "../types";

interface AuditFieldActivityTabProps {
  audit: AuditDetailResponse;
  canManage: boolean;
  onRefresh: () => void;
}

const formatDate = (dateStr?: string | null) => {
  if (!dateStr) return "-";
  try {
    return format(parseISO(dateStr), "dd MMM yyyy");
  } catch {
    return dateStr;
  }
};

const formatCurrency = (amount?: number | null) => {
  if (amount === undefined || amount === null) return "-";
  return `₹${Number(amount).toLocaleString("en-IN")}`;
};

export const AuditFieldActivityTab: React.FC<AuditFieldActivityTabProps> = ({
  audit,
  canManage,
  onRefresh,
}) => {
  const queryClient = useQueryClient();

  const [editingPhysicalStock, setEditingPhysicalStock] = React.useState(false);
  const [physicalStockQtyInput, setPhysicalStockQtyInput] = React.useState("");
  const [physicalStockValueInput, setPhysicalStockValueInput] =
    React.useState("");
  const [savingPhysicalStock, setSavingPhysicalStock] = React.useState(false);

  const [uploadingDoc, setUploadingDoc] = React.useState(false);
  const [approveOpen, setApproveOpen] = React.useState(false);
  const [approving, setApproving] = React.useState(false);
  const [approveQtyInput, setApproveQtyInput] = React.useState("");
  const [approveValInput, setApproveValInput] = React.useState("");

  const [rejectOpen, setRejectOpen] = React.useState(false);
  const [rejectionReason, setRejectionReason] = React.useState("");
  const [rejecting, setRejecting] = React.useState(false);

  const [editingNotes, setEditingNotes] = React.useState(false);
  const [notesInput, setNotesInput] = React.useState("");
  const [savingNotes, setSavingNotes] = React.useState(false);

  const canEdit = canManage && !audit.cancelled;

  const effectivePhysicalQty =
    audit.physicalStockQty ?? audit.completed?.physicalStockQty ?? null;
  const effectivePhysicalValue =
    audit.physicalStockValue ?? audit.completed?.physicalStockValue ?? null;

  React.useEffect(() => {
    setPhysicalStockQtyInput(
      effectivePhysicalQty != null ? String(effectivePhysicalQty) : "",
    );
    setPhysicalStockValueInput(
      effectivePhysicalValue != null ? String(effectivePhysicalValue) : "",
    );
    setNotesInput(audit.completed?.notes ?? "");
  }, [audit.id, effectivePhysicalQty, effectivePhysicalValue, audit.completed?.notes]);

  const invalidateAuditQueries = () => {
    queryClient.invalidateQueries({ queryKey: ["audits"] });
    queryClient.invalidateQueries({ queryKey: ["auditDetails", audit.id] });
    queryClient.invalidateQueries({ queryKey: ["audits/in-review"] });
    queryClient.invalidateQueries({ queryKey: ["audits/completed"] });
    queryClient.invalidateQueries({ queryKey: ["client-billing"] });
  };

  const parsePhysicalInputs = (qtyRaw: string, valRaw: string) => {
    const trimmedQty = qtyRaw.trim();
    const trimmedVal = valRaw.trim();

    if (!trimmedQty) {
      throw new Error("Physical stock quantity is required.");
    }

    const parsedQty = Number(trimmedQty);
    if (!Number.isInteger(parsedQty) || parsedQty < 0) {
      throw new Error(
        "Physical stock quantity must be a valid non-negative whole number.",
      );
    }

    let parsedVal: number | null = null;
    if (trimmedVal) {
      const v = Number(trimmedVal);
      if (!Number.isFinite(v) || v < 0) {
        throw new Error(
          "Physical stock value must be a valid non-negative number.",
        );
      }
      parsedVal = v;
    }

    return { parsedQty, parsedVal };
  };

  const savePhysicalStockRequest = async (
    qty: number,
    val: number | null,
  ) => {
    await httpClient(`${apiUrl}/audits/${audit.id}/physical-stock`, {
      method: "PUT",
      body: JSON.stringify({
        physicalStockQty: qty,
        physicalStockValue: val,
      }),
    });
  };

  const handleSavePhysicalStock = async () => {
    try {
      const { parsedQty, parsedVal } = parsePhysicalInputs(
        physicalStockQtyInput,
        physicalStockValueInput,
      );
      setSavingPhysicalStock(true);
      await savePhysicalStockRequest(parsedQty, parsedVal);
      toast.success("Physical stock details updated successfully");
      setEditingPhysicalStock(false);
      invalidateAuditQueries();
      onRefresh();
    } catch (err: unknown) {
      toast.error(
        err instanceof Error ? err.message : "Failed to update physical stock",
      );
    } finally {
      setSavingPhysicalStock(false);
    }
  };

  const handleSaveNotes = async () => {
    try {
      setSavingNotes(true);
      await httpClient(`${apiUrl}/audits/${audit.id}/field-activity-notes`, {
        method: "PUT",
        body: JSON.stringify({
          notes: notesInput.trim() || null,
        }),
      });
      toast.success("Field activity remarks updated successfully");
      setEditingNotes(false);
      invalidateAuditQueries();
      onRefresh();
    } catch (err: any) {
      toast.error(err?.message || "Failed to update field activity remarks");
    } finally {
      setSavingNotes(false);
    }
  };

  const handleVarianceUpload = async (
    e: React.ChangeEvent<HTMLInputElement>,
  ) => {
    const file = e.target.files?.[0];
    if (!file) return;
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
      invalidateAuditQueries();
      onRefresh();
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
    if (!file) return;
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
      invalidateAuditQueries();
      onRefresh();
    } catch (err: any) {
      toast.error(err?.message || "Failed to upload sign-off copy");
    } finally {
      setUploadingDoc(false);
      e.target.value = "";
    }
  };

  const openApproveDialog = () => {
    setApproveQtyInput(
      effectivePhysicalQty != null ? String(effectivePhysicalQty) : "",
    );
    setApproveValInput(
      effectivePhysicalValue != null ? String(effectivePhysicalValue) : "",
    );
    setApproveOpen(true);
  };

  const handleApprove = async () => {
    setApproving(true);
    try {
      if (effectivePhysicalQty == null) {
        const { parsedQty, parsedVal } = parsePhysicalInputs(
          approveQtyInput,
          approveValInput,
        );
        await savePhysicalStockRequest(parsedQty, parsedVal);
      }

      await httpClient(`${apiUrl}/audits/in-review/${audit.id}/approve`, {
        method: "POST",
      });
      toast.success(
        `Audit #${audit.id} approved successfully and moved to Completed.`,
      );
      invalidateAuditQueries();
      onRefresh();
      setApproveOpen(false);
    } catch (err: any) {
      toast.error(err?.message || "Failed to approve audit");
    } finally {
      setApproving(false);
    }
  };

  const handleReject = async () => {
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
      invalidateAuditQueries();
      onRefresh();
      setRejectOpen(false);
      setRejectionReason("");
    } catch (err: any) {
      toast.error(err?.message || "Failed to reject audit");
    } finally {
      setRejecting(false);
    }
  };

  return (
    <>
      {/* Physical Stock Verification */}
      <div className="p-3.5 rounded-lg border bg-muted/20 space-y-3">
        <div className="flex items-center justify-between gap-2 flex-wrap">
          <div className="flex items-center gap-2">
            <Package className="h-4 w-4 text-primary shrink-0" />
            <div>
              <div className="flex items-center gap-1.5 flex-wrap">
                <span className="text-xs font-semibold text-foreground">
                  Physical Stock Verification
                </span>
                {effectivePhysicalQty == null && (
                  <Badge
                    variant="destructive"
                    className="text-[10px] h-4 px-1.5"
                  >
                    Qty Required to Approve
                  </Badge>
                )}
              </div>
              <span className="text-[11px] text-muted-foreground block">
                Physical stock quantity is required by the PM to approve field activity. Physical stock value is optional.
              </span>
            </div>
          </div>
          {canEdit && (
            <div>
              {editingPhysicalStock ? (
                <div className="flex items-center gap-1.5">
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setEditingPhysicalStock(false);
                      setPhysicalStockQtyInput(
                        effectivePhysicalQty != null
                          ? String(effectivePhysicalQty)
                          : "",
                      );
                      setPhysicalStockValueInput(
                        effectivePhysicalValue != null
                          ? String(effectivePhysicalValue)
                          : "",
                      );
                    }}
                    className="h-7 text-xs px-2"
                    disabled={savingPhysicalStock}
                  >
                    Cancel
                  </Button>
                  <Button
                    type="button"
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
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={() => setEditingPhysicalStock(true)}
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
              <Label htmlFor={`ps-qty-${audit.id}`} className="text-xs font-semibold">
                Physical Stock Qty (pcs) <span className="text-destructive">*</span>
              </Label>
              <Input
                id={`ps-qty-${audit.id}`}
                type="number"
                min="0"
                step="1"
                placeholder="e.g. 1500"
                value={physicalStockQtyInput}
                onChange={(e) => setPhysicalStockQtyInput(e.target.value)}
                className="h-8 text-xs"
              />
            </div>
            <div className="space-y-1">
              <Label htmlFor={`ps-val-${audit.id}`} className="text-xs font-semibold">
                Physical Stock Value (₹){" "}
                <span className="text-muted-foreground font-normal">(Optional)</span>
              </Label>
              <Input
                id={`ps-val-${audit.id}`}
                type="number"
                step="0.01"
                min="0"
                placeholder="e.g. 750000"
                value={physicalStockValueInput}
                onChange={(e) => setPhysicalStockValueInput(e.target.value)}
                className="h-8 text-xs"
              />
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-2 gap-3 pt-1">
            <div className="bg-background/80 p-2.5 rounded border">
              <span className="text-[11px] text-muted-foreground block">
                Physical Stock Qty <span className="text-destructive">*</span>
              </span>
              <span
                className={`text-sm font-semibold ${
                  effectivePhysicalQty == null
                    ? "text-destructive"
                    : "text-foreground"
                }`}
              >
                {effectivePhysicalQty != null
                  ? `${effectivePhysicalQty.toLocaleString()} pcs`
                  : "Required (not entered)"}
              </span>
            </div>
            <div className="bg-background/80 p-2.5 rounded border">
              <span className="text-[11px] text-muted-foreground block">
                Physical Stock Value (Optional)
              </span>
              <span className="text-sm font-semibold text-foreground">
                {effectivePhysicalValue != null
                  ? formatCurrency(effectivePhysicalValue)
                  : "Not provided"}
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
              {(audit.completed.rejectedByName || audit.completed.rejectedBy) && (
                <span className="text-[11px] font-normal text-rose-700 dark:text-rose-300">
                  by {audit.completed.rejectedByName || audit.completed.rejectedBy}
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
                Rejected on {formatDate(audit.completed.rejectedAt)}
              </div>
            )}
          </div>
        )}

        <Separator />

        {/* Buttons: Check-in and Check-out selfies & QC Media */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="h-9 justify-between text-xs font-medium text-emerald-700 dark:text-emerald-400 border-emerald-200/80 hover:bg-emerald-50 dark:hover:bg-emerald-950/30"
            asChild
          >
            <Link to={`/audits/${audit.id}/selfies`}>
              <span className="flex items-center gap-1.5 truncate">
                <Camera className="h-3.5 w-3.5 shrink-0" />
                <span className="truncate">Check-in and Check-out selfies</span>
              </span>
              <ExternalLink className="h-3 w-3 opacity-60 shrink-0" />
            </Link>
          </Button>

          <Button
            type="button"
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
                    {audit.completed.varianceReportUploadedAt && (
                      <span>
                        • {formatDate(audit.completed.varianceReportUploadedAt)}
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
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 text-xs gap-1"
                  asChild
                >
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
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                    View
                  </a>
                </Button>
              )}
              {canEdit && (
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
                    type="button"
                    variant="outline"
                    size="sm"
                    className="h-7 text-xs gap-1 cursor-pointer"
                    onClick={() =>
                      document
                        .getElementById(`variance-upload-${audit.id}`)
                        ?.click()
                    }
                    disabled={uploadingDoc}
                  >
                    {uploadingDoc ? (
                      <Loader2 className="h-3 w-3 animate-spin" />
                    ) : (
                      <Upload className="h-3 w-3" />
                    )}
                    {audit.completed?.varianceReportUrl ? "Change" : "Upload"}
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
                    {audit.completed.signOffCopyUploadedAt && (
                      <span>
                        • {formatDate(audit.completed.signOffCopyUploadedAt)}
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
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 text-xs gap-1"
                  asChild
                >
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
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                    View
                  </a>
                </Button>
              )}
              {canEdit && (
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
                    type="button"
                    variant="outline"
                    size="sm"
                    className="h-7 text-xs gap-1 cursor-pointer"
                    onClick={() =>
                      document
                        .getElementById(`signoff-upload-${audit.id}`)
                        ?.click()
                    }
                    disabled={uploadingDoc}
                  >
                    {uploadingDoc ? (
                      <Loader2 className="h-3 w-3 animate-spin" />
                    ) : (
                      <Upload className="h-3 w-3" />
                    )}
                    {audit.completed?.signOffCopyUrl ? "Change" : "Upload"}
                  </Button>
                </div>
              )}
            </div>
          </div>

          {(audit.completed?.notes || canEdit) && (
            <div className="bg-white/60 dark:bg-black/20 p-2.5 rounded border border-emerald-200/60 text-xs mt-1 space-y-2">
              <div className="flex items-center justify-between gap-2">
                <span className="text-muted-foreground font-medium">
                  Field Activity Remarks / Notes:
                </span>
                {canEdit && (
                  editingNotes ? (
                    <div className="flex items-center gap-1.5">
                      <Button
                        type="button"
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setEditingNotes(false);
                          setNotesInput(audit.completed?.notes ?? "");
                        }}
                        className="h-6 text-[11px] px-2"
                        disabled={savingNotes}
                      >
                        Cancel
                      </Button>
                      <Button
                        type="button"
                        size="sm"
                        onClick={handleSaveNotes}
                        className="h-6 text-[11px] px-2 gap-1"
                        disabled={savingNotes}
                      >
                        {savingNotes ? (
                          <Loader2 className="h-3 w-3 animate-spin" />
                        ) : (
                          <Save className="h-3 w-3" />
                        )}
                        Save
                      </Button>
                    </div>
                  ) : (
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      onClick={() => setEditingNotes(true)}
                      className="h-6 text-[11px] px-2"
                    >
                      {audit.completed?.notes ? "Edit Remarks" : "Add Remarks"}
                    </Button>
                  )
                )}
              </div>
              {editingNotes ? (
                <Textarea
                  rows={3}
                  value={notesInput}
                  onChange={(e) => setNotesInput(e.target.value)}
                  placeholder="Enter field activity remarks or notes..."
                  className="text-xs resize-y bg-background"
                />
              ) : audit.completed?.notes ? (
                <span className="italic text-foreground block whitespace-pre-wrap">
                  "{audit.completed.notes}"
                </span>
              ) : (
                <span className="text-[11px] text-muted-foreground italic block">
                  No remarks added yet
                </span>
              )}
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
                    type="button"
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
                type="button"
                variant="default"
                size="sm"
                onClick={openApproveDialog}
                className="cursor-pointer gap-1.5 bg-emerald-600 hover:bg-emerald-700 text-white"
              >
                <CheckCircle2 className="h-4 w-4" />
                Approve field activity
              </Button>
            </div>
          )}
      </div>

      {/* Approve Confirmation Dialog */}
      {canManage && (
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

            {effectivePhysicalQty == null ? (
              <div className="p-3 rounded-lg border border-amber-300 bg-amber-50/70 dark:bg-amber-950/30 space-y-3 text-xs">
                <div className="flex items-start gap-2 text-amber-900 dark:text-amber-200">
                  <AlertTriangle className="h-4 w-4 text-amber-600 shrink-0 mt-0.5" />
                  <div>
                    <p className="font-semibold">
                      Physical Stock Quantity Required
                    </p>
                    <p className="text-[11px] text-amber-800 dark:text-amber-300">
                      Enter the physical stock quantity before approving this field activity. Physical stock value is optional.
                    </p>
                  </div>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div className="space-y-1">
                    <Label
                      htmlFor={`approve-ps-qty-${audit.id}`}
                      className="text-xs font-semibold"
                    >
                      Physical Stock Qty (pcs){" "}
                      <span className="text-destructive">*</span>
                    </Label>
                    <Input
                      id={`approve-ps-qty-${audit.id}`}
                      type="number"
                      min="0"
                      step="1"
                      placeholder="e.g. 1500"
                      value={approveQtyInput}
                      onChange={(e) => setApproveQtyInput(e.target.value)}
                      className="h-8 text-xs bg-background"
                    />
                  </div>
                  <div className="space-y-1">
                    <Label
                      htmlFor={`approve-ps-val-${audit.id}`}
                      className="text-xs font-semibold"
                    >
                      Physical Stock Value (₹){" "}
                      <span className="text-muted-foreground font-normal">
                        (Optional)
                      </span>
                    </Label>
                    <Input
                      id={`approve-ps-val-${audit.id}`}
                      type="number"
                      step="0.01"
                      min="0"
                      placeholder="e.g. 750000"
                      value={approveValInput}
                      onChange={(e) => setApproveValInput(e.target.value)}
                      className="h-8 text-xs bg-background"
                    />
                  </div>
                </div>
              </div>
            ) : (
              <div className="p-2.5 rounded-md border bg-muted/40 text-xs flex items-center justify-between">
                <span className="text-muted-foreground">
                  Physical Stock Qty:
                </span>
                <span className="font-semibold text-foreground">
                  {effectivePhysicalQty.toLocaleString()} pcs
                </span>
              </div>
            )}

            <DialogFooter className="flex gap-2 justify-end">
              <Button
                type="button"
                variant="outline"
                onClick={() => setApproveOpen(false)}
                disabled={approving}
              >
                Cancel
              </Button>
              <Button
                type="button"
                onClick={handleApprove}
                disabled={
                  approving ||
                  (effectivePhysicalQty == null && !approveQtyInput.trim())
                }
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

      {/* Reject Confirmation Dialog */}
      {canManage && (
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
                {audit.id} ({getAuditLocationName(audit)}) is being rejected. The
                auditor will see this note to fix what was sent.
              </DialogDescription>
            </DialogHeader>
            <div className="space-y-2 py-2">
              <Label htmlFor={`rejectionReason-${audit.id}`} className="text-xs font-semibold">
                Rejection Note / Reason <span className="text-destructive">*</span>
              </Label>
              <Textarea
                id={`rejectionReason-${audit.id}`}
                rows={4}
                value={rejectionReason}
                onChange={(e) => setRejectionReason(e.target.value)}
                placeholder="e.g. Store manager sign-off stamp is illegible, stock count variance is missing explanation, please re-upload..."
                className="text-xs resize-none"
              />
            </div>
            <DialogFooter className="flex gap-2 justify-end">
              <Button
                type="button"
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
                type="button"
                variant="destructive"
                onClick={handleReject}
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
    </>
  );
};
