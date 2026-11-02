import * as React from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Trash2, AlertTriangle, Loader2 } from "lucide-react";
import { toast } from "sonner";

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

export interface DeleteAuditDialogProps {
  open: boolean;
  onClose: () => void;
  ids: (number | string)[];
  onSuccess?: () => void;
}

export const DeleteAuditDialog: React.FC<DeleteAuditDialogProps> = ({
  open,
  onClose,
  ids,
  onSuccess,
}) => {
  const queryClient = useQueryClient();
  const [isDeleting, setIsDeleting] = React.useState(false);

  const count = ids.length;

  const handleDelete = async () => {
    if (ids.length === 0) return;
    setIsDeleting(true);
    try {
      if (ids.length === 1) {
        await httpClient(`${apiUrl}/audits/${ids[0]}`, {
          method: "DELETE",
        });
      } else {
        await httpClient(`${apiUrl}/audits`, {
          method: "DELETE",
          body: JSON.stringify({ ids }),
        });
      }

      toast.success(
        count === 1
          ? `Audit #${ids[0]} deleted successfully.`
          : `${count} audits deleted successfully.`
      );

      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["audits"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/upcoming"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/in-review"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/completed"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/cancelled"] }),
        queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
        queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
      ]);

      onSuccess?.();
      onClose();
    } catch (err: any) {
      toast.error(err?.message || "Failed to delete audit(s)");
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={(val) => !val && onClose()}>
      <DialogContent className="sm:max-w-[425px]">
        <DialogHeader>
          <div className="flex items-center gap-2 text-destructive mb-1">
            <AlertTriangle className="size-5 shrink-0" />
            <DialogTitle className="text-lg">
              {count === 1 ? "Delete Audit" : `Delete ${count} Audits`}
            </DialogTitle>
          </div>
          <DialogDescription className="text-xs text-muted-foreground pt-1">
            Are you sure you want to permanently delete{" "}
            {count === 1 ? (
              <span className="font-semibold text-foreground">Audit #{ids[0]}</span>
            ) : (
              <span className="font-semibold text-foreground">{count} audits</span>
            )}
            ? All assignments, checklists, and records associated with{" "}
            {count === 1 ? "this audit" : "these audits"} will be permanently removed. This action
            cannot be undone.
          </DialogDescription>
        </DialogHeader>

        <DialogFooter className="gap-2 sm:gap-0 pt-4 border-t">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onClose}
            disabled={isDeleting}
            className="text-xs"
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="destructive"
            size="sm"
            onClick={handleDelete}
            disabled={isDeleting || count === 0}
            className="text-xs gap-1.5"
          >
            {isDeleting ? (
              <>
                <Loader2 className="size-3.5 animate-spin" />
                Deleting...
              </>
            ) : (
              <>
                <Trash2 className="size-3.5" />
                Delete {count === 1 ? "Audit" : `${count} Audits`}
              </>
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};
