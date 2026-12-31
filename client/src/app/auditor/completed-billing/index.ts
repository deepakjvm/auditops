import { ResourceProps } from "ra-core";
import { FileCheck } from "lucide-react";

import { AuditorCompletedBillingList } from "./AuditorCompletedBillingList";
import { BillingRequestPage } from "../billing/BillingRequestPage";

export const auditorCompletedBilling: ResourceProps = {
  name: "auditor/completed-billing",
  list: AuditorCompletedBillingList,
  show: BillingRequestPage,
  recordRepresentation: "id",
  icon: FileCheck,
  options: { label: "Completed billing" },
};

export { AuditorCompletedBillingList } from "./AuditorCompletedBillingList";
export { AuditorCompletedBillingOverview } from "./AuditorCompletedBillingOverview";
