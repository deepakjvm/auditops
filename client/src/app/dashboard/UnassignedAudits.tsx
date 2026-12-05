import { UserPlus } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface UnassignedAuditsProps {
  unassignedCnt: number;
  dateRange?: DateRange;
  pmId?: number;
  isOyo?: boolean;
}

const UnassignedAudits = ({
  unassignedCnt,
  dateRange,
  pmId,
  isOyo,
}: UnassignedAuditsProps) => {
  const filterObj: Record<string, unknown> = {};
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
  const params = new URLSearchParams({ status: "unassigned" });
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
      icon={UserPlus}
      title="Unassigned"
      subtitle={unassignedCnt ?? 0}
      iconBgClass="bg-sky-100 dark:bg-sky-950/60"
      iconColorClass="text-sky-600 dark:text-sky-400"
      borderAccentClass="hover:border-sky-400 dark:hover:border-sky-600 border-t-2 border-t-sky-500"
    />
  );
};

export default UnassignedAudits;

