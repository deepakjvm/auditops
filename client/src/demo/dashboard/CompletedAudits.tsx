import { CalendarDays } from "lucide-react";
import { CardWithIcon } from "./CardWithIcon";

const CompletedAudits = ({ completedCnt }: { completedCnt: number }) => {
  return (
    <CardWithIcon
      to="/audits/completed"
      icon={CalendarDays}
      title="Completed"
      subtitle={completedCnt}
      iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
      iconColorClass="text-emerald-600 dark:text-emerald-400"
      borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
    />
  );
};

export default CompletedAudits;
