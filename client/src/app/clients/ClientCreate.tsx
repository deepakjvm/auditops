import {
  Breadcrumb,
  Create,
  SimpleForm,
  TextInput,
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
          <TextInput
            source="rbmNum"
            label="RBM Phone No."
            validate={[required(), phoneNumber()]}
          />

          <div className="pt-3 border-t mt-3 text-xs text-muted-foreground bg-muted/40 p-3 rounded-md">
            Brands and mandatory commercial documents (commercial document, commercial number, commercial type, and pricing) can be added from the client details page immediately after creation.
          </div>
        </SimpleForm>
      </Create>
    </div>
  );
};
