import { RecordField, SimpleForm } from "@/components/admin";
import { EditBase } from "ra-core";

const AssignedEdit = ({ id }: any) => (
  <EditBase resource="audits" id={id}>
    <SimpleForm>
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm mb-3">
        <RecordField source="store.name" label="Store" />
        <RecordField source="store.client.name" label="Client" />
        <RecordField source="store.city.name" label="City" />
        <RecordField source="ongoing.scheduledDate" label="Scheduled date" />
      </div>

    </SimpleForm>
  </EditBase>
);

export default AssignedEdit;
