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
  DialogFooter,
} from "@/components/ui/dialog";
import { format } from "date-fns";
import { toast } from "sonner";
import { apiUrl, httpClient } from "../../dataProvider";
import {
  compressImageIfNeeded,
  MAX_FILE_UPLOAD_SIZE_BYTES,
  MAX_FILE_UPLOAD_SIZE_MB,
} from "@/lib/imageCompression";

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
}

export const AuditorSelfiePage = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const queryClient = useQueryClient();

  const initialTab =
    searchParams.get("type") === "checkout" || searchParams.get("type") === "leaving"
      ? "checkout"
      : "checkin";

  const [activeTab, setActiveTab] = useState<string>(initialTab);
  const [uploading, setUploading] = useState<boolean>(false);
  const [compressing, setCompressing] = useState<boolean>(false);
  const [previewImage, setPreviewImage] = useState<string | null>(null);
  const [selfieToDelete, setSelfieToDelete] = useState<SelfieItem | null>(null);
  const [deleting, setDeleting] = useState<boolean>(false);

  const checkInInputRef = useRef<HTMLInputElement>(null);
  const checkOutInputRef = useRef<HTMLInputElement>(null);

  const { data, isLoading, isError, refetch } = useQuery<AuditSelfiesResponse>({
    queryKey: ["auditSelfies", id],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/audits/${id}/selfies`);
      return json;
    },
    enabled: !!id,
  });

  const checkInCount = data?.checkInSelfies?.length || 0;
  const checkOutCount = data?.checkOutSelfies?.length || 0;
  const maxLimit = data?.maxAllowedPerType || 5;

  const handleUploadButtonClick = (type: "checkin" | "checkout") => {
    const currentCount = type === "checkin" ? checkInCount : checkOutCount;
    if (currentCount >= maxLimit) {
      toast.error(
        `Maximum 5 ${type === "checkin" ? "check-in" : "check-out"} photos allowed per audit.`
      );
      return;
    }
    if (type === "checkin") {
      checkInInputRef.current?.click();
    } else {
      checkOutInputRef.current?.click();
    }
  };

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>, type: string) => {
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

    try {
      setCompressing(true);
      const processedFile = await compressImageIfNeeded(file);
      setCompressing(false);
      setUploading(true);

      const formData = new FormData();
      formData.append("file", processedFile);

      await httpClient(`${apiUrl}/auditor/audits/${id}/selfies?type=${type}`, {
        method: "POST",
        body: formData,
      });

      toast.success(
        `${type === "checkin" ? "Check-in" : "Check-out"} selfie uploaded successfully!`
      );
      await queryClient.invalidateQueries({ queryKey: ["auditSelfies", id] });
      await queryClient.invalidateQueries({ queryKey: ["audits"] });
      await queryClient.invalidateQueries({ queryKey: ["auditor"] });
    } catch (err: any) {
      toast.error(err?.message || `Failed to upload ${type} selfie. Please try again.`);
    } finally {
      setCompressing(false);
      setUploading(false);
      e.target.value = "";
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
      await queryClient.invalidateQueries({ queryKey: ["auditSelfies", id] });
      await queryClient.invalidateQueries({ queryKey: ["audits"] });
      await queryClient.invalidateQueries({ queryKey: ["auditor"] });
    } catch (err: any) {
      toast.error(err?.message || "Failed to delete selfie.");
    } finally {
      setDeleting(false);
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
        <Button variant="outline" size="sm" onClick={() => navigate(-1)} className="gap-1.5">
          <ArrowLeft className="size-4" />
          Back
        </Button>
        <Card className="border-destructive/40 bg-destructive/5 text-center p-6">
          <CardContent className="space-y-3">
            <h3 className="text-base font-semibold text-destructive">Failed to load selfies</h3>
            <p className="text-xs text-muted-foreground">
              Could not retrieve selfies for this audit. You may not be assigned or the audit does not exist.
            </p>
            <Button variant="outline" size="sm" onClick={() => refetch()}>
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
        {selfies.map((selfie) => (
          <Card key={selfie.id} className="overflow-hidden border group relative">
            <div className="aspect-[4/3] bg-muted relative overflow-hidden flex items-center justify-center">
              <img
                src={selfie.selfieUrl}
                alt={`${typeName} selfie`}
                className="w-full h-full object-cover transition-transform group-hover:scale-105"
              />
              <button
                type="button"
                onClick={() => setPreviewImage(selfie.selfieUrl)}
                className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center text-white cursor-pointer"
                title="View full size"
              >
                <Eye className="size-6 drop-shadow" />
              </button>
            </div>
            <CardContent className="p-3 space-y-2 text-xs">
              <div className="flex items-center justify-between gap-1">
                <span className="font-semibold text-foreground flex items-center gap-1 truncate" title={selfie.uploaderName}>
                  <User className="size-3 text-muted-foreground shrink-0" />
                  {selfie.uploaderName}
                </span>
                {selfie.isOwner && (
                  <Badge variant="secondary" className="text-[10px] bg-blue-100 text-blue-800 dark:bg-blue-900/50 dark:text-blue-300">
                    You
                  </Badge>
                )}
              </div>

              <div className="flex items-center justify-between text-[11px] text-muted-foreground pt-1 border-t">
                <span>
                  {selfie.createdAt
                    ? format(new Date(selfie.createdAt), "hh:mm a, dd MMM")
                    : "Recently"}
                </span>

                {selfie.isOwner && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="h-6 w-6 p-0 text-destructive hover:bg-destructive/10"
                    onClick={() => setSelfieToDelete(selfie)}
                    title="Delete your selfie"
                  >
                    <Trash2 className="size-3.5" />
                  </Button>
                )}
              </div>
            </CardContent>
          </Card>
        ))}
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
          onClick={() => navigate(-1)}
          className="gap-1.5 cursor-pointer text-xs"
        >
          <ArrowLeft className="size-3.5" />
          Back to Audits
        </Button>
        <div className="flex items-center gap-2">
          {data.canComplete && (
            <Badge className="bg-emerald-600 text-white gap-1 text-xs">
              <CheckCircle2 className="size-3.5" />
              Ready for Report Submission
            </Badge>
          )}
        </div>
      </div>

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
                <div>
                  <input
                    ref={checkInInputRef}
                    type="file"
                    accept="image/*"
                    capture="user"
                    disabled={uploading || compressing}
                    className="hidden"
                    onChange={(e) => handleFileUpload(e, "checkin")}
                  />
                  <Button
                    type="button"
                    size="sm"
                    disabled={uploading || compressing}
                    onClick={() => handleUploadButtonClick("checkin")}
                    className="bg-blue-600 hover:bg-blue-700 text-white cursor-pointer gap-1.5 text-xs h-8"
                  >
                    {uploading || compressing ? (
                      <>
                        <Loader2 className="size-3.5 animate-spin" />
                        {compressing ? "Optimizing..." : "Uploading..."}
                      </>
                    ) : (
                      <>
                        <Upload className="size-3.5" />
                        Upload Check-in Selfie
                      </>
                    )}
                  </Button>
                </div>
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
                <div>
                  <input
                    ref={checkOutInputRef}
                    type="file"
                    accept="image/*"
                    capture="user"
                    disabled={uploading || compressing}
                    className="hidden"
                    onChange={(e) => handleFileUpload(e, "checkout")}
                  />
                  <Button
                    type="button"
                    size="sm"
                    disabled={uploading || compressing}
                    onClick={() => handleUploadButtonClick("checkout")}
                    className="bg-purple-600 hover:bg-purple-700 text-white cursor-pointer gap-1.5 text-xs h-8"
                  >
                    {uploading || compressing ? (
                      <>
                        <Loader2 className="size-3.5 animate-spin" />
                        {compressing ? "Optimizing..." : "Uploading..."}
                      </>
                    ) : (
                      <>
                        <Upload className="size-3.5" />
                        Upload Check-out Selfie
                      </>
                    )}
                  </Button>
                </div>
              </div>
            </CardHeader>
            <CardContent>
              {renderSelfieGrid(data.checkOutSelfies, "check-out")}
            </CardContent>
          </Card>
        </TabsContent>
      </Tabs>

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
                <img src={selfieToDelete.selfieUrl} alt="thumbnail" className="size-10 rounded object-cover" />
                <div>
                  <span className="font-medium text-foreground block">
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
            >
              Cancel
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              onClick={handleDeleteSelfie}
              disabled={deleting}
              className="gap-1.5"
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

      {/* Image Preview Lightbox Dialog */}
      <Dialog open={!!previewImage} onOpenChange={(open) => !open && setPreviewImage(null)}>
        <DialogContent className="max-w-[90vw] max-h-[90vh] p-1 bg-black/90 border-none flex items-center justify-center">
          {previewImage && (
            <img
              src={previewImage}
              alt="Full size selfie preview"
              className="max-w-full max-h-[85vh] object-contain rounded"
            />
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
};

export default AuditorSelfiePage;
