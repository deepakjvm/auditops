import { ClipboardPenLine } from "lucide-react";
import { addDays, format } from "date-fns";
import { CardWithIcon } from "./CardWithIcon";

const AuditsNext7Days = ({
  next7DaysCnt,
  pmId,
}: {
  next7DaysCnt: number;
  pmId?: number;
}) => {
  const today = new Date();
  const next7Days = addDays(today, 7);
  const filterObj: Record<string, any> = {
    scheduledDateRange: {
      from: format(today, "yyyy-MM-dd"),
      to: format(next7Days, "yyyy-MM-dd"),
    },
  };
  if (pmId) {
    filterObj.pmId = pmId;
  }
  const filterParam = encodeURIComponent(JSON.stringify(filterObj));

  return (
    <CardWithIcon
      to={`/audits/assigned?tab=overview&filter=${filterParam}`}
      icon={ClipboardPenLine}
      title="Next 7 days"
      subtitle={next7DaysCnt ?? 0}
      iconBgClass="bg-teal-100 dark:bg-teal-950/60"
      iconColorClass="text-teal-600 dark:text-teal-400"
      borderAccentClass="hover:border-teal-400 dark:hover:border-teal-600 border-t-2 border-t-teal-500"
    />
  );
};

export default AuditsNext7Days;
