import * as React from "react";
import { useNotify, useRefresh } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { RotateCcw, Loader2 } from "lucide-react";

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

export interface ResetToPendingDialogProps {
  open: boolean;
  onClose: () => void;
  auditIds: (number | string)[];
  onSuccess?: () => void;
}

export const ResetToPendingDialog: React.FC<ResetToPendingDialogProps> = ({
  open,
  onClose,
  auditIds,
  onSuccess,
}) => {
  const notify = useNotify();
  const refresh = useRefresh();
  const queryClient = useQueryClient();

  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (open) {
      setIsSubmitting(false);
    }
  }, [open]);

  const count = auditIds.length;
  const isMultiple = count > 1;

  const handleConfirm = async () => {
    if (count === 0) return;

    setIsSubmitting(true);

    try {
      if (count === 1) {
        await httpClient(`${apiUrl}/audits/cancelled/${auditIds[0]}/reset-to-pending`, {
          method: "PUT",
        });
      } else {
        await httpClient(`${apiUrl}/audits/cancelled/bulk-reset-to-pending`, {
          method: "PUT",
          body: JSON.stringify({ ids: auditIds }),
        });
      }

      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["audits/cancelled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/cancelled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unscheduled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/pending"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/pending/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
        queryClient.invalidateQueries({ queryKey: ["proformas"] }),
        queryClient.invalidateQueries({ queryKey: ["audits"] }),
        queryClient.invalidateQueries({ queryKey: ["auditDetails"] }),
      ]);

      notify(
        `${isMultiple ? `${count} audits` : "Audit"} reset to unscheduled successfully.`,
        { type: "info" }
      );
      refresh();
      onSuccess?.();
      onClose();
    } catch (err: any) {
      const msg =
        err?.message || err?.body?.message || "Failed to reset audit to unscheduled.";
      notify(msg, { type: "error" });
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={(val) => !val && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <RotateCcw className="h-5 w-5 text-primary" />
            Reset to Unscheduled
          </DialogTitle>
          <DialogDescription>
            Are you sure you want to reset{" "}
            {isMultiple ? `these ${count} cancelled audits` : "this cancelled audit"}{" "}
            to unscheduled? This will remove the cancellation record, clear any scheduled
            dates and assigned auditors, and return the audit to the unscheduled list.
          </DialogDescription>
        </DialogHeader>

        <DialogFooter className="gap-2 sm:gap-0">
          <Button
            variant="outline"
            onClick={onClose}
            disabled={isSubmitting}
            type="button"
          >
            Cancel
          </Button>
          <Button
            variant="default"
            onClick={handleConfirm}
            disabled={isSubmitting}
            type="button"
          >
            {isSubmitting && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
            Confirm Reset
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};
