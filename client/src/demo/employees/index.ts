import { ResourceProps } from "ra-core";
import { EmployeeList } from "./EmployeeList";
import { EmployeeEdit } from "./EmployeeEdit";
import { EmployeeCreate } from "./EmployeeCreate";
import { Users } from "lucide-react";

export const employees: ResourceProps = {
  name: "employees",
  list: EmployeeList,
  edit: EmployeeEdit,
  create: EmployeeCreate,
  recordRepresentation: "name",
  icon: Users,
  options: { label: "Internal employees"}
};
