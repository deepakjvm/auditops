import { CalendarDays } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface CompletedAuditsProps {
  completedCnt: number;
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const CompletedAudits = ({
  completedCnt,
  dateRange,
  pmId,
  isOyo,
}: CompletedAuditsProps) => {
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
  if (isOyo !== undefined) {
    filterObj.isOyo = isOyo;
  }
  const params = new URLSearchParams({ status: "completed" });
  if (isOyo !== undefined) {
    params.set("isOyo", String(isOyo));
  }
  if (Object.keys(filterObj).length > 0) {
    params.set("filter", JSON.stringify(filterObj));
  }
  const to = `/audits?${params.toString()}`;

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

