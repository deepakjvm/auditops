import { ResourceProps } from "ra-core";

import { Clock3 } from "lucide-react";

import { PendingList } from "./PendingList";
import { PendingShow } from "./PendingShow";

export const unscheduled: ResourceProps = {
  name: "audits/unscheduled",
  list: PendingList,
  show: PendingShow,
  recordRepresentation: "name",
  icon: Clock3,
  options: { label : "Unscheduled audits" }
};

export const pending = unscheduled;
