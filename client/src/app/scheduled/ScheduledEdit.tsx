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
      <DateInput source="scheduledDate" validate={[required(), futureDate("Scheduled date must be in the future")]}/>
    </SimpleForm>
  </Edit>
);
