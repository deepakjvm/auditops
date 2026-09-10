import {
  Create,
  FileField,
  FileInput,
  NumberInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";

export const ProformaCreate = () => (
  <Create>
    <SimpleForm>
      <TextInput source="number" />
      <NumberInput source="amount" />
      <FileInput
        source="audits"
        accept={{
          "application/vnd.ms-excel": [],
          "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":
            [],
        }}
      >
        <FileField source="audits" title="Audits" />
      </FileInput>
    </SimpleForm>
  </Create>
);
