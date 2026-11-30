import { useState, useMemo } from "react";
import { useGetIdentity } from "ra-core";
import { format } from "date-fns";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { Button } from "@/components/ui/button";
import { Check, ChevronsUpDown, UserCheck } from "lucide-react";
import { cn } from "@/lib/utils";

export const stopCellEvent = (e: React.SyntheticEvent) => {
  e.stopPropagation();
  e.nativeEvent?.stopImmediatePropagation?.();
};

export const isAuditEditable = (record?: any | null) => {
  if (!record || !record.scheduledDate) return false;
  const s = record.status?.toLowerCase();
  if (
    s === "completed" ||
    s === "cancelled" ||
    s === "in_review" ||
    s === "in-review" ||
    s === "inreview"
  ) {
    return false;
  }
  try {
    const scheduledDateStr = String(record.scheduledDate).slice(0, 10);
    const now = new Date();
    const todayStr = format(now, "yyyy-MM-dd");
    const yesterday = new Date(now);
    yesterday.setDate(yesterday.getDate() - 1);
    const yesterdayStr = format(yesterday, "yyyy-MM-dd");
    const nowTimeStr = format(now, "HH:mm:ss");

    const timeFrom = record.timeFrom ? String(record.timeFrom).trim() : null;
    const timeTo = record.timeTo ? String(record.timeTo).trim() : null;
    const normTime = (t: string) => (t.length === 5 ? `${t}:00` : t);
    const normFrom = timeFrom ? normTime(timeFrom) : null;
    const normTo = timeTo ? normTime(timeTo) : null;

    const shift = record.store?.shift;
    const isNightShift =
      normFrom && normTo
        ? normTo < normFrom
        : shift === "NIGHT_SHIFT" || (shift && String(shift).toLowerCase().includes("night"));

    if (scheduledDateStr > todayStr) {
      return true;
    }

    if (scheduledDateStr === todayStr) {
      if (normTo) {
        if (isNightShift) {
          return true;
        }
        return nowTimeStr <= normTo;
      }
      if (normFrom) {
        return nowTimeStr <= normFrom;
      }
      return true;
    }

    if (scheduledDateStr === yesterdayStr) {
      if (isNightShift && normTo) {
        return nowTimeStr <= normTo;
      }
      return false;
    }

    return false;
  } catch {
    return false;
  }
};

export const extractAssigneeIds = (record: any) => {
  let vendorIds: number[] = [];
  if (Array.isArray(record?.vendorIds) && record.vendorIds.length > 0) {
    vendorIds = record.vendorIds.filter((id: any): id is number => typeof id === "number");
  } else if (typeof record?.vendorId === "number") {
    vendorIds = [record.vendorId];
  } else if (Array.isArray(record?.vendors) && record.vendors.length > 0) {
    vendorIds = record.vendors
      .map((v: any) => v?.id)
      .filter((id: any): id is number => typeof id === "number");
  } else if (Array.isArray(record?.assignedAgents || record?.assignedVars) && (record?.assignedAgents || record?.assignedVars).length > 0) {
    vendorIds = (record.assignedAgents || record.assignedVars)
      .map((av: any) => av.variable?.vendor?.id)
      .filter((id: any): id is number => typeof id === "number")
      .filter((id: number, i: number, arr: number[]) => arr.indexOf(id) === i);
  } else if (Array.isArray(record?.assignedVendors) && record.assignedVendors.length > 0) {
    vendorIds = record.assignedVendors
      .map((av: any) => av.vendor?.id ?? av.id)
      .filter((id: any): id is number => typeof id === "number");
  } else if (typeof record?.vendor?.id === "number") {
    vendorIds = [record.vendor.id];
  }

  let variableIds: number[] = [];
  if (Array.isArray(record?.agentIds) && record.agentIds.length > 0) {
    variableIds = record.agentIds.filter((id: any): id is number => typeof id === "number");
  } else if (typeof record?.agentId === "number") {
    variableIds = [record.agentId];
  } else if (Array.isArray(record?.assignedAgents || record?.assignedVars) && (record?.assignedAgents || record?.assignedVars).length > 0) {
    variableIds = (record.assignedAgents || record.assignedVars)
      .map((av: any) => av.variable?.id ?? av.id)
      .filter((id: any): id is number => typeof id === "number");
  }

  let employeeIds: number[] = [];
  if (Array.isArray(record?.employeeIds) && record.employeeIds.length > 0) {
    employeeIds = record.employeeIds.filter((id: any): id is number => typeof id === "number");
  } else if (Array.isArray(record?.assignedEmps) && record.assignedEmps.length > 0) {
    employeeIds = record.assignedEmps
      .map((ae: any) => ae.employee?.id ?? ae.internalAuditor?.id ?? ae.id)
      .filter((id: any): id is number => typeof id === "number");
  } else if (typeof record?.completed?.employee?.id === "number") {
    employeeIds = [record.completed.employee.id];
  } else if (typeof record?.completed?.internalAuditor?.id === "number") {
    employeeIds = [record.completed.internalAuditor.id];
  }

  let freelancerIds: number[] = [];
  if (Array.isArray(record?.freelancerIds) && record.freelancerIds.length > 0) {
    freelancerIds = record.freelancerIds.filter((id: any): id is number => typeof id === "number");
  } else if (Array.isArray(record?.assignedFreelancers) && record.assignedFreelancers.length > 0) {
    freelancerIds = record.assignedFreelancers
      .map((af: any) => af.freelancer?.id ?? af.id)
      .filter((id: any): id is number => typeof id === "number");
  }

  return { vendorIds, variableIds, employeeIds, freelancerIds };
};

interface InternalAuditorCellProps {
  record?: any;
  auditors: any[];
  onAssign: (auditId: number, payload: any) => Promise<void>;
  isUpdating?: boolean;
  disabled?: boolean;
}

export const InternalAuditorCell = ({
  record,
  auditors,
  onAssign,
  isUpdating,
  disabled,
}: InternalAuditorCellProps) => {
  const [open, setOpen] = useState(false);
  const [selectedIds, setSelectedIds] = useState<number[]>([]);

  const editable = isAuditEditable(record);
  const { data: identity } = useGetIdentity();

  const currentEmployeeIds = useMemo<number[]>(() => {
    if (!record) return [];
    const extracted = extractAssigneeIds(record).employeeIds;
    if (extracted.length > 0) return extracted;

    const names = record.internalEmployees || record.employees || [];
    if (Array.isArray(names) && names.length > 0 && auditors.length > 0) {
      return auditors
        .filter((a) => names.includes(a.name))
        .map((a) => a.id);
    }
    return [];
  }, [record, auditors]);

  const myAuditor = useMemo(() => {
    if (!identity?.email && !identity?.fullName) return null;
    const userEmail = identity?.email?.trim().toLowerCase();
    const userName = identity?.fullName?.trim().toLowerCase();
    return (
      auditors.find((a) => {
        if (userEmail && a.email && a.email.trim().toLowerCase() === userEmail) {
          return true;
        }
        if (userName && a.name && a.name.trim().toLowerCase() === userName) {
          return true;
        }
        if (identity?.id && a.id === identity.id) {
          return true;
        }
        return false;
      }) || null
    );
  }, [auditors, identity]);

  const sortedAuditors = useMemo(() => {
    if (!myAuditor) return auditors;
    return [
      myAuditor,
      ...auditors.filter((a) => a.id !== myAuditor.id),
    ];
  }, [auditors, myAuditor]);

  const isMeSelected = myAuditor ? selectedIds.includes(myAuditor.id) : false;

  const displayAuditors = useMemo(() => {
    if (!record) return null;
    const emps = record.internalEmployees || record.employees;
    if (Array.isArray(emps) && emps.length > 0) {
      return emps.join(", ");
    }
    if (Array.isArray(record.assignedEmps) && record.assignedEmps.length > 0) {
      const names = record.assignedEmps
        .map((ae: any) => ae.employee?.name || ae.internalAuditor?.name || ae.name)
        .filter(Boolean);
      if (names.length > 0) return names.join(", ");
    }
    if (record.completed?.employee?.name) {
      return record.completed.employee.name;
    }
    if (record.completed?.internalAuditor?.name) {
      return record.completed.internalAuditor.name;
    }
    if (currentEmployeeIds.length > 0 && auditors.length > 0) {
      const names = auditors
        .filter((a) => currentEmployeeIds.includes(a.id))
        .map((a) => a.name);
      if (names.length > 0) return names.join(", ");
    }
    return null;
  }, [record, currentEmployeeIds, auditors]);

  if (!record) return null;

  if (disabled || !editable) {
    return (
      <div className="flex items-center h-full">
        <span
          className="text-xs text-muted-foreground truncate"
          title={displayAuditors || "-"}
        >
          {displayAuditors || "-"}
        </span>
      </div>
    );
  }

  const handleOpenChange = (nextOpen: boolean) => {
    if (nextOpen) {
      setSelectedIds(currentEmployeeIds);
    }
    setOpen(nextOpen);
  };

  const handleToggle = (auditorId: number) => {
    setSelectedIds((prev) =>
      prev.includes(auditorId)
        ? prev.filter((id) => id !== auditorId)
        : [...prev, auditorId]
    );
  };

  const handleApply = async (e: React.SyntheticEvent) => {
    stopCellEvent(e);
    const { vendorIds, variableIds, freelancerIds } = extractAssigneeIds(record);
    const hasAny =
      selectedIds.length > 0 ||
      vendorIds.length > 0 ||
      variableIds.length > 0 ||
      freelancerIds.length > 0;

    setOpen(false);
    if (!hasAny) {
      await onAssign(Number(record.id), { unassign: true });
    } else {
      await onAssign(Number(record.id), {
        employeeIds: selectedIds,
        vendorIds,
        variableIds,
        freelancerIds,
      });
    }
  };

  return (
    <div
      className="flex items-center h-full w-full"
      onClick={stopCellEvent}
      onDoubleClick={stopCellEvent}
      onMouseDown={stopCellEvent}
      onPointerDown={stopCellEvent}
    >
      <Popover open={open} onOpenChange={handleOpenChange}>
        <PopoverTrigger asChild>
          <button
            type="button"
            disabled={isUpdating}
            onClick={(e) => {
              stopCellEvent(e);
              handleOpenChange(true);
            }}
            onDoubleClick={stopCellEvent}
            onMouseDown={stopCellEvent}
            onPointerDown={stopCellEvent}
            className={cn(
              "flex items-center justify-between w-full h-7 px-2 py-1 text-xs rounded border transition-colors text-left font-normal cursor-pointer",
              displayAuditors
                ? "bg-background border-input hover:bg-accent text-foreground font-medium"
                : "bg-muted/30 border-dashed border-muted-foreground/40 text-muted-foreground hover:bg-muted/70"
            )}
            title={displayAuditors || "Select auditor"}
          >
            <span className="truncate mr-1">
              {isUpdating ? "Saving..." : displayAuditors || "Select auditor"}
            </span>
            <ChevronsUpDown className="size-3 shrink-0 opacity-50" />
          </button>
        </PopoverTrigger>
        <PopoverContent
          className="p-0 w-72 z-50 shadow-lg"
          align="start"
          onClick={stopCellEvent}
          onDoubleClick={stopCellEvent}
          onMouseDown={stopCellEvent}
          onPointerDown={stopCellEvent}
        >
          <Command>
            <CommandInput placeholder="Search internal auditor..." />
            <div className="flex items-center justify-between px-3 py-1.5 border-b text-[11px] text-muted-foreground bg-muted/30">
              <span className="font-medium">{selectedIds.length} selected</span>
              {selectedIds.length > 0 && (
                <button
                  type="button"
                  onClick={(e) => {
                    stopCellEvent(e);
                    setSelectedIds([]);
                  }}
                  className="text-destructive hover:underline text-[11px] font-medium cursor-pointer"
                >
                  Clear selection
                </button>
              )}
            </div>
            {myAuditor && (
              <div className="p-2 border-b bg-muted/40">
                <Button
                  type="button"
                  variant={isMeSelected ? "secondary" : "outline"}
                  size="sm"
                  className={cn(
                    "w-full h-7 text-xs font-medium justify-between px-2.5 cursor-pointer",
                    isMeSelected
                      ? "border-primary/40 text-primary bg-primary/10 hover:bg-primary/15"
                      : "hover:bg-accent"
                  )}
                  onClick={(e) => {
                    stopCellEvent(e);
                    handleToggle(myAuditor.id);
                  }}
                >
                  <span className="flex items-center gap-1.5 truncate">
                    <UserCheck className="size-3.5 shrink-0" />
                    <span>{isMeSelected ? "Assigned to me" : "Assign to me"}</span>
                  </span>
                  {isMeSelected ? (
                    <span className="text-[10px] text-destructive hover:underline ml-1 font-semibold">Remove</span>
                  ) : (
                    <span className="text-[10px] text-primary font-semibold ml-1">+ Add</span>
                  )}
                </Button>
              </div>
            )}
            <CommandList className="max-h-60 overflow-y-auto">
              <CommandEmpty>No internal auditors found.</CommandEmpty>
              <CommandGroup heading="Internal Auditors">
                {sortedAuditors.map((aud) => {
                  const isSelected = selectedIds.includes(aud.id);
                  return (
                    <CommandItem
                      key={aud.id}
                      value={`${aud.name} ${aud.employeeCode || ""} ${aud.location || ""}__${aud.id}`}
                      onSelect={() => handleToggle(aud.id)}
                      className="cursor-pointer flex items-center justify-between"
                    >
                      <div className="flex items-center gap-2 min-w-0">
                        <div
                          className={cn(
                            "size-4 rounded flex items-center justify-center border transition-colors shrink-0",
                            isSelected
                              ? "bg-primary border-primary text-primary-foreground"
                              : "border-muted-foreground/40 bg-background"
                          )}
                        >
                          {isSelected && <Check className="size-3 stroke-[3]" />}
                        </div>
                        <div className="flex flex-col truncate">
                          <div className="flex items-center gap-1.5">
                            <span className="text-xs font-medium truncate">{aud.name}</span>
                            {myAuditor && aud.id === myAuditor.id && (
                              <span className="text-[10px] px-1 py-0.2 rounded bg-primary/15 text-primary font-semibold shrink-0">
                                You
                              </span>
                            )}
                          </div>
                          <div className="flex items-center gap-1.5 text-[10px] text-muted-foreground">
                            {aud.location && <span>{aud.location}</span>}
                            {aud.location && aud.phoneNum && <span>•</span>}
                            {aud.phoneNum && <span>{aud.phoneNum}</span>}
                          </div>
                        </div>
                      </div>
                    </CommandItem>
                  );
                })}
              </CommandGroup>
            </CommandList>
            <div className="flex items-center justify-between p-2 px-3 border-t bg-muted/20">
              <span className="text-xs text-muted-foreground">
                {selectedIds.length} selected
              </span>
              <div className="flex items-center gap-1.5">
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-7 text-xs px-2 cursor-pointer"
                  onClick={() => setOpen(false)}
                >
                  Cancel
                </Button>
                <Button
                  type="button"
                  size="sm"
                  className="h-7 text-xs px-2.5 cursor-pointer"
                  disabled={isUpdating}
                  onClick={handleApply}
                >
                  {isUpdating ? "Saving..." : "Apply"}
                </Button>
              </div>
            </div>
          </Command>
        </PopoverContent>
      </Popover>
    </div>
  );
};

interface FreelancerCellProps {
  record?: any;
  freelancers: any[];
  onAssign: (auditId: number, payload: any) => Promise<void>;
  isUpdating?: boolean;
  disabled?: boolean;
}

export const FreelancerCell = ({
  record,
  freelancers,
  onAssign,
  isUpdating,
  disabled,
}: FreelancerCellProps) => {
  const [open, setOpen] = useState(false);
  const [selectedIds, setSelectedIds] = useState<number[]>([]);

  const editable = isAuditEditable(record);

  const currentFreelancerIds = useMemo<number[]>(() => {
    if (!record) return [];
    const extracted = extractAssigneeIds(record).freelancerIds;
    if (extracted.length > 0) return extracted;

    if (Array.isArray(record.freelancers) && record.freelancers.length > 0 && freelancers.length > 0) {
      return freelancers
        .filter((fl) => record.freelancers?.includes(fl.name))
        .map((fl) => fl.id);
    }
    if (record.freelancer && freelancers.length > 0) {
      const match = freelancers.find((fl) => fl.name === record.freelancer);
      return match ? [match.id] : [];
    }
    return [];
  }, [record, freelancers]);

  const displayFreelancers = useMemo(() => {
    if (!record) return null;
    if (Array.isArray(record.freelancers) && record.freelancers.length > 0) {
      return record.freelancers.join(", ");
    }
    if (record.freelancer) {
      return record.freelancer;
    }
    if (Array.isArray(record.assignedFreelancers) && record.assignedFreelancers.length > 0) {
      const names = record.assignedFreelancers
        .map((af: any) => af.freelancer?.name || af.name)
        .filter(Boolean);
      if (names.length > 0) return names.join(", ");
    }
    if (currentFreelancerIds.length > 0 && freelancers.length > 0) {
      const names = freelancers
        .filter((fl) => currentFreelancerIds.includes(fl.id))
        .map((fl) => fl.name);
      if (names.length > 0) return names.join(", ");
    }
    return null;
  }, [record, currentFreelancerIds, freelancers]);

  if (!record) return null;

  if (disabled || !editable) {
    return (
      <div className="flex items-center h-full">
        <span
          className="text-xs text-muted-foreground truncate"
          title={displayFreelancers || "-"}
        >
          {displayFreelancers || "-"}
        </span>
      </div>
    );
  }

  const handleOpenChange = (nextOpen: boolean) => {
    if (nextOpen) {
      setSelectedIds(currentFreelancerIds);
    }
    setOpen(nextOpen);
  };

  const handleToggle = (freelancerId: number) => {
    setSelectedIds((prev) =>
      prev.includes(freelancerId)
        ? prev.filter((id) => id !== freelancerId)
        : [...prev, freelancerId]
    );
  };

  const handleApply = async (e: React.SyntheticEvent) => {
    stopCellEvent(e);
    const { vendorIds, variableIds, employeeIds } = extractAssigneeIds(record);
    const hasAny =
      selectedIds.length > 0 ||
      vendorIds.length > 0 ||
      variableIds.length > 0 ||
      employeeIds.length > 0;

    setOpen(false);
    if (!hasAny) {
      await onAssign(Number(record.id), { unassign: true });
    } else {
      await onAssign(Number(record.id), {
        freelancerIds: selectedIds,
        vendorIds,
        variableIds,
        employeeIds,
      });
    }
  };

  return (
    <div
      className="flex items-center h-full w-full"
      onClick={stopCellEvent}
      onDoubleClick={stopCellEvent}
      onMouseDown={stopCellEvent}
      onPointerDown={stopCellEvent}
    >
      <Popover open={open} onOpenChange={handleOpenChange}>
        <PopoverTrigger asChild>
          <button
            type="button"
            disabled={isUpdating}
            onClick={(e) => {
              stopCellEvent(e);
              handleOpenChange(true);
            }}
            onDoubleClick={stopCellEvent}
            onMouseDown={stopCellEvent}
            onPointerDown={stopCellEvent}
            className={cn(
              "flex items-center justify-between w-full h-7 px-2 py-1 text-xs rounded border transition-colors text-left font-normal cursor-pointer",
              displayFreelancers
                ? "bg-background border-input hover:bg-accent text-foreground font-medium"
                : "bg-muted/30 border-dashed border-muted-foreground/40 text-muted-foreground hover:bg-muted/70"
            )}
            title={displayFreelancers || "Select freelancer"}
          >
            <span className="truncate mr-1">
              {isUpdating ? "Saving..." : displayFreelancers || "Select freelancer"}
            </span>
            <ChevronsUpDown className="size-3 shrink-0 opacity-50" />
          </button>
        </PopoverTrigger>
        <PopoverContent
          className="p-0 w-72 z-50 shadow-lg"
          align="start"
          onClick={stopCellEvent}
          onDoubleClick={stopCellEvent}
          onMouseDown={stopCellEvent}
          onPointerDown={stopCellEvent}
        >
          <Command>
            <CommandInput placeholder="Search freelancer..." />
            <div className="flex items-center justify-between px-3 py-1.5 border-b text-[11px] text-muted-foreground bg-muted/30">
              <span className="font-medium">{selectedIds.length} selected</span>
              {selectedIds.length > 0 && (
                <button
                  type="button"
                  onClick={(e) => {
                    stopCellEvent(e);
                    setSelectedIds([]);
                  }}
                  className="text-destructive hover:underline text-[11px] font-medium cursor-pointer"
                >
                  Clear selection
                </button>
              )}
            </div>
            <CommandList className="max-h-60 overflow-y-auto">
              <CommandEmpty>No freelancers found.</CommandEmpty>
              <CommandGroup heading="Freelancers">
                {freelancers.map((fl) => {
                  const isSelected = selectedIds.includes(fl.id);
                  return (
                    <CommandItem
                      key={fl.id}
                      value={`${fl.name} ${fl.location || ""}__${fl.id}`}
                      onSelect={() => handleToggle(fl.id)}
                      className="cursor-pointer flex items-center justify-between"
                    >
                      <div className="flex items-center gap-2 min-w-0">
                        <div
                          className={cn(
                            "size-4 rounded flex items-center justify-center border transition-colors shrink-0",
                            isSelected
                              ? "bg-primary border-primary text-primary-foreground"
                              : "border-muted-foreground/40 bg-background"
                          )}
                        >
                          {isSelected && <Check className="size-3 stroke-[3]" />}
                        </div>
                        <div className="flex flex-col truncate">
                          <span className="text-xs font-medium truncate">{fl.name}</span>
                          <div className="flex items-center gap-1.5 text-[10px] text-muted-foreground">
                            {fl.location && <span>{fl.location}</span>}
                            {fl.location && fl.phoneNum && <span>•</span>}
                            {fl.phoneNum && <span>{fl.phoneNum}</span>}
                          </div>
                        </div>
                      </div>
                    </CommandItem>
                  );
                })}
              </CommandGroup>
            </CommandList>
            <div className="flex items-center justify-between p-2 px-3 border-t bg-muted/20">
              <span className="text-xs text-muted-foreground">
                {selectedIds.length} selected
              </span>
              <div className="flex items-center gap-1.5">
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-7 text-xs px-2 cursor-pointer"
                  onClick={() => setOpen(false)}
                >
                  Cancel
                </Button>
                <Button
                  type="button"
                  size="sm"
                  className="h-7 text-xs px-2.5 cursor-pointer"
                  disabled={isUpdating}
                  onClick={handleApply}
                >
                  {isUpdating ? "Saving..." : "Apply"}
                </Button>
              </div>
            </div>
          </Command>
        </PopoverContent>
      </Popover>
    </div>
  );
};

