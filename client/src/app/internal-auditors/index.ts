import { ResourceProps } from "ra-core";
import { InternalAuditorList } from "./InternalAuditorList";
import { InternalAuditorEdit } from "./InternalAuditorEdit";
import { InternalAuditorCreate } from "./InternalAuditorCreate";
import { Users } from "lucide-react";

export const internalAuditors: ResourceProps = {
  name: "internal-auditors",
  list: InternalAuditorList,
  edit: InternalAuditorEdit,
  create: InternalAuditorCreate,
  recordRepresentation: "name",
  icon: Users,
  options: { label: "Internal Auditors" },
};
