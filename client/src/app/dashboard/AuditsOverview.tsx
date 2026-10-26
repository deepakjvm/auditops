import { useCallback, useEffect, useMemo, useState } from "react";
import { FilterContext, ListBase, useGetList, useListContext } from "ra-core";
import type { RaRecord } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  CellClickedEvent,
  CellDoubleClickedEvent,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import {
  AutocompleteInput,
  FilterButton,
  FilterForm,
  ReferenceInput,
  SearchInput,
  SelectInput,
} from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Card, CardContent } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import {
  AlertCircle,
  Building2,
  Calendar,
  Check,
  ChevronsUpDown,
  Plus,
  Trash2,
  Users,
  X,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { apiUrl, httpClient } from "../dataProvider";
import { toast } from "sonner";
import { cn } from "@/lib/utils";

ModuleRegistry.registerModules([AllCommunityModule]);

interface UpcomingAudit extends RaRecord {
  scheduledDate?: string;
  store?: string;
  city?: string;
  client?: string;
  internalEmployees?: string[];
  employees?: string[];
  vendor?: string | null;
  vendorId?: number | null;
  vendorIds?: number[];
  vendors?: string[];
  agent?: string | null;
  agentId?: number | null;
  agentIds?: number[];
  freelancer?: string | null;
  freelancers?: string[];
  freelancerIds?: number[];
  status?: string;
}

interface AuditsOverviewProps {
  dateRange?: DateRange;
  pmId?: number;
}

const isAuditEditable = (record?: UpcomingAudit | null) => {
  if (!record || !record.scheduledDate) return false;
  if (record.status === "completed" || record.status === "cancelled") return false;
  try {
    const parts = String(record.scheduledDate).split("-");
    if (parts.length === 3) {
      const year = parseInt(parts[0], 10);
      const month = parseInt(parts[1], 10) - 1;
      const day = parseInt(parts[2], 10);
      const scheduled = new Date(year, month, day);
      const today = new Date();
      today.setHours(0, 0, 0, 0);
      return scheduled.getTime() > today.getTime();
    }
    const auditDate = new Date(record.scheduledDate);
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    return auditDate.getTime() > today.getTime();
  } catch {
    return false;
  }
};

const isAuditUnassigned = (record?: UpcomingAudit | null) => {
  if (!record) return false;
  if (record.status === "scheduled") return true;
  if (record.status === "completed") return false;
  const hasEmployees =
    (Array.isArray(record.internalEmployees) && record.internalEmployees.length > 0) ||
    (Array.isArray(record.employees) && record.employees.length > 0);
  const hasVendor = typeof record.vendor === "string" && record.vendor.trim() !== "";
  const hasFreelancer =
    (Array.isArray(record.freelancers) && record.freelancers.length > 0) ||
    (typeof record.freelancer === "string" && record.freelancer.trim() !== "");
  const hasAgent = typeof record.agent === "string" && record.agent.trim() !== "";
  return !hasEmployees && !hasVendor && !hasFreelancer && !hasAgent;
};

const statusChoices = [
  { id: "pending", name: "Unscheduled" },
  { id: "scheduled", name: "Unassigned" },
  { id: "assigned", name: "Assigned" },
  { id: "completed", name: "Completed" },
];

const upcomingFilters = [
  <SearchInput source="q" placeholder="Search party or client" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by client" label={false} optionText="name" />
  </ReferenceInput>,
  <SelectInput
    source="status"
    emptyText="All statuses"
    choices={statusChoices}
    alwaysOn
    label={false}
  />,
  <ReferenceInput source="employeeId" reference="internal-auditors">
    <AutocompleteInput placeholder="Filter by auditor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors">
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
];

const AuditsHeader = ({ dateRange }: { dateRange?: DateRange }) => {
  const { total, isPending } = useListContext();

  return (
    <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
      <div className="flex items-center gap-2">
        <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400">
          <Calendar className="size-5" />
        </div>
        <h2 className="text-xl font-semibold">
          {dateRange?.from ? "Audits" : "Upcoming Audits"}
        </h2>
        {!isPending && total !== undefined && (
          <Badge variant="outline" className="text-xs font-medium">
            {total}
          </Badge>
        )}
      </div>
      <div className="flex items-center gap-2">
        {dateRange?.from && (
          <Badge variant="secondary" className="text-xs font-normal">
            {format(dateRange.from, "MMM d, yyyy")}
            {dateRange.to &&
            format(dateRange.from, "yyyy-MM-dd") !== format(dateRange.to, "yyyy-MM-dd")
              ? ` - ${format(dateRange.to, "MMM d, yyyy")}`
              : ""}
          </Badge>
        )}
        <FilterButton />
      </div>
    </div>
  );
};

const stopCellEvent = (e: React.SyntheticEvent) => {
  e.stopPropagation();
  e.nativeEvent?.stopImmediatePropagation?.();
};

interface FreelancerCellProps {
  record?: UpcomingAudit;
  freelancers: any[];
  onAssign: (auditId: number, payload: any) => Promise<void>;
  isUpdating?: boolean;
}

const FreelancerCell = ({
  record,
  freelancers,
  onAssign,
  isUpdating,
}: FreelancerCellProps) => {
  const [open, setOpen] = useState(false);

  if (!record) return null;
  const editable = isAuditEditable(record);

  const displayFreelancer =
    record.freelancer ||
    (Array.isArray(record.freelancers) && record.freelancers.length > 0
      ? record.freelancers.join(", ")
      : null);

  if (!editable) {
    return (
      <div className="flex items-center h-full">
        <span
          className="text-xs text-muted-foreground truncate"
          title={displayFreelancer || "-"}
        >
          {displayFreelancer || "-"}
        </span>
      </div>
    );
  }

  return (
    <div
      className="flex items-center h-full w-full"
      onClick={stopCellEvent}
      onDoubleClick={stopCellEvent}
      onMouseDown={stopCellEvent}
      onPointerDown={stopCellEvent}
    >
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger asChild>
          <button
            type="button"
            disabled={isUpdating}
            onClick={(e) => {
              stopCellEvent(e);
              setOpen(true);
            }}
            onDoubleClick={stopCellEvent}
            onMouseDown={stopCellEvent}
            onPointerDown={stopCellEvent}
            className={cn(
              "flex items-center justify-between w-full h-7 px-2 py-1 text-xs rounded border transition-colors text-left font-normal cursor-pointer",
              displayFreelancer
                ? "bg-background border-input hover:bg-accent text-foreground font-medium"
                : "bg-muted/30 border-dashed border-muted-foreground/40 text-muted-foreground hover:bg-muted/70"
            )}
            title={displayFreelancer || "Select freelancer"}
          >
            <span className="truncate mr-1">
              {isUpdating ? "Saving..." : displayFreelancer || "Select freelancer"}
            </span>
            <ChevronsUpDown className="size-3 shrink-0 opacity-50" />
          </button>
        </PopoverTrigger>
        <PopoverContent
          className="p-0 w-64 z-50 shadow-lg"
          align="start"
          onClick={stopCellEvent}
          onDoubleClick={stopCellEvent}
          onMouseDown={stopCellEvent}
          onPointerDown={stopCellEvent}
        >
          <Command>
            <CommandInput placeholder="Search freelancer..." />
            <CommandList>
              <CommandEmpty>No freelancers found.</CommandEmpty>
              {displayFreelancer && (
                <CommandGroup heading="Actions">
                  <CommandItem
                    value="action_clear_freelancer"
                    onSelect={() => {
                      setOpen(false);
                      const payload: any = { freelancerIds: [] };
                      if (record.vendorIds && record.vendorIds.length > 0) {
                        payload.vendorIds = record.vendorIds;
                      } else if (record.vendorId) {
                        payload.vendorIds = [record.vendorId];
                      }
                      payload.variableIds =
                        record.agentIds || (record.agentId ? [record.agentId] : []);
                      if (
                        record.internalEmployees &&
                        record.internalEmployees.length > 0
                      ) {
                        payload.employeeIds = record.employeeIds || [];
                      }
                      if (
                        (!payload.vendorIds || payload.vendorIds.length === 0) &&
                        (!record.internalEmployees || record.internalEmployees.length === 0)
                      ) {
                        onAssign(Number(record.id), { unassign: true });
                      } else {
                        onAssign(Number(record.id), payload);
                      }
                    }}
                    className="text-destructive font-medium text-xs cursor-pointer"
                  >
                    <X className="mr-2 size-3.5" />
                    Clear Freelancer
                  </CommandItem>
                </CommandGroup>
              )}
              <CommandGroup heading="Freelancers">
                {freelancers.map((fl) => {
                  const isSelected =
                    (record.freelancerIds && record.freelancerIds.includes(fl.id)) ||
                    record.freelancer === fl.name;
                  return (
                    <CommandItem
                      key={fl.id}
                      value={`${fl.name} ${fl.location || ""}__${fl.id}`}
                      onSelect={() => {
                        setOpen(false);
                        const payload: any = {
                          freelancerIds: [fl.id],
                        };
                        if (record.vendorIds && record.vendorIds.length > 0) {
                          payload.vendorIds = record.vendorIds;
                        } else if (record.vendorId) {
                          payload.vendorIds = [record.vendorId];
                        }
                        payload.variableIds =
                          record.agentIds || (record.agentId ? [record.agentId] : []);
                        if (
                          record.internalEmployees &&
                          record.internalEmployees.length > 0
                        ) {
                          payload.employeeIds = record.employeeIds || [];
                        }
                        onAssign(Number(record.id), payload);
                      }}
                      className="cursor-pointer"
                    >
                      <Check
                        className={cn(
                          "mr-2 size-3.5",
                          isSelected ? "opacity-100" : "opacity-0"
                        )}
                      />
                      <div className="flex flex-col">
                        <span className="text-xs font-medium">{fl.name}</span>
                        <div className="flex items-center gap-1.5 text-[10px] text-muted-foreground">
                          {fl.location && <span>{fl.location}</span>}
                          {fl.location && fl.phoneNum && <span>•</span>}
                          {fl.phoneNum && <span>{fl.phoneNum}</span>}
                        </div>
                      </div>
                    </CommandItem>
                  );
                })}
              </CommandGroup>
            </CommandList>
          </Command>
        </PopoverContent>
      </Popover>
    </div>
  );
};

interface AssignVendorAgentsDialogProps {
  audit: UpcomingAudit | null;
  open: boolean;
  onClose: () => void;
  vendors: any[];
  variables: any[];
  onAssign: (auditId: number, payload: any) => Promise<void>;
  isSaving?: boolean;
}

const AssignVendorAgentsDialog = ({
  audit,
  open,
  onClose,
  vendors,
  variables,
  onAssign,
  isSaving,
}: AssignVendorAgentsDialogProps) => {
  const [selectedVendorIds, setSelectedVendorIds] = useState<number[]>([]);
  const [selectedVariableIds, setSelectedVariableIds] = useState<number[]>([]);
  const [addVendorOpen, setAddVendorOpen] = useState(false);

  useEffect(() => {
    if (!audit || !open) {
      setSelectedVendorIds([]);
      setSelectedVariableIds([]);
      return;
    }

    // Initialize vendor IDs
    const vIds: number[] = [];
    if (Array.isArray(audit.vendorIds) && audit.vendorIds.length > 0) {
      audit.vendorIds.forEach((id) => {
        if (id != null && !vIds.includes(Number(id))) vIds.push(Number(id));
      });
    } else if (audit.vendorId != null) {
      vIds.push(Number(audit.vendorId));
    } else if (audit.vendor) {
      const names = audit.vendor.split(",").map((s) => s.trim().toLowerCase());
      vendors.forEach((v) => {
        if (v?.name && names.includes(v.name.toLowerCase()) && !vIds.includes(v.id)) {
          vIds.push(v.id);
        }
      });
    }
    setSelectedVendorIds(vIds);

    // Initialize variable (agent) IDs
    const varIds: number[] = [];
    if (Array.isArray(audit.agentIds) && audit.agentIds.length > 0) {
      audit.agentIds.forEach((id) => {
        if (id != null && !varIds.includes(Number(id))) varIds.push(Number(id));
      });
    } else if (audit.agentId != null) {
      varIds.push(Number(audit.agentId));
    } else if (audit.agent) {
      const names = audit.agent.split(",").map((s) => s.trim().toLowerCase());
      variables.forEach((v) => {
        if (v?.name && names.includes(v.name.toLowerCase()) && !varIds.includes(v.id)) {
          varIds.push(v.id);
        }
      });
    }
    setSelectedVariableIds(varIds);
  }, [audit, open, vendors, variables]);

  const handleAddVendor = (vendorId: number) => {
    if (!selectedVendorIds.includes(vendorId)) {
      setSelectedVendorIds((prev) => [...prev, vendorId]);

      // If this vendor has only 1 registered agent, automatically select it
      const vendorAgents = variables.filter(
        (v) => (v.vendor?.id ?? v.vendorId) === vendorId
      );
      if (vendorAgents.length === 1) {
        const agId = vendorAgents[0].id;
        setSelectedVariableIds((prev) => (prev.includes(agId) ? prev : [...prev, agId]));
      }
    }
    setAddVendorOpen(false);
  };

  const handleRemoveVendor = (vendorId: number) => {
    setSelectedVendorIds((prev) => prev.filter((id) => id !== vendorId));
    // Remove agents belonging to this vendor
    const vendorAgentIds = new Set(
      variables
        .filter((v) => (v.vendor?.id ?? v.vendorId) === vendorId)
        .map((v) => v.id)
    );
    setSelectedVariableIds((prev) => prev.filter((id) => !vendorAgentIds.has(id)));
  };

  const handleToggleAgent = (agentId: number) => {
    setSelectedVariableIds((prev) =>
      prev.includes(agentId) ? prev.filter((id) => id !== agentId) : [...prev, agentId]
    );
  };

  // Check validation: each selected vendor must have at least one agent in selectedVariableIds
  const vendorValidationStatus = useMemo(() => {
    return selectedVendorIds.map((vid) => {
      const vendorObj = vendors.find((v) => v.id === vid) || { id: vid, name: `Vendor #${vid}` };
      const vendorAgents = variables.filter((v) => (v.vendor?.id ?? v.vendorId) === vid);
      const chosenAgents = vendorAgents.filter((ag) => selectedVariableIds.includes(ag.id));
      return {
        vendorId: vid,
        vendor: vendorObj,
        agents: vendorAgents,
        chosenAgents,
        isValid: chosenAgents.length > 0,
      };
    });
  }, [selectedVendorIds, selectedVariableIds, vendors, variables]);

  const allVendorsValid = vendorValidationStatus.every((status) => status.isValid);

  const handleSave = async () => {
    if (!audit) return;
    if (selectedVendorIds.length > 0 && !allVendorsValid) {
      toast.warning("Please select at least one agent for each assigned vendor.");
      return;
    }

    const payload: any = {
      vendorIds: selectedVendorIds,
      variableIds: selectedVariableIds,
      freelancerIds: audit.freelancerIds || [],
    };
    if (audit.internalEmployees && audit.internalEmployees.length > 0) {
      payload.employeeIds = audit.employeeIds || [];
    }
    if (
      selectedVendorIds.length === 0 &&
      (!audit.freelancerIds || audit.freelancerIds.length === 0) &&
      (!audit.internalEmployees || audit.internalEmployees.length === 0)
    ) {
      payload.unassign = true;
    }

    await onAssign(Number(audit.id), payload);
    onClose();
  };

  const handleClearAll = () => {
    setSelectedVendorIds([]);
    setSelectedVariableIds([]);
  };

  const availableVendorsToAdd = vendors.filter(
    (v) => !selectedVendorIds.includes(v.id)
  );

  return (
    <Dialog open={open} onOpenChange={(isOpen) => !isOpen && onClose()}>
      <DialogContent className="max-w-2xl max-h-[85vh] flex flex-col p-0">
        <DialogHeader className="p-6 pb-2">
          <DialogTitle className="text-lg font-semibold flex items-center gap-2">
            <Building2 className="size-5 text-primary" />
            Select Vendor Agents
          </DialogTitle>
          <DialogDescription className="text-xs text-muted-foreground mt-1">
            {audit?.store && <span className="font-medium text-foreground">{audit.store}</span>}
            {audit?.city && ` • ${audit.city}`}
            {audit?.scheduledDate && ` • Audit date: ${format(new Date(audit.scheduledDate), "MMM dd, yyyy")}`}
          </DialogDescription>
        </DialogHeader>

        <div className="flex-1 overflow-y-auto px-6 py-2 space-y-4">
          {/* Add Vendor Selector */}
          <div className="flex items-center justify-between gap-3 p-3 bg-muted/40 rounded-lg border">
            <div>
              <p className="text-xs font-semibold text-foreground">Add Vendor</p>
              <p className="text-[11px] text-muted-foreground">
                Select a vendor to assign to this audit
              </p>
            </div>
            <Popover open={addVendorOpen} onOpenChange={setAddVendorOpen}>
              <PopoverTrigger asChild>
                <Button variant="outline" size="sm" className="h-8 text-xs font-normal gap-1.5 cursor-pointer">
                  <Plus className="size-3.5" />
                  Select Vendor
                  <ChevronsUpDown className="size-3 opacity-50 ml-1" />
                </Button>
              </PopoverTrigger>
              <PopoverContent className="p-0 w-64" align="end">
                <Command>
                  <CommandInput placeholder="Search vendor to add..." />
                  <CommandList>
                    <CommandEmpty>No available vendors.</CommandEmpty>
                    <CommandGroup heading="Vendors">
                      {availableVendorsToAdd.map((v) => (
                        <CommandItem
                          key={v.id}
                          value={`${v.name}__${v.id}`}
                          onSelect={() => handleAddVendor(v.id)}
                          className="cursor-pointer text-xs"
                        >
                          <Building2 className="mr-2 size-3.5 text-muted-foreground" />
                          <div className="flex flex-col">
                            <span className="font-medium">{v.name}</span>
                            {v.phoneNum && (
                              <span className="text-[10px] text-muted-foreground">{v.phoneNum}</span>
                            )}
                          </div>
                        </CommandItem>
                      ))}
                    </CommandGroup>
                  </CommandList>
                </Command>
              </PopoverContent>
            </Popover>
          </div>

          {/* Vendors & Agents List */}
          {selectedVendorIds.length === 0 ? (
            <div className="flex flex-col items-center justify-center p-8 text-center border border-dashed rounded-lg bg-muted/15">
              <Users className="size-9 text-muted-foreground/40 mb-2" />
              <p className="text-sm font-medium text-foreground">No vendors assigned</p>
              <p className="text-xs text-muted-foreground mt-0.5 max-w-sm">
                Click &quot;Select Vendor&quot; above to add vendors and assign their agents.
              </p>
            </div>
          ) : (
            <div className="space-y-3">
              {vendorValidationStatus.map((status) => {
                const { vendor, agents, chosenAgents, isValid } = status;
                return (
                  <div
                    key={status.vendorId}
                    className={cn(
                      "rounded-lg border p-3.5 transition-all space-y-3",
                      isValid
                        ? "border-border bg-card shadow-xs"
                        : "border-amber-400 bg-amber-50/30 dark:border-amber-800 dark:bg-amber-950/20"
                    )}
                  >
                    <div className="flex items-center justify-between pb-2 border-b">
                      <div className="flex items-center gap-2">
                        <Building2 className="size-4 text-primary" />
                        <span className="font-semibold text-sm">{vendor.name}</span>
                        {vendor.phoneNum && (
                          <span className="text-xs text-muted-foreground">({vendor.phoneNum})</span>
                        )}
                        <Badge
                          variant={isValid ? "secondary" : "outline"}
                          className={cn(
                            "text-[10px] py-0 px-2 h-4.5 font-medium",
                            !isValid && "border-amber-500 text-amber-700 dark:text-amber-400"
                          )}
                        >
                          {chosenAgents.length} {chosenAgents.length === 1 ? "agent" : "agents"} selected
                        </Badge>
                      </div>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        onClick={() => handleRemoveVendor(status.vendorId)}
                        className="h-7 w-7 p-0 text-muted-foreground hover:text-destructive hover:bg-destructive/10 cursor-pointer"
                        title="Remove vendor"
                      >
                        <Trash2 className="size-3.5" />
                      </Button>
                    </div>

                    {/* Agent Checkboxes */}
                    {agents.length === 0 ? (
                      <p className="text-xs text-amber-600 dark:text-amber-400 py-1">
                        ⚠️ This vendor has no registered agents. Please add agents to this vendor before assigning.
                      </p>
                    ) : (
                      <div className="space-y-2">
                        <div className="flex items-center justify-between text-xs">
                          <span className="font-medium text-muted-foreground">
                            Select agents for {vendor.name}:
                          </span>
                          {!isValid && (
                            <span className="text-amber-600 dark:text-amber-400 font-semibold text-[11px] flex items-center gap-1">
                              <AlertCircle className="size-3" />
                              Required: select at least 1 agent
                            </span>
                          )}
                        </div>
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                          {agents.map((ag) => {
                            const isChecked = selectedVariableIds.includes(ag.id);
                            return (
                              <button
                                type="button"
                                key={ag.id}
                                onClick={() => handleToggleAgent(ag.id)}
                                className={cn(
                                  "flex items-center gap-2.5 p-2 rounded-md border text-xs text-left transition-colors cursor-pointer",
                                  isChecked
                                    ? "bg-primary/10 border-primary text-primary font-medium"
                                    : "bg-background border-input hover:bg-muted text-foreground"
                                )}
                              >
                                <div
                                  className={cn(
                                    "size-4 rounded flex items-center justify-center border transition-colors shrink-0",
                                    isChecked
                                      ? "bg-primary border-primary text-primary-foreground"
                                      : "border-muted-foreground/40 bg-background"
                                  )}
                                >
                                  {isChecked && <Check className="size-3 stroke-[3]" />}
                                </div>
                                <div className="flex flex-col truncate">
                                  <span className="truncate">{ag.name}</span>
                                  {ag.phoneNum && (
                                    <span className="text-[10px] text-muted-foreground">{ag.phoneNum}</span>
                                  )}
                                </div>
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}

          {/* Warning banner if any vendor has 0 agents */}
          {selectedVendorIds.length > 0 && !allVendorsValid && (
            <div className="flex items-center gap-2 p-2.5 rounded-md bg-amber-100 text-amber-900 dark:bg-amber-950/40 dark:text-amber-300 text-xs border border-amber-300 dark:border-amber-800">
              <AlertCircle className="size-4 shrink-0" />
              <span>
                Vendors cannot be assigned on their own. Please select at least one agent for each vendor before saving.
              </span>
            </div>
          )}
        </div>

        <DialogFooter className="p-4 px-6 border-t flex flex-row items-center justify-between sm:justify-between bg-muted/20">
          <div>
            {selectedVendorIds.length > 0 && (
              <Button
                type="button"
                variant="ghost"
                size="sm"
                onClick={handleClearAll}
                className="text-xs text-destructive hover:bg-destructive/10 cursor-pointer"
              >
                Clear all vendors
              </Button>
            )}
          </div>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onClose}
              disabled={isSaving}
              className="text-xs cursor-pointer"
            >
              Cancel
            </Button>
            <Button
              type="button"
              size="sm"
              onClick={handleSave}
              disabled={isSaving || (selectedVendorIds.length > 0 && !allVendorsValid)}
              className="text-xs cursor-pointer"
            >
              {isSaving ? "Saving..." : "Save Changes"}
            </Button>
          </div>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

const AuditsOverviewGrid = ({
  onSelectAudit,
}: {
  onSelectAudit: (id: number) => void;
}) => {
  const { data, isPending } = useListContext<UpcomingAudit>();
  const queryClient = useQueryClient();
  const [updatingAuditId, setUpdatingAuditId] = useState<number | null>(null);
  const [assigningAudit, setAssigningAudit] = useState<UpcomingAudit | null>(null);

  const { data: vendorsData = [] } = useGetList("vendors", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: variablesData = [] } = useGetList("variables", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const { data: freelancersData = [] } = useGetList("freelancers", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const handleAssign = useCallback(
    async (auditId: number, payload: any) => {
      setUpdatingAuditId(auditId);
      try {
        await httpClient(`${apiUrl}/audits/${auditId}/assign`, {
          method: "PUT",
          body: JSON.stringify(payload),
        });
        toast.success("Audit assignment updated successfully");
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: ["audits/upcoming"] }),
          queryClient.invalidateQueries({ queryKey: ["audits"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
          queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
          queryClient.invalidateQueries({ queryKey: ["unassignedCnt"] }),
          queryClient.invalidateQueries({ queryKey: ["assignedCnt"] }),
        ]);
      } catch (error: any) {
        const msg =
          error?.body?.message ||
          error?.message ||
          "Failed to update audit assignment";
        toast.error(msg);
      } finally {
        setUpdatingAuditId(null);
      }
    },
    [queryClient]
  );

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const columnDefs = useMemo<ColDef<UpcomingAudit>[]>(
    () => [
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        minWidth: 125,
        flex: 0.8,
        valueFormatter: (params) => {
          if (!params.value) return "-";
          try {
            return format(new Date(params.value), "MMM dd, yyyy");
          } catch {
            return String(params.value);
          }
        },
      },
      {
        headerName: "Party name",
        field: "store",
        minWidth: 160,
        flex: 1.1,
        cellClass: "font-medium",
      },
      {
        headerName: "City",
        field: "city",
        minWidth: 100,
        flex: 0.7,
      },
      {
        headerName: "Client",
        field: "client",
        minWidth: 110,
        flex: 0.8,
      },
      {
        headerName: "Auditor",
        minWidth: 120,
        flex: 0.8,
        valueGetter: (params) => {
          const record = params.data;
          if (!record) return "-";
          const emps =
            record.internalEmployees?.join(", ") ||
            record.employees?.join(", ");
          if (emps) return emps;
          if (record.status === "completed") return "Completed";
          return "-";
        },
      },
      {
        headerName: "Vendor",
        field: "vendor",
        colId: "vendor",
        minWidth: 140,
        flex: 0.9,
        valueGetter: (params) => params.data?.vendor || "-",
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const vendorStr = params.data?.vendor;
          if (!vendorStr) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={vendorStr}>{vendorStr}</span>;
        },
      },
      {
        headerName: "Agent",
        field: "agent",
        colId: "agent",
        minWidth: 140,
        flex: 0.9,
        valueGetter: (params) => params.data?.agent || "-",
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const agentStr = params.data?.agent;
          if (!agentStr) return <span className="text-muted-foreground">-</span>;
          return <span className="truncate" title={agentStr}>{agentStr}</span>;
        },
      },
      {
        headerName: "Freelancers",
        field: "freelancer",
        colId: "freelancer",
        minWidth: 150,
        flex: 1.0,
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => (
          <FreelancerCell
            record={params.data}
            freelancers={freelancersData}
            onAssign={handleAssign}
            isUpdating={updatingAuditId === params.data?.id}
          />
        ),
      },
      {
        headerName: "Status",
        field: "status",
        minWidth: 110,
        flex: 0.7,
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const record = params.data;
          if (!record) return null;
          if (record.status === "completed") {
            return (
              <div className="flex items-center h-full">
                <Badge
                  variant="outline"
                  className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800 text-[11px] font-medium px-1.5 py-0"
                >
                  Completed
                </Badge>
              </div>
            );
          }
          if (
            record.status === "assigned" ||
            (!isAuditUnassigned(record) && record.status !== "scheduled")
          ) {
            return (
              <div className="flex items-center h-full">
                <Badge
                  variant="outline"
                  className="bg-indigo-100/80 text-indigo-800 border-indigo-300 dark:bg-indigo-950/60 dark:text-indigo-300 dark:border-indigo-800 text-[11px] font-medium px-1.5 py-0"
                >
                  Assigned
                </Badge>
              </div>
            );
          }
          if (record.status === "pending") {
            return (
              <div className="flex items-center h-full">
                <Badge
                  variant="outline"
                  className="bg-yellow-50 text-yellow-800 border-yellow-300 dark:bg-yellow-950/40 dark:text-yellow-400 text-[11px] font-medium px-1.5 py-0"
                >
                  Unscheduled
                </Badge>
              </div>
            );
          }
          return (
            <div className="flex items-center h-full">
              <Badge
                variant="outline"
                className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium px-1.5 py-0"
              >
                Unassigned
              </Badge>
            </div>
          );
        },
      },
      {
        headerName: "Vendor Agents",
        field: "actions" as any,
        colId: "actions",
        minWidth: 175,
        flex: 1.1,
        sortable: false,
        filter: false,
        cellRenderer: (params: ICellRendererParams<UpcomingAudit>) => {
          const record = params.data;
          const editable = isAuditEditable(record);
          return (
            <div
              className="flex items-center h-full"
              onClick={stopCellEvent}
              onDoubleClick={stopCellEvent}
              onMouseDown={stopCellEvent}
              onPointerDown={stopCellEvent}
            >
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={!editable}
                onClick={(e) => {
                  stopCellEvent(e);
                  if (record) {
                    setAssigningAudit(record);
                  }
                }}
                className={cn(
                  "h-7 px-2.5 text-xs font-normal transition-colors cursor-pointer",
                  record?.vendor
                    ? "bg-primary/5 hover:bg-primary/15 border-primary/40 text-primary font-medium"
                    : "hover:bg-muted text-muted-foreground"
                )}
                title={
                  !editable
                    ? "Completed, cancelled, or past audits cannot be assigned"
                    : "Select or modify vendors and vendor agents"
                }
              >
                <Users className="size-3 mr-1.5" />
                Select vendor agents
              </Button>
            </div>
          );
        },
      },
    ],
    [
      freelancersData,
      handleAssign,
      updatingAuditId,
    ]
  );

  const rowClassRules = useMemo(
    () => ({
      "bg-amber-50/70 hover:bg-amber-100/70 dark:bg-amber-950/30 dark:hover:bg-amber-950/50 border-l-4 border-l-amber-500 font-medium cursor-pointer":
        (params: { data?: UpcomingAudit }) => isAuditUnassigned(params.data),
      "hover:bg-emerald-50/50 dark:hover:bg-emerald-950/20 border-l-4 border-l-emerald-500 cursor-pointer":
        (params: { data?: UpcomingAudit }) => params.data?.status === "completed",
      "hover:bg-muted/50 border-l-4 border-l-indigo-400 cursor-pointer":
        (params: { data?: UpcomingAudit }) =>
          Boolean(params.data && params.data.status !== "completed" && !isAuditUnassigned(params.data)),
    }),
    []
  );

  const handleCellClick = useCallback(
    (event: CellClickedEvent<UpcomingAudit> | CellDoubleClickedEvent<UpcomingAudit>) => {
      const colId = event.column?.getColId() || event.colDef?.field;
      if (colId === "actions" || colId === "freelancer") {
        return;
      }
      const target = event.event?.target as HTMLElement | null;
      if (
        target?.closest(
          'button, [role="combobox"], [data-slot="popover"], [data-slot="popover-content"], [data-radix-popper-content-wrapper], [data-slot="command"], [data-slot="dialog"], input, [tabindex]'
        )
      ) {
        return;
      }
      if (event.data?.id) {
        onSelectAudit(Number(event.data.id));
      }
    },
    [onSelectAudit]
  );

  return (
    <>
      <div className={`w-full h-[400px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<UpcomingAudit>
          rowData={data || []}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          rowClassRules={rowClassRules}
          loading={isPending}
          pagination={true}
          paginationPageSize={10}
          paginationPageSizeSelector={[10, 20, 50, 100]}
          enableCellTextSelection={true}
          animateRows={true}
          onCellClicked={handleCellClick}
          onCellDoubleClicked={handleCellClick}
        />
      </div>

      <AssignVendorAgentsDialog
        audit={assigningAudit}
        open={!!assigningAudit}
        onClose={() => setAssigningAudit(null)}
        vendors={vendorsData}
        variables={variablesData}
        onAssign={handleAssign}
        isSaving={updatingAuditId === assigningAudit?.id}
      />
    </>
  );
};

export const AuditsOverview = ({ dateRange, pmId }: AuditsOverviewProps) => {
  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(null);

  const filter = useMemo(() => {
    const filterObj: Record<string, unknown> = {};
    if (dateRange?.from) {
      filterObj.dateRange = {
        from: format(dateRange.from, "yyyy-MM-dd"),
        to: format(dateRange.to ?? dateRange.from, "yyyy-MM-dd"),
      };
    }
    if (pmId) {
      filterObj.pmId = pmId;
    }
    return Object.keys(filterObj).length > 0 ? filterObj : undefined;
  }, [dateRange, pmId]);

  return (
    <Card>
      <CardContent>
        <ListBase
          key={filter ? JSON.stringify(filter) : "upcoming"}
          resource="audits/upcoming"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "scheduledDate", order: "ASC" }}
        >
          <FilterContext.Provider value={upcomingFilters}>
            <AuditsHeader dateRange={dateRange} />
            <div className="mb-3">
              <FilterForm />
            </div>
            <AuditsOverviewGrid onSelectAudit={setSelectedAuditId} />
          </FilterContext.Provider>
        </ListBase>
      </CardContent>
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </Card>
  );
};

export default AuditsOverview;
