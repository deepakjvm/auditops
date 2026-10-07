import { ResourceProps } from "ra-core";
import { CheckCheck } from "lucide-react";

import { CompletedBillingList } from "./CompletedBillingList";

export const completedBilling: ResourceProps = {
  name: "audits/completed-billing",
  list: CompletedBillingList,
  recordRepresentation: "id",
  icon: CheckCheck,
  options: { label: "Completed billing" },
};

export { CompletedBillingList } from "./CompletedBillingList";
export { CompletedBillingShow } from "./CompletedBillingShow";
export { CompletedBillingOverview } from "./CompletedBillingOverview";
export { CompletedBillingGroupByClient } from "./CompletedBillingGroupByClient";
export { CompletedBillingAggregates } from "./CompletedBillingAggregates";
