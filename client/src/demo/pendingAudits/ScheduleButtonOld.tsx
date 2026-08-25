import { useState } from "react";
import {
  useListContext,
  useUpdateMany,
  useRefresh,
  useNotify,
  useUnselectAll,
} from "ra-core";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Button } from "@/components/ui/button";
import { ChevronDownIcon } from "lucide-react";
import { format } from "date-fns";

const ScheduleButton = () => {
  const { selectedIds } = useListContext();
  const refresh = useRefresh();
  const notify = useNotify();
  const unselectAll = useUnselectAll("posts");
  const [updateMany, { isPending }] = useUpdateMany();
  const [date, setDate] = useState<Date>();

  const handleSelect = (date: Date | undefined) => {
    updateMany(
      "audits/pending/scheduleDate",
      { ids: selectedIds, data: { scheduledDate: date } },
      {
        onSuccess: () => {
          notify("Audit scheduled");
          unselectAll();
        },
        onError: () => {
          refresh();
        }
      },
    );
  };

  return (
    <Popover>
      <PopoverTrigger asChild>
        <Button
          variant={"outline"}
          data-empty={true}
          className="w-[100px] justify-between text-left font-normal data-[empty=true]:text-muted-foreground"
          disabled={isPending}
        >
          <span>Pick date</span>
          <ChevronDownIcon data-icon="inline-end" />
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-auto p-0" align="start">
        <Calendar
          mode="single"
          selected={date}
          onSelect={(date) => {
            const localDate = format(date, "yyyy-MM-dd");
            setDate(localDate);
            handleSelect(localDate);
          }}
          required={false}
        />
      </PopoverContent>
    </Popover>
  );
};

export default ScheduleButton;
