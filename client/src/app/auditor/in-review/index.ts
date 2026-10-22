import { ResourceProps } from "ra-core";
import { ClipboardCheck } from "lucide-react";

import { AuditorInReviewList } from "./AuditorInReviewList";
import { AuditorInReviewShow } from "./AuditorInReviewShow";

export const auditorInReview: ResourceProps = {
  name: "auditor/in-review",
  list: AuditorInReviewList,
  show: AuditorInReviewShow,
  recordRepresentation: "id",
  icon: ClipboardCheck,
  options: { label: "In-Review audits" },
};

export { AuditorInReviewList, AuditorInReviewShow };
