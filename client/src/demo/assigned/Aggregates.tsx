import { useListContext } from "ra-core";
import { BriefcaseBusiness, Clock3 } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";

export const Aggregates = () => {
  const { data, total, isPending } = useListContext();

  return (
    !isPending && (
      <div className="mb-4 flex gap-4">
        <div className="w-1/4">
          <CardWithIcon
            to="#"
            icon={BriefcaseBusiness}
            title="Clients"
            subtitle={total}
          />
        </div>
        <div className="w-1/4">
          <CardWithIcon
            to="#"
            icon={Clock3}
            title="Assigned audits"
            subtitle={data
              .map((cl) => cl.auditsCnt)
              .reduce((acc, curr) => {
                return acc += curr;
              }, 0)}
          />
        </div>
      </div>
    )
  );
};
