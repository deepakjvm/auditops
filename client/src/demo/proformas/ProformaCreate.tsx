import {
  Breadcrumb,
  Create,
  FileField,
  FileInput,
  ImageField,
  NumberInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link } from "react-router";
import { required } from "ra-core";

export const ProformaCreate = () => (
  <div>
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Dashboard</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to="/proformas">Proforma invoices</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>Create PI</Breadcrumb.Item>
    </Breadcrumb>

    <Create disableBreadcrumb title="Create proforma invoice" redirect="list">
      <SimpleForm>
        <TextInput source="number" label="PI No." validate={required()} />
        <NumberInput source="amount" label="PI Amount" validate={required()} />
        <FileInput
          source="invoiceDocument"
          label="Invoice Document"
          accept={{
            "image/*": [".png", ".jpg", ".jpeg", ".gif", ".webp"],
          }}
        >
          <ImageField
            source="src"
            title="title"
            className="[&_img]:h-24 [&_img]:w-24 [&_img]:rounded-md [&_img]:object-cover"
          />
        </FileInput>
        <FileInput
          source="purchaseOrderDocument"
          label="Purchase Order Document"
        >
          <FileField source="src" title="title" />
        </FileInput>
        <FileInput
          source="auditsFile"
          label="Audits file"
          validate={required()}
          accept={{
            "application/vnd.ms-excel": [".xls"],
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":
              [".xlsx"],
          }}
        >
          <FileField source="src" title="title" />
        </FileInput>
      </SimpleForm>
    </Create>
  </div>
);
