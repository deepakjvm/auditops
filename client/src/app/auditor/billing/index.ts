import { ResourceProps } from "ra-core";
import { ReceiptText } from "lucide-react";

import { AuditorBillingList } from "./AuditorBillingList";
import { BillingRequestPage } from "./BillingRequestPage";

export const auditorBilling: ResourceProps = {
  name: "auditor/billing",
  list: AuditorBillingList,
  show: BillingRequestPage,
  recordRepresentation: "id",
  icon: ReceiptText,
  options: { label: "Billing" },
};

export { AuditorBillingList } from "./AuditorBillingList";
export { AuditorBillingShow } from "./AuditorBillingShow";
export { AuditorBillingOverview } from "./AuditorBillingOverview";
export { AuditorBillingGroupByClient } from "./AuditorBillingGroupByClient";
export { AuditorBillingAggregates } from "./AuditorBillingAggregates";
export { AuditorBillingDisputed } from "./AuditorBillingDisputed";
export { BillingRequestPage } from "./BillingRequestPage";
