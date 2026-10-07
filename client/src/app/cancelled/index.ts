import { ResourceProps } from "ra-core";
import { Ban } from "lucide-react";

import { CancelledList } from "./CancelledList";
import { CancelledShow } from "./CancelledShow";

export const cancelledAudits: ResourceProps = {
  name: "audits/cancelled",
  list: CancelledList,
  show: CancelledShow,
  recordRepresentation: "name",
  icon: Ban,
  options: { label: "Cancelled audits" },
};

export { CancelledList, CancelledShow };
