import {
  BooleanInput,
  Create,
  FormToolbar,
  SelectInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { email, required } from "ra-core";
import { phoneNumber } from "@/lib/validators";

const vehicleChoices = [
  { id: "Car", name: "Car" },
  { id: "Bike", name: "Bike" },
  { id: "None", name: "None" },
];

export const InternalAuditorCreate = () => (
  <Create>
    <SimpleForm
      toolbar={
        <FormToolbar className="md:pl-36 pt-4 pb-4 sticky bottom-0 bg-linear-to-b from-transparent to-background to-10%" />
      }
    >
      <div className="flex flex-col md:flex-row gap-4 mb-2">
        <h3 className="min-w-32 text-sm font-semibold">Internal Auditor Details</h3>
        <div className="border rounded-sm p-4 bg-secondary flex-1 flex flex-col gap-4">
          <div className="flex flex-col md:flex-row gap-4">
            <TextInput
              source="name"
              label="Name"
              validate={required()}
              className="[&>input]:bg-white flex-1"
            />
            <TextInput
              source="employeeCode"
              label="Employee Code"
              validate={required()}
              className="[&>input]:bg-white flex-1"
            />
          </div>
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
            <TextInput
              source="location"
              label="Location"
              validate={required()}
              className="[&>input]:bg-white flex-1"
            />
            <SelectInput
              source="vehicle"
              label="Vehicle"
              choices={vehicleChoices}
              className="[&>button]:bg-white flex-1"
            />
          </div>
          <div className="flex flex-col md:flex-row gap-4 items-center">
            <BooleanInput
              source="isOyo"
              label="Oyo Auditor Pool"
              helperText="Enable if this auditor is assigned to Oyo audits (leave disabled for Retail)"
            />
          </div>
        </div>
      </div>
    </SimpleForm>
  </Create>
);
