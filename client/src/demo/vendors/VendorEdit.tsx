import {
  Breadcrumb,
  Edit,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { required } from "ra-core";
import { phoneNumber } from "@/lib/validators";
import { VariableManager } from "./VariableManager";

export const VendorEdit = () => {
  const { id } = useParams();

  return (
    <div className="space-y-6 max-w-4xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/vendors">Vendors</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Edit Vendor</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Edit id={id} disableBreadcrumb>
        <SimpleForm className="max-w-xl">
          <TextInput source="name" label="Vendor Name" validate={required()} />
          <TextInput source="phoneNum" label="Phone Number" validate={[phoneNumber()]} />
        </SimpleForm>
      </Edit>

      {id && <VariableManager vendorId={id} />}
    </div>
  );
};
