import {
  Create,
  SimpleForm,
  TextInput,
  BooleanInput,
  SelectInput,
} from "@/components/admin";
import { required } from "ra-core";

const zoneChoices = [
  { id: "North", name: "North" },
  { id: "South", name: "South" },
  { id: "East", name: "East" },
  { id: "West", name: "West" },
  { id: "Central", name: "Central" },
  { id: "North East", name: "North East" },
];

export const CityCreate = () => (
  <Create>
    <SimpleForm className="max-w-xl">
      <TextInput source="name" label="City Name" validate={required()} />
      <TextInput source="state" label="State" validate={required()} />
      <SelectInput source="zone" label="Zone" choices={zoneChoices} />
      <BooleanInput source="isMetro" label="Is Metro City" defaultValue={false} />
    </SimpleForm>
  </Create>
);
