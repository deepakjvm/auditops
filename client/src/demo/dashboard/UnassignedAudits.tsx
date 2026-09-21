import { UserPlus } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface UnassignedAuditsProps {
  unassignedCnt: number;
  dateRange?: DateRange;
}

const UnassignedAudits = ({ unassignedCnt, dateRange }: UnassignedAuditsProps) => {
  let to = "/audits/scheduled";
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
    to = `/audits/scheduled?tab=overview&filter=${filterParam}`;
  }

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

