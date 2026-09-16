import { useWatch } from "react-hook-form";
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

export interface AssignAuditorsProps {
  id?: string;
  resource?: string;
  redirectLocation?: string;
  onCancel?: () => void;
}

export const AssignAuditors = ({
  resource = "audits/scheduled",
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

  const handleSubmit = async (data: any) => {
    if (!selectedIds || selectedIds.length === 0) {
      notify("Please select at least one audit to assign.", { type: "warning" });
      return;
    }

    try {
      await dataProvider.updateMany(resource, { ids: selectedIds, data });

      // 1. Immediately remove the assigned audits from the scheduled getList cache
      const assignedIds = new Set(selectedIds);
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
      ]);

      notify("Auditors assigned", { type: "info" });
      refresh();

      if (onCancel) {
        onCancel();
      } else if (redirectLocation === "forClient") {
        const parts = location.pathname.split("/");
        redirect(`/audits/scheduled/forClient/${parts[4]}`);
      } else {
        redirect("/audits/scheduled");
      }
    } catch (error: any) {
      notify(error?.message || "Failed to assign auditors", { type: "error" });
    }
  };

  if (!selectedIds || selectedIds.length === 0) {
    return (
      <div className="flex flex-col gap-4 p-4 text-center">
        <p className="text-sm text-muted-foreground">
          No audits selected. Please select one or more audits from the table to assign auditors.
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
      onSubmit={handleSubmit}
      toolbar={
        <FormToolbar>
          <CancelButton onClick={onCancel} />
          <SaveButton label="Assign" />
        </FormToolbar>
      }
    >
      <div className="text-xs text-muted-foreground font-medium mb-1">
        {selectedIds.length} audit{selectedIds.length > 1 ? "s" : ""} selected for assignment
      </div>

      <ReferenceArrayInput
        source="employeeIds"
        reference="audits/scheduled/getAvailableEmployees"
      >
        <AutocompleteArrayInput label="Employees" />
      </ReferenceArrayInput>

      <ReferenceInput source="vendorId" reference="vendors">
        <AutocompleteInput label="Vendors" />
      </ReferenceInput>

      <VariablesInput />
    </SimpleForm>
  );
};

const VariablesInput = () => {
  const vendorId = useWatch({ name: "vendorId" });
  const { data: variables } = useGetList(
    "audits/scheduled/getAvailableVariables",
    { filter: { vendorId } },
    { enabled: !!vendorId },
  );

  return (
    <AutocompleteArrayInput
      label="Variables"
      source="variableIds"
      choices={variables ?? []}
    />
  );
};
