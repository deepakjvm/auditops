import { ResourceProps } from "ra-core";
import { Clock } from "lucide-react";

import { AuditorDueList } from "./AuditorDueList";
import { AuditorDueShow } from "./AuditorDueShow";

export const auditorDue: ResourceProps = {
  name: "auditor/due",
  list: AuditorDueList,
  show: AuditorDueShow,
  recordRepresentation: "id",
  icon: Clock,
  options: { label: "Running audits" },
};

export { AuditorDueList, AuditorDueShow };
export * from "./dueUtils";
