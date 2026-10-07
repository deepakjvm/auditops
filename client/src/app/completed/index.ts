import { ResourceProps } from "ra-core";
import { CircleCheck } from "lucide-react";

import { CompletedList } from "./CompletedList";
import { CompletedShow } from "./CompletedShow";

export const completed: ResourceProps = {
  name: "audits/completed",
  list: CompletedList,
  show: CompletedShow,
  recordRepresentation: "name",
  icon: CircleCheck,
  options: { label: "Completed audits" }
}
