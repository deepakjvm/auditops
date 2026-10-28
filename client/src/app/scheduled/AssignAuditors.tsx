import * as React from "react";
import { useFormContext, useWatch } from "react-hook-form";
import {
  useDataProvider,
  useGetIdentity,
  useGetList,
  useNotify,
  useRecordSelection,
  useRedirect,
  useRefresh,
} from "ra-core";
import { useQueryClient } from "@tanstack/react-query";

import {
  AutocompleteArrayInput,
  CancelButton,
  FormToolbar,
  ReferenceArrayInput,
  SaveButton,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Button } from "@/components/ui/button";
import { UserCheck } from "lucide-react";
import { useLocation } from "react-router";
import { validateAssignAuditors } from "@/lib/validators";
import type { Audit, AssignAuditorsFormData } from "../types";

export interface AssignAuditorsProps {
  id?: string;
  resource?: string;
  auditIds?: (number | string)[] | null;
  initialValues?: any;
  submitLabel?: string;
  redirectLocation?: string;
  onCancel?: () => void;
}

export const getReassignInitialValues = (selectedRecords: (Audit | any)[]) => {
  if (!selectedRecords || selectedRecords.length === 0) {
    return {
      employeeIds: [],
      freelancerIds: [],
      vendorIds: [],
      variableIds: [],
      timeFrom: "",
      timeTo: "",
      initialVariables: [],
    };
  }

  if (selectedRecords.length === 1) {
    const record = selectedRecords[0];
    const initialVars =
      record.assignedVars
        ?.map((av: any) => av.variable ?? (av.name ? av : null))
        .filter((v: any) => v != null) ?? [];

    const vendorIds: number[] = [];
    if (record.assignedVendors && record.assignedVendors.length > 0) {
      record.assignedVendors.forEach((av: any) => {
        const vid = av.vendor?.id ?? av.id;
        if (vid != null && !vendorIds.includes(vid)) vendorIds.push(vid);
      });
    } else if (record.vendor?.id) {
      vendorIds.push(record.vendor.id);
    }
    initialVars.forEach((v: any) => {
      const vid = v.vendor?.id;
      if (vid != null && !vendorIds.includes(vid)) vendorIds.push(vid);
    });
    if (record.assignedVars && record.assignedVars.length > 0) {
      record.assignedVars.forEach((av: any) => {
        const vid = av.variable?.vendor?.id ?? av.vendor?.id;
        if (vid != null && !vendorIds.includes(vid)) vendorIds.push(vid);
      });
    }

    return {
      timeFrom: record.timeFrom ? record.timeFrom.slice(0, 5) : "",
      timeTo: record.timeTo ? record.timeTo.slice(0, 5) : "",
      employeeIds:
        record.assignedEmps
          ?.map((ae: any) => ae.employee?.id ?? (ae.name ? ae.id : null))
          .filter((id: any) => id != null) ?? [],
      freelancerIds:
        record.assignedFreelancers
          ?.map((af: any) => af.freelancer?.id ?? (af.name ? af.id : null))
          .filter((id: any) => id != null) ?? [],
      vendorIds,
      variableIds: initialVars.map((v: any) => v.id),
      initialVariables: initialVars,
      initialFreelancers:
        record.assignedFreelancers
          ?.map((af: any) => af.freelancer ?? (af.name ? af : null))
          .filter((f: any) => f != null && f.id != null) ?? [],
    };
  }

  // Multiple records: find common assignments across all selected records
  const firstRecord = selectedRecords[0];
  const firstEmps = (firstRecord.assignedEmps || [])
    .map((ae: any) => ae.employee?.id ?? (ae.name ? ae.id : null))
    .filter((id: any) => id != null);

  const commonEmployeeIds = firstEmps.filter((empId: any) =>
    selectedRecords.every((r: any) =>
      (r.assignedEmps || []).some((ae: any) => (ae.employee?.id ?? ae.id) === empId)
    )
  );

  const firstFls = (firstRecord.assignedFreelancers || [])
    .map((af: any) => af.freelancer ?? (af.name ? af : null))
    .filter((f: any) => f != null && f.id != null);

  const commonFreelancers = firstFls.filter((fl: any) =>
    selectedRecords.every((r: any) =>
      (r.assignedFreelancers || []).some(
        (af: any) => (af.freelancer?.id ?? af.id) === fl.id
      )
    )
  );

  const commonFreelancerIds = commonFreelancers.map((f: any) => f.id);

  const getRecordVendorIds = (r: any): number[] => {
    const ids: number[] = [];
    if (r.assignedVendors && r.assignedVendors.length > 0) {
      r.assignedVendors.forEach((av: any) => {
        const vid = av.vendor?.id ?? av.id;
        if (vid != null && !ids.includes(vid)) ids.push(vid);
      });
    } else if (r.vendor?.id) {
      ids.push(r.vendor.id);
    }
    if (r.assignedVars && r.assignedVars.length > 0) {
      r.assignedVars.forEach((av: any) => {
        const vid = av.variable?.vendor?.id ?? av.vendor?.id;
        if (vid != null && !ids.includes(vid)) ids.push(vid);
      });
    }
    return ids;
  };

  const firstVendorIds = getRecordVendorIds(firstRecord);
  const commonVendorIds = firstVendorIds.filter((vId: any) =>
    selectedRecords.every((r: any) => getRecordVendorIds(r).includes(vId))
  );

  const firstVars = (firstRecord.assignedVars || [])
    .map((av: any) => av.variable ?? (av.name ? av : null))
    .filter((v: any) => v != null && v.id != null);

  const commonVariables = firstVars.filter((v: any) =>
    selectedRecords.every((r: any) =>
      (r.assignedVars || []).some(
        (av: any) => (av.variable?.id ?? av.id) === v.id
      )
    )
  );

  const allSameTimeFrom = selectedRecords.every(
    (r: any) =>
      (r.timeFrom ? r.timeFrom.slice(0, 5) : "") ===
      (firstRecord.timeFrom ? firstRecord.timeFrom.slice(0, 5) : "")
  );
  const allSameTimeTo = selectedRecords.every(
    (r: any) =>
      (r.timeTo ? r.timeTo.slice(0, 5) : "") ===
      (firstRecord.timeTo ? firstRecord.timeTo.slice(0, 5) : "")
  );

  return {
    timeFrom:
      allSameTimeFrom && firstRecord.timeFrom ? firstRecord.timeFrom.slice(0, 5) : "",
    timeTo:
      allSameTimeTo && firstRecord.timeTo ? firstRecord.timeTo.slice(0, 5) : "",
    employeeIds: commonEmployeeIds,
    freelancerIds: commonFreelancerIds,
    vendorIds: commonVendorIds,
    variableIds: commonVariables.map((v: any) => v.id),
    initialVariables: commonVariables,
    initialFreelancers: commonFreelancers,
  };
};

export const AssignAuditors = ({
  resource = "audits/unassigned",
  auditIds,
  initialValues,
  submitLabel,
  redirectLocation,
  onCancel,
}: AssignAuditorsProps) => {
  const [selectedIds, { clearSelection }] = useRecordSelection({ resource });
  const dataProvider = useDataProvider();
  const queryClient = useQueryClient();
  const notify = useNotify();
  const redirect = useRedirect();
  const refresh = useRefresh();
  const location = useLocation();
  const effectiveIds = auditIds && auditIds.length > 0 ? auditIds : selectedIds;

  const [fetchedAudits, setFetchedAudits] = React.useState<Audit[]>([]);

  const cachedAudits = React.useMemo(() => {
    if (!effectiveIds || effectiveIds.length === 0) return [];
    const queryKeys = [resource, "audits", "auditDetails", "audits/unassigned", "audits/scheduled", "audits/assigned"];
    const cachedItems: any[] = [];
    for (const qk of queryKeys) {
      const queries = queryClient.getQueriesData<any>({ queryKey: [qk] });
      for (const [, queryData] of queries) {
        if (queryData?.data) {
          if (Array.isArray(queryData.data)) {
            cachedItems.push(...queryData.data);
          } else if (typeof queryData.data === "object" && queryData.data.id != null) {
            cachedItems.push(queryData.data);
          }
        }
      }
    }
    return cachedItems.filter((item: any) =>
      effectiveIds.some((id) => String(id) === String(item.id))
    );
  }, [resource, effectiveIds, queryClient]);

  React.useEffect(() => {
    if (!effectiveIds || effectiveIds.length === 0) return;
    const missingIds = effectiveIds.filter(
      (id) => !cachedAudits.some((a: any) => String(a.id) === String(id))
    );
    if (missingIds.length > 0) {
      Promise.all(
        missingIds.map((id) =>
          dataProvider
            .getOne<Audit>("audits", { id })
            .then((res) => res.data)
            .catch(() => null)
        )
      ).then((results) => {
        const valid = results.filter((r): r is Audit => r !== null);
        if (valid.length > 0) {
          setFetchedAudits((prev) => {
            const existingIds = new Set(prev.map((a) => a.id));
            const newOnes = valid.filter((v) => !existingIds.has(v.id));
            return [...prev, ...newOnes];
          });
        }
      });
    }
  }, [effectiveIds, cachedAudits, dataProvider]);

  const allSelectedAudits = React.useMemo(() => {
    const map = new Map<string, Audit>();
    for (const a of cachedAudits) {
      if (a?.id != null) map.set(String(a.id), a);
    }
    for (const a of fetchedAudits) {
      if (a?.id != null) map.set(String(a.id), a);
    }
    return Array.from(map.values());
  }, [cachedAudits, fetchedAudits]);

  const isNightShift = React.useMemo(() => {
    return allSelectedAudits.some((a: any) => {
      const shift = a?.store?.shift;
      if (!shift) return false;
      return shift === "NIGHT_SHIFT" || String(shift).toLowerCase().includes("night");
    });
  }, [allSelectedAudits]);

  const vendorFee = isNightShift ? 1050 : 950;

  const earliestScheduledDate = React.useMemo(() => {
    if (!effectiveIds || effectiveIds.length === 0) return null;
    const dates = allSelectedAudits
      .map((item: any) => item.scheduledDate)
      .filter(Boolean)
      .sort();
    return dates.length > 0 ? dates[0] : null;
  }, [effectiveIds, allSelectedAudits]);

  const [knownVariables, setKnownVariables] = React.useState<any[]>(
    initialValues?.initialVariables || []
  );

  const handleVariablesLoaded = React.useCallback((vars: any[]) => {
    if (!vars || vars.length === 0) return;
    setKnownVariables((prev) => {
      const map = new Map<string, any>();
      for (const v of prev) if (v?.id != null) map.set(String(v.id), v);
      for (const v of vars) if (v?.id != null) map.set(String(v.id), v);
      return Array.from(map.values());
    });
  }, []);

  const variableVendorMap = React.useMemo(() => {
    const map = new Map<string, string>();
    for (const v of knownVariables) {
      if (v?.id != null) {
        const vid = v.vendor?.id ?? v.vendorId;
        if (vid != null) map.set(String(v.id), String(vid));
      }
    }
    return map;
  }, [knownVariables]);

  const validateForm = React.useCallback(
    (values: any) => {
      return validateAssignAuditors(values, variableVendorMap);
    },
    [variableVendorMap]
  );

  const handleSubmit = async (data: AssignAuditorsFormData | any) => {
    if (!effectiveIds || effectiveIds.length === 0) {
      notify(
        `Please select at least one audit to ${resource === "audits/assigned" ? "reassign" : "assign"}.`,
        { type: "warning" }
      );
      return;
    }

    const validationErrors = validateAssignAuditors(data, variableVendorMap);
    if (Object.keys(validationErrors).length > 0) {
      const firstError = Object.values(validationErrors)[0];
      notify(firstError, { type: "warning" });
      return;
    }

    try {
      await dataProvider.updateMany(resource, { ids: effectiveIds, data });

      // 1. Immediately remove the assigned audits from the scheduled/unassigned getList cache if scheduled/unassigned
      if (resource === "audits/unassigned" || resource === "audits/scheduled") {
        const assignedIds = new Set(effectiveIds);
        queryClient.setQueriesData(
          { queryKey: [resource, "getList"] },
          (old: any) => {
            if (!old || !old.data) return old;
            const filtered = old.data.filter((item: any) => !assignedIds.has(item.id));
            return {
              ...old,
              data: filtered,
              total: Math.max(0, (old.total ?? old.data.length) - (old.data.length - filtered.length)),
            };
          }
        );
      }

      // 2. Clear selection so BulkActionsToolbar ("N rows selected") disappears
      clearSelection(true);

      // 3. Invalidate queries so that server state is refreshed and in sync
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned/getAvailableEmployees"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned/getAvailableFreelancers"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned/getAvailableVariables"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/unassigned/getAvailableVendors"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableEmployees"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableFreelancers"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableVariables"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableVendors"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/getAvailableEmployees"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/getAvailableFreelancers"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/getAvailableVariables"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/getAvailableVendors"] }),
        queryClient.invalidateQueries({ queryKey: ["audits"] }),
        queryClient.invalidateQueries({ queryKey: ["auditDetails"] }),
      ]);

      notify(
        resource === "audits/assigned" ? "Auditors reassigned" : "Auditors assigned",
        { type: "info" }
      );
      refresh();

      if (onCancel) {
        onCancel();
      } else if (redirectLocation === "forClient") {
        const parts = location.pathname.split("/");
        redirect(`/audits/unassigned/forClient/${parts[4]}`);
      } else if (redirectLocation === "overview") {
        redirect("/audits/unassigned?tab=overview");
      } else {
        redirect("/audits/unassigned?tab=overview");
      }
    } catch (error: any) {
      notify(
        error?.message ||
          `Failed to ${resource === "audits/assigned" ? "reassign" : "assign"} auditors`,
        { type: "error" }
      );
    }
  };

  if (!effectiveIds || effectiveIds.length === 0) {
    return (
      <div className="flex flex-col gap-4 p-4 text-center">
        <p className="text-sm text-muted-foreground">
          No audits selected. Please select one or more audits from the table to{" "}
          {resource === "audits/assigned" ? "reassign" : "assign"} auditors.
        </p>
        {onCancel && (
          <Button variant="outline" onClick={onCancel} className="self-center cursor-pointer">
            Back to audits
          </Button>
        )}
      </div>
    );
  }

  return (
    <SimpleForm
      key={`${effectiveIds.join(",")}-${JSON.stringify(initialValues ?? {})}`}
      onSubmit={handleSubmit}
      validate={validateForm}
      defaultValues={initialValues}
      toolbar={
        <FormToolbar>
          <CancelButton onClick={onCancel} />
          <SaveButton
            label={
              submitLabel ?? (resource === "audits/assigned" ? "Reassign" : "Assign")
            }
          />
        </FormToolbar>
      }
    >
      <div className="text-xs text-muted-foreground font-medium mb-1">
        {effectiveIds.length} audit{effectiveIds.length > 1 ? "s" : ""} selected for{" "}
        {resource === "audits/assigned" ? "reassignment" : "assignment"}
      </div>

      <hr />

      {/* From and To time fields */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <TextInput
          source="timeFrom"
          label="From Time"
          type="time"
          isRequired
          helperText="Auditor arrival time"
        />
        <TextInput
          source="timeTo"
          label="To Time"
          type="time"
          isRequired
          helperText="Auditor departure time"
        />
      </div>

      <hr />

      {/* Internal Employees */}
      <InternalEmployeesInput
        auditIds={effectiveIds}
        scheduledDate={earliestScheduledDate}
      />

      {/* Freelancers */}
      <FreelancersInput
        auditIds={effectiveIds}
        scheduledDate={earliestScheduledDate}
        initialValues={initialValues}
      />

      {/* Multiple Vendors */}
      <ReferenceArrayInput
        source="vendorIds"
        reference="audits/unassigned/getAvailableVendors"
        filter={{
          auditIds: effectiveIds,
          ...(earliestScheduledDate ? { scheduledDate: earliestScheduledDate } : {}),
        }}
      >
        <AutocompleteArrayInput
          label="Vendors"
          optionText={(choice: any) => {
            const count = choice?.availableVariablesCount ?? choice?.totalVariablesCount ?? 0;
            return `${choice?.name || ""} (${count} agents, ₹${vendorFee})`;
          }}
        />
      </ReferenceArrayInput>

      {/* Vendor Agents */}
      <VariablesInput
        resource={resource}
        auditIds={effectiveIds}
        scheduledDate={earliestScheduledDate}
        initialValues={initialValues}
        vendorFee={vendorFee}
        onVariablesLoaded={handleVariablesLoaded}
      />
    </SimpleForm>
  );
};

const InternalEmployeesInput = ({
  auditIds,
  scheduledDate,
}: {
  auditIds?: (number | string)[];
  scheduledDate?: string | null;
}) => {
  const { setValue } = useFormContext();
  const selectedEmployeeIds = useWatch({ name: "employeeIds" }) || [];
  const { data: identity } = useGetIdentity();

  const reference = "audits/unassigned/getAvailableEmployees";
  const { data: availableEmployees = [] } = useGetList(
    reference,
    {
      filter: {
        auditIds,
        ...(scheduledDate ? { scheduledDate } : {}),
      },
      pagination: { page: 1, perPage: 250 },
    },
  );

  const { data: allInternalAuditors = [] } = useGetList("internal-auditors", {
    pagination: { page: 1, perPage: 250 },
  });

  const myAuditor = React.useMemo(() => {
    if (!identity?.email && !identity?.fullName) return null;
    const userEmail = identity?.email?.trim().toLowerCase();
    const userName = identity?.fullName?.trim().toLowerCase();
    const pool = availableEmployees.length > 0 ? availableEmployees : allInternalAuditors;
    return (
      pool.find((a: any) => {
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
  }, [availableEmployees, allInternalAuditors, identity]);

  const isMeSelected = myAuditor ? selectedEmployeeIds.includes(myAuditor.id) : false;

  const handleToggleMe = (e: React.SyntheticEvent) => {
    e.preventDefault();
    e.stopPropagation();
    if (!myAuditor) return;
    const nextIds = isMeSelected
      ? selectedEmployeeIds.filter((id: any) => id !== myAuditor.id)
      : [...selectedEmployeeIds, myAuditor.id];
    setValue("employeeIds", nextIds, { shouldDirty: true, shouldValidate: true });
  };

  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between">
        <span className="text-sm font-medium leading-none">Internal Auditors</span>
        {myAuditor && (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            onClick={handleToggleMe}
            className="h-6 px-2 text-xs text-primary font-medium hover:bg-primary/10 cursor-pointer flex items-center gap-1"
          >
            <UserCheck className="size-3.5" />
            {isMeSelected ? "Remove myself" : "+ Assign to me"}
          </Button>
        )}
      </div>
      <ReferenceArrayInput
        source="employeeIds"
        reference={reference}
        filter={{
          auditIds,
          ...(scheduledDate ? { scheduledDate } : {}),
        }}
      >
        <AutocompleteArrayInput
          label=""
          optionText={(choice: any) => {
            const isMe = myAuditor && choice?.id === myAuditor.id;
            const suffix = isMe
              ? " (You)"
              : choice?.auditingThatDay
              ? " (Auditing that day)"
              : "";
            return `${choice?.name || ""}${suffix}`;
          }}
        />
      </ReferenceArrayInput>
    </div>
  );
};

const FreelancersInput = ({
  auditIds,
  scheduledDate,
  initialValues,
}: {
  auditIds?: (number | string)[];
  scheduledDate?: string | null;
  initialValues?: any;
}) => {
  const freelancerIds = useWatch({ name: "freelancerIds" }) || [];
  const reference = "audits/unassigned/getAvailableFreelancers";
  const { data: freelancers } = useGetList(
    reference,
    {
      filter: {
        auditIds,
        ...(scheduledDate ? { scheduledDate } : {}),
      },
      pagination: { page: 1, perPage: 100 },
    },
  );

  const combinedFreelancers = React.useMemo(() => {
    const map = new Map<string, any>();
    if (initialValues?.initialFreelancers) {
      for (const f of initialValues.initialFreelancers) {
        if (f && f.id != null) map.set(String(f.id), f);
      }
    }
    if (freelancers) {
      for (const f of freelancers) {
        if (f && f.id != null) map.set(String(f.id), f);
      }
    }
    return Array.from(map.values());
  }, [initialValues?.initialFreelancers, freelancers]);

  const calculationString = React.useMemo(() => {
    const selectedIds = Array.isArray(freelancerIds)
      ? freelancerIds
      : freelancerIds
      ? [freelancerIds]
      : [];
    if (selectedIds.length === 0) return "";

    const terms: string[] = [];
    let totalFee = 0;
    for (const id of selectedIds) {
      const fl = combinedFreelancers.find((f: any) => String(f.id) === String(id));
      const fee = fl?.fee ?? 0;
      terms.push(`₹${fee}`);
      totalFee += fee;
    }

    if (terms.length === 0) return "";
    return terms.length > 1 ? `${terms.join(" + ")} = ₹${totalFee}` : `₹${totalFee}`;
  }, [freelancerIds, combinedFreelancers]);

  return (
    <div>
      <AutocompleteArrayInput
        label="Freelancers"
        source="freelancerIds"
        choices={combinedFreelancers}
        optionText={(choice: any) => {
          const feeStr = choice?.fee != null ? ` (₹${choice.fee})` : "";
          const busyStr = choice?.auditingThatDay ? " (Auditing that day)" : "";
          return `${choice?.name || ""}${feeStr}${busyStr}`;
        }}
      />
      {calculationString && (
        <div className="mt-1.5 px-3 py-2 rounded-md bg-muted/60 border text-xs flex flex-wrap items-center justify-between gap-2">
          <span className="text-muted-foreground font-medium">Calculation:</span>
          <span className="font-mono font-semibold text-foreground">{calculationString}</span>
        </div>
      )}
    </div>
  );
};

const VariablesInput = ({
  auditIds,
  scheduledDate,
  initialValues,
  vendorFee,
  onVariablesLoaded,
}: {
  resource?: string;
  auditIds?: (number | string)[];
  scheduledDate?: string | null;
  initialValues?: any;
  vendorFee: number;
  onVariablesLoaded?: (vars: any[]) => void;
}) => {
  const vendorIds = useWatch({ name: "vendorIds" }) || [];
  const variableIds = useWatch({ name: "variableIds" }) || [];
  const { setValue, getValues } = useFormContext();
  const prevVendorIdsRef = React.useRef<any>(initialValues?.vendorIds || []);

  const normalizedVendorIds = React.useMemo(() => {
    if (Array.isArray(vendorIds)) return vendorIds.map(String);
    if (vendorIds) return [String(vendorIds)];
    return [];
  }, [vendorIds]);

  const reference = "audits/unassigned/getAvailableVariables";
  const { data: variables } = useGetList(
    reference,
    {
      filter: {
        vendorIds: normalizedVendorIds,
        auditIds,
        ...(scheduledDate ? { scheduledDate } : {}),
      },
      pagination: { page: 1, perPage: 100 },
    },
    { enabled: normalizedVendorIds.length > 0 },
  );

  const combinedChoices = React.useMemo(() => {
    const map = new Map<string, any>();
    if (initialValues?.initialVariables) {
      for (const v of initialValues.initialVariables) {
        if (v && v.id != null) map.set(String(v.id), v);
      }
    }
    if (variables) {
      for (const v of variables) {
        if (v && v.id != null) map.set(String(v.id), v);
      }
    }
    return Array.from(map.values());
  }, [initialValues?.initialVariables, variables]);

  React.useEffect(() => {
    if (onVariablesLoaded && combinedChoices.length > 0) {
      onVariablesLoaded(combinedChoices);
    }
  }, [combinedChoices, onVariablesLoaded]);

  // When vendorIds change, remove selected variables that don't belong to any chosen vendor
  React.useEffect(() => {
    const currentVars: number[] = getValues("variableIds") || [];
    if (currentVars.length > 0 && combinedChoices.length > 0) {
      const allowedIds = new Set(
        combinedChoices
          .filter((v: any) => {
            const vVendorId = v.vendor?.id ?? v.vendorId;
            return normalizedVendorIds.includes(String(vVendorId));
          })
          .map((v: any) => v.id)
      );
      const filteredVars = currentVars.filter((id) => allowedIds.has(id));
      if (filteredVars.length !== currentVars.length) {
        setValue("variableIds", filteredVars);
      }
    } else if (normalizedVendorIds.length === 0 && currentVars.length > 0) {
      setValue("variableIds", []);
    }
    prevVendorIdsRef.current = normalizedVendorIds;
  }, [normalizedVendorIds, combinedChoices, getValues, setValue]);

  const calculationString = React.useMemo(() => {
    const selectedVarIds = Array.isArray(variableIds)
      ? variableIds
      : variableIds
      ? [variableIds]
      : [];
    if (selectedVarIds.length === 0) return "";

    const vendorCounts = new Map<string, number>();
    for (const vid of normalizedVendorIds) {
      vendorCounts.set(String(vid), 0);
    }

    for (const varId of selectedVarIds) {
      const vari = combinedChoices.find((c: any) => String(c.id) === String(varId));
      const vid = String(vari?.vendor?.id ?? vari?.vendorId ?? "");
      if (vid) {
        vendorCounts.set(vid, (vendorCounts.get(vid) || 0) + 1);
      }
    }

    const terms: string[] = [];
    let totalFee = 0;
    for (const [, count] of vendorCounts.entries()) {
      if (count > 0) {
        terms.push(`(${count} * ₹${vendorFee})`);
        totalFee += count * vendorFee;
      }
    }

    return terms.length > 0 ? `${terms.join(" + ")} = ₹${totalFee}` : "";
  }, [variableIds, normalizedVendorIds, combinedChoices, vendorFee]);

  return (
    <div>
      <AutocompleteArrayInput
        label="Vendor Agents"
        source="variableIds"
        choices={combinedChoices}
        optionText={(choice: any) => {
          const vendorStr = choice?.vendor?.name ? ` (${choice.vendor.name})` : "";
          const busyStr = choice?.auditingThatDay ? " (Auditing that day)" : "";
          return `${choice?.name || ""}${vendorStr}${busyStr}`;
        }}
      />
      {calculationString && (
        <div className="mt-1.5 px-3 py-2 rounded-md bg-muted/60 border text-xs flex flex-wrap items-center justify-between gap-2">
          <span className="text-muted-foreground font-medium">Calculation:</span>
          <span className="font-mono font-semibold text-foreground">{calculationString}</span>
        </div>
      )}
    </div>
  );
};
