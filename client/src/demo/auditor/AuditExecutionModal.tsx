import { useState } from "react";
import {
  Dialog,
  DialogContent,
  DialogDescription,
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
import { CheckCircle2, FileCheck, Loader2, Store as StoreIcon, Upload, User } from "lucide-react";
import { format } from "date-fns";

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
  const [stockQty, setStockQty] = useState<string>(
    audit?.completed?.stockQty?.toString() ||
      audit?.stockQty?.toString() ||
      ""
  );
  const [stockValue, setStockValue] = useState<string>(
    audit?.completed?.stockValue?.toString() ||
      audit?.stockValue?.toString() ||
      ""
  );
  const [date, setDate] = useState<string>(
    audit?.completed?.date || format(new Date(), "yyyy-MM-dd")
  );
  const [notes, setNotes] = useState<string>(
    audit?.completed?.notes || ""
  );
  const [signOffFile, setSignOffFile] = useState<File | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!audit) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!stockQty || isNaN(Number(stockQty)) || Number(stockQty) < 0) {
      setError("Please enter a valid stock quantity.");
      return;
    }
    if (!stockValue || isNaN(Number(stockValue)) || Number(stockValue) < 0) {
      setError("Please enter a valid stock value.");
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const formData = new FormData();
      formData.append("stockQty", parseInt(stockQty, 10).toString());
      formData.append("stockValue", parseInt(stockValue, 10).toString());
      formData.append("date", date);
      if (notes.trim()) {
        formData.append("notes", notes.trim());
      }
      if (signOffFile) {
        formData.append("signOffCopy", signOffFile);
      }

      await httpClient(`${apiUrl}/auditor/audits/${audit.id}/complete`, {
        method: "POST",
        body: formData,
      });

      setSubmitting(false);
      onCompleted();
      onClose();
    } catch (err: unknown) {
      setSubmitting(false);
      setError(
        err instanceof Error
          ? err.message
          : "Failed to submit audit results. Please verify your data."
      );
    }
  };

  return (
    <Dialog open={isOpen} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-[540px] max-w-[calc(100vw-2rem)]">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <CheckCircle2 className="h-5 w-5 text-emerald-600" />
            Submit Audit Results & Record Stock
          </DialogTitle>
          <DialogDescription>
            Record physical inventory counts, attach the verified store sign-off document, and submit results for Project Manager review.
          </DialogDescription>
        </DialogHeader>

        {/* Audit Context Header */}
        <div className="bg-muted/40 p-3 rounded-md border space-y-2 text-xs">
          <div className="flex items-center justify-between">
            <span className="font-semibold text-sm flex items-center gap-1.5">
              <StoreIcon className="h-4 w-4 text-primary" />
              {audit.store?.name} ({audit.store?.code})
            </span>
            <Badge variant="outline" className="text-xs">
              {audit.store?.city?.name || "Store"}
            </Badge>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-muted-foreground pt-1 border-t border-muted">
            <div>
              <span>Client: </span>
              <span className="font-medium text-foreground">
                {audit.store?.brand?.client?.name || "Client"}
              </span>
            </div>
            <div>
              <span>Brand: </span>
              <span className="font-medium text-foreground">
                {audit.store?.brand?.name || "Brand"}
              </span>
            </div>
            {audit.projectManager && (
              <div className="sm:col-span-2 flex items-center gap-1 text-muted-foreground">
                <User className="h-3.5 w-3.5" />
                <span>Project Manager: </span>
                <span className="font-medium text-foreground">
                  {audit.projectManager.name} ({audit.projectManager.email})
                </span>
              </div>
            )}
          </div>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 pt-1">
          {error && (
            <div className="p-2.5 rounded bg-rose-50 border border-rose-200 text-rose-700 text-xs">
              {error}
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <Label htmlFor="stockQty" className="text-xs font-semibold">
                Counted Stock Quantity (units) *
              </Label>
              <Input
                id="stockQty"
                type="number"
                min="0"
                required
                placeholder="e.g. 450"
                value={stockQty}
                onChange={(e) => setStockQty(e.target.value)}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="stockValue" className="text-xs font-semibold">
                Counted Stock Value (₹ INR) *
              </Label>
              <Input
                id="stockValue"
                type="number"
                min="0"
                required
                placeholder="e.g. 250000"
                value={stockValue}
                onChange={(e) => setStockValue(e.target.value)}
              />
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="date" className="text-xs font-semibold">
              Date of Audit Completion *
            </Label>
            <Input
              id="date"
              type="date"
              required
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
          </div>

          <div className="space-y-1.5">
            <div className="flex items-center justify-between">
              <Label htmlFor="signOffCopy" className="text-xs font-semibold flex items-center gap-1.5">
                <Upload className="h-3.5 w-3.5 text-primary" />
                Store Manager Sign-off Copy (PDF or Image) *
              </Label>
              {audit?.completed?.signOffCopyUrl && (
                <a
                  href={audit.completed.signOffCopyUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-xs text-primary hover:underline inline-flex items-center gap-1"
                >
                  <FileCheck className="h-3 w-3" />
                  View Current
                </a>
              )}
            </div>
            <Input
              id="signOffCopy"
              type="file"
              accept=".pdf,image/png,image/jpeg,image/webp,image/jpg"
              required={!audit?.completed?.signOffCopyUrl}
              onChange={(e) => {
                if (e.target.files && e.target.files[0]) {
                  setSignOffFile(e.target.files[0]);
                } else {
                  setSignOffFile(null);
                }
              }}
              className="cursor-pointer text-xs"
            />
            <p className="text-[11px] text-muted-foreground">
              Upload the physically signed inventory count verification sheet from the store manager. Stored securely in MinIO.
            </p>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="notes" className="text-xs font-semibold">
              Auditor Remarks / Notes (Optional)
            </Label>
            <Textarea
              id="notes"
              rows={3}
              placeholder="e.g. 100% physical count completed. Verified with Store Manager Mr. Sharma. Slight carton damage observed in aisle 3."
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
            />
          </div>

          <DialogFooter className="pt-2">
            <Button
              type="button"
              variant="outline"
              onClick={onClose}
              disabled={submitting}
            >
              Cancel
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? (
                <>
                  <Loader2 className="h-4 w-4 mr-1.5 animate-spin" />
                  Submitting results...
                </>
              ) : (
                "Submit results"
              )}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
};
