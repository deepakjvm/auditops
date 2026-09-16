import { CalendarClock } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const AssignedAudits = ({ assignedCnt }: { assignedCnt: number }) => {
  return (
    <CardWithIcon
      to="/audits/assigned"
      icon={CalendarClock}
      title="Scheduled"
      subtitle={assignedCnt}
      iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
      iconColorClass="text-indigo-600 dark:text-indigo-400"
      borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
    />
  );
};

export default AssignedAudits;
