import { createElement } from "react";
import { Building2 } from "lucide-react";
import { ResourceProps } from "ra-core";
import { AuditsList2 } from "../audits2/AuditsList2";
import { OyoAuditsPage } from "./OyoAuditsPage";

const OyoAuditsList = () => createElement(AuditsList2, { forceIsOyo: true });

export const oyoAudits: ResourceProps = {
  name: "oyo-audits",
  list: OyoAuditsList,
  icon: Building2,
  options: { label: "Oyo Audits" },
};

export { OyoAuditsPage };
