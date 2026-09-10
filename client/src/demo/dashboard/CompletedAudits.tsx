import { CalendarDays } from "lucide-react";
import { CardWithIcon } from "./CardWithIcon";
import { useQuery } from "@tanstack/react-query";

const CompletedAudits = ({ completedCnt }) => {
  return (
    <CardWithIcon
      to="/audits/completed"
      icon={CalendarDays}
      title="Completed"
      subtitle={completedCnt}
    />
  );
};

export default CompletedAudits;
