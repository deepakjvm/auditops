import { useRef, useState } from "react";
import { useParams, useNavigate, useSearchParams } from "react-router";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Camera,
  CheckCircle2,
  ArrowLeft,
  Trash2,
  Upload,
  Loader2,
  Store as StoreIcon,
  Calendar,
  Clock,
  Eye,
  User,
  ExternalLink,
  Download,
  AlertCircle,
  RotateCcw,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
  DialogFooter,
} from "@/components/ui/dialog";
import { format } from "date-fns";
import { toast } from "sonner";
import { usePermissions } from "ra-core";
import { apiUrl, httpClient } from "../../dataProvider";
import {
  compressImageIfNeeded,
  MAX_FILE_UPLOAD_SIZE_BYTES,
  MAX_FILE_UPLOAD_SIZE_MB,
} from "@/lib/imageCompression";
import { invalidateAuditorQueries } from "../auditorUtils";

interface SelfieItem {
  id: number;
  type: string;
  selfieUrl: string;
  uploaderName: string;
  uploaderEmail: string;
  uploaderType: string;
  uploaderId: number;
  createdAt: string;
  isOwner: boolean;
}

interface AuditSelfiesResponse {
  auditId: number;
  storeName: string;
  storeCode: string;
  cityName: string;
  brandName: string;
  clientName: string;
  scheduledDate: string;
  shift: string;
  checkInSelfies: SelfieItem[];
  checkOutSelfies: SelfieItem[];
  hasCheckIn: boolean;
  hasCheckOut: boolean;
  canComplete: boolean;
  checkInCount: number;
  checkOutCount: number;
  maxAllowedPerType: number;
  isCompleted?: boolean;
  isReadOnly?: boolean;
}

interface PendingUpload {
  file: File;
  previewUrl: string;
  type: "checkin" | "checkout";
}

export const AuditorSelfiePage = () => {
  const { id, token } = useParams<{ id?: string; token?: string }>();
  const isExternal = Boolean(token);
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const { permissions } = usePermissions();
  const isAuditor = permissions === "ROLE_AUDITOR";
  const isPM = permissions === "ROLE_PROJECT_MANAGER";
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";
  const hasUploadPermission = isExternal || isAuditor || isPM || isBusinessHead;

  const initialTab =
    searchParams.get("type") === "checkout" || searchParams.get("type") === "leaving"
      ? "checkout"
      : "checkin";

  const [activeTab, setActiveTab] = useState<string>(initialTab);
  const [uploading, setUploading] = useState<boolean>(false);
  const [compressing, setCompressing] = useState<boolean>(false);

  // Pre-upload preview state
  const [pendingUpload, setPendingUpload] = useState<PendingUpload | null>(null);

  // Full-size view modal state
  const [selectedSelfie, setSelectedSelfie] = useState<SelfieItem | null>(null);
  const [lightboxLoading, setLightboxLoading] = useState<boolean>(true);
  const [lightboxError, setLightboxError] = useState<boolean>(false);

  // Delete state
  const [selfieToDelete, setSelfieToDelete] = useState<SelfieItem | null>(null);
  const [deleting, setDeleting] = useState<boolean>(false);

  // Track images that failed initial URL so we fallback to streaming proxy
  const [imageFallbacks, setImageFallbacks] = useState<Record<number, string>>({});
  const [imageErrors, setImageErrors] = useState<Record<number, boolean>>({});

  const checkInInputRef = useRef<HTMLInputElement>(null);
  const checkOutInputRef = useRef<HTMLInputElement>(null);

  const { data, isLoading, isError, refetch } = useQuery<AuditSelfiesResponse>({
    queryKey: ["auditSelfies", token ? `token-${token}` : id],
    queryFn: async () => {
      if (token) {
        const res = await fetch(`${apiUrl}/public/audits/${token}`);
        if (!res.ok) throw new Error("Failed to load audit selfies");
        const json = await res.json();
        const checkInSelfies: SelfieItem[] = (json.selfies || [])
          .filter((s: any) => s.type === "checkin")
          .map((s: any) => ({
            id: s.id,
            type: "checkin",
            selfieUrl: s.selfieUrl,
            uploaderName: s.uploaderName || "External Auditor",
            uploaderEmail: "",
            uploaderType: s.uploaderType || "EXTERNAL",
            uploaderId: 0,
            createdAt: s.createdAt,
            isOwner: false,
          }));
        const checkOutSelfies: SelfieItem[] = (json.selfies || [])
          .filter((s: any) => s.type === "checkout")
          .map((s: any) => ({
            id: s.id,
            type: "checkout",
            selfieUrl: s.selfieUrl,
            uploaderName: s.uploaderName || "External Auditor",
            uploaderEmail: "",
            uploaderType: s.uploaderType || "EXTERNAL",
            uploaderId: 0,
            createdAt: s.createdAt,
            isOwner: false,
          }));
        const isAuditReadOnly = Boolean(
          json.isReadOnly ||
          json.isCompleted ||
          json.status === "completed" ||
          json.completed?.status === "APPROVED"
        );
        return {
          auditId: json.id,
          storeName: json.store?.name || "Store",
          storeCode: json.store?.code || "",
          cityName: json.store?.cityName || "",
          brandName: json.store?.brandName || "",
          clientName: json.store?.clientName || "",
          scheduledDate: json.scheduledDate,
          shift: "",
          isCompleted: json.isCompleted,
          isReadOnly: isAuditReadOnly,
          checkInSelfies,
          checkOutSelfies,
          hasCheckIn: checkInSelfies.length > 0,
          hasCheckOut: checkOutSelfies.length > 0,
          canComplete: checkInSelfies.length > 0 && checkOutSelfies.length > 0,
          checkInCount: checkInSelfies.length,
          checkOutCount: checkOutSelfies.length,
          maxAllowedPerType: 5,
        };
      }
      try {
        const { json } = await httpClient(`${apiUrl}/audits/${id}/selfies`);
        return json;
      } catch {
        const { json } = await httpClient(`${apiUrl}/auditor/audits/${id}/selfies`);
        return json;
      }
    },
    enabled: !!id || !!token,
  });

  const checkInCount = data?.checkInSelfies?.length || 0;
  const checkOutCount = data?.checkOutSelfies?.length || 0;
  const maxLimit = data?.maxAllowedPerType || 5;
  const isReadOnly = Boolean(isExternal && (data?.isReadOnly || data?.isCompleted));
  const canUpload = !isReadOnly && hasUploadPermission;

  const resolveDisplayUrl = (url: string, selfieId?: number): string => {
    if (selfieId && imageFallbacks[selfieId]) {
      return imageFallbacks[selfieId];
    }
    if (!url) return "";
    if (url.startsWith("http://") || url.startsWith("https://")) {
      return url;
    }
    const token = localStorage.getItem("token");
    const tokenQuery = token ? `?token=${encodeURIComponent(token)}` : "";
    if (url.startsWith("/api")) {
      const base = apiUrl.replace(/\/api$/, "");
      return `${base}${url}${tokenQuery}`;
    }
    if (selfieId && id) {
      return `${apiUrl}/auditor/audits/${id}/selfies/${selfieId}/file${tokenQuery}`;
    }
    return url;
  };

  const getStreamingProxyUrl = (selfieId: number): string => {
    const token = localStorage.getItem("token");
    const tokenQuery = token ? `?token=${encodeURIComponent(token)}` : "";
    return `${apiUrl}/auditor/audits/${id}/selfies/${selfieId}/file${tokenQuery}`;
  };

  const handleImageError = (selfie: SelfieItem) => {
    const fallback = getStreamingProxyUrl(selfie.id);
    if (imageFallbacks[selfie.id] !== fallback) {
      setImageFallbacks((prev) => ({ ...prev, [selfie.id]: fallback }));
    } else {
      setImageErrors((prev) => ({ ...prev, [selfie.id]: true }));
    }
  };

  const handleUploadButtonClick = (type: "checkin" | "checkout") => {
    const currentCount = type === "checkin" ? checkInCount : checkOutCount;
    if (currentCount >= maxLimit) {
      toast.error(
        `Maximum 5 ${type === "checkin" ? "check-in" : "check-out"} photos allowed per audit.`
      );
      return;
    }
    if (type === "checkin") {
      if (checkInInputRef.current) {
        checkInInputRef.current.value = "";
        checkInInputRef.current.click();
      }
    } else {
      if (checkOutInputRef.current) {
        checkOutInputRef.current.value = "";
        checkOutInputRef.current.click();
      }
    }
  };

  const handleFileSelected = (e: React.ChangeEvent<HTMLInputElement>, type: "checkin" | "checkout") => {
    const file = e.target.files?.[0];
    if (!file) return;

    const currentCount = type === "checkin" ? checkInCount : checkOutCount;
    if (currentCount >= maxLimit) {
      toast.error(
        `Maximum 5 ${type === "checkin" ? "check-in" : "check-out"} photos allowed per audit.`
      );
      e.target.value = "";
      return;
    }

    if (file.size > MAX_FILE_UPLOAD_SIZE_BYTES) {
      toast.error(
        `File is too large (${(file.size / (1024 * 1024)).toFixed(1)} MB). Maximum limit is ${MAX_FILE_UPLOAD_SIZE_MB} MB.`
      );
      e.target.value = "";
      return;
    }

    // Create a local blob preview for user confirmation before upload
    const previewUrl = URL.createObjectURL(file);
    setPendingUpload({ file, previewUrl, type });
    e.target.value = "";
  };

  const cancelPendingUpload = () => {
    if (pendingUpload?.previewUrl) {
      URL.revokeObjectURL(pendingUpload.previewUrl);
    }
    setPendingUpload(null);
  };

  const confirmAndUploadPending = async () => {
    if (!pendingUpload) return;
    const { file, type, previewUrl } = pendingUpload;

    try {
      setCompressing(true);
      const processedFile = await compressImageIfNeeded(file);
      setCompressing(false);
      setUploading(true);

      const formData = new FormData();
      formData.append("file", processedFile);

      if (token) {
        const res = await fetch(`${apiUrl}/public/audits/${token}/selfies?type=${type}`, {
          method: "POST",
          body: formData,
        });
        if (!res.ok) {
          const err = await res.json().catch(() => ({}));
          throw new Error(err.message || `Failed to upload ${type} selfie`);
        }
      } else {
        await httpClient(`${apiUrl}/auditor/audits/${id}/selfies?type=${type}`, {
          method: "POST",
          body: formData,
        });
      }

      toast.success(
        `${type === "checkin" ? "Check-in" : "Check-out"} selfie uploaded successfully!`
      );
      cancelPendingUpload();
      if (token) {
        refetch();
        queryClient.invalidateQueries({ queryKey: ["externalAudit", token] });
      } else {
        await invalidateAuditorQueries(queryClient, id);
      }
    } catch (err: any) {
      toast.error(err?.message || `Failed to upload ${type} selfie. Please try again.`);
    } finally {
      setCompressing(false);
      setUploading(false);
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    }
  };

  const handleDeleteSelfie = async () => {
    if (!selfieToDelete) return;
    setDeleting(true);

    try {
      await httpClient(`${apiUrl}/auditor/audits/${id}/selfies/${selfieToDelete.id}`, {
        method: "DELETE",
      });
      toast.success("Selfie deleted successfully.");
      setSelfieToDelete(null);
      if (selectedSelfie?.id === selfieToDelete.id) {
        setSelectedSelfie(null);
      }
      await invalidateAuditorQueries(queryClient, id);
    } catch (err: any) {
      toast.error(err?.message || "Failed to delete selfie.");
    } finally {
      setDeleting(false);
    }
  };

  const openLightbox = (selfie: SelfieItem) => {
    setSelectedSelfie(selfie);
    setLightboxLoading(true);
    setLightboxError(false);
  };

  const handleDownload = async (selfie: SelfieItem) => {
    const url = resolveDisplayUrl(selfie.selfieUrl, selfie.id);
    try {
      const response = await fetch(url);
      const blob = await response.blob();
      const blobUrl = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = blobUrl;
      link.download = `audit-${token || id}-${selfie.type.toLowerCase()}-${selfie.id}.jpg`;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      window.URL.revokeObjectURL(blobUrl);
    } catch {
      window.open(url, "_blank");
    }
  };

  if (isLoading) {
    return (
      <div className="flex flex-col items-center justify-center min-h-[50vh] gap-3">
        <Loader2 className="size-8 animate-spin text-primary" />
        <p className="text-sm text-muted-foreground">Loading audit selfies...</p>
      </div>
    );
  }

  if (isError || !data) {
    return (
      <div className="p-6 max-w-2xl mx-auto space-y-4">
        <Button
          variant="outline"
          size="sm"
          onClick={() => (isExternal ? navigate(`/external/audit/${token}`) : navigate(-1))}
          className="gap-1.5 cursor-pointer"
        >
          <ArrowLeft className="size-4" />
          {isExternal ? "Back to Audit Hub" : "Back"}
        </Button>
        <Card className="border-destructive/40 bg-destructive/5 text-center p-6">
          <CardContent className="space-y-3">
            <h3 className="text-base font-semibold text-destructive">Failed to load selfies</h3>
            <p className="text-xs text-muted-foreground">
              Could not retrieve selfies for this audit. You may not be assigned or the audit does not exist.
            </p>
            <Button variant="outline" size="sm" onClick={() => refetch()} className="cursor-pointer">
              Try Again
            </Button>
          </CardContent>
        </Card>
      </div>
    );
  }

  const renderSelfieGrid = (selfies: SelfieItem[], typeName: "check-in" | "check-out") => {
    if (selfies.length === 0) {
      return (
        <div className="border-2 border-dashed rounded-lg p-8 text-center space-y-2 text-muted-foreground bg-muted/10">
          <Camera className="size-8 mx-auto text-muted-foreground/50" />
          <p className="text-sm font-medium">No {typeName} selfies uploaded yet</p>
          <p className="text-xs">
            At least one {typeName} selfie is required from any assigned auditor before report submission.
          </p>
        </div>
      );
    }

    return (
      <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4">
        {selfies.map((selfie) => {
          const displayUrl = resolveDisplayUrl(selfie.selfieUrl, selfie.id);
          const hasError = imageErrors[selfie.id];

          return (
            <Card key={selfie.id} className="overflow-hidden border group relative flex flex-col">
              {/* Photo Frame with portrait 3:4 aspect ratio tailored for selfie framing */}
              <div
                className="aspect-[3/4] sm:aspect-square md:aspect-[3/4] bg-muted/60 relative overflow-hidden flex items-center justify-center cursor-pointer select-none"
                onClick={() => openLightbox(selfie)}
              >
                {hasError ? (
                  <div className="flex flex-col items-center justify-center text-center p-4 text-muted-foreground space-y-2">
                    <AlertCircle className="size-8 text-amber-500/80" />
                    <span className="text-xs font-medium">Image unavailable</span>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      className="text-xs h-7 px-2"
                      onClick={(e) => {
                        e.stopPropagation();
                        setImageErrors((prev) => ({ ...prev, [selfie.id]: false }));
                        setImageFallbacks((prev) => ({
                          ...prev,
                          [selfie.id]: `${getStreamingProxyUrl(selfie.id)}&_t=${Date.now()}`,
                        }));
                      }}
                    >
                      <RotateCcw className="size-3 mr-1" />
                      Retry
                    </Button>
                  </div>
                ) : (
                  <>
                    <img
                      src={displayUrl}
                      alt={`${typeName} selfie by ${selfie.uploaderName}`}
                      className="w-full h-full object-cover object-center transition-transform duration-300 group-hover:scale-105"
                      loading="lazy"
                      onError={() => handleImageError(selfie)}
                    />

                    {/* Desktop Hover & Mobile Tap Overlay */}
                    <div className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center text-white">
                      <div className="bg-black/60 px-3 py-1.5 rounded-full flex items-center gap-1.5 text-xs font-medium backdrop-blur-xs shadow">
                        <Eye className="size-4" />
                        <span>View Photo</span>
                      </div>
                    </div>

                    {/* Mobile Tap Hint Badge */}
                    <div className="sm:hidden absolute bottom-2 right-2 bg-black/60 text-white text-[10px] px-2 py-0.5 rounded-full flex items-center gap-1 backdrop-blur-xs pointer-events-none">
                      <Eye className="size-3" />
                      <span>View</span>
                    </div>
                  </>
                )}
              </div>

              {/* Card Footer / Metadata */}
              <CardContent className="p-3 space-y-2 text-xs mt-auto bg-card">
                <div className="flex items-center justify-between gap-1">
                  <span className="font-semibold text-foreground flex items-center gap-1.5 truncate" title={selfie.uploaderName}>
                    <User className="size-3.5 text-muted-foreground shrink-0" />
                    <span className="truncate">{selfie.uploaderName}</span>
                  </span>
                  {selfie.isOwner && (
                    <Badge variant="secondary" className="text-[10px] bg-blue-100 text-blue-800 dark:bg-blue-900/50 dark:text-blue-300 shrink-0">
                      You
                    </Badge>
                  )}
                </div>

                <div className="flex items-center justify-between text-[11px] text-muted-foreground pt-1.5 border-t">
                  <span>
                    {selfie.createdAt
                      ? format(new Date(selfie.createdAt), "hh:mm a, dd MMM")
                      : "Recently"}
                  </span>

                  <div className="flex items-center gap-1">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      className="h-6 w-6 p-0 text-muted-foreground hover:text-foreground cursor-pointer"
                      onClick={() => openLightbox(selfie)}
                      title="View full size"
                    >
                      <Eye className="size-3.5" />
                    </Button>

                    {!isExternal && (selfie.isOwner || isPM || isBusinessHead) && (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-6 w-6 p-0 text-destructive hover:bg-destructive/10 cursor-pointer"
                        onClick={() => setSelfieToDelete(selfie)}
                        title="Delete selfie"
                      >
                        <Trash2 className="size-3.5" />
                      </Button>
                    )}
                  </div>
                </div>
              </CardContent>
            </Card>
          );
        })}
      </div>
    );
  };

  return (
    <div className="p-4 sm:p-6 max-w-5xl mx-auto space-y-6">
      {/* Navigation Header */}
      <div className="flex items-center justify-between gap-3">
        <Button
          variant="outline"
          size="sm"
          onClick={() => (isExternal ? navigate(`/external/audit/${token}`) : navigate(-1))}
          className="gap-1.5 cursor-pointer text-xs"
        >
          <ArrowLeft className="size-3.5" />
          {isExternal ? "Back to Audit Hub" : "Back to Audits"}
        </Button>
        <div className="flex items-center gap-2">
          {isReadOnly ? (
            <Badge className="bg-amber-600 text-white gap-1 text-xs">
              <Clock className="size-3.5" />
              Read-Only
            </Badge>
          ) : data.canComplete && (
            <Badge className="bg-emerald-600 text-white gap-1 text-xs">
              <CheckCircle2 className="size-3.5" />
              Ready for Report Submission
            </Badge>
          )}
        </div>
      </div>

      {/* Read-Only Notice */}
      {isReadOnly && (
        <Card className="border-amber-200 bg-amber-50/70 shadow-xs">
          <CardContent className="p-3.5 flex items-center gap-2.5">
            <AlertCircle className="size-4 shrink-0 text-amber-700" />
            <p className="text-xs text-amber-800">
              This audit has been completed and is read-only. Uploading and modifying photos is disabled.
            </p>
          </CardContent>
        </Card>
      )}

      {/* Audit Context Card */}
      <Card className="border shadow-sm">
        <CardHeader className="p-4 sm:p-5">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
            <div>
              <CardTitle className="text-xl flex items-center gap-2">
                <StoreIcon className="size-5 text-primary" />
                <span>{data.storeName}</span>
                <span className="text-xs font-normal text-muted-foreground">({data.storeCode})</span>
              </CardTitle>
              <CardDescription className="text-xs mt-1">
                {data.clientName} &bull; {data.brandName} &bull; {data.cityName}
              </CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
              {data.scheduledDate && (
                <span className="inline-flex items-center gap-1 bg-muted px-2.5 py-1 rounded-md">
                  <Calendar className="size-3.5" />
                  {data.scheduledDate}
                </span>
              )}
              {data.shift && (
                <span className="inline-flex items-center gap-1 bg-muted px-2.5 py-1 rounded-md">
                  <Clock className="size-3.5" />
                  {data.shift}
                </span>
              )}
            </div>
          </div>
        </CardHeader>
      </Card>

      {/* Tabs for Check-in vs Check-out */}
      <Tabs value={activeTab} onValueChange={setActiveTab} className="space-y-4">
        <TabsList className="grid w-full grid-cols-2 max-w-md">
          <TabsTrigger value="checkin" className="gap-2 text-xs cursor-pointer">
            <Camera className="size-3.5" />
            <span>Check-in Selfies</span>
          </TabsTrigger>
          <TabsTrigger value="checkout" className="gap-2 text-xs cursor-pointer">
            <Camera className="size-3.5" />
            <span>Check-out Selfies</span>
          </TabsTrigger>
        </TabsList>

        {/* Check-in Tab */}
        <TabsContent value="checkin" className="space-y-4">
          <Card>
            <CardHeader className="pb-3">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <CardTitle className="text-base flex items-center gap-2">
                    Check-in Selfies
                    {checkInCount >= 1 && <CheckCircle2 className="size-4 text-emerald-600" />}
                  </CardTitle>
                  <CardDescription className="text-xs">
                    Photos taken upon reaching the store premises
                  </CardDescription>
                </div>

                {/* Upload Button */}
                {canUpload && (
                  <div>
                    <input
                      ref={checkInInputRef}
                      type="file"
                      accept="image/*"
                      capture="user"
                      disabled={uploading || compressing}
                      className="hidden"
                      onChange={(e) => handleFileSelected(e, "checkin")}
                    />
                    <Button
                      type="button"
                      size="sm"
                      disabled={uploading || compressing}
                      onClick={() => handleUploadButtonClick("checkin")}
                      className="bg-blue-600 hover:bg-blue-700 text-white cursor-pointer gap-1.5 text-xs h-8"
                    >
                      <Upload className="size-3.5" />
                      Upload Check-in Selfie
                    </Button>
                  </div>
                )}
              </div>
            </CardHeader>
            <CardContent>
              {renderSelfieGrid(data.checkInSelfies, "check-in")}
            </CardContent>
          </Card>
        </TabsContent>

        {/* Check-out Tab */}
        <TabsContent value="checkout" className="space-y-4">
          <Card>
            <CardHeader className="pb-3">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <CardTitle className="text-base flex items-center gap-2">
                    Check-out Selfies
                    {checkOutCount >= 1 && <CheckCircle2 className="size-4 text-purple-600" />}
                  </CardTitle>
                  <CardDescription className="text-xs">
                    Photos taken before leaving the store premises
                  </CardDescription>
                </div>

                {/* Upload Button */}
                {canUpload && (
                  <div>
                    <input
                      ref={checkOutInputRef}
                      type="file"
                      accept="image/*"
                      capture="user"
                      disabled={uploading || compressing}
                      className="hidden"
                      onChange={(e) => handleFileSelected(e, "checkout")}
                    />
                    <Button
                      type="button"
                      size="sm"
                      disabled={uploading || compressing}
                      onClick={() => handleUploadButtonClick("checkout")}
                      className="bg-purple-600 hover:bg-purple-700 text-white cursor-pointer gap-1.5 text-xs h-8"
                    >
                      <Upload className="size-3.5" />
                      Upload Check-out Selfie
                    </Button>
                  </div>
                )}
              </div>
            </CardHeader>
            <CardContent>
              {renderSelfieGrid(data.checkOutSelfies, "check-out")}
            </CardContent>
          </Card>
        </TabsContent>
      </Tabs>

      {/* Pre-upload Photo Preview / Confirmation Dialog */}
      <Dialog open={!!pendingUpload} onOpenChange={(open) => !open && cancelPendingUpload()}>
        <DialogContent className="sm:max-w-md p-4 sm:p-6">
          <DialogHeader>
            <DialogTitle className="text-base font-semibold flex items-center gap-2">
              <Camera className="size-4 text-primary" />
              <span>Review {pendingUpload?.type === "checkin" ? "Check-in" : "Check-out"} Photo</span>
            </DialogTitle>
            <DialogDescription className="text-xs">
              Preview your photo before submitting. Ensure your face and store background are clearly visible.
            </DialogDescription>
          </DialogHeader>

          {pendingUpload && (
            <div className="space-y-3 py-2">
              <div className="relative rounded-lg overflow-hidden border bg-black/5 dark:bg-black/40 flex items-center justify-center max-h-[55vh]">
                <img
                  src={pendingUpload.previewUrl}
                  alt="Captured selfie preview"
                  className="max-h-[50vh] w-auto max-w-full object-contain rounded"
                />
              </div>

              <div className="flex items-center justify-between text-xs text-muted-foreground bg-muted/50 px-3 py-2 rounded-md">
                <span className="font-medium text-foreground">
                  {pendingUpload.type === "checkin" ? "Check-in selfie" : "Check-out selfie"}
                </span>
                <span>{(pendingUpload.file.size / (1024 * 1024)).toFixed(2)} MB</span>
              </div>
            </div>
          )}

          <DialogFooter className="gap-2 sm:gap-0 pt-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                const currentType = pendingUpload?.type;
                cancelPendingUpload();
                if (currentType) {
                  setTimeout(() => handleUploadButtonClick(currentType), 150);
                }
              }}
              disabled={uploading || compressing}
              className="cursor-pointer gap-1.5"
            >
              <RotateCcw className="size-3.5" />
              Retake Photo
            </Button>
            <Button
              type="button"
              size="sm"
              onClick={confirmAndUploadPending}
              disabled={uploading || compressing}
              className={`cursor-pointer gap-1.5 text-white ${
                pendingUpload?.type === "checkin"
                  ? "bg-blue-600 hover:bg-blue-700"
                  : "bg-purple-600 hover:bg-purple-700"
              }`}
            >
              {uploading || compressing ? (
                <>
                  <Loader2 className="size-3.5 animate-spin" />
                  {compressing ? "Optimizing..." : "Uploading..."}
                </>
              ) : (
                <>
                  <Upload className="size-3.5" />
                  Confirm & Upload
                </>
              )}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* Full-Featured Lightbox / Fullscreen Dialog */}
      <Dialog open={!!selectedSelfie} onOpenChange={(open) => !open && setSelectedSelfie(null)}>
        <DialogContent className="max-w-[94vw] sm:max-w-3xl md:max-w-4xl p-0 overflow-hidden bg-black/95 text-white border-white/10 shadow-2xl">
          {selectedSelfie && (
            <div className="flex flex-col max-h-[90vh]">
              {/* Header Bar */}
              <div className="flex items-center justify-between px-4 py-3 border-b border-white/10 bg-black/60 backdrop-blur-sm">
                <div className="flex items-center gap-2 truncate pr-2">
                  <DialogTitle className="text-sm sm:text-base font-medium truncate flex items-center gap-2">
                    <Badge
                      variant="outline"
                      className={`text-xs border-0 ${
                        selectedSelfie.type === "CHECKIN"
                          ? "bg-blue-500/20 text-blue-300"
                          : "bg-purple-500/20 text-purple-300"
                      }`}
                    >
                      {selectedSelfie.type === "CHECKIN" ? "Check-in" : "Check-out"}
                    </Badge>
                    <span className="truncate">{selectedSelfie.uploaderName}</span>
                  </DialogTitle>
                  <span className="text-xs text-white/60 hidden sm:inline">
                    &bull;{" "}
                    {selectedSelfie.createdAt
                      ? format(new Date(selectedSelfie.createdAt), "hh:mm a, dd MMM yyyy")
                      : "Recently"}
                  </span>
                </div>

                <div className="flex items-center gap-1.5 shrink-0">
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="h-8 px-2 text-white/80 hover:text-white hover:bg-white/10 cursor-pointer text-xs gap-1"
                    onClick={() => handleDownload(selectedSelfie)}
                    title="Download original photo"
                  >
                    <Download className="size-3.5" />
                    <span className="hidden sm:inline">Download</span>
                  </Button>

                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="h-8 px-2 text-white/80 hover:text-white hover:bg-white/10 cursor-pointer text-xs gap-1"
                    onClick={() =>
                      window.open(
                        resolveDisplayUrl(selectedSelfie.selfieUrl, selectedSelfie.id),
                        "_blank"
                      )
                    }
                    title="Open original in new tab"
                  >
                    <ExternalLink className="size-3.5" />
                    <span className="hidden sm:inline">Open Original</span>
                  </Button>

                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="h-8 w-8 p-0 text-white/80 hover:text-white hover:bg-white/10 cursor-pointer"
                    onClick={() => setSelectedSelfie(null)}
                    title="Close preview"
                  >
                    <X className="size-4" />
                  </Button>
                </div>
              </div>

              {/* Main Image Body */}
              <div className="relative p-2 sm:p-4 flex-1 flex items-center justify-center overflow-auto min-h-[40vh] max-h-[75vh]">
                {lightboxLoading && !lightboxError && (
                  <div className="absolute inset-0 flex items-center justify-center">
                    <Loader2 className="size-8 animate-spin text-white/70" />
                  </div>
                )}

                {lightboxError ? (
                  <div className="flex flex-col items-center justify-center gap-3 text-center p-6">
                    <AlertCircle className="size-10 text-amber-400" />
                    <p className="text-sm font-medium">Unable to load full size image</p>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => {
                        setLightboxError(false);
                        setLightboxLoading(true);
                        setImageFallbacks((prev) => ({
                          ...prev,
                          [selectedSelfie.id]: `${getStreamingProxyUrl(selectedSelfie.id)}&_t=${Date.now()}`,
                        }));
                      }}
                      className="text-xs text-white bg-white/10 border-white/20 hover:bg-white/20"
                    >
                      <RotateCcw className="size-3 mr-1" /> Retry Loading
                    </Button>
                  </div>
                ) : (
                  <img
                    src={resolveDisplayUrl(selectedSelfie.selfieUrl, selectedSelfie.id)}
                    alt={`${selectedSelfie.type} selfie by ${selectedSelfie.uploaderName}`}
                    className="max-h-[72vh] w-auto max-w-full object-contain mx-auto rounded shadow-2xl transition-opacity duration-200"
                    onLoad={() => setLightboxLoading(false)}
                    onError={() => {
                      setLightboxLoading(false);
                      const fallback = getStreamingProxyUrl(selectedSelfie.id);
                      if (imageFallbacks[selectedSelfie.id] !== fallback) {
                        setImageFallbacks((prev) => ({ ...prev, [selectedSelfie.id]: fallback }));
                      } else {
                        setLightboxError(true);
                      }
                    }}
                  />
                )}
              </div>
            </div>
          )}
        </DialogContent>
      </Dialog>

      {/* Delete Confirmation Dialog */}
      <Dialog open={!!selfieToDelete} onOpenChange={(open) => !open && setSelfieToDelete(null)}>
        <DialogContent className="sm:max-w-[400px]">
          <DialogHeader>
            <DialogTitle className="text-base font-semibold text-destructive flex items-center gap-2">
              <Trash2 className="size-4" />
              Delete Selfie
            </DialogTitle>
          </DialogHeader>
          <div className="py-2 text-xs text-muted-foreground space-y-2">
            <p>Are you sure you want to delete this selfie? This photo will be permanently removed.</p>
            {selfieToDelete && (
              <div className="p-2 bg-muted rounded border flex items-center gap-2">
                <img
                  src={resolveDisplayUrl(selfieToDelete.selfieUrl, selfieToDelete.id)}
                  alt="thumbnail"
                  className="size-10 rounded object-cover"
                />
                <div className="truncate">
                  <span className="font-medium text-foreground block truncate">
                    {selfieToDelete.type === "CHECKIN" ? "Check-in selfie" : "Check-out selfie"}
                  </span>
                  <span className="text-[11px] text-muted-foreground">
                    Uploaded {format(new Date(selfieToDelete.createdAt), "hh:mm a, dd MMM")}
                  </span>
                </div>
              </div>
            )}
          </div>
          <DialogFooter className="gap-2 sm:gap-0">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => setSelfieToDelete(null)}
              disabled={deleting}
              className="cursor-pointer"
            >
              Cancel
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              onClick={handleDeleteSelfie}
              disabled={deleting}
              className="gap-1.5 cursor-pointer"
            >
              {deleting ? (
                <>
                  <Loader2 className="size-3.5 animate-spin" />
                  Deleting...
                </>
              ) : (
                "Delete Selfie"
              )}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
};

export default AuditorSelfiePage;
