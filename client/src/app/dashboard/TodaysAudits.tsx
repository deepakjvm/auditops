import { CalendarCheck } from "lucide-react";
import { CardWithIcon } from "./CardWithIcon";

const TodaysAudits = ({
  todayCnt,
  pmId,
  isOyo,
}: {
  todayCnt: number;
  pmId?: number;
  isOyo?: boolean;
}) => {
  const filterObj: Record<string, unknown> = {};
  if (pmId) filterObj.pmId = pmId;
  if (isOyo !== undefined) filterObj.isOyo = isOyo;
  const params = new URLSearchParams({ status: "today" });
  if (isOyo !== undefined) params.set("isOyo", String(isOyo));
  if (Object.keys(filterObj).length > 0) params.set("filter", JSON.stringify(filterObj));
  const to = `/audits?${params.toString()}`;

  return (
    <CardWithIcon
      to={to}
      icon={CalendarCheck}
      title="Today"
      subtitle={todayCnt ?? 0}
      iconBgClass="bg-purple-100 dark:bg-purple-950/60"
      iconColorClass="text-purple-600 dark:text-purple-400"
      borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
    />
  );
};

export default TodaysAudits;
