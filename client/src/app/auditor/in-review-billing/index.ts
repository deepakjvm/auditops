import { ResourceProps } from "ra-core";
import { FileClock } from "lucide-react";

import { AuditorInReviewBillingList } from "./AuditorInReviewBillingList";
import { BillingRequestPage } from "../billing/BillingRequestPage";

export const auditorInReviewBilling: ResourceProps = {
  name: "auditor/in-review-billing",
  list: AuditorInReviewBillingList,
  show: BillingRequestPage,
  recordRepresentation: "id",
  icon: FileClock,
  options: { label: "In-review billing" },
};

export { AuditorInReviewBillingList } from "./AuditorInReviewBillingList";
export { AuditorInReviewBillingOverview } from "./AuditorInReviewBillingOverview";
