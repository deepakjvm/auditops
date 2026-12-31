import { Breadcrumb } from "@/components/admin";
import { Link } from "react-router";

import { AuditorBillingOverview } from "./AuditorBillingOverview";

export const AuditorBillingList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Billing</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorBillingOverview />
    </div>
  );
};
