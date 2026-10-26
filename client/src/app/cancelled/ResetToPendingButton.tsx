import * as React from "react";
import { RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ResetToPendingDialog } from "./ResetToPendingDialog";

export interface ResetToPendingButtonProps {
  auditId: number | string;
  onSuccess?: () => void;
}

export const ResetToPendingButton: React.FC<ResetToPendingButtonProps> = ({
  auditId,
  onSuccess,
}) => {
  const [open, setOpen] = React.useState(false);

  return (
    <>
      <Button
        variant="ghost"
        size="sm"
        type="button"
        className="h-8 px-2 text-xs text-muted-foreground hover:text-foreground hover:bg-muted cursor-pointer"
        onClick={(e) => {
          e.stopPropagation();
          setOpen(true);
        }}
        title="Reset to unscheduled"
      >
        <RotateCcw className="h-3.5 w-3.5 mr-1 text-primary" />
        Reset to unscheduled
      </Button>

      <ResetToPendingDialog
        open={open}
        onClose={() => setOpen(false)}
        auditIds={[auditId]}
        onSuccess={() => {
          setOpen(false);
          onSuccess?.();
        }}
      />
    </>
  );
};
