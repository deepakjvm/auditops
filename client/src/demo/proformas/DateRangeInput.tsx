import * as React from "react";
import { useInput, useListContext } from "ra-core";
import { useFormContext } from "react-hook-form";
import { useSearchParams } from "react-router";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import {
  Popover,
  PopoverTrigger,
  PopoverContent,
} from "@/components/ui/popover";
import { Calendar as CalendarIcon, X } from "lucide-react";
import { differenceInCalendarDays, format } from "date-fns";

export interface DateRangeInputProps {
  source?: string;
  placeholder?: string;
  dateRestriction?: "future" | "pastAndToday" | "all";
  allowedDates?: "future" | "pastAndToday" | "all";
  [key: string]: any;
}

export const DateRangeInput = ({
  source = "scheduledDateRange",
  placeholder = "Scheduled date range",
  dateRestriction,
  allowedDates,
  ...props
}: DateRangeInputProps) => {
  const { field } = useInput({ ...props, source });
  const listContext = useListContext();
  const formContext = useFormContext();
  const [searchParams, setSearchParams] = useSearchParams();
  const [isOpen, setIsOpen] = React.useState(false);

  const restriction = dateRestriction || allowedDates || "all";

  const handleClear = React.useCallback(
    (e?: React.MouseEvent | React.SyntheticEvent) => {
      if (e) {
        e.preventDefault();
        e.stopPropagation();
      }

      // 1. Reset react-hook-form field state
      field.onChange(undefined);
      if (formContext) {
        formContext.setValue(source, undefined, {
          shouldDirty: true,
          shouldTouch: true,
        });
        formContext.resetField(source, { defaultValue: undefined });
      }

      // 2. Explicitly remove the date filter from React Admin's ListContext to reset list
      if (listContext?.setFilters) {
        const currentFilters = listContext.filterValues || {};
        const nextFilters = { ...currentFilters };
        delete nextFilters[source];
        listContext.setFilters(nextFilters, listContext.displayedFilters, false);
      }

      // 3. Clear from URL search params if present (e.g. from Dashboard or Aggregates link)
      const filterParam = searchParams.get("filter");
      if (filterParam) {
        try {
          const parsed = JSON.parse(filterParam);
          delete parsed[source];
          setSearchParams(
            (prev) => {
              const next = new URLSearchParams(prev);
              if (Object.keys(parsed).length === 0) {
                next.delete("filter");
              } else {
                next.set("filter", JSON.stringify(parsed));
              }
              return next;
            },
            { replace: true }
          );
        } catch {
          setSearchParams(
            (prev) => {
              const next = new URLSearchParams(prev);
              next.delete("filter");
              return next;
            },
            { replace: true }
          );
        }
      }

      setIsOpen(false);
    },
    [field, formContext, listContext, searchParams, setSearchParams, source]
  );

  // Auto-clear if the current value violates dateRestriction
  React.useEffect(() => {
    if (field.value?.from) {
      const fromDate = new Date(field.value.from);
      if (!isNaN(fromDate.getTime())) {
        if (restriction === "future" && differenceInCalendarDays(fromDate, new Date()) <= 0) {
          handleClear();
        } else if (restriction === "pastAndToday" && differenceInCalendarDays(fromDate, new Date()) > 0) {
          handleClear();
        }
      }
    }
  }, [field.value, restriction, handleClear]);

  const hasValidDate = (d: any) => d && !isNaN(new Date(d).getTime());
  const hasValue = Boolean(
    field.value && (hasValidDate(field.value.from) || hasValidDate(field.value.to))
  );

  const getDisabledMatcher = () => {
    if (restriction === "future") {
      return (date: Date) => differenceInCalendarDays(date, new Date()) <= 0;
    }
    if (restriction === "pastAndToday") {
      return (date: Date) => differenceInCalendarDays(date, new Date()) > 0;
    }
    return undefined;
  };

  return (
    <Popover open={isOpen} onOpenChange={setIsOpen}>
      <PopoverTrigger asChild>
        <Button variant="outline" className="justify-start px-2.5 font-normal">
          <CalendarIcon data-icon="inline-start" />
          {hasValidDate(field.value?.from) ? (
            hasValidDate(field.value?.to) &&
            format(field.value.from, "yyyy-MM-dd") !==
              format(field.value.to, "yyyy-MM-dd") ? (
              <>
                {format(field.value.from, "LLL dd, y")} -{" "}
                {format(field.value.to, "LLL dd, y")}
              </>
            ) : (
              format(field.value.from, "LLL dd, y")
            )
          ) : hasValidDate(field.value?.to) ? (
            <>Before {format(field.value.to, "LLL dd, y")}</>
          ) : (
            <span>{placeholder}</span>
          )}
          {hasValue && (
            <span
              role="button"
              tabIndex={0}
              aria-label="Clear dates"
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
          )}
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-auto p-0" align="start">
        <Calendar
          mode="range"
          selected={field.value}
          onSelect={(range) => {
            if (range?.from) {
              if (
                restriction === "future" &&
                differenceInCalendarDays(range.from, new Date()) <= 0
              ) {
                return;
              }
              if (
                restriction === "pastAndToday" &&
                differenceInCalendarDays(range.from, new Date()) > 0
              ) {
                return;
              }
            }
            field.onChange(range);
          }}
          disabled={getDisabledMatcher()}
        />
        {hasValue && (
          <div className="p-2 border-t flex justify-end">
            <Button
              variant="ghost"
              size="sm"
              onClick={handleClear}
              className="text-xs h-7 px-2 text-muted-foreground hover:text-foreground cursor-pointer"
            >
              Clear dates
            </Button>
          </div>
        )}
      </PopoverContent>
    </Popover>
  );
};
