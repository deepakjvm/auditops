import { Breadcrumb } from "@/components/admin";
import { AuditorCompletedOverview } from "./AuditorCompletedOverview";
import { Link } from "react-router";

export const AuditorCompletedList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Completed audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorCompletedOverview />
    </div>
  );
};
