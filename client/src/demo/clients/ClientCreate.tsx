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

export const ClientCreate = () => {
  return (
    <div className="space-y-4 max-w-2xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/clients">Clients</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Create Client</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Create disableBreadcrumb redirect="show">
        <SimpleForm className="max-w-xl">
          <TextInput source="name" label="Client Name" validate={required()} />
          <TextInput
            source="regionalBizMgr"
            label="Regional Business Manager"
            validate={required()}
          />
          <TextInput source="rbmNum" label="RBM Phone No." validate={[phoneNumber()]} />

          <div className="pt-2 border-t mt-2">
            <ArrayInput source="brands" label="Initial Brands (optional)">
              <SimpleFormIterator inline getItemLabel={(index) => `Brand #${index + 1}`}>
                <TextInput source="name" label="Brand Name" />
              </SimpleFormIterator>
            </ArrayInput>
          </div>
        </SimpleForm>
      </Create>
    </div>
  );
};
