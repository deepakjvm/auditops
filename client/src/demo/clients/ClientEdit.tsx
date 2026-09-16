import {
  Breadcrumb,
  Edit,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { required } from "ra-core";
import { BrandManager } from "./BrandManager";

export const ClientEdit = () => {
  const { id } = useParams();

  return (
    <div className="space-y-6 max-w-4xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/clients">Clients</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>Edit Client</Breadcrumb.Item>
      </Breadcrumb>

      <Edit id={id} disableBreadcrumb>
        <SimpleForm className="max-w-xl">
          <TextInput source="name" label="Client Name" validate={required()} />
          <TextInput
            source="regionalBizMgr"
            label="Regional Business Manager"
            validate={required()}
          />
          <TextInput source="rbmNum" label="RBM Phone No." />
        </SimpleForm>
      </Edit>

      {id && <BrandManager clientId={id} />}
    </div>
  );
};
