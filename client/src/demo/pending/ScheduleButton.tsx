import { useState, useEffect } from "react";
import { useUpdate, useNotify, useRecordContext } from "ra-core";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Button } from "@/components/ui/button";
import { ChevronDownIcon } from "lucide-react";
import { format, parseISO } from "date-fns";

interface ScheduleButtonProps {
  id: number;
}

export const ScheduleButton = ({ id }: ScheduleButtonProps) => {
  const notify = useNotify();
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
      "audits/pending",
      {
        id,
        data: { scheduledDate: localDate },
        previousData: record,
      },
      {
        mutationMode: "undoable",
        onSuccess: () => {
          notify("Audit scheduled successfully", {
            type: "info",
            undoable: true,
          });
        },
        onError: (error: any) => {
          notify(error?.message || "Failed to schedule audit", {
            type: "error",
          });
          setDate(currentDate);
        },
      },
    );
  };

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <Button
          variant="outline"
          data-empty={!date}
          className="w-[140px] justify-between text-left font-normal"
          disabled={isPending}
        >
          <span className="truncate">
            {date ? format(date, "dd MMM yyyy") : "Pick date"}
          </span>
          <ChevronDownIcon className="ml-2 h-4 w-4 shrink-0 opacity-50" />
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-auto p-0" align="start">
        <Calendar
          mode="single"
          selected={date}
          onSelect={(selectedDate) => {
            if (selectedDate) {
              handleSelect(selectedDate);
            }
          }}
          disabled={(d) => d <= new Date(new Date().setHours(0, 0, 0, 0))}
          required={false}
        />
      </PopoverContent>
    </Popover>
  );
};
