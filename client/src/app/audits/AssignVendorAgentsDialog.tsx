import { useState, useEffect, useMemo } from "react";
import { format } from "date-fns";
import { toast } from "sonner";
import {
  Building2,
  Users,
  Plus,
  ChevronsUpDown,
  Trash2,
  Check,
  AlertCircle,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { Badge } from "@/components/ui/badge";
import { extractAssigneeIds } from "./AuditorAndFreelancerCells";

export interface AssignVendorAgentsDialogProps {
  audit: any | null;
  open: boolean;
  onClose: () => void;
  vendors: any[];
  variables: any[];
  internalAuditors?: any[];
  freelancers?: any[];
  onAssign: (auditId: number, payload: any) => Promise<void>;
  isSaving?: boolean;
}

export const AssignVendorAgentsDialog = ({
  audit,
  open,
  onClose,
  vendors,
  variables,
  internalAuditors = [],
  freelancers = [],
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

    const { vendorIds: extractedVendorIds, variableIds: extractedVarIds } =
      extractAssigneeIds(audit);

    // Initialize vendor IDs
    const vIds: number[] = [...extractedVendorIds];
    if (vIds.length === 0) {
      if (typeof audit?.vendor === "string" && audit.vendor.trim()) {
        const names = audit.vendor.split(",").map((s: string) => s.trim().toLowerCase());
        vendors.forEach((v) => {
          if (v?.name && names.includes(v.name.toLowerCase()) && !vIds.includes(v.id)) {
            vIds.push(v.id);
          }
        });
      } else if (audit?.vendor?.id != null && !vIds.includes(audit.vendor.id)) {
        vIds.push(audit.vendor.id);
      }
    }

    // Initialize variable (agent) IDs
    const varIds: number[] = [...extractedVarIds];
    if (varIds.length === 0) {
      if (typeof audit?.agent === "string" && audit.agent.trim()) {
        const names = audit.agent.split(",").map((s: string) => s.trim().toLowerCase());
        variables.forEach((v) => {
          if (v?.name && names.includes(v.name.toLowerCase()) && !varIds.includes(v.id)) {
            varIds.push(v.id);
          }
        });
      }
    }

    // Ensure vendor IDs include vendors of all selected agents
    varIds.forEach((agId) => {
      const ag = variables.find((v) => v.id === agId);
      const vid = ag?.vendor?.id ?? ag?.vendorId;
      if (vid != null && !vIds.includes(vid)) {
        vIds.push(vid);
      }
    });

    setSelectedVendorIds(vIds);
    setSelectedVariableIds(varIds);
  }, [audit, open, vendors, variables]);

  const handleAddVendor = (vendorId: number) => {
    if (!selectedVendorIds.includes(vendorId)) {
      setSelectedVendorIds((prev) => [...prev, vendorId]);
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

  // Validation: each selected vendor must have at least one agent in selectedVariableIds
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

    const { employeeIds, freelancerIds } = extractAssigneeIds(audit);

    // Fallback: if employeeIds was empty, match against employee names
    let resolvedEmployeeIds = [...employeeIds];
    if (resolvedEmployeeIds.length === 0 && internalAuditors.length > 0) {
      const names = audit.internalEmployees || audit.employees || [];
      if (Array.isArray(names) && names.length > 0) {
        resolvedEmployeeIds = internalAuditors
          .filter((a) => names.includes(a.name))
          .map((a) => a.id);
      }
    }

    // Fallback: if freelancerIds was empty, match against freelancer names
    let resolvedFreelancerIds = [...freelancerIds];
    if (resolvedFreelancerIds.length === 0 && freelancers.length > 0) {
      if (Array.isArray(audit.freelancers) && audit.freelancers.length > 0) {
        resolvedFreelancerIds = freelancers
          .filter((fl) => audit.freelancers.includes(fl.name))
          .map((fl) => fl.id);
      } else if (typeof audit.freelancer === "string" && audit.freelancer.trim()) {
        const match = freelancers.find((fl) => fl.name === audit.freelancer);
        if (match) resolvedFreelancerIds = [match.id];
      }
    }

    const payload: any = {
      vendorIds: selectedVendorIds,
      variableIds: selectedVariableIds,
      employeeIds: resolvedEmployeeIds,
      freelancerIds: resolvedFreelancerIds,
    };

    const hasAny =
      selectedVendorIds.length > 0 ||
      selectedVariableIds.length > 0 ||
      resolvedEmployeeIds.length > 0 ||
      resolvedFreelancerIds.length > 0;

    if (!hasAny) {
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

  const storeName = typeof audit?.store === "string" ? audit.store : audit?.store?.name || "";
  const cityName = typeof audit?.city === "string" ? audit.city : audit?.store?.city?.name || "";
  const scheduledDateStr = audit?.scheduledDate
    ? (() => {
        try {
          return format(new Date(audit.scheduledDate), "MMM dd, yyyy");
        } catch {
          return String(audit.scheduledDate);
        }
      })()
    : null;

  return (
    <Dialog open={open} onOpenChange={(isOpen) => !isOpen && onClose()}>
      <DialogContent className="max-w-2xl max-h-[85vh] flex flex-col p-0">
        <DialogHeader className="p-6 pb-2">
          <DialogTitle className="text-lg font-semibold flex items-center gap-2">
            <Building2 className="size-5 text-primary" />
            Update Vendor Agents
          </DialogTitle>
          <DialogDescription className="text-xs text-muted-foreground mt-1">
            {storeName && <span className="font-medium text-foreground">{storeName}</span>}
            {cityName && ` • ${cityName}`}
            {scheduledDateStr && ` • Audit date: ${scheduledDateStr}`}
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
                                  <div className="flex items-center gap-1.5 truncate">
                                    <span className="truncate">{ag.name}</span>
                                    {(ag.isSelf ||
                                      (vendor.name &&
                                        ag.name?.trim().toLowerCase() ===
                                          vendor.name?.trim().toLowerCase())) && (
                                      <Badge
                                        variant="outline"
                                        className="text-[9px] py-0 px-1 bg-primary/10 text-primary border-primary/30 shrink-0"
                                      >
                                        Self
                                      </Badge>
                                    )}
                                  </div>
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

          {/* Warning banner if any vendor has no chosen agents */}
          {selectedVendorIds.length > 0 && !allVendorsValid && (
            <div className="flex items-center gap-2 p-2.5 rounded-md bg-amber-100 text-amber-900 dark:bg-amber-950/40 dark:text-amber-300 text-xs border border-amber-300 dark:border-amber-800">
              <AlertCircle className="size-4 shrink-0" />
              <span>
                Please select at least one agent for each assigned vendor before saving.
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

