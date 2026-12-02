import { useState } from "react";
import { useGetList } from "ra-core";
import { format, parseISO } from "date-fns";
import type { DateRange } from "react-day-picker";
import { Check, ChevronsUpDown, Search, X } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { cn } from "@/lib/utils";
import DateRangeFilter from "../dashboard/DateRangeFilter";

/**
 * Parses a JSON-serialized `?filter=` URL query parameter into a filter object.
 */
export const parseFilterParam = (filterParam: string | null): Record<string, any> => {
  if (!filterParam) return {};
  try {
    return JSON.parse(filterParam) || {};
  } catch {
    return {};
  }
};

interface AuditorFilterBarProps {
  filterValues: Record<string, any>;
  onChange: (next: Record<string, any>) => void;
  showClientFilter?: boolean;
  searchPlaceholder?: string;
}

/**
 * Shared standalone filter toolbar for auditor portal AG Grid views.
 */
export const AuditorFilterBar = ({
  filterValues,
  onChange,
  showClientFilter = false,
  searchPlaceholder = "Search store, code...",
}: AuditorFilterBarProps) => {
  const [cityOpen, setCityOpen] = useState(false);
  const [clientOpen, setClientOpen] = useState(false);

  const { data: cities = [] } = useGetList("cities", {
    pagination: { page: 1, perPage: 500 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: clients = [] } = useGetList(
    "clients",
    {
      pagination: { page: 1, perPage: 500 },
      sort: { field: "name", order: "ASC" },
    },
    { enabled: showClientFilter }
  );

  const selectedCity = cities.find((c: any) => String(c.id) === String(filterValues.cityId));
  const selectedClient = clients.find((c: any) => String(c.id) === String(filterValues.clientId));

  const dateRange: DateRange | undefined = (() => {
    const r = filterValues.scheduledDateRange;
    if (!r || (!r.from && !r.to)) return undefined;
    try {
      return {
        from: r.from ? parseISO(r.from) : undefined,
        to: r.to ? parseISO(r.to) : undefined,
      };
    } catch {
      return undefined;
    }
  })();

  const updateKey = (key: string, value: any) => {
    const next = { ...filterValues };
    if (value === undefined || value === null || value === "") {
      delete next[key];
    } else {
      next[key] = value;
    }
    onChange(next);
  };

  const hasAny = Boolean(
    filterValues.q ||
      filterValues.cityId ||
      (showClientFilter && filterValues.clientId) ||
      filterValues.scheduledDateRange
  );

  return (
    <div className="flex flex-wrap items-center gap-2 mb-4">
      <div className="relative w-full sm:w-[240px]">
        <Search className="absolute left-2.5 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-muted-foreground" />
        <Input
          value={filterValues.q || ""}
          onChange={(e) => updateKey("q", e.target.value)}
          placeholder={searchPlaceholder}
          className="h-9 pl-8 pr-7 text-xs"
        />
        {filterValues.q && (
          <button
            type="button"
            onClick={() => updateKey("q", undefined)}
            className="absolute right-2 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
            aria-label="Clear search"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        )}
      </div>

      <Popover open={cityOpen} onOpenChange={setCityOpen}>
        <PopoverTrigger asChild>
          <Button
            variant="outline"
            role="combobox"
            size="sm"
            className="w-[170px] h-9 text-xs justify-between font-normal cursor-pointer"
          >
            <span className="truncate">{selectedCity?.name || "Filter by city"}</span>
            <ChevronsUpDown className="ml-1 h-3 w-3 shrink-0 opacity-50" />
          </Button>
        </PopoverTrigger>
        <PopoverContent className="w-[210px] p-0" align="start">
          <Command>
            <CommandInput placeholder="Search city..." className="h-8 text-xs" />
            <CommandList className="max-h-56">
              <CommandEmpty>No city found.</CommandEmpty>
              <CommandGroup>
                <CommandItem
                  value="__all__"
                  onSelect={() => {
                    updateKey("cityId", undefined);
                    setCityOpen(false);
                  }}
                  className="text-xs cursor-pointer"
                >
                  <Check
                    className={cn(
                      "mr-2 h-3.5 w-3.5",
                      !filterValues.cityId ? "opacity-100" : "opacity-0"
                    )}
                  />
                  All Cities
                </CommandItem>
                {cities.map((city: any) => (
                  <CommandItem
                    key={city.id}
                    value={`${city.name}__${city.id}`}
                    onSelect={() => {
                      updateKey("cityId", city.id);
                      setCityOpen(false);
                    }}
                    className="text-xs cursor-pointer"
                  >
                    <Check
                      className={cn(
                        "mr-2 h-3.5 w-3.5",
                        String(filterValues.cityId) === String(city.id)
                          ? "opacity-100"
                          : "opacity-0"
                      )}
                    />
                    <span className="truncate">{city.name}</span>
                  </CommandItem>
                ))}
              </CommandGroup>
            </CommandList>
          </Command>
        </PopoverContent>
      </Popover>

      {showClientFilter && (
        <Popover open={clientOpen} onOpenChange={setClientOpen}>
          <PopoverTrigger asChild>
            <Button
              variant="outline"
              role="combobox"
              size="sm"
              className="w-[180px] h-9 text-xs justify-between font-normal cursor-pointer"
            >
              <span className="truncate">{selectedClient?.name || "Filter by client"}</span>
              <ChevronsUpDown className="ml-1 h-3 w-3 shrink-0 opacity-50" />
            </Button>
          </PopoverTrigger>
          <PopoverContent className="w-[220px] p-0" align="start">
            <Command>
              <CommandInput placeholder="Search client..." className="h-8 text-xs" />
              <CommandList className="max-h-56">
                <CommandEmpty>No client found.</CommandEmpty>
                <CommandGroup>
                  <CommandItem
                    value="__all__"
                    onSelect={() => {
                      updateKey("clientId", undefined);
                      setClientOpen(false);
                    }}
                    className="text-xs cursor-pointer"
                  >
                    <Check
                      className={cn(
                        "mr-2 h-3.5 w-3.5",
                        !filterValues.clientId ? "opacity-100" : "opacity-0"
                      )}
                    />
                    All Clients
                  </CommandItem>
                  {clients.map((client: any) => (
                    <CommandItem
                      key={client.id}
                      value={`${client.name}__${client.id}`}
                      onSelect={() => {
                        updateKey("clientId", client.id);
                        setClientOpen(false);
                      }}
                      className="text-xs cursor-pointer"
                    >
                      <Check
                        className={cn(
                          "mr-2 h-3.5 w-3.5",
                          String(filterValues.clientId) === String(client.id)
                            ? "opacity-100"
                            : "opacity-0"
                        )}
                      />
                      <span className="truncate">{client.name}</span>
                    </CommandItem>
                  ))}
                </CommandGroup>
              </CommandList>
            </Command>
          </PopoverContent>
        </Popover>
      )}

      <DateRangeFilter
        dateRange={dateRange}
        label=""
        setDateRange={(range) => {
          if (!range || (!range.from && !range.to)) {
            updateKey("scheduledDateRange", undefined);
          } else {
            updateKey("scheduledDateRange", {
              from: range.from ? format(range.from, "yyyy-MM-dd") : undefined,
              to: range.to ? format(range.to, "yyyy-MM-dd") : undefined,
            });
          }
        }}
      />

      {hasAny && (
        <Button
          variant="ghost"
          size="sm"
          onClick={() => {
            const next = { ...filterValues };
            delete next.q;
            delete next.cityId;
            delete next.clientId;
            delete next.scheduledDateRange;
            onChange(next);
          }}
          className="h-9 gap-1 text-xs text-muted-foreground hover:text-foreground cursor-pointer"
        >
          <X className="h-3.5 w-3.5" />
          Clear
        </Button>
      )}
    </div>
  );
};
