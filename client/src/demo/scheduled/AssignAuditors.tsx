import { useWatch } from "react-hook-form";
import {
  useGetList,
  useListController,
  useNotify,
  useRedirect,
  useRefresh,
  useUpdateMany,
} from "ra-core";

import {
  AutocompleteArrayInput,
  AutocompleteInput,
  ReferenceArrayInput,
  ReferenceInput,
  SimpleForm,
} from "@/components/admin";
import { useLocation } from "react-router";

export const AssignAuditors = ({ redirectLocation }: any) => {
  const { selectedIds } = useListController({ resource: "audits/scheduled" });
  const [updateMany] = useUpdateMany();
  const notify = useNotify();
  const redirect = useRedirect();
  const refresh = useRefresh();
  const location = useLocation();

  const handleSubmit = (data) => {
    updateMany("audits/scheduled", { ids: selectedIds, data });

    notify("Auditors assigned");
    if (redirectLocation === "forClient") {
      redirect(`/audits/scheduled/forClient/${location.pathname.split("/")[4]}`);
    } else {
      redirect("/audits/scheduled");
    }
    refresh();
  };

  return (
    <SimpleForm onSubmit={handleSubmit}>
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
