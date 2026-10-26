import { Clock } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface PendingAuditsProps {
  pendingCnt: number;
  dateRange?: DateRange;
  pmId?: number;
}

const PendingAudits = ({ pendingCnt, dateRange, pmId }: PendingAuditsProps) => {
  let to = "/audits?status=pending";
  const filterObj: Record<string, unknown> = {};
  if (dateRange?.from) {
    const fromStr = format(dateRange.from, "yyyy-MM-dd");
    const toStr = format(dateRange.to ?? dateRange.from, "yyyy-MM-dd");
    filterObj.createdDateRange = {
      from: fromStr,
      to: toStr,
    };
  }
  if (pmId) {
    filterObj.pmId = pmId;
  }
  if (Object.keys(filterObj).length > 0) {
    to = `/audits?status=pending&filter=${encodeURIComponent(JSON.stringify(filterObj))}`;
  }

  return (
    <CardWithIcon
      to={to}
      icon={Clock}
      title="Unscheduled"
      subtitle={pendingCnt ?? 0}
      iconBgClass="bg-amber-100 dark:bg-amber-950/60"
      iconColorClass="text-amber-600 dark:text-amber-400"
      borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
    />
  );
};

export default PendingAudits;
