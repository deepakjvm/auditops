import { ResourceProps } from "ra-core";
import { CustomerList } from "./CustomerList";
import { CustomerEdit } from "./CustomerEdit";
import { CustomerCreate } from "./CustomerCreate";
import { Users } from "lucide-react";

export const internalEmployees: ResourceProps = {
  name: "internalEmployees",
  list: CustomerList,
  edit: CustomerEdit,
  create: CustomerCreate,
  recordRepresentation: (record) => `${record.firstName} ${record.lastName}`,
  icon: Users,
  options: { label: "Internal employees"}
};
