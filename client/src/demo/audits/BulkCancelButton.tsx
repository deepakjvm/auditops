import * as React from "react";
import { useListContext, useResourceContext, useUnselectAll } from "ra-core";
import { Ban } from "lucide-react";
import { Button } from "@/components/ui/button";
import { CancelDialog } from "./CancelDialog";

export interface BulkCancelButtonProps {
  type?: "audit" | "proforma";
  label?: string;
  className?: string;
}

export const BulkCancelButton: React.FC<BulkCancelButtonProps> = ({
  type = "audit",
  label,
  className,
}) => {
  const resource = useResourceContext();
  const { selectedIds } = useListContext();
  const unselectAll = useUnselectAll(resource);
  const [open, setOpen] = React.useState(false);

  if (!selectedIds || selectedIds.length === 0) {
    return null;
  }

  const defaultLabel = type === "proforma" ? "Cancel order(s)" : "Cancel audit(s)";
  const buttonLabel = label ?? defaultLabel;

  return (
    <>
      <Button
        variant="destructive"
        size="sm"
        type="button"
        onClick={() => setOpen(true)}
        className={className}
      >
        <Ban className="size-4 mr-1.5" />
        {buttonLabel}
      </Button>

      <CancelDialog
        open={open}
        onClose={() => setOpen(false)}
        type={type}
        ids={selectedIds}
        onSuccess={() => {
          unselectAll();
          setOpen(false);
        }}
      />
    </>
  );
};
