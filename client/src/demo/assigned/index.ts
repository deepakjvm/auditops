import { UserCheck } from "lucide-react"
import { ResourceProps } from "ra-core"

import AssignedList from "./AssignedList"

export const assigned: ResourceProps = {
  name: "audits/assigned",
  list: AssignedList,
  recordRepresentation: (record) => record.name,
  icon: UserCheck,
  options: { label: "Assigned audits" }
}
