import { useWatch } from "react-hook-form";
import { useGetList } from "ra-core";

import {
  AutocompleteArrayInput,
  AutocompleteInput,
  ReferenceArrayInput,
  ReferenceInput,
  SimpleForm,
} from "@/components/admin";
import { EditBase } from "ra-core";

const ScheduledEdit = ({ id }: any) => (
  <EditBase
    resource="audits/scheduled"
    id={id}
    transform={(data) => ({
      employeeIds: data.employeeIds,
      vendorId: data.vendorId,
      variableIds: data.variableIds,
    })}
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
  </EditBase>
);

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

export default ScheduledEdit;
