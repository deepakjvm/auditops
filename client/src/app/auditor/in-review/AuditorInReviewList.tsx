import { Breadcrumb } from "@/components/admin";
import { AuditorInReviewOverview } from "./AuditorInReviewOverview";
import { Link } from "react-router";

export const AuditorInReviewList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>In-review audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorInReviewOverview />
    </div>
  );
};
