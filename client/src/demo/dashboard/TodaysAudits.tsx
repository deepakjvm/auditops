import { CalendarCheck } from "lucide-react";
import { format } from "date-fns";
import { CardWithIcon } from "./CardWithIcon";

const TodaysAudits = ({ todayCnt }: { todayCnt: number }) => {
  const todayStr = format(new Date(), "yyyy-MM-dd");
  const filterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: todayStr,
        to: todayStr,
      },
    })
  );

  return (
    <CardWithIcon
      to={`/audits/assigned?tab=overview&filter=${filterParam}`}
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
