import * as React from "react";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverTrigger,
  PopoverContent,
} from "@/components/ui/popover";
import { Calendar as CalendarIcon, X } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

interface DateRangeFilterProps {
  dateRange: DateRange | undefined;
  setDateRange: (range: DateRange | undefined) => void;
  label?: string;
}

const DateRangeFilter = ({
  dateRange,
  setDateRange,
  label = "Scheduled dates:",
}: DateRangeFilterProps) => {
  const [isOpen, setIsOpen] = React.useState(false);
  const [selectedRange, setSelectedRange] = React.useState<DateRange | undefined>(
    dateRange
  );

  React.useEffect(() => {
    setSelectedRange(dateRange);
  }, [dateRange, isOpen]);

  const handleClear = (e?: React.MouseEvent | React.SyntheticEvent) => {
    if (e) {
      e.preventDefault();
      e.stopPropagation();
    }
    setSelectedRange(undefined);
    setDateRange(undefined);
    setIsOpen(false);
  };

  const handleOpenChange = (open: boolean) => {
    setIsOpen(open);
    if (!open) {
      setSelectedRange(dateRange);
    }
  };

  const handleSelect = (range: DateRange | undefined) => {
    setSelectedRange(range);
    if (range?.from && range?.to) {
      setDateRange(range);
      setIsOpen(false);
    }
  };

  return (
    <div className="flex flex-wrap items-center gap-2">
      {label && (
        <span className="text-sm font-medium text-muted-foreground whitespace-nowrap">
          {label}
        </span>
      )}
      <Popover open={isOpen} onOpenChange={handleOpenChange}>
      <PopoverTrigger asChild>
        <Button variant="outline" className="justify-start px-2.5 font-normal">
          <CalendarIcon data-icon="inline-start" />
          {dateRange?.from ? (
            <>
              {dateRange.to &&
              format(dateRange.from, "yyyy-MM-dd") !==
                format(dateRange.to, "yyyy-MM-dd") ? (
                <>
                  {format(dateRange.from, "LLL dd, y")} -{" "}
                  {format(dateRange.to, "LLL dd, y")}
                </>
              ) : (
                <span>{format(dateRange.from, "LLL dd, y")}</span>
              )}
              <span
                role="button"
                tabIndex={0}
                aria-label="Clear date range"
                className="ml-1.5 p-0.5 rounded-sm hover:bg-muted opacity-60 hover:opacity-100 cursor-pointer inline-flex items-center"
                onPointerDown={(e) => {
                  e.preventDefault();
                  e.stopPropagation();
                }}
                onClick={handleClear}
                onKeyDown={(e) => {
                  if (e.key === "Enter" || e.key === " ") {
                    e.preventDefault();
                    e.stopPropagation();
                    handleClear(e);
                  }
                }}
              >
                <X className="h-3.5 w-3.5" />
              </span>
            </>
          ) : (
            <span>All scheduled dates</span>
          )}
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-auto p-0" align="end">
        <Calendar
          mode="range"
          selected={selectedRange}
          onSelect={handleSelect}
          resetOnSelect
        />
        {(dateRange || selectedRange) && (
          <div className="p-2 border-t flex justify-end">
            <Button
              variant="ghost"
              size="sm"
              onClick={handleClear}
              className="text-xs h-7 px-2 text-muted-foreground hover:text-foreground"
            >
              Clear filter
            </Button>
          </div>
        )}
      </PopoverContent>
    </Popover>
    </div>
  );
};

export default DateRangeFilter;


