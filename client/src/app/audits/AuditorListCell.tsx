import * as React from "react";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { cn } from "@/lib/utils";

export interface AuditorItem {
  id?: number | string;
  name: string;
  phone?: string | null;
}

export type AuditorItemInput = AuditorItem | string | null | undefined;

export interface AuditorListCellProps {
  items?: AuditorItemInput[] | null;
  text?: string | null;
  maxWidth?: string;
  emptyPlaceholder?: string;
  className?: string;
}

export const AuditorListCell: React.FC<AuditorListCellProps> = ({
  items,
  text,
  maxWidth = "max-w-36",
  emptyPlaceholder = "-",
  className,
}) => {
  const validItems = React.useMemo<AuditorItem[]>(() => {
    if (text) {
      const trimmed = text.trim();
      return trimmed ? [{ name: trimmed }] : [];
    }
    if (!items || !Array.isArray(items)) return [];

    const result: AuditorItem[] = [];
    for (const item of items) {
      if (!item) continue;
      if (typeof item === "string") {
        const trimmed = item.trim();
        if (trimmed) {
          result.push({ name: trimmed });
        }
      } else if (typeof item === "object" && item.name?.trim()) {
        result.push({
          id: item.id,
          name: item.name.trim(),
          phone: item.phone?.trim() || null,
        });
      }
    }
    return result;
  }, [items, text]);

  if (validItems.length === 0) {
    return <span className="text-muted-foreground text-xs">{emptyPlaceholder}</span>;
  }

  const displayText = validItems.map((i) => i.name).join(", ");

  return (
    <Tooltip>
      <TooltipTrigger asChild>
        <span
          className={cn(
            "block w-full truncate cursor-default text-xs",
            maxWidth,
            className
          )}
        >
          {displayText}
        </span>
      </TooltipTrigger>
      <TooltipContent className="max-w-xs break-words p-2" side="top">
        {validItems.length === 1 && !validItems[0].phone ? (
          <p className="font-medium">{validItems[0].name}</p>
        ) : (
          <div className="flex flex-col gap-1 text-xs">
            {validItems.map((item, idx) => (
              <div key={idx} className="flex items-center justify-between gap-3">
                <span className="font-medium">{item.name}</span>
                {item.phone && (
                  <span className="text-[11px] opacity-75 font-mono">
                    {item.phone}
                  </span>
                )}
              </div>
            ))}
          </div>
        )}
      </TooltipContent>
    </Tooltip>
  );
};

export const getAssignedEmpItems = (record: any): AuditorItem[] => {
  if (!record?.assignedEmps || !Array.isArray(record.assignedEmps)) return [];
  return record.assignedEmps
    .map((ae: any) => ({
      id: ae?.employee?.id ?? ae?.id,
      name: ae?.employee?.name || "",
      phone: ae?.employee?.phoneNum,
    }))
    .filter((item: AuditorItem) => Boolean(item.name));
};

export const getAssignedFreelancerItems = (record: any): AuditorItem[] => {
  if (!record?.assignedFreelancers || !Array.isArray(record.assignedFreelancers)) return [];
  return record.assignedFreelancers
    .map((af: any) => ({
      id: af?.freelancer?.id ?? af?.id,
      name: af?.freelancer?.name || "",
      phone: af?.freelancer?.phoneNum,
    }))
    .filter((item: AuditorItem) => Boolean(item.name));
};

export const getAssignedVendorItems = (record: any): AuditorItem[] => {
  if (record?.assignedVendors && Array.isArray(record.assignedVendors) && record.assignedVendors.length > 0) {
    const list = record.assignedVendors
      .map((av: any) => ({
        id: av?.vendor?.id ?? av?.id,
        name: av?.vendor?.name || "",
        phone: av?.vendor?.phoneNum,
      }))
      .filter((item: AuditorItem) => Boolean(item.name));
    if (list.length > 0) return list;
  }
  if (record?.vendor?.name) {
    return [
      {
        id: record.vendor.id,
        name: record.vendor.name,
        phone: record.vendor.phoneNum,
      },
    ];
  }
  return [];
};

export const getAssignedVarItems = (record: any): AuditorItem[] => {
  if (!record?.assignedVars || !Array.isArray(record.assignedVars)) return [];
  return record.assignedVars
    .map((av: any) => ({
      id: av?.variable?.id ?? av?.id,
      name: av?.variable?.name || "",
      phone: av?.variable?.phoneNum,
    }))
    .filter((item: AuditorItem) => Boolean(item.name));
};
