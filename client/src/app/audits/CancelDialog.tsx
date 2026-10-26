import * as React from "react";
import { useNotify, useRefresh } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, Loader2 } from "lucide-react";

import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { Label } from "@/components/ui/label";
import { apiUrl, httpClient } from "../dataProvider";

export interface CancelDialogProps {
  open: boolean;
  onClose: () => void;
  type: "audit" | "proforma";
  ids: (number | string)[];
  onSuccess?: () => void;
}

export const CancelDialog: React.FC<CancelDialogProps> = ({
  open,
  onClose,
  type,
  ids,
  onSuccess,
}) => {
  const notify = useNotify();
  const refresh = useRefresh();
  const queryClient = useQueryClient();

  const [reason, setReason] = React.useState("");
  const [isSubmitting, setIsSubmitting] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (open) {
      setReason("");
      setError(null);
      setIsSubmitting(false);
    }
  }, [open]);

  const count = ids.length;
  const isMultiple = count > 1;
  const itemLabel =
    type === "proforma"
      ? isMultiple
        ? "orders"
        : "order"
      : isMultiple
      ? "audits"
      : "audit";
  const titleLabel =
    type === "proforma"
      ? isMultiple
        ? "Orders"
        : "Order"
      : isMultiple
      ? "Audits"
      : "Audit";

  const handleConfirm = async () => {
    if (!reason.trim()) {
      setError("Please provide a reason for cancellation.");
      return;
    }

    setIsSubmitting(true);
    setError(null);

    try {
      const url =
        type === "proforma"
          ? `${apiUrl}/proformas/bulk-cancel`
          : `${apiUrl}/audits/bulk-cancel`;
      await httpClient(url, {
        method: "PUT",
        body: JSON.stringify({
          ids,
          reason: reason.trim(),
        }),
      });

      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unscheduled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/pending"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/pending/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/cancelled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/cancelled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["proformas"] }),
        queryClient.invalidateQueries({ queryKey: ["proformas/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits"] }),
        queryClient.invalidateQueries({ queryKey: ["auditDetails"] }),
      ]);

      notify(`${count} ${itemLabel} cancelled successfully.`, { type: "info" });
      refresh();
      onSuccess?.();
      onClose();
    } catch (err: any) {
      const msg = err?.message || err?.body?.message || `Failed to cancel ${itemLabel}`;
      setError(msg);
      notify(msg, { type: "error" });
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={(val) => !val && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2 text-destructive">
            <AlertTriangle className="h-5 w-5" />
            Cancel {titleLabel}
          </DialogTitle>
          <DialogDescription>
            Are you sure you want to cancel{" "}
            {isMultiple ? `these ${count} ${itemLabel}` : `this ${itemLabel}`}?
            Please provide a cancellation reason.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-3 py-2">
          <div className="space-y-1.5">
            <Label htmlFor="cancel-reason">
              Reason for cancellation <span className="text-destructive">*</span>
            </Label>
            <Textarea
              id="cancel-reason"
              placeholder="e.g., Client requested cancellation, store closed, etc."
              value={reason}
              onChange={(e) => {
                setReason(e.target.value);
                if (error) setError(null);
              }}
              rows={3}
              autoFocus
            />
            {error && <p className="text-xs text-destructive">{error}</p>}
          </div>
        </div>

        <DialogFooter className="gap-2 sm:gap-0">
          <Button
            variant="outline"
            onClick={onClose}
            disabled={isSubmitting}
            type="button"
          >
            Back
          </Button>
          <Button
            variant="destructive"
            onClick={handleConfirm}
            disabled={isSubmitting || !reason.trim()}
            type="button"
          >
            {isSubmitting && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
            {type === "proforma" ? "Cancel order(s)" : "Cancel audit(s)"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};
