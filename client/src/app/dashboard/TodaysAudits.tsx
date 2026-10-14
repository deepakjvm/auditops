import { CalendarCheck } from "lucide-react";
import { format } from "date-fns";
import { CardWithIcon } from "./CardWithIcon";

const TodaysAudits = ({
  todayCnt,
  pmId,
}: {
  todayCnt: number;
  pmId?: number;
}) => {
  const todayStr = format(new Date(), "yyyy-MM-dd");
  const filterObj: Record<string, any> = {
    scheduledDateRange: {
      from: todayStr,
      to: todayStr,
    },
  };
  if (pmId) {
    filterObj.pmId = pmId;
  }
  const filterParam = encodeURIComponent(JSON.stringify(filterObj));

  return (
    <CardWithIcon
      to={`/audits/assigned?tab=due&filter=${filterParam}`}
      icon={CalendarCheck}
      title="Today"
      subtitle={todayCnt ?? 0}
      iconBgClass="bg-purple-100 dark:bg-purple-950/60"
      iconColorClass="text-purple-600 dark:text-purple-400"
      borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
    />
  );
};

export default TodaysAudits;
