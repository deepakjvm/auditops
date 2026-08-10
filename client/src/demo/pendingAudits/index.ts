import { ResourceProps } from "ra-core";
import { PendingAuditList } from "./PendingAuditList";
import { ClipboardCheck } from "lucide-react";

export const pendingAudits: ResourceProps = {
  name: "pendingAuditsClients",
  list: PendingAuditList,
  recordRepresentation: (record) => `${record.firstName} ${record.lastName}`,
  icon: ClipboardCheck,
  options: { label : "Pending audits" }
};
