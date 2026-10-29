import { useState, useMemo } from "react";
import { format, parseISO } from "date-fns";
import { Calendar as CalendarIcon } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Calendar } from "@/components/ui/calendar";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { cn } from "@/lib/utils";
import { getScheduledDaysDiff } from "../scheduled/scheduledUtils";
import { stopCellEvent } from "./AuditorAndFreelancerCells";
import type { Audit } from "../types";

const formatDate = (val: string | null | undefined) => {
  if (!val) return "-";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

const isMissedAudit = (audit: Audit): boolean => {
  const s = audit.status?.toLowerCase();
  if (s === "completed" || s === "cancelled" || s === "in_review" || s === "in-review") {
    return false;
  }
  if (!audit.scheduledDate) return false;
  const todayStr = format(new Date(), "yyyy-MM-dd");
  if (audit.scheduledDate < todayStr) return true;
  if (audit.scheduledDate === todayStr && audit.timeFrom) {
    const nowTimeStr = format(new Date(), "HH:mm:ss");
    return nowTimeStr >= audit.timeFrom;
  }
  return s === "missed";
};

interface AuditDateCellProps {
  record?: Audit;
  onUpdateDate: (auditId: number, dateStr: string, reason?: string) => Promise<void>;
  isUpdating?: boolean;
}

export const AuditDateCell = ({
  record,
  onUpdateDate,
  isUpdating = false,
}: AuditDateCellProps) => {
  const [open, setOpen] = useState(false);
  const [selectedDate, setSelectedDate] = useState<Date | undefined>(undefined);
  const [reason, setReason] = useState("");

  const isEditable = useMemo(() => {
    if (!record) return false;
    const s = record.status?.toLowerCase();
    if (
      s === "completed" ||
      s === "cancelled" ||
      s === "in_review" ||
      s === "in-review" ||
      s === "inreview"
    ) {
      return false;
    }
    return true;
  }, [record]);

  if (!record) return null;

  const isRescheduling = Boolean(record.scheduledDate);
  const dateStr = record.scheduledDate ? formatDate(record.scheduledDate) : null;
  const diff = getScheduledDaysDiff(record.scheduledDate);
  const isMissed = isMissedAudit(record);
  const isAssigned = record.status?.toLowerCase() === "assigned";

  // If not editable (e.g. completed, cancelled, in-review), render static
  if (!isEditable) {
    if (!dateStr) return <span className="text-muted-foreground">-</span>;
    return <span className="text-xs text-muted-foreground">{dateStr}</span>;
  }

  const handleOpenChange = (nextOpen: boolean) => {
    if (nextOpen) {
      setReason("");
      if (record.scheduledDate) {
        try {
          setSelectedDate(parseISO(record.scheduledDate));
        } catch {
          setSelectedDate(undefined);
        }
      } else {
        setSelectedDate(undefined);
      }
    }
    setOpen(nextOpen);
  };

  const handleConfirm = async (e: React.SyntheticEvent) => {
    stopCellEvent(e);
    if (!selectedDate || !record.id) return;
    if (isRescheduling && !reason.trim()) return;
    const dateFormatted = format(selectedDate, "yyyy-MM-dd");
    setOpen(false);
    await onUpdateDate(Number(record.id), dateFormatted, reason.trim());
  };

  return (
    <div
      className="flex items-center h-full w-full"
      onClick={stopCellEvent}
      onDoubleClick={stopCellEvent}
      onMouseDown={stopCellEvent}
      onPointerDown={stopCellEvent}
    >
      <Popover open={open} onOpenChange={handleOpenChange}>
        <PopoverTrigger asChild>
          {!record.scheduledDate ? (
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={isUpdating}
              onClick={(e) => {
                stopCellEvent(e);
                handleOpenChange(true);
              }}
              className="h-7 px-2 text-xs font-normal gap-1 text-amber-700 hover:text-amber-800 border-amber-300 bg-amber-50/50 hover:bg-amber-100/50 cursor-pointer"
              title="Set audit date"
            >
              <CalendarIcon className="size-3.5" />
              {isUpdating ? "Setting..." : "Set date"}
            </Button>
          ) : (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              disabled={isUpdating}
              onClick={(e) => {
                stopCellEvent(e);
                handleOpenChange(true);
              }}
              className={cn(
                "h-7 px-2 text-xs font-normal gap-1.5 justify-start border border-transparent hover:border-input hover:bg-accent hover:text-accent-foreground cursor-pointer transition-colors max-w-full",
                isMissed &&
                  "border-rose-300 text-rose-700 bg-rose-50/40 hover:bg-rose-100/50 dark:border-rose-800 dark:bg-rose-950/30",
                (diff === 1 || diff === 2) &&
                  "border-amber-300 text-amber-900 bg-amber-50/40 hover:bg-amber-100/50 dark:border-amber-800 dark:bg-amber-950/30"
              )}
              title="Click to reschedule audit date"
            >
              <CalendarIcon className="size-3 shrink-0 opacity-70" />
              <span className="font-medium truncate">{dateStr}</span>
              {isMissed && (
                <Badge variant="destructive" className="text-[10px] h-4 px-1 py-0 shrink-0">
                  Missed
                </Badge>
              )}
              {diff === 1 && (
                <Badge
                  variant="outline"
                  className="bg-amber-100/80 text-amber-800 border-amber-300 text-[10px] h-4 px-1 py-0 shrink-0"
                >
                  Tomorrow
                </Badge>
              )}
              {diff === 2 && (
                <Badge
                  variant="outline"
                  className="bg-amber-100/80 text-amber-800 border-amber-300 text-[10px] h-4 px-1 py-0 shrink-0"
                >
                  Day after
                </Badge>
              )}
            </Button>
          )}
        </PopoverTrigger>
        <PopoverContent
          className="p-0 w-auto z-50 shadow-lg"
          align="start"
          onClick={stopCellEvent}
          onDoubleClick={stopCellEvent}
          onMouseDown={stopCellEvent}
          onPointerDown={stopCellEvent}
        >
          <div className="p-3 border-b bg-muted/30">
            <div className="text-xs font-semibold text-foreground">
              {!record.scheduledDate ? "Set Audit Date" : "Reschedule Audit Date"}
            </div>
            {isAssigned && (
              <div className="text-[11px] text-amber-700 dark:text-amber-300 mt-1">
                Note: Rescheduling will clear assignees and move to unassigned.
              </div>
            )}
          </div>
          <div className="p-1">
            <Calendar
              mode="single"
              selected={selectedDate}
              onSelect={setSelectedDate}
              disabled={(date) => date <= new Date(new Date().setHours(0, 0, 0, 0))}
            />
          </div>
          {isRescheduling && (
            <div className="p-3 border-t bg-muted/10 space-y-1.5">
              <label className="text-xs font-semibold text-foreground flex items-center justify-between">
                <span>
                  Reason for rescheduling <span className="text-destructive">*</span>
                </span>
              </label>
              <textarea
                className="w-full text-xs rounded-md border border-input bg-background p-2 focus:outline-none focus:ring-1 focus:ring-primary min-h-[55px] resize-none"
                placeholder="Enter reason for rescheduling..."
                value={reason}
                onChange={(e) => setReason(e.target.value)}
              />
            </div>
          )}
          <div className="flex items-center justify-between p-2 px-3 border-t bg-muted/20">
            <span className="text-xs text-muted-foreground">
              {selectedDate ? format(selectedDate, "dd MMM yyyy") : "Pick a date"}
            </span>
            <div className="flex items-center gap-1.5">
              <Button
                type="button"
                variant="ghost"
                size="sm"
                className="h-7 text-xs px-2 cursor-pointer"
                onClick={() => setOpen(false)}
              >
                Cancel
              </Button>
              <Button
                type="button"
                size="sm"
                className="h-7 text-xs px-2.5 cursor-pointer"
                disabled={!selectedDate || isUpdating || (isRescheduling && !reason.trim())}
                onClick={handleConfirm}
              >
                {isUpdating ? "Saving..." : !record.scheduledDate ? "Set Date" : "Reschedule"}
              </Button>
            </div>
          </div>
        </PopoverContent>
      </Popover>
    </div>
  );
};
