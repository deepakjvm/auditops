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
import { format } from "date-fns";

export interface DateRangeInputProps {
  source?: string;
  placeholder?: string;
  [key: string]: any;
}

export const DateRangeInput = ({
  source = "cancelledDateRange",
  placeholder = "Cancelled date range",
  ...props
}: DateRangeInputProps) => {
  const { field } = useInput({ ...props, source });
  const listContext = useListContext();
  const formContext = useFormContext();
  const [searchParams, setSearchParams] = useSearchParams();
  const [isOpen, setIsOpen] = React.useState(false);

  const handleClear = React.useCallback(
    (e?: React.MouseEvent | React.SyntheticEvent) => {
      if (e) {
        e.preventDefault();
        e.stopPropagation();
      }

      field.onChange(undefined);
      if (formContext) {
        formContext.setValue(source, undefined, {
          shouldDirty: true,
          shouldTouch: true,
        });
        formContext.resetField(source, { defaultValue: undefined });
      }

      if (listContext?.setFilters) {
        const currentFilters = listContext.filterValues || {};
        const nextFilters = { ...currentFilters };
        delete nextFilters[source];
        listContext.setFilters(nextFilters, listContext.displayedFilters, false);
      }

      const currentUrlFilter = searchParams.get("filter");
      if (currentUrlFilter) {
        try {
          const parsed = JSON.parse(currentUrlFilter);
          if (parsed[source]) {
            delete parsed[source];
            setSearchParams(
              (prev) => {
                const next = new URLSearchParams(prev);
                if (Object.keys(parsed).length > 0) {
                  next.set("filter", JSON.stringify(parsed));
                } else {
                  next.delete("filter");
                }
                return next;
              },
              { replace: true }
            );
          }
        } catch {}
      }
    },
    [field, formContext, listContext, searchParams, setSearchParams, source]
  );

  const value = field.value;

  const displayLabel = React.useMemo(() => {
    if (!value || (!value.from && !value.to)) return placeholder;
    if (value.from && value.to) {
      return `${format(new Date(value.from), "dd/MM/yyyy")} - ${format(
        new Date(value.to),
        "dd/MM/yyyy"
      )}`;
    }
    if (value.from) {
      return `From ${format(new Date(value.from), "dd/MM/yyyy")}`;
    }
    return `To ${format(new Date(value.to), "dd/MM/yyyy")}`;
  }, [value, placeholder]);

  return (
    <div className="relative inline-flex items-center">
      <Popover open={isOpen} onOpenChange={setIsOpen}>
        <PopoverTrigger asChild>
          <Button
            variant="outline"
            className={`w-[260px] justify-start text-left font-normal ${
              !value ? "text-muted-foreground" : ""
            } ${value ? "pr-8" : ""}`}
            type="button"
          >
            <CalendarIcon className="mr-2 h-4 w-4" />
            <span className="truncate">{displayLabel}</span>
          </Button>
        </PopoverTrigger>
        <PopoverContent className="w-auto p-0" align="start">
          <Calendar
            mode="range"
            selected={
              value
                ? {
                    from: value.from ? new Date(value.from) : undefined,
                    to: value.to ? new Date(value.to) : undefined,
                  }
                : undefined
            }
            onSelect={(range) => {
              field.onChange(range);
            }}
            numberOfMonths={2}
          />
        </PopoverContent>
      </Popover>
      {value && (value.from || value.to) && (
        <button
          type="button"
          onClick={handleClear}
          className="absolute right-2 p-1 text-muted-foreground hover:text-foreground rounded-full hover:bg-muted"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      )}
    </div>
  );
};
