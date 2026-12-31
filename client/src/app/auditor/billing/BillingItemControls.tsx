import React, { useState } from "react";
import { Check, ChevronsUpDown, X } from "lucide-react";

import { cn } from "@/lib/utils";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Command,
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

export const TRAVEL_VEHICLE_OPTIONS = [
  "Bus",
  "Train",
  "Ride hailing apps (Rapido, Uber, etc)",
  "Personal two-wheeler",
  "Personal four-wheeler",
  "Rickshaw",
] as const;

export const FOOD_TYPE_OPTIONS = ["Breakfast", "Lunch", "Dinner"] as const;

export interface AuditorOption {
  id: number;
  name: string;
  email?: string | null;
}

interface VehicleComboboxProps {
  value: string;
  onChange: (value: string) => void;
  disabled?: boolean;
}

export const VehicleCombobox: React.FC<VehicleComboboxProps> = ({
  value,
  onChange,
  disabled = false,
}) => {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");

  const trimmedSearch = search.trim();
  const filteredOptions = TRAVEL_VEHICLE_OPTIONS.filter((opt) =>
    opt.toLowerCase().includes(trimmedSearch.toLowerCase())
  );
  const exactMatch = TRAVEL_VEHICLE_OPTIONS.some(
    (opt) => opt.toLowerCase() === trimmedSearch.toLowerCase()
  );

  return (
    <Popover open={open} onOpenChange={(next) => !disabled && setOpen(next)}>
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="outline"
          role="combobox"
          aria-expanded={open}
          disabled={disabled}
          className={cn(
            "w-full justify-between h-9 text-xs font-normal px-3",
            !value && "text-muted-foreground"
          )}
        >
          <span className="truncate text-left">{value || "Select or enter vehicle"}</span>
          <ChevronsUpDown className="ml-2 h-3.5 w-3.5 shrink-0 opacity-50" />
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-[var(--radix-popover-trigger-width)] p-0" align="start">
        <Command shouldFilter={false}>
          <CommandInput
            placeholder="Search or type vehicle..."
            value={search}
            onValueChange={setSearch}
            className="text-xs h-9"
          />
          <CommandList>
            <CommandGroup>
              {filteredOptions.map((option) => (
                <CommandItem
                  key={option}
                  value={option}
                  className="text-xs cursor-pointer"
                  onSelect={() => {
                    onChange(option);
                    setSearch("");
                    setOpen(false);
                  }}
                >
                  <Check
                    className={cn(
                      "mr-2 h-3.5 w-3.5",
                      value === option ? "opacity-100" : "opacity-0"
                    )}
                  />
                  <span>{option}</span>
                </CommandItem>
              ))}
              {trimmedSearch.length > 0 && !exactMatch && (
                <CommandItem
                  value={`__custom__${trimmedSearch}`}
                  className="text-xs cursor-pointer"
                  onSelect={() => {
                    onChange(trimmedSearch);
                    setSearch("");
                    setOpen(false);
                  }}
                >
                  <Check className="mr-2 h-3.5 w-3.5 opacity-0" />
                  <span>Use &quot;{trimmedSearch}&quot;</span>
                </CommandItem>
              )}
              {filteredOptions.length === 0 && trimmedSearch.length === 0 && (
                <div className="py-4 text-center text-xs text-muted-foreground">
                  No options found.
                </div>
              )}
            </CommandGroup>
          </CommandList>
        </Command>
      </PopoverContent>
    </Popover>
  );
};

interface SharedAuditorsMultiSelectProps {
  options: AuditorOption[];
  selectedIds: number[];
  onChange: (ids: number[]) => void;
  disabled?: boolean;
}

export const SharedAuditorsMultiSelect: React.FC<SharedAuditorsMultiSelectProps> = ({
  options,
  selectedIds,
  onChange,
  disabled = false,
}) => {
  const [open, setOpen] = useState(false);

  const toggleId = (id: number) => {
    if (selectedIds.includes(id)) {
      onChange(selectedIds.filter((item) => item !== id));
    } else {
      onChange([...selectedIds, id]);
    }
  };

  const selectedOptions = options.filter((opt) => selectedIds.includes(opt.id));

  if (options.length === 0) {
    return (
      <p className="text-[11px] text-muted-foreground italic py-1.5">
        No other internal auditors are assigned to this audit.
      </p>
    );
  }

  return (
    <div className="space-y-1.5">
      <Popover open={open} onOpenChange={(next) => !disabled && setOpen(next)}>
        <PopoverTrigger asChild>
          <Button
            type="button"
            variant="outline"
            role="combobox"
            aria-expanded={open}
            disabled={disabled}
            className={cn(
              "w-full justify-between h-9 text-xs font-normal px-3",
              selectedIds.length === 0 && "text-muted-foreground"
            )}
          >
            <span className="truncate text-left">
              {selectedIds.length === 0
                ? "Select fellow internal auditor(s)"
                : `${selectedIds.length} auditor${selectedIds.length === 1 ? "" : "s"} selected`}
            </span>
            <ChevronsUpDown className="ml-2 h-3.5 w-3.5 shrink-0 opacity-50" />
          </Button>
        </PopoverTrigger>
        <PopoverContent className="w-[var(--radix-popover-trigger-width)] p-0" align="start">
          <Command>
            <CommandInput placeholder="Search internal auditors..." className="text-xs h-9" />
            <CommandList>
              <CommandGroup>
                {options.map((opt) => {
                  const checked = selectedIds.includes(opt.id);
                  return (
                    <CommandItem
                      key={opt.id}
                      value={`${opt.name} ${opt.email || ""}`}
                      className="text-xs cursor-pointer gap-2"
                      onSelect={() => toggleId(opt.id)}
                    >
                      <Checkbox checked={checked} className="pointer-events-none" />
                      <div className="flex flex-col min-w-0">
                        <span className="truncate font-medium">{opt.name}</span>
                        {opt.email && (
                          <span className="truncate text-[10px] text-muted-foreground">
                            {opt.email}
                          </span>
                        )}
                      </div>
                    </CommandItem>
                  );
                })}
              </CommandGroup>
            </CommandList>
          </Command>
        </PopoverContent>
      </Popover>

      {selectedOptions.length > 0 && (
        <div className="flex flex-wrap gap-1.5">
          {selectedOptions.map((opt) => (
            <Badge
              key={opt.id}
              variant="secondary"
              className="text-[11px] font-normal gap-1 pr-1"
            >
              <span>{opt.name}</span>
              {!disabled && (
                <button
                  type="button"
                  onClick={() => toggleId(opt.id)}
                  className="rounded-full hover:bg-muted-foreground/20 p-0.5 cursor-pointer"
                  aria-label={`Remove ${opt.name}`}
                >
                  <X className="h-3 w-3" />
                </button>
              )}
            </Badge>
          ))}
        </div>
      )}
    </div>
  );
};
