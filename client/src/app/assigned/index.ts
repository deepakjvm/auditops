import { ResourceProps } from "ra-core"
import { UserCheck } from "lucide-react"

import { AssignedList } from "./AssignedList"
import { AssignedShow } from "./AssignedShow"

export const assigned: ResourceProps = {
  name: "audits/assigned",
  list: AssignedList,
  show: AssignedShow,
  recordRepresentation: "name",
  icon: UserCheck,
  options: { label: "Assigned audits" }
};

export * from "./AssignedDue";
export * from "./AssignedList";
export * from "./AssignedShow";
export * from "./Overview";
