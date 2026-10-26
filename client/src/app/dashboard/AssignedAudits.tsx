import { CalendarClock } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface AssignedAuditsProps {
  assignedCnt: number;
  dateRange?: DateRange;
  pmId?: number;
}

const AssignedAudits = ({ assignedCnt, dateRange, pmId }: AssignedAuditsProps) => {
  let to = "/audits?status=assigned";
  const filterObj: Record<string, any> = {};
  if (dateRange?.from) {
    const fromStr = format(dateRange.from, "yyyy-MM-dd");
    const toStr = format(dateRange.to ?? dateRange.from, "yyyy-MM-dd");
    filterObj.scheduledDateRange = {
      from: fromStr,
      to: toStr,
    };
  }
  if (pmId) {
    filterObj.pmId = pmId;
  }
  if (Object.keys(filterObj).length > 0) {
    to = `/audits?status=assigned&filter=${encodeURIComponent(JSON.stringify(filterObj))}`;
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
