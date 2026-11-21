import {
  Breadcrumb,
  Edit,
  SelectInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { required, useRecordContext } from "ra-core";
import { phoneNumber } from "@/lib/validators";
import { BrandManager } from "./BrandManager";
import type { Client } from "@/app/types";

const ClientStatusField = () => {
  const record = useRecordContext<Client>();
  const choices = [
    { id: true, name: "Active" },
    {
      id: false,
      name: record?.hasOngoingAudits
        ? "Inactive (Cannot deactivate: uncompleted audits exist)"
        : "Inactive",
      disabled: !!record?.hasOngoingAudits,
    },
  ];

  return (
    <div className="flex flex-col gap-1.5 w-full">
      <SelectInput
        source="active"
        label="Status"
        choices={choices}
      />
      {record?.hasOngoingAudits && (
        <span className="text-xs text-amber-600 dark:text-amber-400">
          This client has audits that are not completed and cannot be marked inactive.
        </span>
      )}
    </div>
  );
};

export const ClientEdit = () => {
  const { id } = useParams();

  return (
    <div className="space-y-6 max-w-4xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/clients">Clients</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Edit Client</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Edit id={id} disableBreadcrumb>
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
          <ClientStatusField />
        </SimpleForm>
      </Edit>

      {id && <BrandManager clientId={id} />}
    </div>
  );
};
