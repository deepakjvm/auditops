import { CalendarDays } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface CompletedAuditsProps {
  completedCnt: number;
  dateRange?: DateRange;
}

const CompletedAudits = ({ completedCnt, dateRange }: CompletedAuditsProps) => {
  let to = "/audits/completed";
  if (dateRange?.from) {
    const fromStr = format(dateRange.from, "yyyy-MM-dd");
    const toStr = format(dateRange.to ?? dateRange.from, "yyyy-MM-dd");
    const filterParam = encodeURIComponent(
      JSON.stringify({
        scheduledDateRange: {
          from: fromStr,
          to: toStr,
        },
      })
    );
    to = `/audits/completed?tab=overview&filter=${filterParam}`;
  }

  return (
    <CardWithIcon
      to={to}
      icon={CalendarDays}
      title="Completed"
      subtitle={completedCnt ?? 0}
      iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
      iconColorClass="text-emerald-600 dark:text-emerald-400"
      borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
    />
  );
};

export default CompletedAudits;

