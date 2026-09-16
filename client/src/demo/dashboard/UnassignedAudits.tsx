import { UserPlus } from "lucide-react";
import { CardWithIcon } from "./CardWithIcon";

const UnassignedAudits = ({ unassignedCnt }: { unassignedCnt: number }) => {
  return (
    <CardWithIcon
      to="/audits/scheduled"
      icon={UserPlus}
      title="Unassigned"
      subtitle={unassignedCnt}
      iconBgClass="bg-sky-100 dark:bg-sky-950/60"
      iconColorClass="text-sky-600 dark:text-sky-400"
      borderAccentClass="hover:border-sky-400 dark:hover:border-sky-600 border-t-2 border-t-sky-500"
    />
  );
};

export default UnassignedAudits;
