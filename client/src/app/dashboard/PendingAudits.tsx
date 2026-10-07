import { Clock } from "lucide-react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";

import { CardWithIcon } from "./CardWithIcon";

interface PendingAuditsProps {
  pendingCnt: number;
  dateRange?: DateRange;
}

const PendingAudits = ({ pendingCnt, dateRange }: PendingAuditsProps) => {
  let to = "/audits/pending";
  if (dateRange?.from) {
    const fromStr = format(dateRange.from, "yyyy-MM-dd");
    const toStr = format(dateRange.to ?? dateRange.from, "yyyy-MM-dd");
    const filterParam = encodeURIComponent(
      JSON.stringify({
        createdDateRange: {
          from: fromStr,
          to: toStr,
        },
      })
    );
    to = `/audits/pending?tab=overview&filter=${filterParam}`;
  }

  return (
    <CardWithIcon
      to={to}
      icon={Clock}
      title="Pending"
      subtitle={pendingCnt ?? 0}
      iconBgClass="bg-amber-100 dark:bg-amber-950/60"
      iconColorClass="text-amber-600 dark:text-amber-400"
      borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
    />
  );
};

export default PendingAudits;
