import React, { useState, useRef, useEffect } from "react";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { apiUrl, httpClient } from "../dataProvider";
import {
  Camera,
  CheckCircle2,
  ExternalLink,
  Loader2,
  RotateCcw,
  Upload,
  X,
} from "lucide-react";
import { format, parseISO } from "date-fns";
import { useNotify } from "ra-core";
import { compressImageIfNeeded } from "@/lib/imageCompression";

export interface SelfieModalProps {
  audit: any | null;
  type: "reached" | "leaving";
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
}

export const SelfieModal: React.FC<SelfieModalProps> = ({
  audit,
  type,
  isOpen,
  onClose,
  onSuccess,
}) => {
  const notify = useNotify();
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [compressing, setCompressing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [isReplacing, setIsReplacing] = useState(false);

  const isReached = type === "reached";
  const title = isReached ? "Reached Store Selfie" : "Leaving Store Selfie";
  const existingUrl = isReached ? audit?.reachedSelfieUrl : audit?.leavingSelfieUrl;
  const existingAt = isReached ? audit?.reachedAt : audit?.leavingAt;

  useEffect(() => {
    if (isOpen) {
      setSelectedFile(null);
      setPreviewUrl(null);
      setError(null);
      setIsReplacing(false);
    }
  }, [isOpen, audit?.id, type]);

  useEffect(() => {
    return () => {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  if (!audit) return null;

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (file) {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
      setCompressing(true);
      setError(null);
      try {
        const fileToUse = await compressImageIfNeeded(file);
        setSelectedFile(fileToUse);
        setPreviewUrl(URL.createObjectURL(fileToUse));
      } catch (err: any) {
        setError(err?.message || "Failed to process photo");
      } finally {
        setCompressing(false);
      }
    }
  };

  const handleCancelSelection = () => {
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
    }
    setSelectedFile(null);
    setPreviewUrl(null);
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
    if (existingUrl) {
      setIsReplacing(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedFile || !audit.id) return;

    setSubmitting(true);
    setError(null);

    try {
      const fileToUpload = await compressImageIfNeeded(selectedFile);
      const formData = new FormData();
      formData.append("file", fileToUpload);

      await httpClient(`${apiUrl}/auditor/audits/${audit.id}/selfie?type=${type}`, {
        method: "POST",
        body: formData,
      });

      notify(
        `${isReached ? "Reached" : "Leaving"} selfie uploaded successfully!`,
        { type: "info" }
      );
      setSubmitting(false);
      onSuccess();
      onClose();
    } catch (err: any) {
      setSubmitting(false);
      setError(
        err?.message ||
          `Failed to upload ${isReached ? "reached" : "leaving"} selfie. Please try again.`
      );
    }
  };

  const formatTimestamp = (dateStr?: string | null) => {
    if (!dateStr) return "-";
    try {
      return format(parseISO(dateStr), "dd MMM yyyy, hh:mm a");
    } catch {
      return dateStr;
    }
  };

  return (
    <Dialog open={isOpen} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <div className="flex items-center gap-2">
            <div
              className={`p-2 rounded-full ${
                isReached
                  ? "bg-emerald-100 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300"
                  : "bg-purple-100 text-purple-700 dark:bg-purple-950 dark:text-purple-300"
              }`}
            >
              <Camera className="h-5 w-5" />
            </div>
            <div>
              <DialogTitle className="text-lg font-semibold">{title}</DialogTitle>
              <DialogDescription className="text-xs text-muted-foreground">
                {audit.store?.name} {audit.store?.code ? `(${audit.store.code})` : ""}
              </DialogDescription>
            </div>
          </div>
        </DialogHeader>

        <form onSubmit={handleSubmit} className="space-y-4">
          <input
            type="file"
            accept="image/*"
            capture="user"
            ref={fileInputRef}
            onChange={handleFileChange}
            className="hidden"
          />

          {error && (
            <div className="p-2.5 text-xs text-destructive bg-destructive/10 rounded-md border border-destructive/20 font-medium">
              {error}
            </div>
          )}

          {/* If there's an existing selfie and we are not in replace mode */}
          {existingUrl && !isReplacing && !selectedFile ? (
            <div className="space-y-3">
              <div className="flex items-center justify-between text-xs bg-muted/50 p-2.5 rounded-lg border">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                  <div>
                    <span className="font-semibold block">Selfie Recorded</span>
                    <span className="text-muted-foreground text-[11px]">
                      {formatTimestamp(existingAt)}
                    </span>
                  </div>
                </div>
                <a
                  href={existingUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="text-primary hover:underline text-xs flex items-center gap-1 font-medium"
                >
                  <span>View Original</span>
                  <ExternalLink className="h-3 w-3" />
                </a>
              </div>

              <div className="relative rounded-lg overflow-hidden border bg-muted/20 flex items-center justify-center max-h-64">
                <img
                  src={existingUrl}
                  alt={`${type} selfie`}
                  className="object-contain max-h-60 w-full"
                />
              </div>

              <Button
                type="button"
                variant="outline"
                className="w-full text-xs gap-1.5 cursor-pointer"
                onClick={() => {
                  setIsReplacing(true);
                  fileInputRef.current?.click();
                }}
              >
                <RotateCcw className="h-3.5 w-3.5" />
                <span>Retake / Update Selfie</span>
              </Button>
            </div>
          ) : compressing ? (
            <div className="flex flex-col items-center justify-center p-8 border rounded-xl bg-muted/10 gap-3">
              <Loader2 className="h-8 w-8 animate-spin text-primary" />
              <div className="text-center space-y-1">
                <span className="text-sm font-semibold block">Compressing Photo...</span>
                <span className="text-xs text-muted-foreground block">
                  Optimizing photo to meet maximum file size limit
                </span>
              </div>
            </div>
          ) : selectedFile && previewUrl ? (
            <div className="space-y-3">
              <div className="relative rounded-lg overflow-hidden border bg-muted/20 flex items-center justify-center max-h-64">
                <img
                  src={previewUrl}
                  alt="Selfie preview"
                  className="object-contain max-h-60 w-full"
                />
              </div>
              <div className="flex items-center justify-between text-xs text-muted-foreground px-1">
                <span className="truncate max-w-[200px]">{selectedFile.name}</span>
                <span>{(selectedFile.size / 1024).toFixed(1)} KB</span>
              </div>
              <div className="flex gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="w-full text-xs gap-1.5 cursor-pointer"
                  onClick={() => fileInputRef.current?.click()}
                  disabled={compressing || submitting}
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  <span>Choose Different Photo</span>
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="text-xs text-muted-foreground cursor-pointer"
                  onClick={handleCancelSelection}
                  disabled={compressing || submitting}
                >
                  <X className="h-4 w-4" />
                </Button>
              </div>
            </div>
          ) : (
            <div className="space-y-3">
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="w-full border-2 border-dashed border-muted-foreground/30 hover:border-primary/60 rounded-xl p-8 flex flex-col items-center justify-center gap-3 transition-colors cursor-pointer bg-muted/10 hover:bg-muted/30"
              >
                <div className="p-3 rounded-full bg-primary/10 text-primary">
                  <Camera className="h-8 w-8" />
                </div>
                <div className="text-center space-y-1">
                  <span className="text-sm font-semibold block">
                    Take Selfie or Choose Photo
                  </span>
                  <span className="text-xs text-muted-foreground block">
                    Opens camera on mobile or allows photo upload
                  </span>
                </div>
              </button>
            </div>
          )}

          <DialogFooter className="gap-2 sm:gap-0 mt-4">
            <Button
              type="button"
              variant="outline"
              onClick={onClose}
              disabled={submitting || compressing}
            >
              Close
            </Button>
            {selectedFile && (
              <Button
                type="submit"
                disabled={submitting || compressing}
                className={
                  isReached
                    ? "bg-emerald-600 hover:bg-emerald-700 text-white"
                    : "bg-purple-600 hover:bg-purple-700 text-white"
                }
              >
                {submitting ? (
                  <>
                    <Loader2 className="h-4 w-4 mr-1.5 animate-spin" />
                    Uploading selfie...
                  </>
                ) : (
                  <>
                    <Upload className="h-4 w-4 mr-1.5" />
                    <span>Upload {isReached ? "Reached" : "Leaving"} Selfie</span>
                  </>
                )}
              </Button>
            )}
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
};
