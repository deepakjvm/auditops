import { CalendarClock } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface RescheduledAuditsCardProps {
  rescheduledCnt: number;
  dateRange?: DateRange;
  pmId?: number;
}

export const RescheduledAuditsCard = ({
  rescheduledCnt,
  dateRange,
  pmId,
}: RescheduledAuditsCardProps) => {
  let to = "/audits/rescheduled?status=pending";
  const filterObj: Record<string, unknown> = { status: "pending" };
  if (dateRange?.from) {
    const fromStr = format(dateRange.from, "yyyy-MM-dd");
    const toStr = format(dateRange.to ?? dateRange.from, "yyyy-MM-dd");
    filterObj.dateRange = {
      from: fromStr,
      to: toStr,
    };
  }
  if (pmId) {
    filterObj.pmId = pmId;
  }
  to = `/audits/rescheduled?status=pending&filter=${encodeURIComponent(JSON.stringify(filterObj))}`;

  return (
    <CardWithIcon
      to={to}
      icon={CalendarClock}
      title="Rescheduled"
      subtitle={rescheduledCnt ?? 0}
      iconBgClass="bg-violet-100 dark:bg-violet-950/60"
      iconColorClass="text-violet-600 dark:text-violet-400"
      borderAccentClass="hover:border-violet-400 dark:hover:border-violet-600 border-t-2 border-t-violet-500"
    />
  );
};

export default RescheduledAuditsCard;
