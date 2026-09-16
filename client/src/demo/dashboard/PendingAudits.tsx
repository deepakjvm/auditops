import { Clock } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const PendingAudits = ({ pendingCnt }: { pendingCnt: number }) => {
  return (
    <CardWithIcon
      to="/audits/pending"
      icon={Clock}
      title="Pending"
      subtitle={pendingCnt}
      iconBgClass="bg-amber-100 dark:bg-amber-950/60"
      iconColorClass="text-amber-600 dark:text-amber-400"
      borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
    />
  );
};

export default PendingAudits;
