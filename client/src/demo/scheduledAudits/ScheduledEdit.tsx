import { useWatch } from "react-hook-form";
import { useGetList } from "ra-core";

import {
  AutocompleteArrayInput,
  AutocompleteInput,
  RecordField,
  ReferenceArrayInput,
  ReferenceInput,
  SimpleForm,
} from "@/components/admin";
import { EditBase } from "ra-core";

const ScheduledEdit = ({ id }: any) => (
  <EditBase resource="audits/scheduled" id={id} transform={(data) => ({
    employeeIds: data.employeeIds,
    vendorId: data.vendorId,
    variableIds: data.variableIds
  })}>
    <SimpleForm>
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm mb-3">
        <RecordField source="store.name" label="Store" />
        <RecordField source="store.client.name" label="Client" />
        <RecordField source="store.city.name" label="City" />
        <RecordField source="ongoing.scheduledDate" label="Scheduled date" />
      </div>

      <ReferenceArrayInput
        source="employeeIds"
        reference="audits/scheduled/getAvailableEmployees"
      >
        <AutocompleteArrayInput
          label="Employees"
          optionText={(choice) =>
            choice ? `${choice.firstName} ${choice.lastName}` : ""
          }
        />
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
