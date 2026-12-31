import { Breadcrumb } from "@/components/admin";
import { Link } from "react-router";

import { AuditorInReviewBillingOverview } from "./AuditorInReviewBillingOverview";

export const AuditorInReviewBillingList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>In-review billing</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorInReviewBillingOverview />
    </div>
  );
};
