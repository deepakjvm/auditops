import { ResourceProps } from "ra-core";
import { ScheduledList } from "./ScheduledList";
import { CalendarCheck } from "lucide-react";
import { ScheduledShow } from "./ScheduledShow";
import { ScheduledEdit } from "./ScheduledEdit";

export const unassigned: ResourceProps = {
  name: "audits/unassigned",
  list: ScheduledList,
  show: ScheduledShow,
  edit: ScheduledEdit,
  recordRepresentation: (record) => record.name,
  icon: CalendarCheck,
  options: { label : "Unassigned audits" }
};

export const scheduled = unassigned;

export * from "./scheduledUtils";
