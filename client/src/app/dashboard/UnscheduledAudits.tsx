import { CalendarOff } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface UnscheduledAuditsProps {
  unscheduledCnt: number;
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

export const UnscheduledAudits = ({
  unscheduledCnt,
  dateRange,
  pmId,
  isOyo,
}: UnscheduledAuditsProps) => {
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
  if (isOyo !== undefined) {
    filterObj.isOyo = isOyo;
  }
  const params = new URLSearchParams({ status: "unscheduled" });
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
      icon={CalendarOff}
      title="Unscheduled"
      subtitle={unscheduledCnt ?? 0}
      iconBgClass="bg-amber-100 dark:bg-amber-950/60"
      iconColorClass="text-amber-600 dark:text-amber-400"
      borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
    />
  );
};

export default UnscheduledAudits;
