import { Breadcrumb } from "@/components/admin";
import { Link } from "react-router";

import { AuditorCompletedBillingOverview } from "./AuditorCompletedBillingOverview";

export const AuditorCompletedBillingList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Completed billing</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorCompletedBillingOverview />
    </div>
  );
};
