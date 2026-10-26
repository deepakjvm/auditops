import { ResourceProps } from "ra-core";
import { ClipboardCheck } from "lucide-react";

import { AuditsList2 } from "./AuditsList2";

export const audits: ResourceProps = {
  name: "audits",
  list: AuditsList2,
  icon: ClipboardCheck,
  options: { label: "Audits" },
};

export const audits2 = audits;
