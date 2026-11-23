import { Breadcrumb } from "@/components/admin";
import { AuditorUpcomingOverview } from "./AuditorUpcomingOverview";
import { Link } from "react-router";

export const AuditorUpcomingList = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Upcoming audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>
      <AuditorUpcomingOverview />
    </div>
  );
};
