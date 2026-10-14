import {
  Breadcrumb,
  Create,
  SimpleForm,
  TextInput,
  ArrayInput,
  SimpleFormIterator,
  FileInput,
  FileField,
} from "@/components/admin";
import { Link } from "react-router";
import { required } from "ra-core";
import { phoneNumber } from "@/lib/validators";

export const VendorCreate = () => {
  return (
    <div className="space-y-4 max-w-2xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/vendors">Vendors</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Create Vendor</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Create disableBreadcrumb redirect="show">
        <SimpleForm className="max-w-xl">
          <TextInput source="name" label="Vendor Name" validate={required()} />

          <div className="space-y-4 pt-2 border-t mt-2">
            <div>
              <h3 className="text-sm font-semibold">Vendor Documents</h3>
              <p className="text-xs text-muted-foreground">
                Upload agreement and commercial documents for this vendor.
              </p>
            </div>
            <FileInput
              source="agreement"
              label="Agreement Document"
              accept={{ "application/pdf": [".pdf"], "image/*": [".jpg", ".jpeg", ".png"] }}
            >
              <FileField source="src" title="title" />
            </FileInput>

            <FileInput
              source="commercial"
              label="Commercial Document"
              accept={{ "application/pdf": [".pdf"], "image/*": [".jpg", ".jpeg", ".png"] }}
            >
              <FileField source="src" title="title" />
            </FileInput>
          </div>

          <div className="pt-2 border-t mt-2">
            <ArrayInput
              source="variables"
              label="Initial Variable Auditors (optional)"
            >
              <SimpleFormIterator
                inline
                getItemLabel={(index) => `Auditor #${index + 1}`}
              >
                <TextInput source="name" label="Auditor Name" />
                <TextInput source="phoneNum" label="Phone Number" validate={[phoneNumber()]} />
              </SimpleFormIterator>
            </ArrayInput>
          </div>
        </SimpleForm>
      </Create>
    </div>
  );
};
