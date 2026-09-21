import {
  DateInput,
  Edit,
  SimpleForm,
} from "@/components/admin";

import { required } from "ra-core";

export const ScheduledEdit = () => (
  <Edit>
    <SimpleForm>
      <DateInput source="scheduledDate" validate={required()}/>
    </SimpleForm>
  </Edit>
);
