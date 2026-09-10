import { useListController } from "ra-core";
import { BriefcaseBusiness, CalendarCheck } from "lucide-react";

import CardWithIcon from "../dashboard/CardWithIcon";

export const Aggregates = () => {
  const { data, total, isPending } = useListController({
    resource: "audits/completed",
  });

  return (
    !isPending && (
      <div className="mb-4 flex gap-4">
        <div className="w-1/4">
          <CardWithIcon
            to="#"
            icon={BriefcaseBusiness}
            title="Clients"
            subtitle={
              [...new Set(data.map((audit) => audit.store.brand.client.id))].length
            }
          />
        </div>
        <div className="w-1/4">
          <CardWithIcon
            to="#"
            icon={CalendarCheck}
            title="Completed audits"
            subtitle={total}
          />
        </div>
      </div>
    )
  );
};
