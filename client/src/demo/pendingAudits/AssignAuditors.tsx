import { BooleanInput, Edit, SimpleForm, TextInput, Show, RecordField, AutocompleteArrayInput } from "@/components/admin";
import { required } from "ra-core";

export const AssignAuditors = () => (
  <div>
    <Show>
      <div className="flex flex-col gap-4 mb-4">
        <RecordField source="partyName" />
        <RecordField
          label="Distributor Id"
          source="distributorId"
        />
        <RecordField source="contactNum" label="Phone no." />
        <RecordField source="type" />
        <RecordField source="state" />
        <RecordField source="city" />
        <RecordField source="zone" />
        <RecordField source="address" />
      </div>
    </Show>

    <Edit>
      <SimpleForm>
        <AutocompleteArrayInput source="internalEmployees"/>
      </SimpleForm>
    </Edit>
  </div>
);
