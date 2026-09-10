import { CalendarClock } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const AssignedAudits = ({ assignedCnt }) => {
  return (
    <CardWithIcon
      to="/audits/assigned"
      icon={CalendarClock}
      title="Scheduled"
      subtitle={assignedCnt}
    />
  );
};

export default AssignedAudits;
