import { CalendarCheck } from "lucide-react";
import { CardWithIcon } from "./CardWithIcon";

const TodaysAudits = ({ todayCnt }: { todayCnt: number }) => {
  return (
    <CardWithIcon
      to=""
      icon={CalendarCheck}
      title="Today"
      subtitle={todayCnt.toString()}
      iconBgClass="bg-purple-100 dark:bg-purple-950/60"
      iconColorClass="text-purple-600 dark:text-purple-400"
      borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
    />
  );
};

export default TodaysAudits;
