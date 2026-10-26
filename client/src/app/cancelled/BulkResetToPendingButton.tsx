import * as React from "react";
import { useListContext, useResourceContext, useUnselectAll } from "ra-core";
import { RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ResetToPendingDialog } from "./ResetToPendingDialog";

export interface BulkResetToPendingButtonProps {
  label?: string;
  className?: string;
}

export const BulkResetToPendingButton: React.FC<BulkResetToPendingButtonProps> = ({
  label = "Reset to unscheduled",
  className,
}) => {
  const resource = useResourceContext();
  const { selectedIds } = useListContext();
  const unselectAll = useUnselectAll(resource);
  const [open, setOpen] = React.useState(false);

  if (!selectedIds || selectedIds.length === 0) {
    return null;
  }

  return (
    <>
      <Button
        variant="outline"
        size="sm"
        type="button"
        onClick={() => setOpen(true)}
        className={className}
      >
        <RotateCcw className="size-4 mr-1.5" />
        {label} ({selectedIds.length})
      </Button>

      <ResetToPendingDialog
        open={open}
        onClose={() => setOpen(false)}
        auditIds={selectedIds}
        onSuccess={() => {
          unselectAll();
          setOpen(false);
        }}
      />
    </>
  );
};
