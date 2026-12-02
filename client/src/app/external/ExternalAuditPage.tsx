import React, { useState, useRef } from "react";
import { useParams, Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { toast } from "sonner";
import { format } from "date-fns";
import {
  Camera,
  Upload,
  CheckCircle2,
  AlertCircle,
  XCircle,
  Clock,
  MapPin,
  Calendar,
  Store as StoreIcon,
  FileSpreadsheet,
  FileText,
  Video,
  ChevronRight,
  ShieldAlert,
  ExternalLink,
  FileCheck,
  Download,
  Package,
  Save,
} from "lucide-react";
import { apiUrl } from "../dataProvider";
import { isPdfFile } from "@/lib/imageCompression";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Textarea } from "@/components/ui/textarea";

interface StoreData {
  id: number;
  code: string;
  name: string;
  address?: string;
  cityName?: string;
  state?: string;
  brandName?: string;
  clientName?: string;
  commercialType?: string;
  commercialSlabs?: string;
}

interface HotelData {
  id: number;
  code?: string;
  oyoName?: string;
  name?: string;
  operator?: string;
  roomCnt?: number;
  phone?: string;
  address?: string;
  cluster?: string;
  hub?: string;
  landmark?: string;
  pin?: string;
  mapLink?: string;
  cityName?: string;
  state?: string;
  brandName?: string;
  clientName?: string;
}

interface SelfieData {
  id: number;
  type: string;
  selfieUrl: string;
  createdAt: string;
  uploaderName?: string;
}

interface QcMediaData {
  id: number;
  mediaType: string;
  displayUrl: string;
  originalFilename?: string;
  fileSizeBytes?: number;
  durationSeconds?: number;
  createdAt: string;
}

interface CompletedData {
  status: string;
  notes?: string;
  submittedAt?: string;
  signOffCopyUrl?: string;
  varianceReportUrl?: string;
  rejectionReason?: string;
  rejectedAt?: string;
}

interface ExternalAuditResponse {
  id: number;
  token: string;
  status: string;
  isCompleted?: boolean;
  isReadOnly?: boolean;
  scheduledDate?: string;
  timeFrom?: string;
  timeTo?: string;
  stockQty?: number;
  stockValue?: number;
  physicalStockQty?: number;
  physicalStockValue?: number;
  store?: StoreData;
  hotel?: HotelData;
  selfies: SelfieData[];
  checkInCount: number;
  checkOutCount: number;
  qcMedia: QcMediaData[];
  qcMediaCount: number;
  completed?: CompletedData | null;
}

export const ExternalAuditPage: React.FC = () => {
  const { token } = useParams<{ token: string }>();

  const [submittingReport, setSubmittingReport] = useState(false);
  const [signOffFile, setSignOffFile] = useState<File | null>(null);
  const [varianceFile, setVarianceFile] = useState<File | null>(null);
  const [notes, setNotes] = useState<string>("");
  const [physicalStockQty, setPhysicalStockQty] = useState<string>("");
  const [physicalStockValue, setPhysicalStockValue] = useState<string>("");
  const [savingPhysicalStock, setSavingPhysicalStock] = useState(false);

  const signOffInputRef = useRef<HTMLInputElement>(null);
  const varianceInputRef = useRef<HTMLInputElement>(null);

  const {
    data: audit,
    isLoading,
    isError,
    refetch,
  } = useQuery<ExternalAuditResponse>({
    queryKey: ["externalAudit", token],
    queryFn: async () => {
      const res = await fetch(`${apiUrl}/public/audits/${token}`);
      if (!res.ok) {
        throw new Error("Invalid or expired audit access link");
      }
      return res.json();
    },
    enabled: !!token,
  });

  React.useEffect(() => {
    if (audit?.physicalStockQty != null) {
      setPhysicalStockQty(String(audit.physicalStockQty));
    }
    if (audit?.physicalStockValue != null) {
      setPhysicalStockValue(String(audit.physicalStockValue));
    }
  }, [audit?.physicalStockQty, audit?.physicalStockValue]);

  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-4">
        <div className="flex flex-col items-center gap-3 text-slate-500">
          <div className="h-8 w-8 animate-spin rounded-full border-4 border-primary border-t-transparent" />
          <p className="text-sm font-medium">Loading audit portal...</p>
        </div>
      </div>
    );
  }

  if (isError || !audit) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-4">
        <Card className="max-w-md w-full shadow-md text-center p-6">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-rose-100 text-rose-600 mb-4">
            <ShieldAlert className="h-7 w-7" />
          </div>
          <CardTitle className="text-xl font-bold text-slate-800">
            Access Link Invalid or Expired
          </CardTitle>
          <CardDescription className="mt-2 text-sm text-slate-600">
            This external link is either invalid, expired, or has been reset by
            the Project Manager. Please contact your Project Manager to receive
            a new link.
          </CardDescription>
        </Card>
      </div>
    );
  }

  const checkInSelfies = audit.selfies.filter((s) => s.type === "checkin");
  const checkOutSelfies = audit.selfies.filter((s) => s.type === "checkout");

  const hasCheckIn = checkInSelfies.length > 0;
  const hasCheckOut = checkOutSelfies.length > 0;
  const hasQc = audit.qcMediaCount > 0;
  const hasSignOff = Boolean(signOffFile || audit.completed?.signOffCopyUrl);
  const hasVariance = Boolean(
    varianceFile || audit.completed?.varianceReportUrl,
  );

  const isRejected = audit.completed?.status === "REJECTED";
  const isInReview = audit.completed?.status === "IN_REVIEW";
  const isApproved =
    audit.completed?.status === "APPROVED" ||
    audit.status === "completed" ||
    Boolean(audit.isCompleted);
  const isReadOnly = Boolean(
    audit.isReadOnly || isApproved || (isInReview && !isRejected),
  );

  const commType = audit?.store?.commercialType?.toLowerCase() || "";
  let isPerPieceOrSlab = commType === "per-piece" || commType === "perpiece";
  if (commType === "slab" && audit?.store?.commercialSlabs) {
    isPerPieceOrSlab = audit.store.commercialSlabs.includes('"per-piece"');
  }

  const handleSavePhysicalStock = async () => {
    if (!token) return;
    try {
      setSavingPhysicalStock(true);
      const res = await fetch(
        `${apiUrl}/public/audits/${token}/physical-stock`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            physicalStockQty: physicalStockQty
              ? Number(physicalStockQty)
              : null,
            physicalStockValue: physicalStockValue
              ? Number(physicalStockValue)
              : null,
          }),
        },
      );
      if (!res.ok) throw new Error("Failed to save physical stock data");
      toast.success("Physical stock count and value saved successfully.");
      refetch();
    } catch (err) {
      toast.error(
        err instanceof Error ? err.message : "Failed to save physical stock.",
      );
    } finally {
      setSavingPhysicalStock(false);
    }
  };

  const handleSubmitReport = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) return;

    if (!hasCheckIn) {
      toast.error(
        "Please upload at least one Check-in selfie before submitting field activity.",
      );
      return;
    }
    if (!hasCheckOut) {
      toast.error(
        "Please upload at least one Check-out selfie before submitting field activity.",
      );
      return;
    }
    if (!hasQc) {
      toast.error(
        "Please upload at least one QC photo or video before submitting field activity.",
      );
      return;
    }
    if (!hasSignOff) {
      toast.error(
        "Please upload the signed store sign-off copy before submitting.",
      );
      return;
    }
    if (!hasVariance) {
      toast.error("Please upload the variance report before submitting.");
      return;
    }
    if (isPerPieceOrSlab) {
      if (!physicalStockQty || physicalStockQty.trim() === "") {
        toast.error(
          "Physical stock quantity is mandatory for per-piece / slab audits.",
        );
        return;
      }
      if (!physicalStockValue || physicalStockValue.trim() === "") {
        toast.error(
          "Physical stock value is mandatory for per-piece / slab audits.",
        );
        return;
      }
    }

    try {
      setSubmittingReport(true);
      const formData = new FormData();
      if (signOffFile) {
        if (!isPdfFile(signOffFile)) {
          toast.error(
            "Only PDF documents are allowed for the store sign-off copy.",
          );
          setSubmittingReport(false);
          return;
        }
        formData.append("signOffCopy", signOffFile);
      }
      if (varianceFile) {
        if (varianceFile.size > 5 * 1024 * 1024) {
          toast.error("Variance report must not exceed 5 MB.");
          setSubmittingReport(false);
          return;
        }
        formData.append("varianceReport", varianceFile);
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

      const res = await fetch(`${apiUrl}/public/audits/${token}/complete`, {
        method: "POST",
        body: formData,
      });

      if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(
          err.message || "Failed to submit field activity details",
        );
      }

      toast.success(
        "Field activity details submitted to Project Manager for approval!",
      );
      refetch();
    } catch (err: unknown) {
      toast.error(
        err instanceof Error
          ? err.message
          : "Failed to submit field activity details",
      );
    } finally {
      setSubmittingReport(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 pb-12">
      {/* Top Header */}
      <header className="bg-white border-b sticky top-0 z-30 px-4 py-3 shadow-xs">
        <div className="max-w-4xl mx-auto flex items-center justify-between">
          <div className="flex items-center gap-2">
            <span className="font-bold text-lg tracking-tight text-blue-600">
              AuditOps
            </span>
            <span className="text-xs bg-slate-100 text-slate-700 px-2 py-0.5 rounded-full font-medium">
              External Auditor Portal
            </span>
          </div>
          <div>
            {isApproved && (
              <Badge className="bg-emerald-600 text-white gap-1 text-xs">
                <CheckCircle2 className="size-3.5" /> Approved
              </Badge>
            )}
            {isInReview && (
              <Badge className="bg-amber-600 text-white gap-1 text-xs">
                <Clock className="size-3.5" /> In Review
              </Badge>
            )}
            {isRejected && (
              <Badge className="bg-rose-600 text-white gap-1 text-xs">
                <XCircle className="size-3.5" /> Changes Requested
              </Badge>
            )}
            {!isApproved && !isInReview && !isRejected && (
              <Badge variant="outline" className="text-xs gap-1">
                <Clock className="size-3.5" /> In Progress
              </Badge>
            )}
          </div>
        </div>
      </header>

      <main className="max-w-4xl mx-auto p-4 sm:p-6 space-y-6">
        {/* Approved / Completed Status Banner */}
        {isApproved && (
          <Card className="border-emerald-300 bg-emerald-50/70 shadow-xs">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start gap-3">
                <div className="p-2 rounded-full bg-emerald-100 text-emerald-700 shrink-0">
                  <CheckCircle2 className="size-5" />
                </div>
                <div className="space-y-1">
                  <h4 className="font-semibold text-emerald-900 text-sm">
                    Audit Completed & Approved
                  </h4>
                  <p className="text-xs text-emerald-800">
                    This audit has been marked completed and approved by the
                    Project Manager. All activity selfies, QC media, and
                    documents are preserved in read-only mode.
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>
        )}

        {/* Rejection Notice Banner */}
        {isRejected && (
          <Card className="border-rose-300 bg-rose-50/70 shadow-xs">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start gap-3">
                <div className="p-2 rounded-full bg-rose-100 text-rose-600 shrink-0">
                  <AlertCircle className="size-5" />
                </div>
                <div className="space-y-1.5 flex-1">
                  <h4 className="font-semibold text-rose-900 text-sm">
                    Action Required: Submission Rejected by Project Manager
                  </h4>
                  <div className="text-xs text-rose-800 bg-white/80 p-3 rounded-md border border-rose-200 mt-1 whitespace-pre-wrap">
                    <span className="font-medium text-rose-900">PM Note: </span>
                    {audit.completed?.rejectionReason ||
                      "Please fix the submitted documents and re-upload."}
                  </div>
                  <p className="text-xs text-rose-700 mt-1">
                    Please review the feedback above, update the selfies, QC
                    media, or report files, and resubmit below.
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>
        )}

        {/* In-Review Status Banner */}
        {isInReview && (
          <Card className="border-amber-200 bg-amber-50/70 shadow-xs">
            <CardContent className="p-4 sm:p-5">
              <div className="flex items-start gap-3">
                <div className="p-2 rounded-full bg-amber-100 text-amber-700 shrink-0">
                  <Clock className="size-5" />
                </div>
                <div className="space-y-1">
                  <h4 className="font-semibold text-amber-900 text-sm">
                    Audit Report Under Review
                  </h4>
                  <p className="text-xs text-amber-800">
                    Your report and files have been submitted and are currently
                    being reviewed by the Project Manager. If any changes are
                    required, you will see instructions here.
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>
        )}

        {/* Store & Schedule Information Card */}
        <Card className="shadow-xs border-slate-200">
          <CardHeader className="pb-3">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
              <div>
                <CardTitle className="text-lg flex items-center gap-2 text-slate-800">
                  <StoreIcon className="size-5 text-blue-600" />
                  <span>
                    {audit.hotel?.oyoName || audit.hotel?.name || audit.store?.name || "Store"}
                  </span>
                  <span className="text-xs font-normal text-slate-500">
                    ({audit.hotel?.code || audit.store?.code})
                  </span>
                </CardTitle>
                <CardDescription className="text-xs mt-1">
                  {audit.hotel?.clientName || audit.store?.clientName} &bull;{" "}
                  {audit.hotel?.brandName || audit.store?.brandName} &bull;{" "}
                  {audit.hotel?.cityName || audit.store?.cityName}
                </CardDescription>
              </div>
              <div className="flex items-center gap-2 text-xs text-slate-600 bg-slate-100 px-3 py-1.5 rounded-md">
                <Calendar className="size-4 text-slate-500" />
                <span>
                  {audit.scheduledDate
                    ? format(new Date(audit.scheduledDate), "EEE, dd MMM yyyy")
                    : "Scheduled"}
                </span>
                {audit.timeFrom && (
                  <span>
                    &bull; {audit.timeFrom.substring(0, 5)} -{" "}
                    {audit.timeTo ? audit.timeTo.substring(0, 5) : "Close"}
                  </span>
                )}
              </div>
            </div>
          </CardHeader>
          <CardContent className="pt-0 text-xs text-slate-600 space-y-1">
            {(audit.hotel?.address || audit.store?.address) && (
              <div className="flex items-start gap-1.5">
                <MapPin className="size-3.5 text-slate-400 mt-0.5 shrink-0" />
                <span>
                  {audit.hotel?.address || audit.store?.address}
                  {audit.hotel?.landmark ? `, ${audit.hotel.landmark}` : ""}
                  {audit.hotel?.pin ? ` - ${audit.hotel.pin}` : ""}
                </span>
                {audit.hotel?.mapLink && (
                  <a
                    href={audit.hotel.mapLink}
                    target="_blank"
                    rel="noreferrer"
                    className="text-blue-600 hover:underline flex items-center gap-0.5 font-medium ml-1"
                  >
                    Map <ExternalLink className="size-3" />
                  </a>
                )}
              </div>
            )}
          </CardContent>
        </Card>

        {/* Audit Activity Pages / Links (Identical pages used by PM, IA, and EA) */}
        <div className="space-y-3">
          <h3 className="text-xs font-semibold text-slate-700 uppercase tracking-wider px-1">
            Audit Activity Items
          </h3>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            {/* Check-in Selfies Card */}
            <Card className="shadow-xs hover:border-slate-300 transition-colors">
              <CardContent className="p-4 flex flex-col justify-between h-full space-y-4">
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between">
                    <div className="p-2 rounded-lg bg-emerald-50 text-emerald-700">
                      <Camera className="size-5" />
                    </div>
                    {hasCheckIn ? (
                      <Badge className="bg-emerald-100 text-emerald-800 hover:bg-emerald-100 border-emerald-200 text-[11px] gap-1">
                        <CheckCircle2 className="size-3" />{" "}
                        {checkInSelfies.length} Uploaded
                      </Badge>
                    ) : (
                      <Badge
                        variant="outline"
                        className="text-[11px] text-slate-500"
                      >
                        Required (0)
                      </Badge>
                    )}
                  </div>
                  <h4 className="font-semibold text-sm text-slate-900 pt-1">
                    Check-in Selfies
                  </h4>
                  <p className="text-xs text-slate-500">
                    Photos taken upon reaching the store premises (Max 5).
                  </p>
                </div>
                <Button
                  variant="outline"
                  size="sm"
                  asChild
                  className="w-full justify-between text-xs font-medium cursor-pointer"
                >
                  <Link to={`/external/audit/${token}/selfies?type=checkin`}>
                    <span>
                      {isReadOnly
                        ? "View Check-in Selfies"
                        : "Open Check-in Selfies"}
                    </span>
                    <ChevronRight className="size-3.5 opacity-60" />
                  </Link>
                </Button>
              </CardContent>
            </Card>

            {/* Check-out Selfies Card */}
            <Card className="shadow-xs hover:border-slate-300 transition-colors">
              <CardContent className="p-4 flex flex-col justify-between h-full space-y-4">
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between">
                    <div className="p-2 rounded-lg bg-purple-50 text-purple-700">
                      <Camera className="size-5" />
                    </div>
                    {hasCheckOut ? (
                      <Badge className="bg-purple-100 text-purple-800 hover:bg-purple-100 border-purple-200 text-[11px] gap-1">
                        <CheckCircle2 className="size-3" />{" "}
                        {checkOutSelfies.length} Uploaded
                      </Badge>
                    ) : (
                      <Badge
                        variant="outline"
                        className="text-[11px] text-slate-500"
                      >
                        Required (0)
                      </Badge>
                    )}
                  </div>
                  <h4 className="font-semibold text-sm text-slate-900 pt-1">
                    Check-out Selfies
                  </h4>
                  <p className="text-xs text-slate-500">
                    Photos taken before leaving the store premises (Max 5).
                  </p>
                </div>
                <Button
                  variant="outline"
                  size="sm"
                  asChild
                  className="w-full justify-between text-xs font-medium cursor-pointer"
                >
                  <Link to={`/external/audit/${token}/selfies?type=checkout`}>
                    <span>
                      {isReadOnly
                        ? "View Check-out Selfies"
                        : "Open Check-out Selfies"}
                    </span>
                    <ChevronRight className="size-3.5 opacity-60" />
                  </Link>
                </Button>
              </CardContent>
            </Card>

            {/* QC Media Card */}
            <Card className="shadow-xs hover:border-slate-300 transition-colors">
              <CardContent className="p-4 flex flex-col justify-between h-full space-y-4">
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between">
                    <div className="p-2 rounded-lg bg-blue-50 text-blue-700">
                      <Video className="size-5" />
                    </div>
                    {hasQc ? (
                      <Badge className="bg-blue-100 text-blue-800 hover:bg-blue-100 border-blue-200 text-[11px] gap-1">
                        <CheckCircle2 className="size-3" /> {audit.qcMediaCount}{" "}
                        Files
                      </Badge>
                    ) : (
                      <Badge
                        variant="outline"
                        className="text-[11px] text-slate-500"
                      >
                        Required (0)
                      </Badge>
                    )}
                  </div>
                  <h4 className="font-semibold text-sm text-slate-900 pt-1">
                    QC Photos & Video
                  </h4>
                  <p className="text-xs text-slate-500">
                    Store aisles, racks photos (up to 20) and 30s walkthrough
                    video.
                  </p>
                </div>
                <Button
                  variant="outline"
                  size="sm"
                  asChild
                  className="w-full justify-between text-xs font-medium cursor-pointer"
                >
                  <Link to={`/external/audit/${token}/qc-media`}>
                    <span>
                      {isReadOnly ? "View QC Media Page" : "Open QC Media Page"}
                    </span>
                    <ChevronRight className="size-3.5 opacity-60" />
                  </Link>
                </Button>
              </CardContent>
            </Card>
          </div>
        </div>

        {/* Document Submission & Complete Audit Card */}
        <Card className="shadow-xs border-slate-200">
          <CardHeader className="pb-3">
            <CardTitle className="text-base flex items-center gap-2">
              <FileCheck className="size-5 text-emerald-600" />
              <span>
                {isReadOnly
                  ? "Submitted Field Activity & Documents"
                  : "Submit Field Activity Details for Approval"}
              </span>
            </CardTitle>
            <CardDescription className="text-xs">
              {isReadOnly
                ? "Physical sign-off copy, variance report, and field activity details submitted for this audit."
                : "Upload the signed store sign-off copy, variance report, and submit your field activity to the Project Manager for approval."}
            </CardDescription>
          </CardHeader>
          <CardContent>
            {isReadOnly ? (
              <div className="space-y-4">
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  {/* Sign-off copy display */}
                  <div className="border rounded-lg p-3.5 bg-slate-50/60 flex flex-col justify-between space-y-3">
                    <div className="flex items-start gap-2.5">
                      <div className="p-2 rounded-md bg-blue-100 text-blue-700 shrink-0">
                        <FileText className="size-4" />
                      </div>
                      <div className="min-w-0 flex-1">
                        <p className="text-xs font-semibold text-slate-800">
                          Store Sign-off Copy
                        </p>
                        <p className="text-[11px] text-slate-500">
                          {audit.completed?.signOffCopyUrl
                            ? "Signed document on record"
                            : "No document uploaded"}
                        </p>
                      </div>
                    </div>
                    {audit.completed?.signOffCopyUrl ? (
                      <Button
                        variant="outline"
                        size="sm"
                        asChild
                        className="w-full text-xs h-8 gap-1.5 cursor-pointer"
                      >
                        <a
                          href={`${apiUrl}/public/audits/${token}/sign-off-copy`}
                          target="_blank"
                          rel="noreferrer"
                          download
                        >
                          <Download className="size-3.5" /> Download Sign-off
                          Copy
                        </a>
                      </Button>
                    ) : (
                      <Badge
                        variant="outline"
                        className="text-[10px] w-fit text-slate-400"
                      >
                        Not Provided
                      </Badge>
                    )}
                  </div>

                  {/* Variance Report display */}
                  <div className="border rounded-lg p-3.5 bg-slate-50/60 flex flex-col justify-between space-y-3">
                    <div className="flex items-start gap-2.5">
                      <div className="p-2 rounded-md bg-emerald-100 text-emerald-700 shrink-0">
                        <FileSpreadsheet className="size-4" />
                      </div>
                      <div className="min-w-0 flex-1">
                        <p className="text-xs font-semibold text-slate-800">
                          Variance Report
                        </p>
                        <p className="text-[11px] text-slate-500">
                          {audit.completed?.varianceReportUrl
                            ? "Excel sheet on record"
                            : "No variance report uploaded"}
                        </p>
                      </div>
                    </div>
                    {audit.completed?.varianceReportUrl ? (
                      <Button
                        variant="outline"
                        size="sm"
                        asChild
                        className="w-full text-xs h-8 gap-1.5 cursor-pointer"
                      >
                        <a
                          href={`${apiUrl}/public/audits/${token}/variance-report`}
                          target="_blank"
                          rel="noreferrer"
                          download
                        >
                          <Download className="size-3.5" /> Download Variance
                          Report
                        </a>
                      </Button>
                    ) : (
                      <Badge
                        variant="outline"
                        className="text-[10px] w-fit text-slate-400"
                      >
                        Optional / Not Uploaded
                      </Badge>
                    )}
                  </div>
                </div>

                {/* Submitted Notes */}
                {audit.completed?.notes && (
                  <div className="p-3 bg-slate-50 border rounded-lg space-y-1">
                    <span className="text-[11px] font-semibold text-slate-700 uppercase tracking-wider">
                      Auditor Notes / Remarks:
                    </span>
                    <p className="text-xs text-slate-800 whitespace-pre-wrap">
                      {audit.completed.notes}
                    </p>
                  </div>
                )}

                <div className="pt-2 flex items-center justify-between text-xs text-slate-500 border-t">
                  <span className="flex items-center gap-1.5 text-emerald-700 font-medium">
                    <CheckCircle2 className="size-4 text-emerald-600" />
                    This audit is marked{" "}
                    {isApproved ? "completed" : "in review"} and is read-only.
                  </span>
                  {audit.completed?.submittedAt && (
                    <span>
                      Submitted{" "}
                      {format(
                        new Date(audit.completed.submittedAt),
                        "dd MMM yyyy, hh:mm a",
                      )}
                    </span>
                  )}
                </div>
              </div>
            ) : (
              <form onSubmit={handleSubmitReport} className="space-y-5">
                {/* Sign-off copy file upload */}
                <div className="space-y-2">
                  <label className="text-xs font-semibold text-slate-700 flex items-center justify-between">
                    <span className="flex items-center gap-1.5">
                      <FileText className="size-3.5 text-blue-600" />
                      Store Sign-off Copy (Required)
                    </span>
                    {audit.completed?.signOffCopyUrl && (
                      <span className="text-emerald-600 font-normal flex items-center gap-1">
                        <CheckCircle2 className="size-3" /> Existing file
                        uploaded
                      </span>
                    )}
                  </label>
                  <input
                    ref={signOffInputRef}
                    type="file"
                    accept=".pdf,application/pdf"
                    className="hidden"
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      if (f && !isPdfFile(f)) {
                        toast.error(
                          "Only PDF documents are allowed for the store sign-off copy. Please select a .pdf file.",
                        );
                        e.target.value = "";
                        setSignOffFile(null);
                        return;
                      }
                      setSignOffFile(f || null);
                    }}
                  />
                  <div
                    onClick={() => signOffInputRef.current?.click()}
                    className={`border-2 border-dashed rounded-lg p-4 text-center cursor-pointer transition-colors ${
                      signOffFile
                        ? "border-emerald-300 bg-emerald-50/50"
                        : "border-slate-300 hover:border-slate-400 bg-slate-50/30"
                    }`}
                  >
                    {signOffFile ? (
                      <div className="flex items-center justify-center gap-2 text-emerald-800 text-sm font-medium">
                        <CheckCircle2 className="size-4 text-emerald-600" />
                        <span>
                          {signOffFile.name} (
                          {(signOffFile.size / 1024).toFixed(0)} KB)
                        </span>
                      </div>
                    ) : (
                      <div className="space-y-1">
                        <Upload className="size-5 text-slate-400 mx-auto" />
                        <p className="text-xs font-medium text-slate-700">
                          Click to upload signed store document (PDF / Photo) -
                          Required
                        </p>
                      </div>
                    )}
                  </div>
                </div>

                {/* Variance Report Excel upload */}
                <div className="space-y-2">
                  <label className="text-xs font-semibold text-slate-700 flex items-center justify-between">
                    <span className="flex items-center gap-1.5">
                      <FileSpreadsheet className="size-3.5 text-emerald-600" />
                      Variance Report (Excel .xlsx / .xls)
                    </span>
                    {audit.completed?.varianceReportUrl && (
                      <span className="text-emerald-600 font-normal flex items-center gap-1">
                        <CheckCircle2 className="size-3" /> Existing file
                        uploaded
                      </span>
                    )}
                  </label>
                  <input
                    ref={varianceInputRef}
                    type="file"
                    accept=".xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel"
                    className="hidden"
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      if (f && f.size > 5 * 1024 * 1024) {
                        toast.error(
                          `Variance report "${f.name}" exceeds the 5 MB limit. Please upload a file under 5 MB.`,
                        );
                        e.target.value = "";
                        setVarianceFile(null);
                        return;
                      }
                      setVarianceFile(f || null);
                    }}
                  />
                  <div
                    onClick={() => varianceInputRef.current?.click()}
                    className={`border-2 border-dashed rounded-lg p-4 text-center cursor-pointer transition-colors ${
                      varianceFile
                        ? "border-emerald-300 bg-emerald-50/50"
                        : "border-slate-300 hover:border-slate-400 bg-slate-50/30"
                    }`}
                  >
                    {varianceFile ? (
                      <div className="flex items-center justify-center gap-2 text-emerald-800 text-sm font-medium">
                        <CheckCircle2 className="size-4 text-emerald-600" />
                        <span>
                          {varianceFile.name} (
                          {(varianceFile.size / 1024).toFixed(0)} KB)
                        </span>
                      </div>
                    ) : (
                      <div className="space-y-1">
                        <Upload className="size-5 text-slate-400 mx-auto" />
                        <p className="text-xs font-medium text-slate-700">
                          Click to upload Excel variance report (Required)
                        </p>
                      </div>
                    )}
                  </div>
                </div>

                {/* Physical Stock Count & Value */}
                <div className="p-4 bg-slate-50 border rounded-lg space-y-3">
                  <div className="flex items-center justify-between">
                    <div>
                      <span className="text-xs font-semibold text-slate-800 flex items-center gap-1.5">
                        <Package className="size-4 text-blue-600" />
                        Physical Stock Count & Value
                        {isPerPieceOrSlab && (
                          <Badge
                            variant="destructive"
                            className="text-[10px] h-4 px-1.5"
                          >
                            Required
                          </Badge>
                        )}
                      </span>
                      <p className="text-[11px] text-slate-500 mt-0.5">
                        {isPerPieceOrSlab
                          ? "Mandatory for per-piece / slab audits. Enter the physically counted quantity and total value."
                          : "Enter the physically verified stock count and total value."}
                      </p>
                    </div>
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      onClick={handleSavePhysicalStock}
                      disabled={
                        savingPhysicalStock ||
                        (!physicalStockQty && !physicalStockValue)
                      }
                      className="h-7 text-xs px-2 gap-1 border-slate-300"
                    >
                      <Save className="size-3" />
                      {savingPhysicalStock ? "Saving..." : "Save Count"}
                    </Button>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="text-[11px] font-semibold text-slate-700">
                        Physical Stock Qty (pcs){" "}
                        {isPerPieceOrSlab && (
                          <span className="text-rose-500">*</span>
                        )}
                      </label>
                      <input
                        type="number"
                        min="0"
                        placeholder="e.g. 1500"
                        value={physicalStockQty}
                        onChange={(e) => setPhysicalStockQty(e.target.value)}
                        className="flex h-8 w-full rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs shadow-xs focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-blue-600"
                        required={isPerPieceOrSlab}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-[11px] font-semibold text-slate-700">
                        Physical Stock Value (₹){" "}
                        {isPerPieceOrSlab && (
                          <span className="text-rose-500">*</span>
                        )}
                      </label>
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        placeholder="e.g. 750000"
                        value={physicalStockValue}
                        onChange={(e) => setPhysicalStockValue(e.target.value)}
                        className="flex h-8 w-full rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs shadow-xs focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-blue-600"
                        required={isPerPieceOrSlab}
                      />
                    </div>
                  </div>
                </div>

                {/* Notes */}
                <div className="space-y-2">
                  <label className="text-xs font-semibold text-slate-700">
                    Auditor Notes / Remarks
                  </label>
                  <Textarea
                    placeholder="Add any relevant observations regarding physical stock count, damages, or store conditions..."
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    rows={3}
                    className="text-xs resize-none"
                  />
                </div>

                {/* Submit Button */}
                <div className="pt-2">
                  <Button
                    type="submit"
                    disabled={
                      submittingReport ||
                      !hasCheckIn ||
                      !hasCheckOut ||
                      !hasQc ||
                      !hasSignOff ||
                      !hasVariance
                    }
                    className="w-full bg-blue-600 hover:bg-blue-700 text-white font-medium cursor-pointer h-10 gap-2"
                  >
                    {submittingReport ? (
                      "Submitting Field Activity..."
                    ) : isRejected ? (
                      <>
                        <CheckCircle2 className="size-4" />
                        Resubmit Field Activity for Approval
                      </>
                    ) : (
                      <>
                        <CheckCircle2 className="size-4" />
                        Submit Field Activity to PM for Approval
                      </>
                    )}
                  </Button>
                  {(!hasCheckIn ||
                    !hasCheckOut ||
                    !hasQc ||
                    !hasSignOff ||
                    !hasVariance) && (
                    <p className="text-xs text-rose-600 text-center mt-2">
                      * Please upload at least one check-in selfie, check-out
                      selfie, QC media, store sign-off copy, and variance report
                      using the links above before submitting.
                    </p>
                  )}
                </div>
              </form>
            )}
          </CardContent>
        </Card>
      </main>
    </div>
  );
};

export default ExternalAuditPage;
