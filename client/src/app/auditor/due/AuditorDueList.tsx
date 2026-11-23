import { Breadcrumb } from "@/components/admin";
import { AuditorDueOverview } from "./AuditorDueOverview";
import { Link } from "react-router";

export const AuditorDueList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Running audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorDueOverview />
    </div>
  );
};
