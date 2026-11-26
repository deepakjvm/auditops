import {
  BooleanInput,
  Edit,
  FormToolbar,
  SelectInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { email, required, useRecordContext } from "ra-core";
import { phoneNumber } from "@/lib/validators";
import type { InternalAuditor } from "@/app/types";

const vehicleChoices = [
  { id: "Car", name: "Car" },
  { id: "Bike", name: "Bike" },
  { id: "None", name: "None" },
];

const StatusField = () => {
  const record = useRecordContext<InternalAuditor>();
  const choices = [
    { id: true, name: "Active" },
    {
      id: false,
      name: record?.hasOngoingAudits
        ? "Inactive (Cannot deactivate: assigned to ongoing audits)"
        : "Inactive",
      disabled: !!record?.hasOngoingAudits,
    },
  ];

  return (
    <div className="flex-1 flex flex-col gap-1.5">
      <SelectInput
        source="active"
        label="Status"
        choices={choices}
        className="[&>button]:bg-white w-full"
      />
      {record?.hasOngoingAudits && (
        <span className="text-xs text-amber-600 dark:text-amber-400">
          This internal auditor is assigned to ongoing audits and cannot be marked inactive.
        </span>
      )}
    </div>
  );
};

export const InternalAuditorEdit = () => (
  <Edit>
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
            <StatusField />
            <BooleanInput
              source="isOyo"
              label="Oyo Auditor Pool"
              helperText="Enable if this auditor is assigned to Oyo audits (leave disabled for Retail)"
            />
          </div>
        </div>
      </div>
    </SimpleForm>
  </Edit>
);
