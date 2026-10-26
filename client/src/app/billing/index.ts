import { ResourceProps } from "ra-core";
import { Receipt } from "lucide-react";

import { BillingList } from "./BillingList";
import { PmBillingReviewPage } from "../pm-billing/PmBillingReviewPage";

export const billing: ResourceProps = {
  name: "billing",
  list: BillingList,
  show: PmBillingReviewPage,
  recordRepresentation: "id",
  icon: Receipt,
  options: { label: "Billing" },
};

export { BillingList } from "./BillingList";
export { BillingShow } from "./BillingShow";
export { PmBillingReviewPage } from "../pm-billing/PmBillingReviewPage";

