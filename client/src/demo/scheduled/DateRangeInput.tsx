import { useInput } from "ra-core";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverTrigger,
  PopoverContent,
} from "@/components/ui/popover";
import { Calendar as CalendarIcon } from "lucide-react";
import { format } from "date-fns";

export const DateRangeInput = (props: any) => {
  const { field } = useInput(props);

  return (
    <Popover>
      <PopoverTrigger asChild>
        <Button variant="outline" className="justify-start px-2.5 font-normal">
          <CalendarIcon data-icon="inline-start" />
          {field.value?.from ? (
            field.value.to ? (
              <>
                {format(field.value.from, "LLL dd, y")} -{" "}
                {format(field.value.to, "LLL dd, y")}
              </>
            ) : (
              format(field.value.from, "LLL dd, y")
            )
          ) : (
            <span>Scheduled date range</span>
          )}
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-auto p-0" align="start">
        <Calendar
          mode="range"
          selected={field.value}
          onSelect={field.onChange}
        />
      </PopoverContent>
    </Popover>
  );
};
