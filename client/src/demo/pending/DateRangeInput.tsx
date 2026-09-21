import { useInput } from "ra-core";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverTrigger,
  PopoverContent,
} from "@/components/ui/popover";
import { Calendar as CalendarIcon, X } from "lucide-react";
import { format } from "date-fns";

export const DateRangeInput = ({
  placeholder = "Created date range",
  ...props
}: any) => {
  const { field } = useInput(props);

  const handleClear = (e: React.MouseEvent) => {
    e.stopPropagation();
    field.onChange(undefined);
  };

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
          ) : field.value?.to ? (
            <>Before {format(field.value.to, "LLL dd, y")}</>
          ) : (
            <span>{placeholder}</span>
          )}
          {field.value && (field.value.from || field.value.to) && (
            <X
              className="ml-2 h-4 w-4 opacity-50 hover:opacity-100 cursor-pointer"
              onClick={handleClear}
            />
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
