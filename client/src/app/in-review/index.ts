import { ResourceProps } from "ra-core";
import { ClipboardCheck } from "lucide-react";

import { InReviewList } from "./InReviewList";
import { InReviewShow } from "./InReviewShow";

export const inReview: ResourceProps = {
  name: "audits/in-review",
  list: InReviewList,
  show: InReviewShow,
  recordRepresentation: "name",
  icon: ClipboardCheck,
  options: { label: "In-Review audits" },
};

export { InReviewList, InReviewShow };
