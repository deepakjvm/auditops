import { CalendarDays } from "lucide-react";
import { addDays, format } from "date-fns";
import { CardWithIcon } from "./CardWithIcon";

const TomorrowsAudits = ({ tomorrowCnt }: { tomorrowCnt: number }) => {
  const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");
  const filterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: tomorrowStr,
        to: tomorrowStr,
      },
    }),
  );

  return (
    <CardWithIcon
      to={`/audits/assigned?tab=overview&filter=${filterParam}`}
      icon={CalendarDays}
      title="Tomorrow"
      subtitle={tomorrowCnt ?? 0}
      iconBgClass="bg-blue-100 dark:bg-blue-950/60"
      iconColorClass="text-blue-600 dark:text-blue-400"
      borderAccentClass="hover:border-blue-400 dark:hover:border-blue-600 border-t-2 border-t-blue-500"
    />
  );
};

export default TomorrowsAudits;
