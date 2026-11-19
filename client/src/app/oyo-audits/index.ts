import { Building2 } from "lucide-react";
import { ResourceProps } from "ra-core";
import { OyoAuditsPage } from "./OyoAuditsPage";

export const oyoAudits: ResourceProps = {
  name: "oyo-audits",
  list: OyoAuditsPage,
  icon: Building2,
  options: { label: "Oyo Audits" },
};

export { OyoAuditsPage };
