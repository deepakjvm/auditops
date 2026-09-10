import { Clock } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const PendingAudits = ({ pendingCnt }) => {
  return (
    <CardWithIcon
      to="/audits/pending"
      icon={Clock}
      title="Pending"
      subtitle={pendingCnt}
    />
  );
};

export default PendingAudits;
