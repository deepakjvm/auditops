import { ResourceProps } from "ra-core";
import { Receipt } from "lucide-react";

import { AuditorBillingList } from "./AuditorBillingList";
import { PmBillingReviewPage } from "./PmBillingReviewPage";

export const pmBilling: ResourceProps = {
  name: "audits/billing",
  list: AuditorBillingList,
  show: PmBillingReviewPage,
  recordRepresentation: "id",
  icon: Receipt,
  options: { label: "Auditor billing" },
};

export const pmAuditorBilling = pmBilling;

export { AuditorBillingList } from "./AuditorBillingList";
export { AuditorBillingShow } from "./AuditorBillingShow";
export { AuditorBillingOverview } from "./AuditorBillingOverview";
export { AuditorBillingGroupByClient } from "./AuditorBillingGroupByClient";
export { AuditorBillingAggregates } from "./AuditorBillingAggregates";
export { AuditorBillingDisputed } from "./AuditorBillingDisputed";
export { AuditorBillingNotReceived } from "./AuditorBillingNotReceived";
export { PmBillingReviewPage } from "./PmBillingReviewPage";
