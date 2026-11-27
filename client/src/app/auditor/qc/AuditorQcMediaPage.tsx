import React, { useRef, useState } from "react";
import { useParams, useNavigate } from "react-router";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  ArrowLeft,
  Video,
  Camera,
  Upload,
  Trash2,
  CheckCircle2,
  AlertCircle,
  Loader2,
  Store as StoreIcon,
  Calendar,
  Clock,
  Eye,
  Download,
  RotateCcw,
  X,
  Film,
  Sparkles,
  AlertTriangle,
  Archive,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardHeader,
  CardTitle,
  CardDescription,
} from "@/components/ui/card";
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
import { formatIndianDateWithTime } from "@/lib/formatters";
import { toast } from "sonner";
import { usePermissions } from "ra-core";
import { apiUrl, httpClient } from "../../dataProvider";
import {
  compressImageIfNeeded,
  MAX_FILE_UPLOAD_SIZE_BYTES,
  MAX_FILE_UPLOAD_SIZE_MB,
} from "@/lib/imageCompression";
import { invalidateAuditorQueries } from "../auditorUtils";
import {
  compressVideo,
  getVideoMetadata,
  validateVideoDuration,
} from "@/lib/videoCompression";

export interface QcMediaItem {
  id: number;
  mediaType: "IMAGE" | "VIDEO";
  mediaUrl: string;
  originalFilename: string;
  fileSizeBytes: number;
  durationSeconds?: number;
  uploaderName: string;
  uploaderEmail: string;
  uploaderType: string;
  uploaderId: number;
  createdAt: string;
  isOwner: boolean;
  storagePurged?: boolean;
  purgedAt?: string;
}

export interface AuditQcMediaResponse {
  auditId: number;
  storeName: string;
  storeCode: string;
  cityName: string;
  brandName: string;
  clientName: string;
  scheduledDate: string;
  shift: string;
  images: QcMediaItem[];
  videos?: QcMediaItem[];
  video: QcMediaItem | null;
  hasQcMedia: boolean;
  imageCount: number;
  videoCount: number;
  maxImagesAllowed: number;
  maxVideosAllowed: number;
  isCompleted?: boolean;
  isReadOnly?: boolean;
}

interface PendingImageUpload {
  file: File;
  previewUrl: string;
}

interface PendingVideoUpload {
  file: File;
  previewUrl: string;
  duration: number;
  width: number;
  height: number;
}

export const AuditorQcMediaPage: React.FC = () => {
  const { id, token } = useParams<{ id?: string; token?: string }>();
  const isExternal = Boolean(token);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { permissions } = usePermissions();
  const isAuditor = permissions === "ROLE_AUDITOR";
  const isPM = permissions === "ROLE_PROJECT_MANAGER";
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";
  const hasUploadPermission = (isExternal || isAuditor || isPM) && !isBusinessHead;

  const [activeTab, setActiveTab] = useState<string>("photos");
  const [uploadingImage, setUploadingImage] = useState<boolean>(false);
  const [uploadingVideo, setUploadingVideo] = useState<boolean>(false);
  const [compressingImage, setCompressingImage] = useState<boolean>(false);
  const [compressingVideo, setCompressingVideo] = useState<boolean>(false);
  const [compressionProgress, setCompressionProgress] = useState<number>(0);
  const [compressionStatus, setCompressionStatus] = useState<string>("");

  // Pre-upload preview states
  const [pendingImages, setPendingImages] = useState<PendingImageUpload[]>([]);
  const [pendingVideo, setPendingVideo] = useState<PendingVideoUpload | null>(
    null,
  );

  // Lightbox modal state for images
  const [selectedImage, setSelectedImage] = useState<QcMediaItem | null>(null);
  const [lightboxRotation, setLightboxRotation] = useState<number>(0);

  // Delete modal state
  const [mediaToDelete, setMediaToDelete] = useState<QcMediaItem | null>(null);
  const [deleting, setDeleting] = useState<boolean>(false);

  // File input refs
  const imageInputRef = useRef<HTMLInputElement>(null);
  const videoInputRef = useRef<HTMLInputElement>(null);

  // Fetch QC Media data
  const {
    data: qcData,
    isLoading,
    error,
    refetch,
  } = useQuery<AuditQcMediaResponse>({
    queryKey: ["auditQcMedia", token ? `token-${token}` : id],
    queryFn: async () => {
      if (token) {
        const res = await fetch(`${apiUrl}/public/audits/${token}`);
        if (!res.ok) throw new Error("Failed to load QC media");
        const json = await res.json();
        const images: QcMediaItem[] = (json.qcMedia || [])
          .filter((m: any) => m.mediaType === "IMAGE")
          .map((m: any) => ({
            id: m.id,
            mediaType: "IMAGE",
            mediaUrl: m.displayUrl,
            originalFilename: m.originalFilename || "image.jpg",
            fileSizeBytes: m.fileSizeBytes || 0,
            durationSeconds: m.durationSeconds,
            uploaderName: "External Auditor",
            uploaderEmail: "",
            uploaderType: "EXTERNAL",
            uploaderId: 0,
            createdAt: m.createdAt,
            isOwner: true,
          }));
        const videoListRaw = (json.qcMedia || []).filter((m: any) => m.mediaType === "VIDEO");
        const videos: QcMediaItem[] = videoListRaw.map((v: any) => ({
          id: v.id,
          mediaType: "VIDEO",
          mediaUrl: v.displayUrl,
          originalFilename: v.originalFilename || "video.mp4",
          fileSizeBytes: v.fileSizeBytes || 0,
          durationSeconds: v.durationSeconds,
          uploaderName: "External Auditor",
          uploaderEmail: "",
          uploaderType: "EXTERNAL",
          uploaderId: 0,
          createdAt: v.createdAt,
          isOwner: true,
          storagePurged: Boolean(v.storagePurged),
          purgedAt: v.purgedAt,
        }));
        const video: QcMediaItem | null = videos.length > 0 ? videos[0] : null;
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
          isReadOnly: Boolean(
            json.isReadOnly ||
            json.isCompleted ||
            json.status === "completed" ||
            json.completed?.status === "APPROVED"
          ),
          images,
          videos,
          video,
          imageCount: images.length,
          videoCount: videos.length,
          hasVideo: videos.length > 0,
          hasQcMedia: images.length > 0 || videos.length > 0,
          canComplete: images.length > 0 || videos.length > 0,
          maxAllowedImages: 20,
          maxAllowedVideos: 3,
          maxVideoDurationSeconds: 60,
        };
      }
      try {
        const { json } = await httpClient(`${apiUrl}/audits/${id}/qc-media`);
        return json;
      } catch {
        const { json } = await httpClient(
          `${apiUrl}/auditor/audits/${id}/qc-media`,
        );
        return json;
      }
    },
    enabled: !!id || !!token,
  });

  const isReadOnly = Boolean(isExternal && (qcData?.isReadOnly || qcData?.isCompleted));
  const canUpload = !isReadOnly && hasUploadPermission;

  const videoList: QcMediaItem[] = React.useMemo(() => {
    if (!qcData) return [];
    if (qcData.videos && qcData.videos.length > 0) return qcData.videos;
    return qcData.video ? [qcData.video] : [];
  }, [qcData]);
  const activeVideos = videoList.filter((v) => !v.storagePurged);

  const resolveMediaUrl = (
    url: string | null | undefined,
    mediaId?: number,
  ): string => {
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
    if (mediaId && id) {
      return `${apiUrl}/auditor/audits/${id}/qc-media/${mediaId}/file${tokenQuery}`;
    }
    return url;
  };

  // --- IMAGE UPLOAD HANDLERS ---

  const handleImageFileSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;

    const newPending: PendingImageUpload[] = [];
    for (let i = 0; i < files.length; i++) {
      const file = files[i];
      if (file.size > MAX_FILE_UPLOAD_SIZE_BYTES) {
        toast.error(
          `Image "${file.name}" is too large (${(
            file.size /
            (1024 * 1024)
          ).toFixed(1)} MB). Maximum limit is ${MAX_FILE_UPLOAD_SIZE_MB} MB.`,
        );
        continue;
      }
      const previewUrl = URL.createObjectURL(file);
      newPending.push({ file, previewUrl });
    }

    if (newPending.length > 0) {
      setPendingImages((prev) => [...prev, ...newPending]);
    }
    e.target.value = "";
  };

  const removePendingImage = (index: number) => {
    setPendingImages((prev) => {
      const target = prev[index];
      if (target?.previewUrl) {
        URL.revokeObjectURL(target.previewUrl);
      }
      return prev.filter((_, i) => i !== index);
    });
  };

  const clearPendingImages = () => {
    pendingImages.forEach((img) => URL.revokeObjectURL(img.previewUrl));
    setPendingImages([]);
  };

  const uploadPendingImages = async () => {
    if (pendingImages.length === 0) return;

    setCompressingImage(true);
    setUploadingImage(true);

    let successCount = 0;
    try {
      for (const item of pendingImages) {
        const compressed = await compressImageIfNeeded(item.file);
        const formData = new FormData();
        formData.append("file", compressed);
        formData.append("mediaType", "IMAGE");

        if (token) {
          const res = await fetch(`${apiUrl}/public/audits/${token}/qc-media`, {
            method: "POST",
            body: formData,
          });
          if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || "Failed to upload photo");
          }
        } else {
          await httpClient(`${apiUrl}/auditor/audits/${id}/qc-media`, {
            method: "POST",
            body: formData,
          });
        }
        successCount++;
      }

      toast.success(
        successCount === 1
          ? "1 QC photo uploaded successfully!"
          : `${successCount} QC photos uploaded successfully!`,
      );
      clearPendingImages();
      if (token) {
        refetch();
        queryClient.invalidateQueries({ queryKey: ["externalAudit", token] });
      } else {
        await invalidateAuditorQueries(queryClient, id);
      }
    } catch (err: any) {
      toast.error(
        err?.message || "Failed to upload some QC photos. Please try again.",
      );
    } finally {
      setCompressingImage(false);
      setUploadingImage(false);
    }
  };

  // --- VIDEO UPLOAD HANDLERS ---

  const handleVideoFileSelected = async (
    e: React.ChangeEvent<HTMLInputElement>,
  ) => {
    const file = e.target.files?.[0];
    if (!file) return;

    const maxVideos = qcData?.maxVideosAllowed || 3;
    if (activeVideos.length >= maxVideos) {
      toast.error(
        `Maximum ${maxVideos} QC videos are allowed per audit. Please delete an existing video before uploading a new one.`,
      );
      e.target.value = "";
      return;
    }

    try {
      toast.info("Inspecting video duration...");
      const metadata = await getVideoMetadata(file);

      const durationValidation = validateVideoDuration(metadata.duration);
      if (!durationValidation.valid) {
        toast.error(
          durationValidation.message || "Video exceeds 1 minute (60 seconds) limit.",
        );
        e.target.value = "";
        return;
      }

      const previewUrl = URL.createObjectURL(file);
      setPendingVideo({
        file,
        previewUrl,
        duration: metadata.duration,
        width: metadata.width,
        height: metadata.height,
      });
    } catch (err: any) {
      toast.error(
        err?.message ||
          "Failed to read video file. Please ensure it is a valid video format.",
      );
    } finally {
      e.target.value = "";
    }
  };

  const cancelPendingVideo = () => {
    if (pendingVideo?.previewUrl) {
      URL.revokeObjectURL(pendingVideo.previewUrl);
    }
    setPendingVideo(null);
    setCompressionProgress(0);
    setCompressionStatus("");
  };

  const compressAndUploadVideo = async () => {
    if (!pendingVideo) return;

    const { file, duration } = pendingVideo;

    try {
      setCompressingVideo(true);
      setCompressionProgress(5);
      setCompressionStatus("Starting compression...");

      // Compress video to 720p, 30fps, target 2.5 Mbps
      const processedFile = await compressVideo(file, {
        onProgress: (pct, status) => {
          setCompressionProgress(pct);
          setCompressionStatus(status);
        },
      });

      setCompressingVideo(false);
      setUploadingVideo(true);
      setCompressionStatus("Uploading compressed video to server...");

      const formData = new FormData();
      formData.append("file", processedFile);
      formData.append("mediaType", "VIDEO");
      formData.append("duration", String(duration || 0));

      if (token) {
        const res = await fetch(`${apiUrl}/public/audits/${token}/qc-media`, {
          method: "POST",
          body: formData,
        });
        if (!res.ok) {
          const err = await res.json().catch(() => ({}));
          throw new Error(err.message || "Failed to upload video");
        }
      } else {
        await httpClient(`${apiUrl}/auditor/audits/${id}/qc-media`, {
          method: "POST",
          body: formData,
        });
      }

      toast.success(
        "Quality check video compressed and uploaded successfully!",
      );
      cancelPendingVideo();
      if (token) {
        refetch();
        queryClient.invalidateQueries({ queryKey: ["externalAudit", token] });
      } else {
        await invalidateAuditorQueries(queryClient, id);
      }
    } catch (err: any) {
      toast.error(
        err?.message || "Failed to compress or upload video. Please try again.",
      );
    } finally {
      setCompressingVideo(false);
      setUploadingVideo(false);
      setCompressionProgress(0);
      setCompressionStatus("");
    }
  };

  // --- DELETE HANDLER ---

  const handleDeleteMedia = async () => {
    if (!mediaToDelete) return;

    setDeleting(true);
    try {
      if (token) {
        const res = await fetch(
          `${apiUrl}/public/audits/${token}/qc-media/${mediaToDelete.id}`,
          {
            method: "DELETE",
          },
        );
        if (!res.ok) {
          throw new Error("Failed to delete media item");
        }
      } else {
        await httpClient(
          `${apiUrl}/auditor/audits/${id}/qc-media/${mediaToDelete.id}`,
          {
            method: "DELETE",
          },
        );
      }

      toast.success(
        `${mediaToDelete.mediaType === "VIDEO" ? "Video" : "Photo"} deleted successfully.`,
      );
      setMediaToDelete(null);
      if (selectedImage?.id === mediaToDelete.id) {
        setSelectedImage(null);
      }

      if (token) {
        refetch();
        queryClient.invalidateQueries({ queryKey: ["externalAudit", token] });
      } else {
        await invalidateAuditorQueries(queryClient, id);
      }
    } catch (err: any) {
      toast.error(err?.message || "Failed to delete media item.");
    } finally {
      setDeleting(false);
    }
  };

  // --- DOWNLOAD HELPER ---

  const handleDownload = async (media: QcMediaItem) => {
    const url = resolveMediaUrl(media.mediaUrl, media.id);
    try {
      const response = await fetch(url);
      const blob = await response.blob();
      const blobUrl = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = blobUrl;
      const ext = media.mediaType === "VIDEO" ? ".mp4" : ".jpg";
      link.download = `qc-${id}-${media.mediaType.toLowerCase()}-${media.id}${ext}`;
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
      <div className="flex flex-col items-center justify-center min-h-[60vh] gap-3">
        <Loader2 className="h-8 w-8 animate-spin text-primary" />
        <p className="text-sm text-muted-foreground">
          Loading Quality Check media...
        </p>
      </div>
    );
  }

  if (error || !qcData) {
    return (
      <div className="p-6 max-w-2xl mx-auto">
        <Button
          variant="ghost"
          onClick={() => (isExternal ? navigate(`/external/audit/${token}`) : navigate(-1))}
          className="mb-4"
        >
          <ArrowLeft className="h-4 w-4 mr-2" />
          {isExternal ? "Back to Audit Hub" : "Back"}
        </Button>
        <Card className="border-destructive/50 bg-destructive/5">
          <CardHeader>
            <CardTitle className="text-destructive flex items-center gap-2">
              <AlertCircle className="h-5 w-5" />
              Failed to load QC media
            </CardTitle>
            <CardDescription>
              Could not retrieve quality check media for this audit. You may not
              be assigned to this audit or the audit does not exist.
            </CardDescription>
          </CardHeader>
        </Card>
      </div>
    );
  }

  const totalCount =
    (qcData.imageCount || 0) + (videoList.length || qcData.videoCount || 0);
  const hasMedia =
    (qcData.images && qcData.images.length > 0) ||
    videoList.length > 0 ||
    qcData.hasQcMedia;

  return (
    <div className="p-4 md:p-6 max-w-5xl mx-auto space-y-5">
      {/* Top Header & Navigation */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <Button
            variant="ghost"
            size="sm"
            onClick={() => (isExternal ? navigate(`/external/audit/${token}`) : navigate(-1))}
            className="h-8 px-2"
          >
            <ArrowLeft className="h-4 w-4 mr-1" />
            {isExternal ? "Back to Audit Hub" : "Back"}
          </Button>
          <div>
            <h1 className="text-xl font-bold tracking-tight flex items-center gap-2">
              <Camera className="h-5 w-5 text-primary" />
              Quality Check Images / Video
            </h1>
            <p className="text-xs text-muted-foreground">
              Upload QC inspection photos and/or up to 3 QC videos (max 1m each)
            </p>
          </div>
        </div>

        {/* Status Badge */}
        {isReadOnly ? (
          <div className="flex items-center gap-2 self-start sm:self-auto">
            <Badge className="bg-amber-600 text-white gap-1 py-1 px-2.5">
              <Clock className="h-3.5 w-3.5" />
              Read-Only
            </Badge>
          </div>
        ) : hasMedia && (
          <div className="flex items-center gap-2 self-start sm:self-auto">
            <Badge className="bg-emerald-600 text-white gap-1 py-1 px-2.5">
              <CheckCircle2 className="h-3.5 w-3.5" />
              Requirement Met ({totalCount} media uploaded)
            </Badge>
          </div>
        )}
      </div>

      {/* Read-Only Notice */}
      {isReadOnly && (
        <Card className="border-amber-200 bg-amber-50/70 shadow-xs">
          <CardContent className="p-3.5 flex items-center gap-2.5">
            <AlertCircle className="size-4 shrink-0 text-amber-700" />
            <p className="text-xs text-amber-800">
              This audit has been completed and is read-only. Uploading and modifying QC media is disabled.
            </p>
          </CardContent>
        </Card>
      )}

      {/* Audit Context Details */}
      <Card className="bg-muted/30 border-muted">
        <CardContent className="p-3.5 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-muted">
            <div className="flex items-center gap-2">
              <StoreIcon className="h-4 w-4 text-primary" />
              <span className="font-semibold text-sm">
                {qcData.storeName} ({qcData.storeCode})
              </span>
              <Badge variant="secondary" className="text-[11px]">
                {qcData.cityName}
              </Badge>
            </div>
            <div className="flex items-center gap-3 text-muted-foreground text-[11px]">
              {qcData.scheduledDate && (
                <span className="flex items-center gap-1">
                  <Calendar className="h-3 w-3" />
                  {qcData.scheduledDate}
                </span>
              )}
              {qcData.shift && (
                <span className="flex items-center gap-1">
                  <Clock className="h-3 w-3" />
                  {qcData.shift} Shift
                </span>
              )}
            </div>
          </div>
          <div className="grid grid-cols-2 gap-2 pt-2 text-muted-foreground">
            <div>
              <span className="text-foreground/70">Client:</span>{" "}
              <span className="font-medium text-foreground">
                {qcData.clientName}
              </span>
            </div>
            <div>
              <span className="text-foreground/70">Brand:</span>{" "}
              <span className="font-medium text-foreground">
                {qcData.brandName}
              </span>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Guidelines Banner */}
      <div className="rounded-lg border border-amber-200 bg-amber-50/70 p-4 text-amber-950 space-y-2">
        <div className="flex items-start gap-2.5">
          <AlertCircle className="h-5 w-5 text-amber-600 shrink-0 mt-0.5" />
          <div className="space-y-1">
            <h4 className="font-semibold text-sm text-amber-900">
              Video upload guidelines
            </h4>
            <p className="text-xs text-amber-800 leading-relaxed">
              Please be mindful of the video size and{" "}
              <strong>do not have your video camera settings too high</strong>{" "}
              (record in standard 720p or 1080p; avoid 4K or 60fps). Videos must
              not exceed <strong>30 seconds</strong> in length.
            </p>
          </div>
        </div>
      </div>

      {/* Main Tabs: Photos & Video */}
      <Tabs value={activeTab} onValueChange={setActiveTab} className="w-full">
        <div className="flex items-center justify-between border-b pb-2">
          <TabsList className="grid w-full sm:w-[320px] grid-cols-2">
            <TabsTrigger
              value="photos"
              className="flex items-center gap-1.5 text-xs"
            >
              <Camera className="h-3.5 w-3.5" />
              QC Photos
            </TabsTrigger>
            <TabsTrigger
              value="video"
              className="flex items-center gap-1.5 text-xs"
            >
              <Video className="h-3.5 w-3.5" />
              QC Videos ({videoList.length})
            </TabsTrigger>
          </TabsList>
        </div>

        {/* Hidden File Inputs */}
        <input
          ref={imageInputRef}
          type="file"
          accept="image/*"
          multiple
          className="hidden"
          onChange={handleImageFileSelected}
        />
        <input
          ref={videoInputRef}
          type="file"
          accept="video/*"
          className="hidden"
          onChange={handleVideoFileSelected}
        />

        {/* --- PHOTOS TAB CONTENT --- */}
        <TabsContent value="photos" className="space-y-4 pt-3">
          <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2">
            <div>
              <h3 className="text-sm font-semibold">Quality Check Photos</h3>
            </div>
            {canUpload && (
              <Button
                size="sm"
                onClick={() => imageInputRef.current?.click()}
                disabled={uploadingImage || compressingImage}
                className="gap-1.5 h-8 text-xs shrink-0"
              >
                <Upload className="h-3.5 w-3.5" />
                Select Photos
              </Button>
            )}
          </div>

          {/* Pending Photos Preview & Confirm Dialog */}
          {pendingImages.length > 0 && (
            <Card className="border-primary/30 bg-primary/5">
              <CardHeader className="p-3 pb-2">
                <div className="flex items-center justify-between">
                  <CardTitle className="text-xs font-semibold flex items-center gap-1.5">
                    <Sparkles className="h-3.5 w-3.5 text-primary" />
                    {pendingImages.length} photo
                    {pendingImages.length > 1 ? "s" : ""} selected for upload
                  </CardTitle>
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={clearPendingImages}
                    disabled={uploadingImage}
                    className="h-6 text-[11px] px-2"
                  >
                    Cancel All
                  </Button>
                </div>
              </CardHeader>
              <CardContent className="p-3 pt-0 space-y-3">
                <div className="grid grid-cols-3 sm:grid-cols-6 gap-2">
                  {pendingImages.map((img, idx) => (
                    <div
                      key={idx}
                      className="relative group aspect-square rounded-md overflow-hidden border bg-background"
                    >
                      <img
                        src={img.previewUrl}
                        alt={`Preview ${idx + 1}`}
                        className="w-full h-full object-cover"
                      />
                      {!uploadingImage && (
                        <button
                          type="button"
                          onClick={() => removePendingImage(idx)}
                          className="absolute top-1 right-1 bg-black/70 hover:bg-black text-white p-1 rounded-full opacity-80 group-hover:opacity-100 transition-opacity"
                        >
                          <X className="h-3 w-3" />
                        </button>
                      )}
                    </div>
                  ))}
                </div>

                <div className="flex items-center justify-end gap-2 pt-1">
                  <Button
                    size="sm"
                    onClick={uploadPendingImages}
                    disabled={uploadingImage || compressingImage}
                    className="h-8 text-xs gap-1.5"
                  >
                    {uploadingImage || compressingImage ? (
                      <>
                        <Loader2 className="h-3.5 w-3.5 animate-spin" />
                        {compressingImage
                          ? "Optimizing images..."
                          : "Uploading..."}
                      </>
                    ) : (
                      <>
                        <Upload className="h-3.5 w-3.5" />
                        Upload {pendingImages.length} Photo
                        {pendingImages.length > 1 ? "s" : ""}
                      </>
                    )}
                  </Button>
                </div>
              </CardContent>
            </Card>
          )}

          {/* Uploaded Photos Grid */}
          {qcData.images.length === 0 && pendingImages.length === 0 ? (
            <div className="flex flex-col items-center justify-center p-8 border border-dashed rounded-lg bg-muted/10 text-center space-y-2">
              <Camera className="h-10 w-10 text-muted-foreground/60" />
              <p className="text-sm font-medium">No QC photos uploaded yet</p>
            </div>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-3">
              {qcData.images.map((item) => (
                <div
                  key={item.id}
                  className="group relative rounded-lg border bg-card overflow-hidden shadow-sm flex flex-col hover:border-primary/50 transition-colors"
                >
                  <div
                    className="aspect-square w-full relative bg-muted cursor-pointer overflow-hidden"
                    onClick={() => {
                      setSelectedImage(item);
                      setLightboxRotation(0);
                    }}
                  >
                    <img
                      src={resolveMediaUrl(item.mediaUrl, item.id)}
                      alt={item.originalFilename || "QC Photo"}
                      className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-200"
                      loading="lazy"
                    />
                    <div className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center gap-2">
                      <Button
                        size="icon"
                        variant="secondary"
                        className="h-7 w-7 rounded-full bg-white/90 text-foreground hover:bg-white"
                        onClick={(e) => {
                          e.stopPropagation();
                          setSelectedImage(item);
                          setLightboxRotation(0);
                        }}
                      >
                        <Eye className="h-3.5 w-3.5" />
                      </Button>
                      <Button
                        size="icon"
                        variant="secondary"
                        className="h-7 w-7 rounded-full bg-white/90 text-foreground hover:bg-white"
                        onClick={(e) => {
                          e.stopPropagation();
                          handleDownload(item);
                        }}
                      >
                        <Download className="h-3.5 w-3.5" />
                      </Button>
                      {!isReadOnly && (item.isOwner || isPM || isBusinessHead) && (
                        <Button
                          size="icon"
                          variant="destructive"
                          className="h-7 w-7 rounded-full"
                          onClick={(e) => {
                            e.stopPropagation();
                            setMediaToDelete(item);
                          }}
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </Button>
                      )}
                    </div>
                  </div>

                  <div className="p-2 text-[11px] space-y-0.5">
                    <p className="font-medium truncate text-foreground">
                      {item.uploaderName}
                    </p>
                    <p className="text-muted-foreground text-[10px]">
                      {item.createdAt
                        ? formatIndianDateWithTime(item.createdAt, false)
                        : "Uploaded"}
                    </p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </TabsContent>

        {/* --- VIDEO TAB CONTENT --- */}
        <TabsContent value="video" className="space-y-4 pt-3">
          <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2">
            <div>
              <h3 className="text-sm font-semibold">Quality Check Videos</h3>
              <p className="text-xs text-muted-foreground">
                Up to 3 videos allowed. 1 minute maximum per video. Videos are automatically compressed down to 720p HD.
              </p>
            </div>
            {activeVideos.length < (qcData.maxVideosAllowed || 3) && !pendingVideo && canUpload && (
              <Button
                size="sm"
                onClick={() => videoInputRef.current?.click()}
                disabled={uploadingVideo || compressingVideo}
                className="gap-1.5 h-8 text-xs shrink-0"
              >
                <Upload className="h-3.5 w-3.5" />
                Select / Record Video ({activeVideos.length}/{qcData.maxVideosAllowed || 3})
              </Button>
            )}
          </div>

          {/* Pending Video Pre-upload Box */}
          {pendingVideo && (
            <Card className="border-primary/40 bg-primary/5">
              <CardHeader className="p-4 pb-2">
                <CardTitle className="text-sm font-semibold flex items-center justify-between">
                  <span className="flex items-center gap-1.5">
                    <Film className="h-4 w-4 text-primary" />
                    Review Video Before Compression & Upload
                  </span>
                  <Badge variant="outline" className="text-xs">
                    {pendingVideo.duration.toFixed(1)}s / 60s max
                  </Badge>
                </CardTitle>
                <CardDescription className="text-xs">
                  Original file: {pendingVideo.file.name} (
                  {(pendingVideo.file.size / (1024 * 1024)).toFixed(1)} MB,{" "}
                  {pendingVideo.width}x{pendingVideo.height})
                </CardDescription>
              </CardHeader>
              <CardContent className="p-4 pt-2 space-y-3">
                <div className="max-w-md mx-auto aspect-video rounded-md overflow-hidden bg-black shadow-inner">
                  <video
                    src={pendingVideo.previewUrl}
                    controls
                    playsInline
                    className="w-full h-full object-contain"
                  />
                </div>

                {/* Compression Progress Bar */}
                {(compressingVideo || uploadingVideo) && (
                  <div className="space-y-1.5 pt-2">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-medium text-primary flex items-center gap-1">
                        <Loader2 className="h-3 w-3 animate-spin" />
                        {compressionStatus || "Processing video..."}
                      </span>
                      <span className="font-semibold text-primary">
                        {compressionProgress}%
                      </span>
                    </div>
                    <div className="h-2 w-full bg-muted rounded-full overflow-hidden">
                      <div
                        className="h-full bg-primary transition-all duration-300 rounded-full"
                        style={{
                          width: `${Math.max(5, compressionProgress)}%`,
                        }}
                      />
                    </div>
                    <p className="text-[11px] text-muted-foreground">
                      Compressing to 720p HD (30fps, ~2.5 Mbps). Target size:
                      under 100 MB.
                    </p>
                  </div>
                )}

                <div className="flex items-center justify-end gap-2 pt-2">
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={cancelPendingVideo}
                    disabled={compressingVideo || uploadingVideo}
                    className="h-8 text-xs"
                  >
                    Cancel
                  </Button>
                  <Button
                    size="sm"
                    onClick={compressAndUploadVideo}
                    disabled={compressingVideo || uploadingVideo}
                    className="h-8 text-xs gap-1.5"
                  >
                    {compressingVideo || uploadingVideo ? (
                      <>
                        <Loader2 className="h-3.5 w-3.5 animate-spin" />
                        {compressingVideo
                          ? "Compressing Video..."
                          : "Uploading..."}
                      </>
                    ) : (
                      <>
                        <Upload className="h-3.5 w-3.5" />
                        Compress & Upload Video
                      </>
                    )}
                  </Button>
                </div>
              </CardContent>
            </Card>
          )}

          {/* Uploaded Videos List */}
          {videoList.length > 0 ? (
            <div className="space-y-4">
              {videoList.map((video) =>
                video.storagePurged ? (
                  <Card
                    key={video.id}
                    className="overflow-hidden border border-amber-300 dark:border-amber-800 bg-amber-50/40 dark:bg-amber-950/20 shadow-xs"
                  >
                    <CardHeader className="p-4 pb-2.5 border-b bg-amber-100/50 dark:bg-amber-900/30">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <AlertTriangle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                          <div>
                            <CardTitle className="text-sm font-semibold text-amber-950 dark:text-amber-100">
                              QC Video #{video.id} — Deleted as per Retention Policy
                            </CardTitle>
                            <CardDescription className="text-[11px] text-amber-800 dark:text-amber-300">
                              Uploaded by {video.uploaderName} on{" "}
                              {video.createdAt
                                ? formatIndianDateWithTime(video.createdAt, true)
                                : "Audit date"}
                            </CardDescription>
                          </div>
                        </div>

                        {!isReadOnly && (video.isOwner || isPM || isBusinessHead) && (
                          <Button
                            size="sm"
                            variant="outline"
                            className="h-7 text-xs gap-1 border-amber-400 text-amber-900 hover:bg-amber-100 dark:text-amber-200"
                            onClick={() => setMediaToDelete(video)}
                          >
                            <Trash2 className="h-3 w-3" />
                            Delete Record
                          </Button>
                        )}
                      </div>
                    </CardHeader>
                    <CardContent className="p-4 space-y-3">
                      <div className="rounded-md p-3 bg-amber-100/70 dark:bg-amber-900/40 border border-amber-300 dark:border-amber-700/60 text-xs text-amber-950 dark:text-amber-200 space-y-1">
                        <div className="font-semibold flex items-center gap-1.5">
                          <Archive className="h-3.5 w-3.5 text-amber-700 dark:text-amber-400" />
                          File Purged from Cloud Storage & Application
                        </div>
                        <p className="text-[11px] opacity-90 leading-relaxed">
                          This QC video is older than the last quarter (neither from the current nor the last quarter). As per the company data retention policy, the video file has been permanently deleted from storage (S3) and the application. Its verification metadata below has been preserved.
                        </p>
                      </div>

                      <div className="flex flex-wrap items-center justify-center gap-4 text-xs text-muted-foreground pt-1">
                        {video.durationSeconds && (
                          <span>
                            Duration:{" "}
                            <strong className="text-foreground">
                              {video.durationSeconds.toFixed(1)}s
                            </strong>
                          </span>
                        )}
                        {video.fileSizeBytes && (
                          <span>
                            Original Size:{" "}
                            <strong className="text-foreground">
                              {(video.fileSizeBytes / (1024 * 1024)).toFixed(1)} MB
                            </strong>
                          </span>
                        )}
                        {video.originalFilename && (
                          <span>
                            Filename:{" "}
                            <strong className="text-foreground">
                              {video.originalFilename}
                            </strong>
                          </span>
                        )}
                        <span>
                          Status:{" "}
                          <strong className="text-amber-700 dark:text-amber-400 font-semibold">
                            Purged (Retention)
                          </strong>
                        </span>
                      </div>
                    </CardContent>
                  </Card>
                ) : (
                  <Card key={video.id} className="overflow-hidden border bg-card">
                    <CardHeader className="p-4 pb-2 border-b bg-muted/20">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                          <div>
                            <CardTitle className="text-sm font-semibold">
                              Quality Check Video #{video.id}
                            </CardTitle>
                            <CardDescription className="text-[11px]">
                              Uploaded by {video.uploaderName} on{" "}
                              {video.createdAt
                                ? formatIndianDateWithTime(video.createdAt, true)
                                : "Audit date"}
                            </CardDescription>
                          </div>
                        </div>

                        <div className="flex items-center gap-2">
                          <Button
                            size="sm"
                            variant="outline"
                            className="h-7 text-xs gap-1"
                            onClick={() => handleDownload(video)}
                          >
                            <Download className="h-3 w-3" />
                            Download
                          </Button>
                          {!isReadOnly && (video.isOwner || isPM || isBusinessHead) && (
                            <Button
                              size="sm"
                              variant="destructive"
                              className="h-7 text-xs gap-1"
                              onClick={() => setMediaToDelete(video)}
                            >
                              <Trash2 className="h-3 w-3" />
                              Delete
                            </Button>
                          )}
                        </div>
                      </div>
                    </CardHeader>
                    <CardContent className="p-4 space-y-3">
                      <div className="max-w-xl mx-auto aspect-video rounded-lg overflow-hidden bg-black shadow-inner">
                        <video
                          src={resolveMediaUrl(video.mediaUrl, video.id)}
                          controls
                          playsInline
                          preload="metadata"
                          className="w-full h-full object-contain"
                        />
                      </div>

                      <div className="flex flex-wrap items-center justify-center gap-4 text-xs text-muted-foreground pt-1">
                        {video.durationSeconds && (
                          <span>
                            Duration:{" "}
                            <strong className="text-foreground">
                              {video.durationSeconds.toFixed(1)}s
                            </strong>
                          </span>
                        )}
                        {video.fileSizeBytes && (
                          <span>
                            Size:{" "}
                            <strong className="text-foreground">
                              {(video.fileSizeBytes / (1024 * 1024)).toFixed(1)} MB
                            </strong>
                          </span>
                        )}
                        <span>
                          Status:{" "}
                          <strong className="text-emerald-600">
                            Verified & Compressed
                          </strong>
                        </span>
                      </div>
                    </CardContent>
                  </Card>
                )
              )}
            </div>
          ) : !pendingVideo ? (
            <div className="flex flex-col items-center justify-center p-8 border border-dashed rounded-lg bg-muted/10 text-center space-y-2">
              <Video className="h-10 w-10 text-muted-foreground/60" />
              <p className="text-sm font-medium">No QC video uploaded yet</p>
            </div>
          ) : null}
        </TabsContent>
      </Tabs>

      {/* Lightbox Modal for Full-Size Image Preview */}
      <Dialog
        open={!!selectedImage}
        onOpenChange={(open) => {
          if (!open) {
            setSelectedImage(null);
            setLightboxRotation(0);
          }
        }}
      >
        <DialogContent className="max-w-3xl max-h-[90vh] p-4 flex flex-col">
          <DialogHeader className="pb-2 flex flex-row items-center justify-between">
            <div>
              <DialogTitle className="text-sm font-semibold">
                QC Photo Preview
              </DialogTitle>
              {selectedImage && (
                <DialogDescription className="text-xs">
                  Uploaded by {selectedImage.uploaderName} •{" "}
                  {selectedImage.createdAt
                    ? formatIndianDateWithTime(selectedImage.createdAt, true)
                    : ""}
                </DialogDescription>
              )}
            </div>
            <div className="flex items-center gap-1">
              <Button
                size="icon"
                variant="ghost"
                className="h-8 w-8"
                onClick={() => setLightboxRotation((prev) => (prev + 90) % 360)}
                title="Rotate image"
              >
                <RotateCcw className="h-4 w-4" />
              </Button>
              {selectedImage && (
                <Button
                  size="icon"
                  variant="ghost"
                  className="h-8 w-8"
                  onClick={() => handleDownload(selectedImage)}
                  title="Download image"
                >
                  <Download className="h-4 w-4" />
                </Button>
              )}
            </div>
          </DialogHeader>

          {selectedImage && (
            <div className="flex-1 min-h-[300px] flex items-center justify-center overflow-hidden bg-black/5 rounded-md p-2">
              <img
                src={resolveMediaUrl(selectedImage.mediaUrl, selectedImage.id)}
                alt="Full size QC Photo"
                className="max-h-[65vh] max-w-full object-contain transition-transform duration-200"
                style={{ transform: `rotate(${lightboxRotation}deg)` }}
              />
            </div>
          )}

          <DialogFooter className="pt-2 flex sm:justify-between items-center">
            {selectedImage && !isReadOnly && (selectedImage.isOwner || isPM || isBusinessHead) ? (
              <Button
                variant="destructive"
                size="sm"
                onClick={() => {
                  setMediaToDelete(selectedImage);
                }}
                className="text-xs h-8"
              >
                <Trash2 className="h-3.5 w-3.5 mr-1" />
                Delete Photo
              </Button>
            ) : (
              <div />
            )}
            <Button
              variant="outline"
              size="sm"
              onClick={() => setSelectedImage(null)}
              className="text-xs h-8"
            >
              Close
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* Delete Confirmation Modal */}
      <Dialog
        open={!!mediaToDelete}
        onOpenChange={(open) => !open && setMediaToDelete(null)}
      >
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2 text-destructive">
              <Trash2 className="h-5 w-5" />
              Delete {mediaToDelete?.mediaType === "VIDEO" ? "Video" : "Photo"}?
            </DialogTitle>
            <DialogDescription className="text-xs pt-1">
              Are you sure you want to delete this{" "}
              {mediaToDelete?.mediaType === "VIDEO" ? "video" : "photo"}? This
              action cannot be undone.
            </DialogDescription>
          </DialogHeader>
          <DialogFooter className="pt-2">
            <Button
              variant="outline"
              size="sm"
              onClick={() => setMediaToDelete(null)}
              disabled={deleting}
              className="h-8 text-xs"
            >
              Cancel
            </Button>
            <Button
              variant="destructive"
              size="sm"
              onClick={handleDeleteMedia}
              disabled={deleting}
              className="h-8 text-xs gap-1.5"
            >
              {deleting ? (
                <>
                  <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  Deleting...
                </>
              ) : (
                "Delete Permanently"
              )}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
};
