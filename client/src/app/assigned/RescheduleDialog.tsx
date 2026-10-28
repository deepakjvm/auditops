import * as React from "react";
import { format, parseISO } from "date-fns";
import {
  useDataProvider,
  useListContext,
  useNotify,
  useRefresh,
} from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, CalendarClock } from "lucide-react";

import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import { Audit, AuditDetailResponse } from "../types";

export interface RescheduleDialogProps {
  open: boolean;
  onClose: () => void;
  audit?: Audit | AuditDetailResponse | null;
  auditIds?: (number | string)[];
  audits?: (Audit | AuditDetailResponse)[];
  resource?: string;
  onSuccess?: () => void;
}

export const RescheduleDialog: React.FC<RescheduleDialogProps> = ({
  open,
  onClose,
  audit,
  auditIds,
  audits,
  resource = "audits/assigned",
  onSuccess,
}) => {
  const dataProvider = useDataProvider();
  const queryClient = useQueryClient();
  const notify = useNotify();
  const refresh = useRefresh();

  const [selectedDate, setSelectedDate] = React.useState<Date | undefined>(
    undefined,
  );
  const [reason, setReason] = React.useState("");
  const [reasonTouched, setReasonTouched] = React.useState(false);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  const effectiveIds = React.useMemo(() => {
    if (auditIds && auditIds.length > 0) return auditIds;
    if (audits && audits.length > 0) return audits.map((a) => a.id);
    if (audit?.id) return [audit.id];
    return [];
  }, [auditIds, audits, audit]);

  const effectiveAudits = React.useMemo(() => {
    if (audits && audits.length > 0) return audits;
    if (audit) return [audit];
    return [];
  }, [audits, audit]);

  const isBulk = effectiveIds.length > 1;
  const targetAudit = effectiveAudits[0] || audit;

  const trimmedReason = reason.trim();
  const reasonError =
    reasonTouched && !trimmedReason ? "Reason for rescheduling is required" : "";

  React.useEffect(() => {
    if (open) {
      setSelectedDate(undefined);
      setReason("");
      setReasonTouched(false);
      setIsSubmitting(false);
    }
  }, [open]);

  const handleConfirm = async () => {
    if (!selectedDate || !trimmedReason || effectiveIds.length === 0) {
      setReasonTouched(true);
      return;
    }
    setIsSubmitting(true);
    const dateStr = format(selectedDate, "yyyy-MM-dd");

    try {
      if (effectiveIds.length === 1) {
        await dataProvider.update(resource, {
          id: effectiveIds[0],
          data: { scheduledDate: dateStr, reason: trimmedReason },
          previousData: targetAudit,
        });
      } else {
        await dataProvider.updateMany(resource, {
          ids: effectiveIds,
          data: { scheduledDate: dateStr, reason: trimmedReason },
        });
      }

      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
        queryClient.invalidateQueries({
          queryKey: ["audits/assigned/groupedByClient"],
        }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
        queryClient.invalidateQueries({
          queryKey: ["audits/unassigned/groupedByClient"],
        }),
        queryClient.invalidateQueries({
          queryKey: ["audits/unassigned", "missedCount"],
        }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] }),
        queryClient.invalidateQueries({
          queryKey: ["audits/scheduled/groupedByClient"],
        }),
        queryClient.invalidateQueries({
          queryKey: ["audits/scheduled", "missedCount"],
        }),
        queryClient.invalidateQueries({ queryKey: ["audits"] }),
        queryClient.invalidateQueries({ queryKey: ["auditDetails"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/reschedulings"] }),
        queryClient.invalidateQueries({ queryKey: ["reschedulings"] }),
      ]);

      notify(
        effectiveIds.length === 1
          ? `Audit rescheduled to ${format(selectedDate, "dd MMM yyyy")}.`
          : `${effectiveIds.length} audits rescheduled.`,
        { type: "info" },
      );

      refresh();
      onSuccess?.();
      onClose();
    } catch (error: any) {
      notify(error?.message || "Failed to reschedule audit", { type: "error" });
    } finally {
      setIsSubmitting(false);
    }
  };

  const currentScheduledDate = targetAudit?.scheduledDate
    ? typeof targetAudit.scheduledDate === "string"
      ? parseISO(targetAudit.scheduledDate)
      : new Date(targetAudit.scheduledDate)
    : undefined;

  return (
    <Dialog open={open} onOpenChange={(val) => !val && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <CalendarClock className="h-5 w-5 text-primary" />
            {isBulk
              ? `Reschedule ${effectiveIds.length} Audits`
              : `Reschedule Audit #${targetAudit?.id ?? ""}`}
          </DialogTitle>
          <DialogDescription>
            {isBulk
              ? `Pick a new audit date for the ${effectiveIds.length} selected audits.`
              : `Pick a new audit date for ${targetAudit?.store?.name ?? "this audit"}.`}
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4 py-1">
          {/* Prominent warning alert */}
          {
            <Alert
              variant="destructive"
              className="border-amber-400 bg-amber-50 text-amber-950 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-200"
            >
              <AlertTriangle className="h-4 w-4 text-amber-600 dark:text-amber-400" />
              <AlertTitle className="font-semibold text-amber-900 dark:text-amber-100">
                Auditors will be unassigned
              </AlertTitle>
              <AlertDescription className="text-xs text-amber-850 dark:text-amber-200/90 leading-relaxed mt-1">
                {isBulk
                  ? 'The audits will be moved to Unassigned Audits.'
                  : 'The audit will be moved to Unassigned Audits.'}
              </AlertDescription>
            </Alert>
          }

          {/* Single audit summary */}
          {!isBulk && targetAudit && (
            <div className="rounded-md border bg-muted/40 p-3 text-xs space-y-1.5 text-muted-foreground">
              <div className="flex justify-between">
                <span className="font-medium text-foreground">
                  Current date:
                </span>
                <span>
                  {currentScheduledDate
                    ? format(currentScheduledDate, "dd MMM yyyy")
                    : "-"}
                </span>
              </div>
              {targetAudit.assignedEmps &&
                targetAudit.assignedEmps.length > 0 && (
                  <div className="flex justify-between gap-2">
                    <span className="font-medium text-foreground shrink-0">
                      Employees:
                    </span>
                    <span className="text-right truncate">
                      {targetAudit.assignedEmps
                        .map((ae: any) => ae.employee?.name)
                        .filter(Boolean)
                        .join(", ")}
                    </span>
                  </div>
                )}
              {targetAudit.vendor?.name && (
                <div className="flex justify-between gap-2">
                  <span className="font-medium text-foreground shrink-0">
                    Vendor:
                  </span>
                  <span className="text-right truncate">
                    {targetAudit.vendor.name}
                  </span>
                </div>
              )}
              {targetAudit.assignedVars &&
                targetAudit.assignedVars.length > 0 && (
                  <div className="flex justify-between gap-2">
                    <span className="font-medium text-foreground shrink-0">
                      Vendor agents:
                    </span>
                    <span className="text-right truncate">
                      {targetAudit.assignedVars
                        .map((av: any) => av.variable?.name)
                        .filter(Boolean)
                        .join(", ")}
                    </span>
                  </div>
                )}
            </div>
          )}

          {/* Calendar picker */}
          <div className="space-y-2">
            <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground block text-center">
              Select new audit date
            </label>
            <div className="flex justify-center border rounded-md p-1 bg-card">
              <Calendar
                mode="single"
                selected={selectedDate}
                onSelect={setSelectedDate}
                disabled={(date) =>
                  date <= new Date(new Date().setHours(0, 0, 0, 0))
                }
              />
            </div>
            {selectedDate && (
              <div className="text-center text-xs font-medium text-primary">
                New date: {format(selectedDate, "EEEE, dd MMMM yyyy")}
              </div>
            )}
          </div>

          {/* Reason for rescheduling */}
          <div className="space-y-1.5">
            <label className="text-xs font-semibold text-foreground flex items-center justify-between">
              <span>
                Reason for rescheduling <span className="text-destructive">*</span>
              </span>
            </label>
            <textarea
              className="w-full text-xs rounded-md border border-input bg-background p-2.5 focus:outline-none focus:ring-1 focus:ring-primary min-h-[65px] resize-none"
              placeholder="Provide a reason for rescheduling..."
              value={reason}
              onChange={(e) => {
                setReason(e.target.value);
                if (!reasonTouched) setReasonTouched(true);
              }}
              onBlur={() => setReasonTouched(true)}
            />
            {reasonError && (
              <p className="text-[11px] text-destructive font-medium">{reasonError}</p>
            )}
          </div>
        </div>

        <DialogFooter className="gap-2 sm:gap-0">
          <Button variant="outline" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button
            variant="destructive"
            onClick={handleConfirm}
            disabled={!selectedDate || !trimmedReason || isSubmitting}
            className="cursor-pointer font-medium"
          >
            {isSubmitting ? "Rescheduling..." : "Confirm & Reschedule"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export const BulkRescheduleButton = ({
  onReschedule,
}: {
  onReschedule: (ids: (number | string)[], records: any[]) => void;
}) => {
  const { selectedIds, data } = useListContext();
  return (
    <Button
      variant="outline"
      size="sm"
      className="cursor-pointer"
      onClick={() => {
        const selectedRecords = (data || []).filter((r: any) =>
          selectedIds.includes(r.id),
        );
        onReschedule(selectedIds, selectedRecords);
      }}
    >
      <CalendarClock className="h-4 w-4 mr-1" />
      Reschedule
    </Button>
  );
};
