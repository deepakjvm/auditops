import { ResourceProps } from "ra-core";
import { VariablesList } from "./VariablesList";
import { Users } from "lucide-react";

export const variables: ResourceProps = {
  name: "variables",
  list: VariablesList,
  recordRepresentation: "name",
  icon: Users,
  options: { label: "Variables" },
};
