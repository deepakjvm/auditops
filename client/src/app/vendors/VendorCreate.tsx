import {
  Breadcrumb,
  Create,
  SimpleForm,
  TextInput,
  ArrayInput,
  SimpleFormIterator,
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
          <TextInput source="phoneNum" label="Phone Number" validate={[phoneNumber()]} />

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
