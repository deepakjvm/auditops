import { useQuery } from "@tanstack/react-query";
import { CalendarCheck } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

const TodaysAudits = ({ todayCnt }) => {
  return (
    <CardWithIcon
      to=""
      icon={CalendarCheck}
      title="Today"
      subtitle={todayCnt.toString()}
    />
  );
};

export default TodaysAudits;
