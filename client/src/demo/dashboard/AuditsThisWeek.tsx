import { useQuery } from "@tanstack/react-query";
import { ClipboardPenLine } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const AuditsThisWeek = ({ thisWeekCnt }) => {
  return (
    <CardWithIcon
      to=""
      icon={ClipboardPenLine}
      title="Week"
      subtitle={thisWeekCnt.toString()}
    />
  );
};

export default AuditsThisWeek;
