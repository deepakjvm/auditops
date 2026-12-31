import { Breadcrumb } from "@/components/admin";
import { AuditorRunningOverview } from "./AuditorRunningOverview";
import { Link } from "react-router";

export const AuditorRunningList = () => {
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
      <AuditorRunningOverview />
    </div>
  );
};
