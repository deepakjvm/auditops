import {
  DateInput,
  Edit,
  SimpleForm,
} from "@/components/admin";

import { required } from "ra-core";

export const ScheduledEdit = () => (
  <Edit>
    <SimpleForm>
      <DateInput source="shceduledDate" validate={required()}/>
    </SimpleForm>
  </Edit>
);
