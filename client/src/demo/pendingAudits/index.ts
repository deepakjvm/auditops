import { ResourceProps } from "ra-core";
import { PendingAuditList } from "./PendingAuditList";
import { ClipboardCheck } from "lucide-react";
import { PendingAuditShow } from "./PendingAuditShow";

export const pendingAudits: ResourceProps = {
  name: "audits/pendingGroupByClient",
  list: PendingAuditList,
  show: PendingAuditShow,
  recordRepresentation: (record) => record.client.name,
  icon: ClipboardCheck,
  options: { label : "Pending audits" }
};
