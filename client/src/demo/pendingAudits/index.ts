import { ResourceProps } from "ra-core";
import { PendingAuditList } from "./PendingAuditList";
import { Clock3 } from "lucide-react";
import { PendingAuditShow } from "./PendingAuditShow";

export const pendingAudits: ResourceProps = {
  name: "audits/pending",
  list: PendingAuditList,
  show: PendingAuditShow,
  recordRepresentation: (record) => record.name,
  icon: Clock3,
  options: { label : "Pending audits" }
};
