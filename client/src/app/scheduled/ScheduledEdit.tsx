import {
  DateInput,
  Edit,
  SimpleForm,
} from "@/components/admin";

import { required } from "ra-core";
import { futureDate } from "@/lib/validators";

export const ScheduledEdit = () => (
  <Edit>
    <SimpleForm>
      <DateInput source="scheduledDate" label="Audit date" validate={[required(), futureDate("Audit date must be in the future")]}/>
    </SimpleForm>
  </Edit>
);
