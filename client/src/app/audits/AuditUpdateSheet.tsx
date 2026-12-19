import * as React from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { toast } from "sonner";
import {
  Calendar,
  AlertTriangle,
  Building2,
  MapPin,
  FileText,
  User,
  Users,
  Briefcase,
  Loader2,
  Trash2,
  CheckCircle2,
  Info,
  Clock,
  DollarSign,
  Layers,
  ExternalLink,
  X,
  XCircle,
  ChevronsUpDown,
} from "lucide-react";
import { useGetIdentity, useGetList, usePermissions } from "ra-core";

import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetDescription,
  SheetFooter,
} from "@/components/ui/sheet";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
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
import { AuditDetailResponse } from "../types";
import { CancelDialog } from "./CancelDialog";
import { DeleteAuditDialog } from "./DeleteAuditDialog";

interface AuditUpdateSheetProps {
  auditId: number | string | null;
  open: boolean;
  onClose: () => void;
  onSuccess?: () => void;
}

export const AuditUpdateSheet: React.FC<AuditUpdateSheetProps> = ({
  auditId,
  open,
  onClose,
  onSuccess,
}) => {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const { permissions } = usePermissions();
  const { data: identity } = useGetIdentity();
  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));
  const isOyoUser = Boolean(identity?.isOyo);

  const [deleteOpen, setDeleteOpen] = React.useState(false);
  const [cancelOpen, setCancelOpen] = React.useState(false);

  // Form states
  const [scheduledDate, setScheduledDate] = React.useState("");
  const [endDate, setEndDate] = React.useState("");
  const [shift, setShift] = React.useState("");
  const [fromTime, setFromTime] = React.useState("");
  const [toTime, setToTime] = React.useState("");
  const [commercial, setCommercial] = React.useState("");
  const [partyCode, setPartyCode] = React.useState("");
  const [partyName, setPartyName] = React.useState("");
  const [storeType, setStoreType] = React.useState("");
  const [stockistType, setStockistType] = React.useState("");
  const [cityName, setCityName] = React.useState("");
  const [metroType, setMetroType] = React.useState<"Metro" | "Non-Metro" | "">("");
  const [gstin, setGstin] = React.useState("");
  const [address, setAddress] = React.useState("");
  const [phone, setPhone] = React.useState("");
  const [email, setEmail] = React.useState("");

  const [clientName, setClientName] = React.useState("");
  const [brandName, setBrandName] = React.useState("");

  const [soh, setSoh] = React.useState("");
  const [stockValue, setStockValue] = React.useState("");
  const [note, setNote] = React.useState("");

  // Team tab states: only pre-existing IDs / records
  const [selectedAuditorNames, setSelectedAuditorNames] = React.useState<string[]>([]);
  const [selectedVendorIds, setSelectedVendorIds] = React.useState<number[]>([]);
  const [selectedVariableIds, setSelectedVariableIds] = React.useState<number[]>([]);
  const [selectedFreelancerIds, setSelectedFreelancerIds] = React.useState<number[]>([]);
  const [vendorSearchOpen, setVendorSearchOpen] = React.useState(false);
  const [freelancerSearchOpen, setFreelancerSearchOpen] = React.useState(false);

  // Fetch full details of the audit
  const {
    data: audit,
    isLoading,
    isError,
  } = useQuery<AuditDetailResponse | null>({
    queryKey: ["auditDetails", auditId],
    queryFn: async () => {
      if (!auditId) return null;
      const response = await httpClient(`${apiUrl}/audits/${auditId}`);
      return response.json;
    },
    enabled: !!auditId && open,
  });

  const isOyoAudit = Boolean(
    isOyoUser ||
      (audit as any)?.hotel != null ||
      (audit as any)?.isOyo ||
      audit?.store?.brand?.client?.name?.trim().toLowerCase() === "oyo" ||
      audit?.proforma?.client?.name?.trim().toLowerCase() === "oyo"
  );

  // Reference data
  const { data: clientsData = [] } = useGetList(
    "clients",
    {
      pagination: { page: 1, perPage: 1000 },
      sort: { field: "name", order: "ASC" },
      filter: !isBusinessHead ? { managedByMe: true } : {},
    },
    { enabled: open && !isOyoAudit }
  );

  const selectedClientId = React.useMemo(() => {
    if (isOyoAudit || !clientName.trim()) return null;
    const matchedClient = (clientsData as any[]).find(
      (c) => c.name?.trim().toLowerCase() === clientName.trim().toLowerCase()
    );
    if (matchedClient?.id) return matchedClient.id;
    if (audit?.store?.brand?.client?.name?.trim().toLowerCase() === clientName.trim().toLowerCase()) {
      return audit.store.brand.client.id;
    }
    return null;
  }, [isOyoAudit, clientName, clientsData, audit]);

  const { data: brandsData = [] } = useGetList(
    "brands",
    {
      pagination: { page: 1, perPage: 200 },
      sort: { field: "name", order: "ASC" },
      filter: selectedClientId ? { clientId: selectedClientId } : {},
    },
    { enabled: open && !isOyoAudit && !!selectedClientId }
  );

  const { data: internalAuditorsData = [] } = useGetList(
    "internal-auditors",
    {
      pagination: { page: 1, perPage: 200 },
      sort: { field: "name", order: "ASC" },
      filter: { includePms: true },
    },
    { enabled: open }
  );

  const [vendorSearch, setVendorSearch] = React.useState("");
  const [debouncedVendorSearch, setDebouncedVendorSearch] = React.useState("");
  React.useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedVendorSearch(vendorSearch);
    }, 250);
    return () => clearTimeout(timer);
  }, [vendorSearch]);

  const { data: vendorsData = [], isPending: isVendorsLoading } = useGetList(
    "vendors",
    {
      pagination: { page: 1, perPage: 20 },
      sort: { field: "name", order: "ASC" },
      filter: debouncedVendorSearch.trim() ? { q: debouncedVendorSearch.trim() } : {},
    },
    { enabled: open }
  );

  const { data: variablesData = [] } = useGetList(
    "variables",
    {
      pagination: { page: 1, perPage: 200 },
      sort: { field: "name", order: "ASC" },
      filter: selectedVendorIds.length > 0 ? { vendorIds: selectedVendorIds } : {},
    },
    { enabled: open && selectedVendorIds.length > 0 }
  );

  const [freelancerSearch, setFreelancerSearch] = React.useState("");
  const [debouncedFreelancerSearch, setDebouncedFreelancerSearch] = React.useState("");
  React.useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedFreelancerSearch(freelancerSearch);
    }, 250);
    return () => clearTimeout(timer);
  }, [freelancerSearch]);

  const { data: freelancersData = [], isPending: isFreelancersLoading } = useGetList(
    "freelancers",
    {
      pagination: { page: 1, perPage: 20 },
      sort: { field: "name", order: "ASC" },
      filter: debouncedFreelancerSearch.trim() ? { q: debouncedFreelancerSearch.trim() } : {},
    },
    { enabled: open }
  );

  // Cache selected vendor/freelancer records so they remain accessible across search queries
  const [knownVendors, setKnownVendors] = React.useState<Record<number, any>>({});
  const [knownFreelancers, setKnownFreelancers] = React.useState<Record<number, any>>({});

  React.useEffect(() => {
    if (vendorsData && vendorsData.length > 0) {
      setKnownVendors((prev) => {
        const next = { ...prev };
        for (const v of vendorsData) {
          if (v && v.id) next[v.id] = v;
        }
        return next;
      });
    }
  }, [vendorsData]);

  React.useEffect(() => {
    const vendors = audit?.vendors;
    const v = audit?.vendor;
    const vars = audit?.assignedAgents || audit?.assignedVars;
    if (vendors || v || vars) {
      setKnownVendors((prev) => {
        const next = { ...prev };
        if (vendors) {
          for (const vend of vendors) {
            if (vend?.id) next[vend.id] = vend;
          }
        }
        if (vars) {
          for (const av of vars) {
            if (av.variable?.vendor?.id) next[av.variable.vendor.id] = av.variable.vendor;
          }
        }
        if (v?.id) next[v.id] = v;
        return next;
      });
    }
  }, [audit]);

  React.useEffect(() => {
    if (freelancersData && freelancersData.length > 0) {
      setKnownFreelancers((prev) => {
        const next = { ...prev };
        for (const f of freelancersData) {
          if (f && f.id) next[f.id] = f;
        }
        return next;
      });
    }
  }, [freelancersData]);

  React.useEffect(() => {
    const assignedFreelancers = audit?.assignedFreelancers;
    if (assignedFreelancers) {
      setKnownFreelancers((prev) => {
        const next = { ...prev };
        for (const af of assignedFreelancers) {
          if (af.freelancer?.id) next[af.freelancer.id] = af.freelancer;
        }
        return next;
      });
    }
  }, [audit]);

  const [updateNote, setUpdateNote] = React.useState("");
  const [updateNoteError, setUpdateNoteError] = React.useState<string | null>(null);
  const updateNoteRef = React.useRef<HTMLTextAreaElement>(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);
  const [validationError, setValidationError] = React.useState<string | null>(null);

  // Initialize form when audit data loads
  React.useEffect(() => {
    if (audit) {
      setScheduledDate(audit.scheduledDate || "");
      setEndDate(audit.endDate || audit.scheduledDate || "");
      const shiftVal = audit.store?.shift;
      setShift(
        shiftVal === "DAY_SHIFT" || shiftVal === "day"
          ? "Day shift"
          : shiftVal === "NIGHT_SHIFT" || shiftVal === "night"
            ? "Night shift"
            : shiftVal || "Day shift"
      );
      setFromTime(audit.timeFrom ? String(audit.timeFrom) : "");
      setToTime(audit.timeTo ? String(audit.timeTo) : "");
      setCommercial(
        audit.auditCommercial?.commercialType ||
          audit.commercial ||
          audit.store?.brand?.currentCommercial?.commercialType ||
          audit.store?.commercial ||
          ""
      );
      setPartyCode(audit.hotel?.code || audit.store?.code || "");
      setPartyName(audit.hotel?.oyoName || audit.hotel?.name || audit.store?.name || "");
      const rawStoreType = audit.store?.storeType ? String(audit.store.storeType).trim().toUpperCase() : "";
      setStoreType(isOyoAudit ? "" : rawStoreType);
      setStockistType(audit.store?.stockistType || "");
      setCityName(audit.hotel?.address?.city?.name || audit.store?.city?.name || "");
      setMetroType(audit.isMetro ? "Metro" : "Non-Metro");
      setGstin(audit.store?.gstin || "");
      setAddress(audit.hotel?.address?.fullAddress || audit.store?.address || "");
      setPhone(audit.hotel?.phone || audit.store?.phoneNum || "");
      setEmail(audit.store?.email || "");

      if (isOyoAudit) {
        setClientName("Oyo");
        setBrandName("Oyo");
      } else {
        const rawBrand = audit.store?.brand;
        const initialClient = rawBrand?.client?.name || audit.proforma?.client?.name || "";
        const initialBrand = rawBrand?.name || "";
        setClientName(initialClient);
        setBrandName(initialBrand);
      }

      setSoh(audit.stockQty != null ? String(audit.stockQty) : "");
      setStockValue(audit.stockValue != null ? String(audit.stockValue) : "");
      setNote(audit.note || "");

      // Internal team
      const empNames = (audit.assignedEmps || [])
        .map((ae) => ae.employee?.name)
        .filter(Boolean) as string[];
      setSelectedAuditorNames(empNames);

      // Vendors
      const vIds: number[] = [];
      if (audit.vendors && audit.vendors.length > 0) {
        audit.vendors.forEach((v) => {
          if (v?.id && !vIds.includes(v.id)) {
            vIds.push(v.id);
          }
        });
      } else if ((audit.assignedAgents || audit.assignedVars) && (audit.assignedAgents || audit.assignedVars)!.length > 0) {
        (audit.assignedAgents || audit.assignedVars)!.forEach((av) => {
          if (av.variable?.vendor?.id && !vIds.includes(av.variable.vendor.id)) {
            vIds.push(av.variable.vendor.id);
          }
        });
      } else if (audit.vendor?.id) {
        vIds.push(audit.vendor.id);
      }
      setSelectedVendorIds(vIds);

      // Vendor Agents (Variables)
      const varIds: number[] = [];
      const agentsList = audit.assignedAgents || audit.assignedVars;
      if (agentsList && agentsList.length > 0) {
        agentsList.forEach((av) => {
          if (av.variable?.id && !varIds.includes(av.variable.id)) {
            varIds.push(av.variable.id);
          }
        });
      }
      setSelectedVariableIds(varIds);

      // Freelancers
      const flIds: number[] = [];
      if (audit.assignedFreelancers && audit.assignedFreelancers.length > 0) {
        audit.assignedFreelancers.forEach((af) => {
          if (af.freelancer?.id && !flIds.includes(af.freelancer.id)) {
            flIds.push(af.freelancer.id);
          }
        });
      }
      setSelectedFreelancerIds(flIds);

      setUpdateNote("");
      setUpdateNoteError(null);
      setValidationError(null);
    }
  }, [audit]);

  // Sync client & brand for Retail audits
  React.useEffect(() => {
    if (isOyoAudit) {
      setClientName("Oyo");
      setBrandName("Oyo");
      return;
    }
    if (audit?.store?.brand) {
      const b = audit.store.brand;
      const curClientName = b.client?.name || audit.proforma?.client?.name || "";
      const curBrandName = b.name || "";

      if (!clientName && curClientName) {
        setClientName(curClientName);
      }
      if (!brandName && curBrandName) {
        setBrandName(curBrandName);
      }
    }
  }, [audit, isOyoAudit]);

  // Brands for the selected client (already filtered on backend by clientId)
  const availableBrandsForClient = React.useMemo(() => {
    if (isOyoAudit || !selectedClientId) return [];
    return (brandsData as any[]) || [];
  }, [isOyoAudit, selectedClientId, brandsData]);

  const handleClientSelect = (selectedName: string) => {
    setClientName(selectedName);
    setBrandName("");
  };

  // Internal auditor selection toggling
  const toggleAuditor = (auditorName: string) => {
    setSelectedAuditorNames((prev) =>
      prev.includes(auditorName)
        ? prev.filter((n) => n !== auditorName)
        : [...prev, auditorName]
    );
  };

  // Vendor handling
  const availableVendorsToAdd = React.useMemo(() => {
    return (vendorsData as any[]).filter(
      (v) => !selectedVendorIds.includes(v.id)
    );
  }, [vendorsData, selectedVendorIds]);

  const handleAddVendor = (vendorIdStr: string) => {
    const id = Number(vendorIdStr);
    if (!id || selectedVendorIds.includes(id)) return;
    const vObj = (vendorsData as any[]).find((v) => v.id === id);
    if (vObj) {
      setKnownVendors((prev) => ({ ...prev, [id]: vObj }));
    }
    setSelectedVendorIds((prev) => [...prev, id]);
  };

  const handleRemoveVendor = (vendorId: number) => {
    setSelectedVendorIds((prev) => prev.filter((id) => id !== vendorId));
    // Also remove any assigned agents belonging to this vendor
    setSelectedVariableIds((prev) => {
      const vendorVarIds = new Set(
        (variablesData as any[])
          .filter((v) => (v.vendor?.id ?? v.vendorId) === vendorId)
          .map((v) => v.id)
      );
      return prev.filter((id) => !vendorVarIds.has(id));
    });
  };

  const toggleVariable = (varId: number) => {
    setSelectedVariableIds((prev) =>
      prev.includes(varId)
        ? prev.filter((id) => id !== varId)
        : [...prev, varId]
    );
  };

  // Freelancer handling
  const availableFreelancersToAdd = React.useMemo(() => {
    return (freelancersData as any[]).filter(
      (f) => !selectedFreelancerIds.includes(f.id)
    );
  }, [freelancersData, selectedFreelancerIds]);

  const handleAddFreelancer = (flIdStr: string) => {
    const id = Number(flIdStr);
    if (!id || selectedFreelancerIds.includes(id)) return;
    const fObj = (freelancersData as any[]).find((f) => f.id === id);
    if (fObj) {
      setKnownFreelancers((prev) => ({ ...prev, [id]: fObj }));
    }
    setSelectedFreelancerIds((prev) => [...prev, id]);
  };

  const handleRemoveFreelancer = (flId: number) => {
    setSelectedFreelancerIds((prev) => prev.filter((id) => id !== flId));
  };

  const isCompleted =
    audit?.status?.toLowerCase() === "completed" || !!audit?.completed;

  const originalDate = audit?.scheduledDate || "";
  const isDateChanged = Boolean(originalDate) && scheduledDate !== originalDate;
  const isNoteMandatory = isDateChanged || isCompleted;

  // Check if any previously assigned internal auditors were removed
  const originalAuditorNames = React.useMemo(() => {
    return (audit?.assignedEmps || [])
      .map((ae) => ae.employee?.name)
      .filter(Boolean) as string[];
  }, [audit]);

  const removedAuditors = React.useMemo(() => {
    return originalAuditorNames.filter((name) => !selectedAuditorNames.includes(name));
  }, [originalAuditorNames, selectedAuditorNames]);

  // Form submission
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setValidationError(null);
    setUpdateNoteError(null);

    if (isDateChanged && !updateNote.trim()) {
      const msg = "Update note required when changing audit date";
      setUpdateNoteError(msg);
      setValidationError(msg);
      updateNoteRef.current?.focus();
      updateNoteRef.current?.scrollIntoView({ behavior: "smooth", block: "center" });
      return;
    }

    if (isCompleted && !updateNote.trim()) {
      const msg = "Update note required for updating completed audits";
      setUpdateNoteError(msg);
      setValidationError(msg);
      updateNoteRef.current?.focus();
      updateNoteRef.current?.scrollIntoView({ behavior: "smooth", block: "center" });
      return;
    }

    const effectiveClient = isOyoAudit ? "Oyo" : clientName.trim();
    const effectiveBrand = isOyoAudit ? "Oyo" : brandName.trim();

    if (!effectiveClient) {
      setValidationError("Client name is required.");
      return;
    }

    if (!effectiveBrand) {
      setValidationError("Brand name is required.");
      return;
    }

    if (!cityName.trim()) {
      setValidationError("City is required.");
      return;
    }

    if (!metroType) {
      setValidationError("Metro / Non-Metro classification is required.");
      return;
    }

    if (!isOyoAudit && !gstin.trim()) {
      setValidationError("GSTIN is required.");
      return;
    }

    if (endDate && !scheduledDate) {
      setValidationError("End date cannot be set without an Audit Date.");
      return;
    }

    if (endDate && scheduledDate && endDate < scheduledDate) {
      setValidationError("End date cannot be earlier than Audit Date.");
      return;
    }

    try {
      setIsSubmitting(true);

      // Resolve selected vendor records
      const selectedVendors = selectedVendorIds
        .map(
          (id) =>
            knownVendors[id] ||
            (vendorsData as any[]).find((v) => v.id === id) ||
            (audit?.vendors || []).find((v: any) => v.id === id) ||
            ((audit?.assignedAgents || audit?.assignedVars) || []).find((av: any) => av.variable?.vendor?.id === id)?.variable?.vendor ||
            (audit?.vendor?.id === id ? audit.vendor : null)
        )
        .filter(Boolean);

      // Resolve selected variable records
      const selectedVariables = selectedVariableIds
        .map(
          (id) =>
            (variablesData as any[]).find((v) => v.id === id) ||
            ((audit?.assignedAgents || audit?.assignedVars) || []).find((av: any) => av.variable?.id === id)?.variable
        )
        .filter(Boolean);

      // Resolve selected freelancer records
      const selectedFreelancers = selectedFreelancerIds
        .map(
          (id) =>
            knownFreelancers[id] ||
            (freelancersData as any[]).find((f) => f.id === id) ||
            (audit?.assignedFreelancers || []).find((af: any) => af.freelancer?.id === id)?.freelancer
        )
        .filter(Boolean);

      const payload: Record<string, any> = {
        updateNote: updateNote.trim(),
        auditDate: scheduledDate || null,
        endDate: scheduledDate ? (endDate || scheduledDate) : null,
        shift: shift || null,
        fromTime: fromTime || null,
        toTime: toTime || null,
        partyCode: partyCode || null,
        partyName: partyName || null,
        type: isOyoAudit ? null : (storeType || null),
        stockistType: stockistType || null,
        city: cityName || null,
        isMetro: metroType === "Metro",
        gstin: isOyoAudit ? null : (gstin.trim().toUpperCase() || null),
        address: address || null,
        phone: phone || null,
        email: email || null,
        client: effectiveClient || null,
        brand: effectiveBrand || null,
        soh: soh || null,
        stockValue: stockValue || null,
        note: note || null,
        internalTeam: selectedAuditorNames.join(", "),
        // IDs for direct relationship binding
        vendorIds: selectedVendorIds,
        variableIds: selectedVariableIds,
        freelancerIds: selectedFreelancerIds,
        // String equivalents for Excel compatibility and audit histories
        vendor: selectedVendors.map((v) => v.name).join(", "),
        vendorPhone: selectedVendors.map((v) => v.phoneNum || "").join(", "),
        vendorFee: selectedVendors.map((v) => (v.fee != null ? String(v.fee) : "")).join(", "),
        vendorDayFee: selectedVendors.map((v) => (v.dayFee != null ? String(v.dayFee) : (v.fee != null ? String(v.fee) : ""))).join(", "),
        vendorNightFee: selectedVendors.map((v) => (v.nightFee != null ? String(v.nightFee) : "")).join(", "),
        vendorAgents: selectedVariables.map((v) => v.name).join(", "),
        vendorAgentPhone: selectedVariables.map((v) => v.phoneNum || "").join(", "),
        freelancers: selectedFreelancers.map((f) => f.name).join(", "),
        freelancerPhone: selectedFreelancers.map((f) => f.phoneNum || "").join(", "),
        freelancerFee: selectedFreelancers.map((f) => (f.fee != null ? String(f.fee) : "")).join(", "),
      };

      await httpClient(`${apiUrl}/audits/${auditId}/update-details`, {
        method: "PUT",
        body: JSON.stringify(payload),
      });

      toast.success(`Audit #${auditId} updated successfully`);

      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["auditDetails", auditId] });
      queryClient.invalidateQueries({ queryKey: ["post-completion-changes"] });
      queryClient.invalidateQueries({ queryKey: ["rescheduledCnt"] });
      queryClient.invalidateQueries({ queryKey: ["pendingCompletionCnt"] });
      queryClient.invalidateQueries({ queryKey: ["todayCnt"] });
      queryClient.invalidateQueries({ queryKey: ["tomorrowCnt"] });
      queryClient.invalidateQueries({ queryKey: ["dashboardStats"] });

      if (onSuccess) {
        onSuccess();
      } else {
        onClose();
      }
    } catch (err: any) {
      const msg = err?.message || err?.body?.message || "Failed to update audit";
      setValidationError(msg);
      toast.error(msg);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <>
      <Sheet open={open} onOpenChange={(isOpen) => !isOpen && onClose()}>
      <SheetContent
        side="right"
        className="sm:max-w-xl md:max-w-2xl lg:max-w-3xl w-full flex flex-col p-0 overflow-hidden"
      >
        {/* Header */}
        <SheetHeader className="p-6 pb-4 border-b bg-muted/20">
          <div className="flex items-center justify-between gap-2 pr-6">
            <span className="text-xs font-semibold tracking-wider text-muted-foreground uppercase flex items-center gap-1.5">
              <span>Audit #{auditId}</span>
              {audit?.status && (
                <Badge variant="secondary" className="capitalize text-[11px] px-1.5 py-0">
                  {audit.status}
                </Badge>
              )}
            </span>
            {isCompleted && (
              <Badge variant="outline" className="bg-amber-50 text-amber-800 border-amber-300 dark:bg-amber-950/40 dark:text-amber-300 text-[11px]">
                Completed Audit
              </Badge>
            )}
          </div>
          <SheetTitle className="text-xl font-bold mt-1 text-left line-clamp-1">
            {isLoading ? (
              <Skeleton className="h-6 w-48" />
            ) : (
              `Update: ${audit?.store?.name || "Audit Details"}`
            )}
          </SheetTitle>
          <SheetDescription className="text-xs text-muted-foreground text-left">
            Modify audit schedule, store info, inventory, or assigned team members.
          </SheetDescription>
        </SheetHeader>

        {/* Content Body */}
        <div className="flex-1 overflow-y-auto px-6 py-4">
          {isLoading ? (
            <div className="space-y-4">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-24 w-full" />
              <Skeleton className="h-40 w-full" />
            </div>
          ) : isError || !audit ? (
            <Alert variant="destructive">
              <AlertTriangle className="size-4" />
              <AlertTitle>Error loading audit</AlertTitle>
              <AlertDescription>
                Could not load details for audit #{auditId}. Please close and try again.
              </AlertDescription>
            </Alert>
          ) : (
            <form id="audit-update-form" onSubmit={handleSubmit} className="space-y-6">
              {validationError && (
                <Alert variant="destructive" className="py-2.5">
                  <AlertTriangle className="size-4" />
                  <AlertTitle className="text-xs font-bold">Cannot Save Changes</AlertTitle>
                  <AlertDescription className="text-xs">{validationError}</AlertDescription>
                </Alert>
              )}

              {/* Informational banners */}
              {isCompleted && (
                <Alert className="bg-amber-500/10 border-amber-500/30 text-amber-900 dark:text-amber-200 py-2.5">
                  <Info className="size-4 text-amber-600 dark:text-amber-400" />
                  <AlertTitle className="text-xs font-semibold">Post-Completion Edit</AlertTitle>
                  <AlertDescription className="text-xs">
                    This audit has already been completed. Any changes will be recorded in the audit trail with your update note.
                  </AlertDescription>
                </Alert>
              )}

              {isDateChanged && (
                <Alert className="bg-blue-500/10 border-blue-500/30 text-blue-900 dark:text-blue-200 py-2.5">
                  <Clock className="size-4 text-blue-600 dark:text-blue-400" />
                  <AlertTitle className="text-xs font-semibold">
                    {scheduledDate ? "Rescheduling Audit" : "Removing Audit Date"}
                  </AlertTitle>
                  <AlertDescription className="text-xs">
                    {scheduledDate ? (
                      <>
                        Date changed from <strong>{originalDate}</strong> to{" "}
                        <strong>{scheduledDate}</strong>. This will be logged as a reschedule event.
                      </>
                    ) : (
                      <>
                        Audit date will be removed (marked as unscheduled). Original date was{" "}
                        <strong>{originalDate}</strong>.
                      </>
                    )}
                  </AlertDescription>
                </Alert>
              )}

              {removedAuditors.length > 0 && (
                <Alert className="bg-amber-500/10 border-amber-500/30 text-amber-900 dark:text-amber-200 py-2.5">
                  <AlertTriangle className="size-4 text-amber-600 dark:text-amber-400" />
                  <AlertTitle className="text-xs font-semibold">Auditor Removal</AlertTitle>
                  <AlertDescription className="text-xs">
                    Removing {removedAuditors.join(", ")} will log an auditor removal event with reason: "Updated by PM".
                  </AlertDescription>
                </Alert>
              )}

              <Tabs defaultValue="schedule" className="w-full">
                <TabsList className="grid grid-cols-4 w-full mb-4">
                  <TabsTrigger value="schedule" className="text-xs">Schedule</TabsTrigger>
                  <TabsTrigger value="store" className="text-xs">Store & Client</TabsTrigger>
                  <TabsTrigger value="inventory" className="text-xs">Inventory</TabsTrigger>
                  <TabsTrigger value="team" className="text-xs">Team</TabsTrigger>
                </TabsList>

                {/* 1. Schedule & Timings */}
                <TabsContent value="schedule" className="space-y-4 pt-1">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div className="space-y-1.5">
                      <div className="flex items-center justify-between">
                        <Label htmlFor="auditDate" className="text-xs font-medium flex items-center gap-1.5">
                          <Calendar className="size-3.5 text-muted-foreground" />
                          Audit Date (From Date)
                        </Label>
                        {scheduledDate && (
                          <button
                            type="button"
                            onClick={() => {
                              setScheduledDate("");
                              setEndDate("");
                            }}
                            className="text-[11px] text-muted-foreground hover:text-destructive flex items-center gap-0.5 cursor-pointer"
                            title="Remove date (make unscheduled)"
                          >
                            <X className="size-3" />
                            Remove date
                          </button>
                        )}
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Input
                          id="auditDate"
                          type="date"
                          value={scheduledDate}
                          onChange={(e) => {
                            const val = e.target.value;
                            setScheduledDate(val);
                            if (!val) {
                              setEndDate("");
                            } else if (!endDate || endDate < val) {
                              setEndDate(val);
                            }
                          }}
                          className="h-9 text-xs flex-1"
                        />
                        {scheduledDate && (
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            onClick={() => {
                              setScheduledDate("");
                              setEndDate("");
                            }}
                            className="h-9 px-2 text-xs text-muted-foreground hover:text-destructive shrink-0 cursor-pointer"
                            title="Remove date"
                          >
                            <X className="size-3.5 mr-1" />
                            Clear
                          </Button>
                        )}
                      </div>
                      <span className="text-[11px] text-muted-foreground">
                        {scheduledDate
                          ? "Can be set to past, present, or future dates. Click Clear to remove."
                          : "Unscheduled (no date set)."}
                      </span>
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="endDate" className="text-xs font-medium flex items-center gap-1.5">
                        <Calendar className="size-3.5 text-muted-foreground" />
                        End Date (To Date)
                      </Label>
                      <Input
                        id="endDate"
                        type="date"
                        min={scheduledDate || undefined}
                        value={endDate}
                        onChange={(e) => setEndDate(e.target.value)}
                        disabled={!scheduledDate}
                        className="h-9 text-xs"
                      />
                      <span className="text-[11px] text-muted-foreground">
                        {scheduledDate
                          ? "Leave same as Audit Date for 1-day audits, or set later for multi-day audits."
                          : "Set Audit Date first."}
                      </span>
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="fromTime" className="text-xs font-medium">From Time</Label>
                      <Input
                        id="fromTime"
                        type="text"
                        placeholder="HH:mm or h:mm a (e.g. 10:00 AM)"
                        value={fromTime}
                        onChange={(e) => setFromTime(e.target.value)}
                        className="h-9 text-xs font-mono"
                      />
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="toTime" className="text-xs font-medium">To Time</Label>
                      <Input
                        id="toTime"
                        type="text"
                        placeholder="HH:mm or h:mm a (e.g. 06:00 PM)"
                        value={toTime}
                        onChange={(e) => setToTime(e.target.value)}
                        className="h-9 text-xs font-mono"
                      />
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="shift" className="text-xs font-medium flex items-center gap-1.5">
                        <Clock className="size-3.5 text-muted-foreground" />
                        Shift
                      </Label>
                      <Select value={shift} onValueChange={setShift}>
                        <SelectTrigger id="shift" className="h-9 text-xs">
                          <SelectValue placeholder="Select Shift" />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="Day shift">Day shift</SelectItem>
                          <SelectItem value="Night shift">Night shift</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="commercial" className="text-xs font-medium">Commercial Model</Label>
                      <Input
                        id="commercial"
                        type="text"
                        value={commercial || "Derived from Brand"}
                        disabled
                        readOnly
                        className="h-9 text-xs bg-muted/40 capitalize"
                      />
                      <p className="text-[11px] text-muted-foreground">
                        Locked to the brand commercial active at import and cannot be switched for an audit.
                      </p>
                    </div>
                  </div>
                </TabsContent>

                {/* 2. Store & Client Details */}
                <TabsContent value="store" className="space-y-4 pt-1">
                  {/* Client & Brand section */}
                  <div className="p-3 rounded-lg border bg-muted/20 space-y-3">
                    <span className="text-xs font-semibold text-muted-foreground uppercase tracking-wider flex items-center gap-1.5">
                      <Building2 className="size-3.5 text-primary" />
                      Client & Brand
                    </span>

                    {isOyoAudit ? (
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                        <div className="space-y-1.5">
                          <Label className="text-xs font-medium text-muted-foreground">Client</Label>
                          <div className="h-9 px-3 flex items-center bg-muted/40 border rounded-md text-xs font-medium text-foreground">
                            Oyo
                          </div>
                        </div>
                        <div className="space-y-1.5">
                          <Label className="text-xs font-medium text-muted-foreground">Brand</Label>
                          <div className="h-9 px-3 flex items-center bg-muted/40 border rounded-md text-xs font-medium text-foreground">
                            Oyo
                          </div>
                        </div>
                      </div>
                    ) : (
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                        <div className="space-y-1.5">
                          <Label htmlFor="clientSelect" className="text-xs font-medium">Client *</Label>
                          <Select
                            value={clientName}
                            onValueChange={handleClientSelect}
                          >
                            <SelectTrigger id="clientSelect" className="h-9 text-xs">
                              <SelectValue placeholder="Select client" />
                            </SelectTrigger>
                            <SelectContent className="max-h-60">
                              {(clientsData as any[]).map((c) => (
                                <SelectItem key={c.id} value={c.name} className="text-xs">
                                  {c.name}
                                </SelectItem>
                              ))}
                              {clientName && !(clientsData as any[]).some((c) => c.name?.toLowerCase() === clientName.toLowerCase()) && (
                                <SelectItem value={clientName} className="text-xs">
                                  {clientName}
                                </SelectItem>
                              )}
                            </SelectContent>
                          </Select>
                        </div>

                        <div className="space-y-1.5">
                          <Label htmlFor="brandSelect" className="text-xs font-medium">Brand *</Label>
                          <Select
                            value={brandName}
                            onValueChange={(val) => setBrandName(val)}
                            disabled={!clientName && !brandName}
                          >
                            <SelectTrigger id="brandSelect" className="h-9 text-xs">
                              <SelectValue placeholder={!clientName ? "Select client first" : availableBrandsForClient.length === 0 ? "No brands for this client" : "Select brand"} />
                            </SelectTrigger>
                            <SelectContent className="max-h-60">
                              {availableBrandsForClient.map((b) => (
                                <SelectItem key={b.id} value={b.name} className="text-xs">
                                  {b.name}
                                </SelectItem>
                              ))}
                              {brandName && !availableBrandsForClient.some((b) => b.name?.toLowerCase() === brandName.toLowerCase()) && (
                                <SelectItem value={brandName} className="text-xs">
                                  {brandName}
                                </SelectItem>
                              )}
                            </SelectContent>
                          </Select>
                        </div>
                      </div>
                    )}
                  </div>

                  {/* Store info section */}
                  <div className="p-3 rounded-lg border bg-muted/20 space-y-3">
                    <span className="text-xs font-semibold text-muted-foreground uppercase tracking-wider flex items-center gap-1.5">
                      <MapPin className="size-3.5 text-primary" />
                      Store / Branch Info
                    </span>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div className="space-y-1.5">
                        <Label htmlFor="partyCode" className="text-xs font-medium">Party / Store Code</Label>
                        <Input
                          id="partyCode"
                          type="text"
                          placeholder="Unique code (e.g. DEL-001)"
                          value={partyCode}
                          onChange={(e) => setPartyCode(e.target.value)}
                          className="h-9 text-xs font-mono"
                        />
                      </div>

                      <div className="space-y-1.5">
                        <Label htmlFor="partyName" className="text-xs font-medium">Party / Store Name</Label>
                        <Input
                          id="partyName"
                          type="text"
                          placeholder="Store branch name"
                          value={partyName}
                          onChange={(e) => setPartyName(e.target.value)}
                          className="h-9 text-xs"
                        />
                      </div>

                      <div className="space-y-1.5">
                        <Label htmlFor="city" className="text-xs font-medium">City *</Label>
                        <Input
                          id="city"
                          type="text"
                          placeholder="City name"
                          value={cityName}
                          onChange={(e) => setCityName(e.target.value)}
                          className="h-9 text-xs"
                          required
                        />
                      </div>

                      <div className="space-y-1.5">
                        <Label htmlFor="metroType" className="text-xs font-medium">Metro / Non-Metro *</Label>
                        <Select
                          value={metroType}
                          onValueChange={(val) => setMetroType(val as "Metro" | "Non-Metro")}
                        >
                          <SelectTrigger id="metroType" className="h-9 text-xs">
                            <SelectValue placeholder="Select Metro or Non-Metro" />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="Metro">Metro</SelectItem>
                            <SelectItem value="Non-Metro">Non-Metro</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>

                      {!isOyoAudit && (
                        <div className="space-y-1.5">
                          <Label htmlFor="gstin" className="text-xs font-medium">GSTIN *</Label>
                          <Input
                            id="gstin"
                            type="text"
                            placeholder="e.g. 27AABCU9603R1ZM"
                            value={gstin}
                            onChange={(e) => setGstin(e.target.value.toUpperCase())}
                            className="h-9 text-xs font-mono"
                            required
                          />
                        </div>
                      )}

                      {!isOyoAudit && (
                        <div className="space-y-1.5">
                          <Label htmlFor="storeType" className="text-xs font-medium">Store Type</Label>
                          <Select
                            value={storeType || "NONE"}
                            onValueChange={(val) => setStoreType(val === "NONE" ? "" : val)}
                          >
                            <SelectTrigger id="storeType" className="h-9 text-xs">
                              <SelectValue placeholder="Select store type" />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="NONE">None</SelectItem>
                              <SelectItem value="STORE">Store</SelectItem>
                              <SelectItem value="DISTRIBUTOR">Distributor</SelectItem>
                              <SelectItem value="WAREHOUSE">Warehouse</SelectItem>
                            </SelectContent>
                          </Select>
                        </div>
                      )}

                      <div className="space-y-1.5">
                        <Label htmlFor="stockistType" className="text-xs font-medium">Stockist Type</Label>
                        <Select
                          value={stockistType || "NONE"}
                          onValueChange={(val) => setStockistType(val === "NONE" ? "" : val)}
                        >
                          <SelectTrigger id="stockistType" className="h-9 text-xs">
                            <SelectValue placeholder="Select type (optional)" />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="NONE">None</SelectItem>
                            <SelectItem value="Super-stockist">Super-stockist</SelectItem>
                            <SelectItem value="Sub-stockist">Sub-stockist</SelectItem>
                            <SelectItem value="Distributor">Distributor</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>

                      <div className="space-y-1.5">
                        <Label htmlFor="phone" className="text-xs font-medium">Contact Phone</Label>
                        <Input
                          id="phone"
                          type="text"
                          placeholder="Phone number"
                          value={phone}
                          onChange={(e) => setPhone(e.target.value)}
                          className="h-9 text-xs font-mono"
                        />
                      </div>

                      <div className="space-y-1.5">
                        <Label htmlFor="email" className="text-xs font-medium">Contact Email</Label>
                        <Input
                          id="email"
                          type="email"
                          placeholder="Email address"
                          value={email}
                          onChange={(e) => setEmail(e.target.value)}
                          className="h-9 text-xs"
                        />
                      </div>

                      <div className="space-y-1.5 sm:col-span-2">
                        <Label htmlFor="address" className="text-xs font-medium">Address</Label>
                        <Input
                          id="address"
                          type="text"
                          placeholder="Store physical street address"
                          value={address}
                          onChange={(e) => setAddress(e.target.value)}
                          className="h-9 text-xs"
                        />
                      </div>
                    </div>
                  </div>
                </TabsContent>

                {/* 3. Inventory & Remarks */}
                <TabsContent value="inventory" className="space-y-4 pt-1">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div className="space-y-1.5">
                      <Label htmlFor="soh" className="text-xs font-medium flex items-center gap-1.5">
                        <Layers className="size-3.5 text-muted-foreground" />
                        Stock On Hand (SOH Qty)
                      </Label>
                      <Input
                        id="soh"
                        type="number"
                        placeholder="Quantity of items"
                        value={soh}
                        onChange={(e) => setSoh(e.target.value)}
                        className="h-9 text-xs font-mono"
                      />
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="stockValue" className="text-xs font-medium flex items-center gap-1.5">
                        <DollarSign className="size-3.5 text-muted-foreground" />
                        Stock Value (INR)
                      </Label>
                      <Input
                        id="stockValue"
                        type="number"
                        placeholder="Monetary stock value"
                        value={stockValue}
                        onChange={(e) => setStockValue(e.target.value)}
                        className="h-9 text-xs font-mono"
                      />
                    </div>

                    <div className="space-y-1.5 sm:col-span-2">
                      <Label htmlFor="note" className="text-xs font-medium flex items-center gap-1.5">
                        <FileText className="size-3.5 text-muted-foreground" />
                        General Audit Note / Remarks
                      </Label>
                      <Textarea
                        id="note"
                        placeholder="Special remarks or instructions for the audit..."
                        value={note}
                        onChange={(e) => setNote(e.target.value)}
                        className="min-h-[80px] text-xs resize-y"
                      />
                    </div>
                  </div>
                </TabsContent>

                {/* 4. Team Assignments (Only Pre-existing values, redirects to Masters) */}
                <TabsContent value="team" className="space-y-5 pt-1">
                  {/* Internal Team */}
                  <div className="space-y-2.5 p-3.5 rounded-lg border bg-card">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold flex items-center gap-1.5">
                        <Users className="size-3.5 text-primary" />
                        Internal Auditor Team
                      </span>
                      <span className="text-[11px] text-muted-foreground">
                        {selectedAuditorNames.length} selected
                      </span>
                    </div>

                    <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 max-h-48 overflow-y-auto p-1 border rounded-md bg-muted/20">
                      {internalAuditorsData.map((aud: any) => {
                        const isSelected = selectedAuditorNames.includes(aud.name);
                        return (
                          <button
                            key={aud.id}
                            type="button"
                            onClick={() => toggleAuditor(aud.name)}
                            className={`flex items-center gap-1.5 p-2 rounded text-left text-xs transition-colors border ${
                              isSelected
                                ? "bg-primary/10 border-primary/40 font-medium text-primary"
                                : "hover:bg-muted border-transparent text-muted-foreground"
                            }`}
                          >
                            <CheckCircle2
                              className={`size-3.5 shrink-0 ${
                                isSelected ? "text-primary" : "text-muted-foreground/40"
                              }`}
                            />
                            <span className="truncate">{aud.name}</span>
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  {/* Vendors & Vendor Agents */}
                  <div className="space-y-3 p-3.5 rounded-lg border bg-card">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold flex items-center gap-1.5">
                        <Briefcase className="size-3.5 text-primary" />
                        Vendors & Vendor Agents
                      </span>
                      <span className="text-[11px] text-muted-foreground">
                        {selectedVendorIds.length} assigned
                      </span>
                    </div>

                    {/* Master redirect hint */}
                    <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2 p-2.5 rounded-md border border-dashed bg-muted/30 text-xs text-muted-foreground">
                      <span className="flex items-center gap-1.5">
                        <Info className="size-3.5 text-blue-500 shrink-0" />
                        To register a new vendor or vendor agent, use the Vendors master.
                      </span>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => {
                          onClose();
                          navigate("/vendors");
                        }}
                        className="h-7 text-xs gap-1.5 shrink-0"
                      >
                        <ExternalLink className="size-3" />
                        Vendors Master
                      </Button>
                    </div>

                    {/* Select from pre-existing vendors */}
                    <div className="space-y-1.5">
                      <Label className="text-xs text-muted-foreground font-medium">
                        Assign Pre-existing Vendor
                      </Label>
                      <Popover modal={true} open={vendorSearchOpen} onOpenChange={setVendorSearchOpen}>
                        <PopoverTrigger asChild>
                          <Button
                            variant="outline"
                            role="combobox"
                            aria-expanded={vendorSearchOpen}
                            className="w-full justify-between h-9 text-xs font-normal bg-background"
                          >
                            <span className="flex items-center gap-2 truncate text-muted-foreground">
                              <Building2 className="size-3.5 shrink-0" />
                              <span className="truncate">
                                Select a registered vendor to assign...
                              </span>
                            </span>
                            <ChevronsUpDown className="size-3.5 shrink-0 opacity-50 ml-2" />
                          </Button>
                        </PopoverTrigger>
                        <PopoverContent
                          className="p-0 w-[var(--radix-popover-trigger-width)] min-w-[320px] max-w-[480px] z-[60]"
                          align="start"
                          onWheel={(e) => e.stopPropagation()}
                        >
                          <Command shouldFilter={false}>
                            <CommandInput
                              value={vendorSearch}
                              onValueChange={setVendorSearch}
                              placeholder="Search vendor by name, phone..."
                              className="h-8 text-xs"
                            />
                            <CommandList className="max-h-60 overflow-y-auto">
                              {isVendorsLoading && (
                                <div className="py-2 text-center text-xs text-muted-foreground">
                                  Searching vendors...
                                </div>
                              )}
                              {!isVendorsLoading && availableVendorsToAdd.length === 0 && (
                                <CommandEmpty className="py-4 text-center text-xs text-muted-foreground">
                                  No matching vendors found.
                                </CommandEmpty>
                              )}
                              <CommandGroup heading="Available Vendors">
                                {availableVendorsToAdd.map((v: any) => {
                                  const day = v.dayFee ?? v.fee;
                                  const night = v.nightFee;
                                  const feeParts = [];
                                  if (day != null) feeParts.push(`Day: ₹${day}`);
                                  if (night != null) feeParts.push(`Night: ₹${night}`);
                                  const feeStr = feeParts.length > 0 ? `(${feeParts.join(", ")})` : "";
                                  const searchValue = `${v.name || ""} ${v.phoneNum || ""} ${v.email || ""} ${feeStr} ${v.id}`;
                                  return (
                                    <CommandItem
                                      key={v.id}
                                      value={searchValue}
                                      onSelect={() => {
                                        handleAddVendor(String(v.id));
                                        setVendorSearchOpen(false);
                                      }}
                                      className="cursor-pointer text-xs py-2 px-2.5 flex items-center justify-between"
                                    >
                                      <div className="flex flex-col min-w-0 pr-2">
                                        <span className="font-medium text-foreground truncate">{v.name}</span>
                                        <div className="flex items-center gap-1.5 text-[10px] text-muted-foreground">
                                          {v.phoneNum && <span>{v.phoneNum}</span>}
                                          {v.phoneNum && feeStr && <span>•</span>}
                                          {feeStr && <span>{feeStr}</span>}
                                        </div>
                                      </div>
                                      <Building2 className="size-3.5 text-muted-foreground/50 shrink-0" />
                                    </CommandItem>
                                  );
                                })}
                              </CommandGroup>
                            </CommandList>
                          </Command>
                        </PopoverContent>
                      </Popover>
                    </div>

                    {/* Assigned Vendors List */}
                    {selectedVendorIds.length === 0 ? (
                      <div className="text-center py-4 text-xs text-muted-foreground border border-dashed rounded-md">
                        No vendors currently assigned.
                      </div>
                    ) : (
                      <div className="space-y-3">
                        {selectedVendorIds.map((vId) => {
                          const vendor =
                            knownVendors[vId] ||
                            (vendorsData as any[]).find((v) => v.id === vId) ||
                            (audit?.vendors || []).find((v: any) => v.id === vId) ||
                            ((audit?.assignedAgents || audit?.assignedVars) || []).find((av: any) => av.variable?.vendor?.id === vId)?.variable?.vendor ||
                            (audit?.vendor?.id === vId ? audit.vendor : null);

                          const vendorName = vendor?.name || `Vendor #${vId}`;
                          const vendorPhone = vendor?.phoneNum || "";
                          const vendorDayFee = vendor?.dayFee ?? vendor?.fee;
                          const vendorNightFee = vendor?.nightFee;

                          // Agents registered under this vendor
                          const registeredAgents = (variablesData as any[]).filter(
                            (vr) => (vr.vendor?.id ?? vr.vendorId) === vId
                          );

                          return (
                            <div key={vId} className="p-3 rounded-lg border bg-muted/20 space-y-2.5 text-xs">
                              <div className="flex items-center justify-between">
                                <div className="space-y-0.5">
                                  <div className="font-semibold text-foreground flex items-center gap-2">
                                    <span>{vendorName}</span>
                                    {vendorDayFee != null && (
                                      <Badge variant="secondary" className="text-[10px] px-1.5 py-0 font-mono">
                                        Day: ₹{vendorDayFee}
                                      </Badge>
                                    )}
                                    {vendorNightFee != null && (
                                      <Badge variant="secondary" className="text-[10px] px-1.5 py-0 font-mono">
                                        Night: ₹{vendorNightFee}
                                      </Badge>
                                    )}
                                  </div>
                                  {vendorPhone && (
                                    <span className="text-[11px] text-muted-foreground font-mono">
                                      {vendorPhone}
                                    </span>
                                  )}
                                </div>
                                <Button
                                  type="button"
                                  variant="ghost"
                                  size="sm"
                                  onClick={() => handleRemoveVendor(vId)}
                                  className="h-7 w-7 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                                >
                                  <Trash2 className="size-3.5" />
                                </Button>
                              </div>

                              {/* Vendor's Agents */}
                              <div className="pt-2 border-t border-muted/60 space-y-2">
                                <div className="flex items-center justify-between">
                                  <span className="text-[11px] font-medium text-muted-foreground">
                                    Assigned Agents (Variables)
                                  </span>
                                  <button
                                    type="button"
                                    onClick={() => {
                                      onClose();
                                      navigate(`/vendors/${vId}/show`);
                                    }}
                                    className="text-[10px] text-primary hover:underline flex items-center gap-1"
                                  >
                                    Manage in Vendors Master
                                    <ExternalLink className="size-2.5" />
                                  </button>
                                </div>

                                {registeredAgents.length === 0 ? (
                                  <div className="text-[11px] text-muted-foreground italic py-1">
                                    No agents registered under this vendor. Add agents in the Vendors Master.
                                  </div>
                                ) : (
                                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-1.5">
                                    {registeredAgents.map((ag: any) => {
                                      const isAgSelected = selectedVariableIds.includes(ag.id);
                                      return (
                                        <button
                                          key={ag.id}
                                          type="button"
                                          onClick={() => toggleVariable(ag.id)}
                                          className={`flex items-center justify-between p-2 rounded text-left text-xs transition-colors border ${
                                            isAgSelected
                                              ? "bg-primary/10 border-primary/40 font-medium text-primary"
                                              : "hover:bg-muted border-muted/40 text-muted-foreground"
                                          }`}
                                        >
                                          <div className="truncate pr-1">
                                            <div className="truncate">{ag.name}</div>
                                            {ag.phoneNum && (
                                              <div className="text-[10px] font-mono opacity-80 truncate">
                                                {ag.phoneNum}
                                              </div>
                                            )}
                                          </div>
                                          <CheckCircle2
                                            className={`size-3.5 shrink-0 ${
                                              isAgSelected ? "text-primary" : "text-muted-foreground/30"
                                            }`}
                                          />
                                        </button>
                                      );
                                    })}
                                  </div>
                                )}
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    )}
                  </div>

                  {/* Freelancers */}
                  <div className="space-y-3 p-3.5 rounded-lg border bg-card">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold flex items-center gap-1.5">
                        <User className="size-3.5 text-primary" />
                        Freelancers
                      </span>
                      <span className="text-[11px] text-muted-foreground">
                        {selectedFreelancerIds.length} assigned
                      </span>
                    </div>

                    {/* Master redirect hint */}
                    <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2 p-2.5 rounded-md border border-dashed bg-muted/30 text-xs text-muted-foreground">
                      <span className="flex items-center gap-1.5">
                        <Info className="size-3.5 text-blue-500 shrink-0" />
                        To register a new freelancer, use the Freelancers master.
                      </span>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => {
                          onClose();
                          navigate("/freelancers");
                        }}
                        className="h-7 text-xs gap-1.5 shrink-0"
                      >
                        <ExternalLink className="size-3" />
                        Freelancers Master
                      </Button>
                    </div>

                    {/* Select from pre-existing freelancers */}
                    <div className="space-y-1.5">
                      <Label className="text-xs text-muted-foreground font-medium">
                        Assign Pre-existing Freelancer
                      </Label>
                      <Popover modal={true} open={freelancerSearchOpen} onOpenChange={setFreelancerSearchOpen}>
                        <PopoverTrigger asChild>
                          <Button
                            variant="outline"
                            role="combobox"
                            aria-expanded={freelancerSearchOpen}
                            className="w-full justify-between h-9 text-xs font-normal bg-background"
                          >
                            <span className="flex items-center gap-2 truncate text-muted-foreground">
                              <User className="size-3.5 shrink-0" />
                              <span className="truncate">
                                Select a registered freelancer to assign...
                              </span>
                            </span>
                            <ChevronsUpDown className="size-3.5 shrink-0 opacity-50 ml-2" />
                          </Button>
                        </PopoverTrigger>
                        <PopoverContent
                          className="p-0 w-[var(--radix-popover-trigger-width)] min-w-[320px] max-w-[480px] z-[60]"
                          align="start"
                          onWheel={(e) => e.stopPropagation()}
                        >
                          <Command shouldFilter={false}>
                            <CommandInput
                              value={freelancerSearch}
                              onValueChange={setFreelancerSearch}
                              placeholder="Search freelancer by name, phone, city..."
                              className="h-8 text-xs"
                            />
                            <CommandList className="max-h-60 overflow-y-auto">
                              {isFreelancersLoading && (
                                <div className="py-2 text-center text-xs text-muted-foreground">
                                  Searching freelancers...
                                </div>
                              )}
                              {!isFreelancersLoading && availableFreelancersToAdd.length === 0 && (
                                <CommandEmpty className="py-4 text-center text-xs text-muted-foreground">
                                  No matching freelancers found.
                                </CommandEmpty>
                              )}
                              <CommandGroup heading="Available Freelancers">
                                {availableFreelancersToAdd.map((fl: any) => {
                                  const searchValue = `${fl.name || ""} ${fl.phoneNum || ""} ${fl.location || ""} ${fl.fee != null ? fl.fee : ""} ${fl.id}`;
                                  return (
                                    <CommandItem
                                      key={fl.id}
                                      value={searchValue}
                                      onSelect={() => {
                                        handleAddFreelancer(String(fl.id));
                                        setFreelancerSearchOpen(false);
                                      }}
                                      className="cursor-pointer text-xs py-2 px-2.5 flex items-center justify-between"
                                    >
                                      <div className="flex flex-col min-w-0 pr-2">
                                        <span className="font-medium text-foreground truncate">{fl.name}</span>
                                        <div className="flex items-center gap-1.5 text-[10px] text-muted-foreground">
                                          {fl.phoneNum && <span>{fl.phoneNum}</span>}
                                          {fl.location && <span>• {fl.location}</span>}
                                          {fl.fee != null && <span>• ₹{fl.fee}</span>}
                                        </div>
                                      </div>
                                      <User className="size-3.5 text-muted-foreground/50 shrink-0" />
                                    </CommandItem>
                                  );
                                })}
                              </CommandGroup>
                            </CommandList>
                          </Command>
                        </PopoverContent>
                      </Popover>
                    </div>

                    {/* Assigned Freelancers List */}
                    {selectedFreelancerIds.length === 0 ? (
                      <div className="text-center py-4 text-xs text-muted-foreground border border-dashed rounded-md">
                        No freelancers currently assigned.
                      </div>
                    ) : (
                      <div className="space-y-2">
                        {selectedFreelancerIds.map((flId) => {
                          const freelancer =
                            knownFreelancers[flId] ||
                            (freelancersData as any[]).find((f) => f.id === flId) ||
                            (audit?.assignedFreelancers || []).find((af: any) => af.freelancer?.id === flId)?.freelancer;

                          const flName = freelancer?.name || `Freelancer #${flId}`;
                          const flPhone = freelancer?.phoneNum || "";
                          const flFee = freelancer?.fee;

                          return (
                            <div
                              key={flId}
                              className="flex items-center justify-between p-2.5 rounded-md border bg-muted/20 text-xs"
                            >
                              <div className="space-y-0.5">
                                <div className="font-semibold text-foreground flex items-center gap-2">
                                  <span>{flName}</span>
                                  {flFee != null && (
                                    <Badge variant="secondary" className="text-[10px] px-1.5 py-0 font-mono">
                                      ₹{flFee}
                                    </Badge>
                                  )}
                                </div>
                                {flPhone && (
                                  <div className="text-[11px] text-muted-foreground font-mono">
                                    {flPhone}
                                  </div>
                                )}
                              </div>
                              <Button
                                type="button"
                                variant="ghost"
                                size="sm"
                                onClick={() => handleRemoveFreelancer(flId)}
                                className="h-7 w-7 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                              >
                                <Trash2 className="size-3.5" />
                              </Button>
                            </div>
                          );
                        })}
                      </div>
                    )}
                  </div>
                </TabsContent>
              </Tabs>

              {/* Update Note Section */}
              <div
                className={`p-4 rounded-lg border-2 transition-all duration-200 space-y-2 ${
                  updateNoteError
                    ? "border-destructive/80 bg-destructive/10 ring-2 ring-destructive/20"
                    : isNoteMandatory
                      ? "border-primary/40 bg-primary/5"
                      : "border-border bg-card"
                }`}
              >
                <div className="flex items-center justify-between">
                  <Label
                    htmlFor="updateNote"
                    className={`text-xs font-bold flex items-center gap-1.5 ${
                      updateNoteError ? "text-destructive" : "text-foreground"
                    }`}
                  >
                    <FileText className="size-3.5 text-primary" />
                    Update Note {isNoteMandatory ? "*" : "(Optional)"}
                  </Label>
                  <Badge
                    variant={updateNoteError ? "destructive" : isNoteMandatory ? "default" : "secondary"}
                    className="text-[10px] font-semibold"
                  >
                    {isNoteMandatory ? "Required" : "Optional"}
                  </Badge>
                </div>
                <Textarea
                  ref={updateNoteRef}
                  id="updateNote"
                  placeholder={
                    isDateChanged
                      ? "Update note required when changing audit date..."
                      : isCompleted
                        ? "Update note required for updating completed audits..."
                        : "Optional explanation for the changes made to this audit..."
                  }
                  value={updateNote}
                  onChange={(e) => {
                    setUpdateNote(e.target.value);
                    if (updateNoteError) setUpdateNoteError(null);
                    if (validationError) setValidationError(null);
                  }}
                  className={`min-h-[72px] text-xs resize-y bg-background transition-colors ${
                    updateNoteError ? "border-destructive focus-visible:ring-destructive" : ""
                  }`}
                  required={isNoteMandatory}
                />
                {updateNoteError ? (
                  <p className="text-xs font-semibold text-destructive flex items-center gap-1 mt-1">
                    <AlertTriangle className="size-3.5 shrink-0" />
                    {updateNoteError}
                  </p>
                ) : (
                  <span className="text-[11px] text-muted-foreground block">
                    {isNoteMandatory
                      ? isDateChanged
                        ? "Update note required when changing audit date."
                        : "Update note required for updating completed audits."
                      : "Optional for uncompleted audits without date changes."}
                  </span>
                )}
              </div>
            </form>
          )}
        </div>

        {/* Footer Actions */}
        <SheetFooter className="p-4 border-t bg-muted/20 flex flex-row items-center justify-between gap-3 sm:justify-between flex-wrap">
          <div className="flex items-center gap-2">
            {audit && !audit.completed && !audit.cancelled && !isBusinessHead && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setCancelOpen(true)}
                disabled={isSubmitting}
                className="text-xs gap-1.5 text-destructive hover:bg-destructive/10 hover:text-destructive cursor-pointer"
              >
                <XCircle className="size-3.5" />
                Cancel audit
              </Button>
            )}
            {audit && !isBusinessHead && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setDeleteOpen(true)}
                disabled={isSubmitting || audit.status?.toLowerCase() === "completed" || !!audit.completed}
                title={
                  audit.status?.toLowerCase() === "completed" || !!audit.completed
                    ? "Completed audits cannot be deleted"
                    : "Delete audit"
                }
                className="text-xs gap-1.5 text-destructive hover:bg-destructive/10 hover:text-destructive cursor-pointer disabled:opacity-50"
              >
                <Trash2 className="size-3.5" />
                Delete audit
              </Button>
            )}
          </div>

          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onClose}
              disabled={isSubmitting}
              className="text-xs cursor-pointer"
            >
              Cancel
            </Button>

            <Button
              type="submit"
              form="audit-update-form"
              size="sm"
              disabled={isSubmitting || isLoading}
              className="text-xs gap-1.5 cursor-pointer"
            >
              {isSubmitting ? (
                <>
                  <Loader2 className="size-3.5 animate-spin" />
                  Updating...
                </>
              ) : (
                <>
                  <CheckCircle2 className="size-3.5" />
                  Save Changes
                </>
              )}
            </Button>
          </div>
        </SheetFooter>
      </SheetContent>
    </Sheet>
    {cancelOpen && audit && (
      <CancelDialog
        open={cancelOpen}
        onClose={() => setCancelOpen(false)}
        type="audit"
        ids={[audit.id]}
        onSuccess={() => {
          setCancelOpen(false);
          onSuccess?.();
          onClose();
        }}
      />
    )}
    {deleteOpen && audit && (
      <DeleteAuditDialog
        open={deleteOpen}
        onClose={() => setDeleteOpen(false)}
        ids={[audit.id]}
        onSuccess={() => {
          setDeleteOpen(false);
          onSuccess?.();
          onClose();
        }}
      />
    )}
  </>
  );
};

export default AuditUpdateSheet;
