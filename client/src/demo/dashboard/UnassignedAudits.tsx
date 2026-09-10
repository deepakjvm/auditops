import { useQuery } from "@tanstack/react-query";
import { UserPlus } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const UnassignedAudits = ({ unassignedCnt }) => {
  return (
      <CardWithIcon
        to="/audits/scheduled"
        icon={UserPlus}
        title="Unassigned"
        subtitle={unassignedCnt}
      />
  );
};

export default UnassignedAudits;
