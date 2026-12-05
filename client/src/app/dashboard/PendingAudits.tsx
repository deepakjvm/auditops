import { Clock } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface PendingAuditsProps {
  pendingCnt: number;
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

export const PendingAudits = ({ pendingCnt, dateRange, pmId, isOyo }: PendingAuditsProps) => {
  const filterObj: Record<string, unknown> = {};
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
  if (isOyo !== undefined) {
    filterObj.isOyo = isOyo;
  }
  const params = new URLSearchParams({ status: "pending" });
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
      icon={Clock}
      title="Pending"
      subtitle={pendingCnt ?? 0}
      iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
      iconColorClass="text-indigo-600 dark:text-indigo-400"
      borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
    />
  );
};

export default PendingAudits;
