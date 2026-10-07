import { ResourceProps } from "ra-core";
import { ScheduledList } from "./ScheduledList";
import { CalendarCheck } from "lucide-react";
import { ScheduledShow } from "./ScheduledShow";
import { ScheduledEdit } from "./ScheduledEdit";

export const scheduled: ResourceProps = {
  name: "audits/scheduled",
  list: ScheduledList,
  show: ScheduledShow,
  edit: ScheduledEdit,
  recordRepresentation: (record) => record.name,
  icon: CalendarCheck,
  options: { label : "Scheduled audits" }
};

export * from "./scheduledUtils";
