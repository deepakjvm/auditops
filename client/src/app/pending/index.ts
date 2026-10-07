import { ResourceProps } from "ra-core";

import { Clock3 } from "lucide-react";

import { PendingList } from "./PendingList";
import { PendingShow } from "./PendingShow";

export const pending: ResourceProps = {
  name: "audits/pending",
  list: PendingList,
  show: PendingShow,
  recordRepresentation: "name",
  icon: Clock3,
  options: { label : "Pending audits" }
};
