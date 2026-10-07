import {
  AutocompleteInput,
  Create,
  FormToolbar,
  ReferenceInput,
  SelectInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { email, required } from "ra-core";
import { phoneNumber } from "@/lib/validators";

const designationChoices = [
  { id: "L1", name: "L1" },
  { id: "L2", name: "L2" },
  { id: "L3", name: "L3" },
];

const vehicleChoices = [
  { id: "Car", name: "Car" },
  { id: "Bike", name: "Bike" },
  { id: "None", name: "None" },
];

export const EmployeeCreate = () => (
  <Create>
    <SimpleForm
      toolbar={
        <FormToolbar className="md:pl-36 pt-4 pb-4 sticky bottom-0 bg-linear-to-b from-transparent to-background to-10%" />
      }
    >
      <div className="flex flex-col md:flex-row gap-4 mb-2">
        <h3 className="min-w-32 text-sm font-semibold">Employee Details</h3>
        <div className="border rounded-sm p-4 bg-secondary flex-1 flex flex-col gap-4">
          <TextInput
            source="name"
            label="Name"
            validate={required()}
            className="[&>input]:bg-white"
          />
          <div className="flex flex-col md:flex-row gap-4">
            <TextInput
              source="phoneNum"
              label="Phone no."
              validate={[required(), phoneNumber()]}
              className="[&>input]:bg-white flex-1"
            />
            <TextInput
              source="email"
              label="Email"
              validate={[required(), email()]}
              className="[&>input]:bg-white flex-1"
            />
          </div>
          <div className="flex flex-col md:flex-row gap-4">
            <SelectInput
              source="designation"
              label="Designation"
              choices={designationChoices}
              className="[&>button]:bg-white flex-1"
            />
            <SelectInput
              source="vehicle"
              label="Vehicle"
              choices={vehicleChoices}
              className="[&>button]:bg-white flex-1"
            />
          </div>
        </div>
      </div>
      <div className="flex flex-col md:flex-row gap-4 mb-2">
        <h3 className="min-w-32 text-sm font-semibold">Address</h3>
        <div className="border rounded-sm p-4 bg-secondary flex-1 flex flex-col gap-4">
          <TextInput
            source="address.detailedAddress"
            label="Detailed Address"
            multiline
            rows={3}
            className="[&>textarea]:bg-white"
          />
          <ReferenceInput source="address.city.id" reference="cities">
            <AutocompleteInput
              label="City"
              optionText="name"
              className="[&>button]:bg-white"
            />
          </ReferenceInput>
        </div>
      </div>
    </SimpleForm>
  </Create>
);
