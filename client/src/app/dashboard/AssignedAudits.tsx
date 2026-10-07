import { CalendarClock } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface AssignedAuditsProps {
  assignedCnt: number;
  dateRange?: DateRange;
}

const AssignedAudits = ({ assignedCnt, dateRange }: AssignedAuditsProps) => {
  let to = "/audits/assigned";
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
    to = `/audits/assigned?tab=overview&filter=${filterParam}`;
  }

  return (
    <CardWithIcon
      to={to}
      icon={CalendarClock}
      title="Assigned"
      subtitle={assignedCnt ?? 0}
      iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
      iconColorClass="text-indigo-600 dark:text-indigo-400"
      borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
    />
  );
};

export default AssignedAudits;
