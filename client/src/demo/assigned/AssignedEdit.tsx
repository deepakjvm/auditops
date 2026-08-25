import { Edit, RecordField, SimpleForm } from "@/components/admin";

const AssignedEdit = ({ id }: any) => (
  <Edit resource="audits" id={id}>
    <SimpleForm>
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm mb-3">
        <RecordField source="store.name" label="Store" />
        <RecordField source="client.name" label="Client" />
        <RecordField source="city.name" label="City" />
        <RecordField source="ongoing.scheduledDate" label="Scheduled date" />
      </div>

    </SimpleForm>
  </Edit>
);

export default AssignedEdit;
