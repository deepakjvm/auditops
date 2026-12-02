import { useEffect, useState } from "react";
import { Link } from "react-router";
import { usePermissions } from "ra-core";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Badge } from "@/components/ui/badge";
import { apiUrl, httpClient } from "../dataProvider";
import {
  AlertTriangle,
  Camera,
  CheckCircle2,
  FileCheck,
  FileSpreadsheet,
  Loader2,
  RotateCcw,
  Store as StoreIcon,
  Upload,
  User,
  Video,
  X,
  Package,
  Save,
} from "lucide-react";
import { toast } from "sonner";
import { isPdfFile, MAX_FILE_UPLOAD_SIZE_BYTES } from "@/lib/imageCompression";
import {
  clearExecutionDraft,
  loadExecutionDraft,
  saveExecutionDraft,
} from "@/lib/auditDraftStorage";

interface AuditExecutionModalProps {
  audit: any | null;
  isOpen: boolean;
  onClose: () => void;
  onCompleted: () => void;
}

export const AuditExecutionModal = ({
  audit,
  isOpen,
  onClose,
  onCompleted,
}: AuditExecutionModalProps) => {
  const [notes, setNotes] = useState<string>(audit?.completed?.notes || "");
  const [signOffFile, setSignOffFile] = useState<File | null>(null);
  const [varianceReportFile, setVarianceReportFile] = useState<File | null>(
    null,
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [currentVarianceUrl, setCurrentVarianceUrl] = useState<string | null>(
    audit?.completed?.varianceReportUrl || null,
  );
  const [currentSignOffUrl, setCurrentSignOffUrl] = useState<string | null>(
    audit?.completed?.signOffCopyUrl || null,
  );
  const [uploadingVariance, setUploadingVariance] = useState(false);
  const [uploadingSignOff, setUploadingSignOff] = useState(false);
  const [physicalStockQty, setPhysicalStockQty] = useState<string>(
    audit?.physicalStockQty != null
      ? String(audit.physicalStockQty)
      : audit?.completed?.physicalStockQty != null
        ? String(audit.completed.physicalStockQty)
        : "",
  );
  const [physicalStockValue, setPhysicalStockValue] = useState<string>(
    audit?.physicalStockValue != null
      ? String(audit.physicalStockValue)
      : audit?.completed?.physicalStockValue != null
        ? String(audit.completed.physicalStockValue)
        : "",
  );
  const [savingPhysicalStock, setSavingPhysicalStock] = useState(false);

  useEffect(() => {
    if (audit?.physicalStockQty != null) {
      setPhysicalStockQty(String(audit.physicalStockQty));
    } else if (audit?.completed?.physicalStockQty != null) {
      setPhysicalStockQty(String(audit.completed.physicalStockQty));
    }
    if (audit?.physicalStockValue != null) {
      setPhysicalStockValue(String(audit.physicalStockValue));
    } else if (audit?.completed?.physicalStockValue != null) {
      setPhysicalStockValue(String(audit.completed.physicalStockValue));
    }
  }, [
    audit?.physicalStockQty,
    audit?.physicalStockValue,
    audit?.completed?.physicalStockQty,
    audit?.completed?.physicalStockValue,
  ]);

  useEffect(() => {
    setCurrentVarianceUrl(audit?.completed?.varianceReportUrl || null);
    setCurrentSignOffUrl(audit?.completed?.signOffCopyUrl || null);
  }, [audit?.completed?.varianceReportUrl, audit?.completed?.signOffCopyUrl]);

  const isRejected = audit?.completed?.status === "REJECTED";

  // Load draft from IndexedDB when modal opens or audit changes
  useEffect(() => {
    let isMounted = true;
    if (audit?.id && isOpen) {
      loadExecutionDraft(audit.id).then((draft) => {
        if (!isMounted || !draft) return;
        if (draft.varianceReportFile) {
          setVarianceReportFile(draft.varianceReportFile);
        }
        if (draft.signOffFile) {
          setSignOffFile(draft.signOffFile);
        }
        if (draft.notes && !audit?.completed?.notes) {
          setNotes(draft.notes);
        }
      });
    }
    return () => {
      isMounted = false;
    };
  }, [audit?.id, isOpen]);

  // Keep notes synchronized if audit prop provides completed notes
  useEffect(() => {
    if (audit?.completed?.notes) {
      setNotes(audit.completed.notes);
    }
  }, [audit?.completed?.notes]);

  const persistDraft = (
    vFile: File | null,
    sFile: File | null,
    nStr: string,
  ) => {
    if (!audit?.id) return;
    if (vFile || sFile || nStr.trim()) {
      saveExecutionDraft(audit.id, {
        varianceReportFile: vFile,
        signOffFile: sFile,
        notes: nStr,
      });
    } else {
      clearExecutionDraft(audit.id);
    }
  };

  const { permissions } = usePermissions();
  const isManager = permissions === "ROLE_PROJECT_MANAGER";

  if (!audit) return null;

  const hasCheckIn =
    audit?.checkInCount !== undefined
      ? audit.checkInCount > 0
      : !!audit?.hasCheckInSelfie || !!audit?.reachedSelfieUrl;
  const hasCheckOut =
    audit?.checkOutCount !== undefined
      ? audit.checkOutCount > 0
      : !!audit?.hasCheckOutSelfie || !!audit?.leavingSelfieUrl;
  const hasQcMedia =
    !!audit?.hasQcMedia || (audit?.qcMediaCount && audit.qcMediaCount > 0);
  const hasSignOff = Boolean(
    signOffFile || currentSignOffUrl || audit?.completed?.signOffCopyUrl,
  );
  const hasVariance = Boolean(
    varianceReportFile ||
    currentVarianceUrl ||
    audit?.completed?.varianceReportUrl,
  );
  const brand = audit?.store?.brand;
  const commType = brand?.commercialType?.toLowerCase() || "";
  let isPerPieceOrSlabPerPiece =
    commType === "per-piece" || commType === "perpiece";
  if (commType === "slab" && brand?.commercialSlabs) {
    isPerPieceOrSlabPerPiece = brand.commercialSlabs.includes('"per-piece"');
  }

  const hasPhysicalStock =
    !isPerPieceOrSlabPerPiece ||
    (Boolean(physicalStockQty && physicalStockQty.trim() !== "") &&
      Boolean(physicalStockValue && physicalStockValue.trim() !== ""));

  const canSubmit =
    isManager ||
    (hasCheckIn &&
      hasCheckOut &&
      hasQcMedia &&
      hasSignOff &&
      hasVariance &&
      hasPhysicalStock);

  const getVarianceReportViewUrl = () => {
    if (!currentVarianceUrl) return null;
    if (
      currentVarianceUrl.startsWith("http") &&
      (currentVarianceUrl.includes("X-Amz-Signature") ||
        currentVarianceUrl.includes("X-Amz-Credential"))
    ) {
      return currentVarianceUrl;
    }
    return `${apiUrl}/auditor/audits/${audit?.id}/variance-report`;
  };

  const getSignOffViewUrl = () => {
    if (!currentSignOffUrl) return null;
    if (
      currentSignOffUrl.startsWith("http") &&
      (currentSignOffUrl.includes("X-Amz-Signature") ||
        currentSignOffUrl.includes("X-Amz-Credential"))
    ) {
      return currentSignOffUrl;
    }
    return `${apiUrl}/auditor/audits/${audit?.id}/sign-off-copy`;
  };

  const handleSaveVarianceIndividually = async () => {
    if (!varianceReportFile || !audit?.id) return;
    setUploadingVariance(true);
    setError(null);
    try {
      const formData = new FormData();
      formData.append("file", varianceReportFile);
      const { json: data } = await httpClient(
        `${apiUrl}/auditor/audits/${audit.id}/variance-report`,
        {
          method: "POST",
          body: formData,
        },
      );
      toast.success("Variance report saved successfully");
      if (data?.completed?.varianceReportUrl) {
        setCurrentVarianceUrl(data.completed.varianceReportUrl);
      }
      setVarianceReportFile(null);
      persistDraft(null, signOffFile, notes);
      const el = document.getElementById("varianceReport") as HTMLInputElement;
      if (el) el.value = "";
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : "Failed to upload variance report.",
      );
    } finally {
      setUploadingVariance(false);
    }
  };

  const handleSaveSignOffIndividually = async () => {
    if (!signOffFile || !audit?.id) return;
    if (!isPdfFile(signOffFile)) {
      setError("Only PDF documents are allowed for the store sign-off copy.");
      return;
    }
    setUploadingSignOff(true);
    setError(null);
    try {
      const formData = new FormData();
      formData.append("file", signOffFile);
      const { json: data } = await httpClient(
        `${apiUrl}/auditor/audits/${audit.id}/sign-off-copy`,
        {
          method: "POST",
          body: formData,
        },
      );
      toast.success("Sign-off copy saved successfully");
      if (data?.completed?.signOffCopyUrl) {
        setCurrentSignOffUrl(data.completed.signOffCopyUrl);
      }
      setSignOffFile(null);
      persistDraft(varianceReportFile, null, notes);
      const el = document.getElementById("signOffCopy") as HTMLInputElement;
      if (el) el.value = "";
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Failed to upload sign-off copy.",
      );
    } finally {
      setUploadingSignOff(false);
    }
  };

  const handleSavePhysicalStockIndividually = async () => {
    if (!audit?.id) return;
    setSavingPhysicalStock(true);
    setError(null);
    try {
      await httpClient(`${apiUrl}/auditor/audits/${audit.id}/physical-stock`, {
        method: "PUT",
        body: JSON.stringify({
          physicalStockQty: physicalStockQty ? Number(physicalStockQty) : null,
          physicalStockValue: physicalStockValue
            ? Number(physicalStockValue)
            : null,
        }),
      });
      toast.success("Physical stock data saved successfully");
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : "Failed to save physical stock data.",
      );
    } finally {
      setSavingPhysicalStock(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    if (!canSubmit && !isManager) {
      if (!hasCheckIn || !hasCheckOut) {
        setError(
          "Cannot submit report: At least one check-in selfie and one check-out selfie must be uploaded by the auditors before submitting report.",
        );
        return;
      }
      if (!hasQcMedia) {
        setError(
          "Cannot submit report: At least one Quality Check media file (image or video) must be uploaded by the auditors before submitting report.",
        );
        return;
      }
      if (!hasSignOff) {
        setError(
          "Cannot submit report: Store sign-off copy is required before submitting report.",
        );
        return;
      }
      if (!hasVariance) {
        setError(
          "Cannot submit report: Variance report is required before submitting report.",
        );
        return;
      }
    }

    setSubmitting(true);
    setError(null);

    try {
      const formData = new FormData();
      if (varianceReportFile) {
        formData.append("varianceReport", varianceReportFile);
      }
      if (signOffFile) {
        if (!isPdfFile(signOffFile)) {
          setError(
            "Only PDF documents are allowed for the store sign-off copy.",
          );
          setSubmitting(false);
          return;
        }
        formData.append("signOffCopy", signOffFile);
      }
      if (notes.trim()) {
        formData.append("notes", notes.trim());
      }
      if (physicalStockQty.trim()) {
        formData.append("physicalStockQty", physicalStockQty.trim());
      }
      if (physicalStockValue.trim()) {
        formData.append("physicalStockValue", physicalStockValue.trim());
      }

      await httpClient(`${apiUrl}/auditor/audits/${audit.id}/complete`, {
        method: "POST",
        body: formData,
      });

      await clearExecutionDraft(audit.id);

      setSubmitting(false);
      onCompleted();
      onClose();
    } catch (err: unknown) {
      setSubmitting(false);
      setError(
        err instanceof Error
          ? err.message
          : "Failed to submit audit report. Please verify your data.",
      );
    }
  };

  return (
    <Dialog open={isOpen} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-[540px] max-w-[calc(100vw-2rem)] max-h-[90vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            {isRejected ? (
              <>
                <RotateCcw className="h-5 w-5 text-rose-600" />
                Fix & Resubmit Audit Report
              </>
            ) : (
              <>
                <CheckCircle2 className="h-5 w-5 text-emerald-600" />
                Submit QC, report and sign-off
              </>
            )}
          </DialogTitle>
        </DialogHeader>

        {/* Audit Context Header */}
        <div className="bg-muted/40 p-3 rounded-md border space-y-2 text-xs">
          <div className="flex items-center justify-between">
            <span className="font-semibold text-sm flex items-center gap-1.5">
              <StoreIcon className="h-4 w-4 text-primary" />
              {audit.hotel?.oyoName || audit.hotel?.name || audit.store?.name} (
              {audit.hotel?.code || audit.store?.code})
            </span>
            <Badge variant="outline" className="text-xs">
              {audit.hotel?.address?.city?.name || audit.store?.city?.name || "Store"}
            </Badge>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-muted-foreground pt-1 border-t border-muted">
            <div>
              <span>Client: </span>
              <span className="font-medium text-foreground">
                {audit.hotel ? "Oyo" : (audit.store?.brand?.client?.name || "Client")}
              </span>
            </div>
            <div>
              <span>Brand: </span>
              <span className="font-medium text-foreground">
                {audit.hotel ? "Oyo" : (audit.store?.brand?.name || "Brand")}
              </span>
            </div>
            {audit.scheduledDate && (
              <div>
                <span>Audit Date: </span>
                <span className="font-medium text-foreground">
                  {audit.scheduledDate}
                </span>
              </div>
            )}
            {audit.projectManager && (
              <div
                className={`${audit.scheduledDate ? "" : "sm:col-span-2 "}flex items-center gap-1 text-muted-foreground`}
              >
                <User className="h-3.5 w-3.5" />
                <span>Project Manager: </span>
                <span className="font-medium text-foreground">
                  {audit.projectManager.name}
                </span>
              </div>
            )}
          </div>
        </div>

        {isRejected && (
          <div className="bg-rose-50 dark:bg-rose-950/40 border border-rose-300 dark:border-rose-800 rounded-md p-3 text-xs space-y-2">
            <div className="flex items-center gap-2 font-semibold text-rose-800 dark:text-rose-300">
              <AlertTriangle className="h-4 w-4 text-rose-600 shrink-0" />
              <span>Submission Rejected by PM</span>
            </div>
            {audit?.completed?.rejectionReason && (
              <div className="space-y-1">
                <span className="text-[11px] font-medium text-rose-700 dark:text-rose-400 block">
                  Feedback / Reason:
                </span>
                <p className="bg-white/90 dark:bg-black/40 p-2 rounded border border-rose-200 dark:border-rose-900 font-mono text-xs text-foreground whitespace-pre-wrap">
                  {audit.completed.rejectionReason}
                </p>
              </div>
            )}
            <p className="text-[11px] text-muted-foreground">
              Please review the feedback above, update your field notes, or
              replace the variance report / sign-off document below, and
              resubmit.
            </p>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4 pt-1">
          {(!hasCheckIn || !hasCheckOut) && (
            <div className="p-3 rounded-md bg-amber-50 border border-amber-200 text-amber-900 text-xs flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2">
              <div className="flex items-start gap-2">
                <AlertTriangle className="h-4 w-4 text-amber-600 shrink-0 mt-0.5" />
                <div>
                  <p className="font-semibold">
                    Selfies required before submission
                  </p>
                  <p className="text-[11px] text-amber-800">
                    {!hasCheckIn && !hasCheckOut
                      ? "Both check-in and check-out selfies are missing."
                      : !hasCheckIn
                        ? "Check-in selfie is missing."
                        : "Check-out selfie is missing."}{" "}
                    At least one of each is required from the audit team.
                  </p>
                </div>
              </div>
              <Button
                asChild
                size="sm"
                variant="outline"
                className="shrink-0 h-7 text-xs bg-white border-amber-300 hover:bg-amber-100/50"
              >
                <Link to={`/audits/${audit.id}/selfies`}>
                  <Camera className="h-3.5 w-3.5 mr-1 text-amber-700" />
                  Upload Selfies
                </Link>
              </Button>
            </div>
          )}

          {/* Quality Check Media Block */}
          <div className="flex items-center justify-between p-3 rounded-md border bg-muted/20">
            <div className="space-y-0.5">
              <div className="text-xs font-semibold flex items-center gap-1.5">
                <Video className="h-4 w-4 text-primary" />
                <span>Quality Check media</span>
                {hasQcMedia ? (
                  <Badge
                    variant="outline"
                    className="text-[10px] text-emerald-700 bg-emerald-50 border-emerald-200"
                  >
                    {audit?.qcMediaCount
                      ? `${audit.qcMediaCount} uploaded`
                      : "Uploaded"}
                  </Badge>
                ) : (
                  <Badge
                    variant="outline"
                    className="text-[10px] text-amber-700 bg-amber-50 border-amber-200"
                  >
                    Required
                  </Badge>
                )}
              </div>
            </div>
            <Button
              asChild
              size="sm"
              variant={hasQcMedia ? "outline" : "default"}
              className="shrink-0 h-8 text-xs"
            >
              <Link to={`/audits/${audit.id}/qc-media`}>
                <Camera className="h-3.5 w-3.5 mr-1" />
                Quality Check
              </Link>
            </Button>
          </div>

          {/* Physical Stock Verification */}
          <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-xs font-semibold text-foreground flex items-center gap-1.5">
                  <Package className="w-3.5 h-3.5 text-primary" />
                  Physical Stock Count & Value
                  {isPerPieceOrSlabPerPiece && (
                    <Badge
                      variant="destructive"
                      className="text-[10px] h-4 px-1.5"
                    >
                      Required
                    </Badge>
                  )}
                </p>
                <p className="text-[11px] text-muted-foreground">
                  {isPerPieceOrSlabPerPiece
                    ? "Mandatory for per-piece / slab audits. Enter the physically verified stock count and total value."
                    : "Enter the physically verified stock count and total monetary value."}
                </p>
              </div>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={handleSavePhysicalStockIndividually}
                disabled={
                  savingPhysicalStock ||
                  (!physicalStockQty && !physicalStockValue)
                }
                className="h-7 text-xs px-2 gap-1"
              >
                {savingPhysicalStock ? (
                  <Loader2 className="w-3 h-3 animate-spin" />
                ) : (
                  <Save className="w-3 h-3" />
                )}
                Save
              </Button>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="space-y-1">
                <Label
                  htmlFor="physicalStockQty"
                  className="text-xs font-semibold"
                >
                  Physical Stock Qty (pcs){" "}
                  {isPerPieceOrSlabPerPiece && (
                    <span className="text-destructive">*</span>
                  )}
                </Label>
                <Input
                  id="physicalStockQty"
                  type="number"
                  min="0"
                  placeholder="e.g. 1500"
                  value={physicalStockQty}
                  onChange={(e) => setPhysicalStockQty(e.target.value)}
                  className="h-8 text-xs"
                  required={isPerPieceOrSlabPerPiece}
                />
              </div>
              <div className="space-y-1">
                <Label
                  htmlFor="physicalStockValue"
                  className="text-xs font-semibold"
                >
                  Physical Stock Value (₹){" "}
                  {isPerPieceOrSlabPerPiece && (
                    <span className="text-destructive">*</span>
                  )}
                </Label>
                <Input
                  id="physicalStockValue"
                  type="number"
                  step="0.01"
                  min="0"
                  placeholder="e.g. 750000"
                  value={physicalStockValue}
                  onChange={(e) => setPhysicalStockValue(e.target.value)}
                  className="h-8 text-xs"
                  required={isPerPieceOrSlabPerPiece}
                />
              </div>
            </div>
          </div>

          {error && (
            <div className="p-2.5 rounded bg-rose-50 border border-rose-200 text-rose-700 text-xs">
              {error}
            </div>
          )}

          <div className="space-y-1.5">
            <div className="flex items-center justify-between">
              <Label
                htmlFor="varianceReport"
                className="text-xs font-semibold flex items-center gap-1.5"
              >
                <FileSpreadsheet className="h-3.5 w-3.5 text-primary" />
                Variance Report (Excel file)
              </Label>
              {getVarianceReportViewUrl() && (
                <a
                  href={getVarianceReportViewUrl()!}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-xs text-primary hover:underline inline-flex items-center gap-1"
                >
                  <FileCheck className="h-3 w-3 text-emerald-600" />
                  View Current
                </a>
              )}
            </div>
            <Input
              id="varianceReport"
              type="file"
              accept=".xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel"
              onChange={(e) => {
                if (e.target.files && e.target.files[0]) {
                  const file = e.target.files[0];
                  if (file.size > MAX_FILE_UPLOAD_SIZE_BYTES) {
                    const sizeMb = (file.size / (1024 * 1024)).toFixed(1);
                    toast.warning(
                      `File "${file.name}" exceeds the 5 MB limit (${sizeMb} MB). Please upload a file under 5 MB.`,
                    );
                    setError(
                      `Variance report file exceeds the 5 MB limit. Please select a file smaller than 5 MB.`,
                    );
                    e.target.value = "";
                    setVarianceReportFile(null);
                    persistDraft(null, signOffFile, notes);
                    return;
                  }
                  setError(null);
                  setVarianceReportFile(file);
                  persistDraft(file, signOffFile, notes);
                } else {
                  setVarianceReportFile(null);
                  persistDraft(null, signOffFile, notes);
                }
              }}
              className="cursor-pointer text-xs"
            />
            {varianceReportFile && (
              <div className="flex items-center justify-between text-xs bg-muted/40 p-2 rounded border gap-2">
                <span className="text-muted-foreground truncate">
                  Selected:{" "}
                  <strong className="text-foreground">
                    {varianceReportFile.name}
                  </strong>{" "}
                  ({(varianceReportFile.size / 1024).toFixed(1)} KB)
                </span>
                <div className="flex items-center gap-1.5 shrink-0">
                  <Button
                    type="button"
                    size="sm"
                    disabled={uploadingVariance}
                    onClick={handleSaveVarianceIndividually}
                    className="h-6 px-2 text-xs cursor-pointer gap-1 bg-emerald-600 hover:bg-emerald-700 text-white"
                  >
                    {uploadingVariance ? (
                      <Loader2 className="h-3 w-3 animate-spin" />
                    ) : (
                      <Upload className="h-3 w-3" />
                    )}
                    Save Document
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      setVarianceReportFile(null);
                      persistDraft(null, signOffFile, notes);
                      const el = document.getElementById(
                        "varianceReport",
                      ) as HTMLInputElement;
                      if (el) el.value = "";
                    }}
                    className="h-6 px-1.5 text-xs text-rose-600 hover:text-rose-700 hover:bg-rose-50 cursor-pointer gap-1"
                  >
                    <X className="h-3 w-3" />
                  </Button>
                </div>
              </div>
            )}
          </div>

          <div className="space-y-1.5">
            <div className="flex items-center justify-between">
              <Label
                htmlFor="signOffCopy"
                className="text-xs font-semibold flex items-center gap-1.5"
              >
                <Upload className="h-3.5 w-3.5 text-primary" />
                Store Manager Sign-off Copy (PDF or Image)
              </Label>
              {getSignOffViewUrl() && (
                <a
                  href={getSignOffViewUrl()!}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-xs text-primary hover:underline inline-flex items-center gap-1"
                >
                  <FileCheck className="h-3 w-3 text-emerald-600" />
                  View Current
                </a>
              )}
            </div>
            <Input
              id="signOffCopy"
              type="file"
              accept=".pdf,application/pdf"
              onChange={(e) => {
                if (e.target.files && e.target.files[0]) {
                  const file = e.target.files[0];
                  if (!isPdfFile(file)) {
                    toast.warning(
                      "Only PDF documents are allowed for the store sign-off copy.",
                    );
                    setError(
                      "Only PDF documents are allowed for the store sign-off copy. Please select a .pdf file.",
                    );
                    e.target.value = "";
                    setSignOffFile(null);
                    persistDraft(varianceReportFile, null, notes);
                    return;
                  }
                  setError(null);
                  setSignOffFile(file);
                  persistDraft(varianceReportFile, file, notes);
                } else {
                  setSignOffFile(null);
                  persistDraft(varianceReportFile, null, notes);
                }
              }}
              className="cursor-pointer text-xs"
            />
            {signOffFile && (
              <div className="flex items-center justify-between text-xs bg-muted/40 p-2 rounded border gap-2">
                <span className="text-muted-foreground truncate">
                  Selected:{" "}
                  <strong className="text-foreground">
                    {signOffFile.name}
                  </strong>{" "}
                  ({(signOffFile.size / 1024).toFixed(1)} KB)
                </span>
                <div className="flex items-center gap-1.5 shrink-0">
                  <Button
                    type="button"
                    size="sm"
                    disabled={uploadingSignOff}
                    onClick={handleSaveSignOffIndividually}
                    className="h-6 px-2 text-xs cursor-pointer gap-1 bg-emerald-600 hover:bg-emerald-700 text-white"
                  >
                    {uploadingSignOff ? (
                      <Loader2 className="h-3 w-3 animate-spin" />
                    ) : (
                      <Upload className="h-3 w-3" />
                    )}
                    Save Document
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      setSignOffFile(null);
                      persistDraft(varianceReportFile, null, notes);
                      const el = document.getElementById(
                        "signOffCopy",
                      ) as HTMLInputElement;
                      if (el) el.value = "";
                    }}
                    className="h-6 px-1.5 text-xs text-rose-600 hover:text-rose-700 hover:bg-rose-50 cursor-pointer gap-1"
                  >
                    <X className="h-3 w-3" />
                  </Button>
                </div>
              </div>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="notes" className="text-xs font-semibold">
              Your remarks (if any)
            </Label>
            <Textarea
              id="notes"
              rows={3}
              value={notes}
              onChange={(e) => {
                setNotes(e.target.value);
                persistDraft(varianceReportFile, signOffFile, e.target.value);
              }}
            />
          </div>

          {!canSubmit && !isManager && (
            <p className="text-xs text-rose-600">
              * Please ensure check-in selfie, check-out selfie, QC media, store
              sign-off copy, variance report
              {isPerPieceOrSlabPerPiece
                ? ", and physical stock quantity & value"
                : ""}{" "}
              are all provided before submitting.
            </p>
          )}

          <DialogFooter className="pt-2">
            <Button
              type="button"
              variant="outline"
              onClick={onClose}
              disabled={submitting}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              disabled={submitting || !canSubmit}
              className={
                isRejected ? "bg-rose-600 hover:bg-rose-700 text-white" : ""
              }
            >
              {submitting ? (
                <>
                  <Loader2 className="h-4 w-4 mr-1.5 animate-spin" />
                  {isRejected
                    ? "Resubmitting report..."
                    : "Submitting report..."}
                </>
              ) : isRejected ? (
                "Resubmit audit report"
              ) : (
                "Submit report"
              )}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
};
