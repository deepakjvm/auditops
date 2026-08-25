import { useWatch } from "react-hook-form";
import { useGetList, useNotify, useRedirect, useRefresh } from "ra-core";

import {
  AutocompleteArrayInput,
  AutocompleteInput,
  Edit,
  ReferenceArrayInput,
  ReferenceInput,
  SimpleForm,
} from "@/components/admin";

export const AssignAuditors = ({ id, redirectLocation }: any) => {
  const notify = useNotify();
  const redirect = useRedirect();
  const refresh = useRefresh();

  const onSuccess = (data) => {
    notify("Auditors assigned");
    if (redirectLocation === "forClient") {
      redirect(`audits/scheduled/forClient/${data.client.id}`);
    } else {
      redirect("audits/scheduled");
    }
    refresh();
  };

  return (
    <Edit
      resource="audits/scheduled"
      id={id}
      transform={(data) => ({
        employeeIds: data.employeeIds,
        vendorId: data.vendorId,
        variableIds: data.variableIds,
      })}
      mutationOptions={{ onSuccess }}
      mutationMode="pessimistic"
    >
      <SimpleForm>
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
    </Edit>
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
