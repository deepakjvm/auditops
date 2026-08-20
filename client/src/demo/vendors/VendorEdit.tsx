import { Edit, SimpleForm, TextInput } from "@/components/admin";
import { required } from "ra-core";

export const VendorEdit = () => (
  <Edit>
    <SimpleForm>
      <TextInput source="name" validate={required()} />
    </SimpleForm>
  </Edit>
);
