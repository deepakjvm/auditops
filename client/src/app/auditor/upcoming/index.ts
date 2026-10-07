import { ResourceProps } from "ra-core";
import { CalendarClock } from "lucide-react";

import { AuditorUpcomingList } from "./AuditorUpcomingList";
import { AuditorUpcomingShow } from "./AuditorUpcomingShow";

export const auditorUpcoming: ResourceProps = {
  name: "auditor/upcoming",
  list: AuditorUpcomingList,
  show: AuditorUpcomingShow,
  recordRepresentation: "id",
  icon: CalendarClock,
  options: { label: "Upcoming audits" },
};

export { AuditorUpcomingList, AuditorUpcomingShow };
