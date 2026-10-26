import { useState, useEffect } from "react";
import { useUpdate, useNotify, useRecordContext, useRefresh } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Button } from "@/components/ui/button";
import { CalendarIcon } from "lucide-react";
import { format, parseISO } from "date-fns";
import { cn } from "@/lib/utils";

interface ScheduleButtonProps {
  id: number;
}

export const ScheduleButton = ({ id }: ScheduleButtonProps) => {
  const notify = useNotify();
  const refresh = useRefresh();
  const queryClient = useQueryClient();
  const [update, { isPending }] = useUpdate();
  const [open, setOpen] = useState(false);
  const record = useRecordContext();

  const currentDate = record?.scheduledDate
    ? typeof record.scheduledDate === "string"
      ? parseISO(record.scheduledDate)
      : new Date(record.scheduledDate)
    : undefined;

  const [date, setDate] = useState<Date | undefined>(currentDate);

  useEffect(() => {
    setDate(currentDate);
  }, [record?.scheduledDate]);

  const handleSelect = (selectedDate: Date) => {
    const localDate = format(selectedDate, "yyyy-MM-dd");
    setDate(selectedDate);
    setOpen(false);

    update(
      "audits/unscheduled",
      {
        id,
        data: { scheduledDate: localDate },
        previousData: record,
      },
      {
        mutationMode: "pessimistic",
        onSuccess: () => {
          queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] });
          queryClient.invalidateQueries({ queryKey: ["audits/unscheduled/groupedByClient"] });
          queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] });
          queryClient.invalidateQueries({ queryKey: ["audits/unassigned/groupedByClient"] });
          queryClient.invalidateQueries({ queryKey: ["audits/pending"] });
          queryClient.invalidateQueries({ queryKey: ["audits/pending/groupedByClient"] });
          queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] });
          queryClient.invalidateQueries({ queryKey: ["audits/scheduled/groupedByClient"] });
          queryClient.invalidateQueries({ queryKey: ["audits"] });
          queryClient.invalidateQueries({ queryKey: ["auditDetails"] });
          queryClient.invalidateQueries({ queryKey: ["proformas"] });
          notify("Audit scheduled successfully", {
            type: "info",
          });
          refresh();
        },
        onError: (error: any) => {
          const msg = error?.message || error?.body?.message || "Failed to schedule audit";
          notify(msg, {
            type: "error",
          });
          setDate(currentDate);
        },
      },
    );
  };

  return (
    <div onClick={(e) => e.stopPropagation()}>
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger asChild>
          <Button
            variant="outline"
            className={cn(
              "w-[190px] justify-start text-left font-normal",
              !date && "text-muted-foreground",
            )}
            disabled={isPending}
            onClick={(e) => {
              e.stopPropagation();
            }}
          >
            <CalendarIcon className="mr-2 h-4 w-4" />
            <span className="truncate">
              {date ? format(date, "dd MMM yyyy") : "Choose audit date"}
            </span>
          </Button>
        </PopoverTrigger>
        <PopoverContent
          className="w-auto p-0"
          align="start"
          onClick={(e) => e.stopPropagation()}
        >
          <Calendar
            mode="single"
            selected={date}
            onSelect={(selectedDate) => {
              if (selectedDate) {
                handleSelect(selectedDate);
              }
            }}
            disabled={(d) => d <= new Date(new Date().setHours(0, 0, 0, 0))}
          />
        </PopoverContent>
      </Popover>
    </div>
  );
};
