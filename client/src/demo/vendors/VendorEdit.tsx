import {
  Breadcrumb,
  Edit,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { required } from "ra-core";
import { VariableManager } from "./VariableManager";

export const VendorEdit = () => {
  const { id } = useParams();

  return (
    <div className="space-y-6 max-w-4xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/vendors">Vendors</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>Edit Vendor</Breadcrumb.Item>
      </Breadcrumb>

      <Edit id={id} disableBreadcrumb>
        <SimpleForm className="max-w-xl">
          <TextInput source="name" label="Vendor Name" validate={required()} />
          <TextInput source="phoneNum" label="Phone Number" />
        </SimpleForm>
      </Edit>

      {id && <VariableManager vendorId={id} />}
    </div>
  );
};
