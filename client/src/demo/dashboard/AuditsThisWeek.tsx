import { ClipboardPenLine } from "lucide-react";
import { CardWithIcon } from "./CardWithIcon";

const AuditsThisWeek = ({ thisWeekCnt }: { thisWeekCnt: number }) => {
  return (
    <CardWithIcon
      to=""
      icon={ClipboardPenLine}
      title="Week"
      subtitle={thisWeekCnt.toString()}
      iconBgClass="bg-teal-100 dark:bg-teal-950/60"
      iconColorClass="text-teal-600 dark:text-teal-400"
      borderAccentClass="hover:border-teal-400 dark:hover:border-teal-600 border-t-2 border-t-teal-500"
    />
  );
};

export default AuditsThisWeek;
