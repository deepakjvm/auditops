import { ResourceProps } from "ra-core";
import { ScheduledAuditList } from "./ScheduledAuditList";
import { CalendarCheck } from "lucide-react";

export const scheduledAudits: ResourceProps = {
  name: "audits/scheduled",
  list: ScheduledAuditList,
  recordRepresentation: (record) => record.name,
  icon: CalendarCheck,
  options: { label : "Scheduled audits" }
};
