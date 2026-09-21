import { ResourceProps } from "ra-core";
import { CircleCheck } from "lucide-react";

import { AuditorCompletedList } from "./AuditorCompletedList";
import { AuditorCompletedShow } from "./AuditorCompletedShow";

export const auditorCompleted: ResourceProps = {
  name: "auditor/completed",
  list: AuditorCompletedList,
  show: AuditorCompletedShow,
  recordRepresentation: "id",
  icon: CircleCheck,
  options: { label: "Completed audits" },
};

export { AuditorCompletedList, AuditorCompletedShow };
