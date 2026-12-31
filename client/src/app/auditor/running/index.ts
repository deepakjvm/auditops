import { ResourceProps } from "ra-core";
import { Clock } from "lucide-react";

import { AuditorRunningList } from "./AuditorRunningList";

export const auditorRunning: ResourceProps = {
  name: "auditor/running",
  list: AuditorRunningList,
  icon: Clock,
  options: { label: "Running audits" },
};

export { AuditorRunningList };
export * from "./runningUtils";
