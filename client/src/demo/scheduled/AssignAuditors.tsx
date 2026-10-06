import * as React from "react";
import { useFormContext, useWatch } from "react-hook-form";
import {
  useDataProvider,
  useGetList,
  useNotify,
  useRecordSelection,
  useRedirect,
  useRefresh,
} from "ra-core";
import { useQueryClient } from "@tanstack/react-query";

import {
  AutocompleteArrayInput,
  AutocompleteInput,
  CancelButton,
  FormToolbar,
  ReferenceArrayInput,
  ReferenceInput,
  SaveButton,
  SimpleForm,
} from "@/components/admin";
import { Button } from "@/components/ui/button";
import { useLocation } from "react-router";
import { format, parseISO, subDays } from "date-fns";
import { Info } from "lucide-react";
import { validateAssignAuditors } from "@/lib/validators";
import type { Audit, AssignAuditorsFormData, Vendor } from "../types";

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
      vendorId: "",
      variableIds: [],
      initialVariables: [],
    };
  }

  if (selectedRecords.length === 1) {
    const record = selectedRecords[0];
    const initialVars =
      record.assignedVars
        ?.map((av: any) => av.variable ?? (av.name ? av : null))
        .filter((v: any) => v != null) ?? [];
    return {
      employeeIds:
        record.assignedEmps
          ?.map((ae: any) => ae.employee?.id ?? (ae.name ? ae.id : null))
          .filter((id: any) => id != null) ?? [],
      vendorId: record.vendor?.id ?? "",
      variableIds: initialVars.map((v: any) => v.id),
      initialVariables: initialVars,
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

  const firstVendorId = firstRecord.vendor?.id ?? null;
  const allSameVendor = selectedRecords.every(
    (r: any) => (r.vendor?.id ?? null) === firstVendorId
  );
  const vendorId = allSameVendor && firstVendorId != null ? firstVendorId : "";

  let commonVariables: any[] = [];
  if (vendorId) {
    const firstVars = (firstRecord.assignedVars || [])
      .map((av: any) => av.variable ?? (av.name ? av : null))
      .filter((v: any) => v != null && v.id != null);

    commonVariables = firstVars.filter((v: any) =>
      selectedRecords.every((r: any) =>
        (r.assignedVars || []).some(
          (av: any) => (av.variable?.id ?? av.id) === v.id
        )
      )
    );
  }

  return {
    employeeIds: commonEmployeeIds,
    vendorId,
    variableIds: commonVariables.map((v: any) => v.id),
    initialVariables: commonVariables,
  };
};

export const AssignAuditors = ({
  resource = "audits/scheduled",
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

  const earliestScheduledDate = React.useMemo(() => {
    if (!effectiveIds || effectiveIds.length === 0) return null;
    const queries = queryClient.getQueriesData<any>({ queryKey: [resource] });
    const cachedItems: any[] = [];
    for (const [, queryData] of queries) {
      if (queryData?.data && Array.isArray(queryData.data)) {
        cachedItems.push(...queryData.data);
      }
    }
    const matched = cachedItems.filter((item: any) =>
      effectiveIds.some((id) => String(id) === String(item.id))
    );
    const dates = matched
      .map((item: any) => item.scheduledDate)
      .filter(Boolean)
      .sort();
    return dates.length > 0 ? dates[0] : null;
  }, [resource, effectiveIds, queryClient]);

  const thresholdDate = React.useMemo(() => {
    if (!earliestScheduledDate) return null;
    try {
      return format(subDays(parseISO(earliestScheduledDate), 4), "yyyy-MM-dd");
    } catch {
      return null;
    }
  }, [earliestScheduledDate]);

  const handleSubmit = async (data: AssignAuditorsFormData | any) => {
    if (!effectiveIds || effectiveIds.length === 0) {
      notify(
        `Please select at least one audit to ${resource === "audits/assigned" ? "reassign" : "assign"}.`,
        { type: "warning" }
      );
      return;
    }

    const validationErrors = validateAssignAuditors(data);
    if (Object.keys(validationErrors).length > 0) {
      const firstError = Object.values(validationErrors)[0];
      notify(firstError, { type: "warning" });
      return;
    }

    try {
      await dataProvider.updateMany(resource, { ids: effectiveIds, data });

      // 1. Immediately remove the assigned audits from the scheduled getList cache if scheduled
      if (resource === "audits/scheduled") {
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
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/groupedByClient"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableEmployees"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableVariables"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/scheduled/getAvailableVendors"] }),
        queryClient.invalidateQueries({ queryKey: ["audits/assigned/getAvailableEmployees"] }),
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
        redirect(`/audits/scheduled/forClient/${parts[4]}`);
      } else if (redirectLocation === "overview") {
        redirect("/audits/scheduled?tab=overview");
      } else {
        redirect("/audits/scheduled?tab=overview");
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
      validate={validateAssignAuditors}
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

      {earliestScheduledDate && thresholdDate && (
        <div className="rounded-md bg-blue-50 dark:bg-blue-950/40 p-2.5 border border-blue-200 dark:border-blue-800 text-xs text-blue-900 dark:text-blue-300 mb-2 space-y-0.5">
          <div className="font-medium flex items-center gap-1.5">
            <Info className="h-3.5 w-3.5 shrink-0 text-blue-600 dark:text-blue-400" />
            <span>
              Earliest scheduled date:{" "}
              <strong>{format(parseISO(earliestScheduledDate), "dd MMM yyyy")}</strong>
            </span>
          </div>
          <p className="text-[11px] text-blue-700 dark:text-blue-400 pl-5">
            Showing auditors free or with audits scheduled on or before{" "}
            <strong>{format(parseISO(thresholdDate), "dd MMM yyyy")}</strong> (at least 4 days before).
          </p>
        </div>
      )}

      <ReferenceArrayInput
        source="employeeIds"
        reference="audits/scheduled/getAvailableEmployees"
        filter={{
          auditIds: effectiveIds,
          ...(earliestScheduledDate ? { scheduledDate: earliestScheduledDate } : {}),
        }}
      >
        <AutocompleteArrayInput label="Employees" optionText="name" />
      </ReferenceArrayInput>

      <ReferenceInput
        source="vendorId"
        reference="audits/scheduled/getAvailableVendors"
        filter={{
          auditIds: effectiveIds,
          ...(earliestScheduledDate ? { scheduledDate: earliestScheduledDate } : {}),
        }}
      >
        <AutocompleteInput
          label="Vendors"
          optionText={(choice: Vendor) =>
            choice?.displayName ||
            (choice?.availableVariablesCount !== undefined
              ? `${choice.name} (${choice.availableVariablesCount})`
              : choice?.name || "")
          }
        />
      </ReferenceInput>

      <VariablesInput
        resource={resource}
        auditIds={effectiveIds}
        scheduledDate={earliestScheduledDate}
        initialValues={initialValues}
      />
    </SimpleForm>
  );
};

const VariablesInput = ({
  auditIds,
  scheduledDate,
  initialValues,
}: {
  resource?: string;
  auditIds?: (number | string)[];
  scheduledDate?: string | null;
  initialValues?: any;
}) => {
  const vendorId = useWatch({ name: "vendorId" });
  const { setValue } = useFormContext();
  const prevVendorIdRef = React.useRef<any>(initialValues?.vendorId);

  React.useEffect(() => {
    if (
      prevVendorIdRef.current !== undefined &&
      prevVendorIdRef.current !== "" &&
      vendorId !== undefined &&
      vendorId !== "" &&
      String(prevVendorIdRef.current) !== String(vendorId)
    ) {
      setValue("variableIds", []);
    }
    prevVendorIdRef.current = vendorId;
  }, [vendorId, setValue]);

  const reference = "audits/scheduled/getAvailableVariables";
  const { data: variables } = useGetList(
    reference,
    {
      filter: {
        vendorId,
        auditIds,
        ...(scheduledDate ? { scheduledDate } : {}),
      },
      pagination: { page: 1, perPage: 100 },
    },
    { enabled: !!vendorId },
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

  return (
    <AutocompleteArrayInput
      label="Variables"
      source="variableIds"
      choices={combinedChoices}
      optionText="name"
    />
  );
};
