import { useQuery } from "@tanstack/react-query";
import { ChevronRightIcon } from "lucide-react";

import { Card, CardContent } from "@/components/ui/card";
import {
  Item,
  ItemActions,
  ItemContent,
  ItemTitle,
} from "@/components/ui/item";

import { apiUrl } from "../dataProvider";

const NeedsAttention = () => {
  const scheduled2Qry = useQuery({
    queryKey: ["scheduledWithin2Days"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/scheduled/within2Days`,
      );
      return await response.json();
    },
  });
  const pending7Qry = useQuery({
    queryKey: ["pendingFor7Days"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/pending/for7Days`,
      );
      return await response.json();
    },
  });

  return (
    <Card>
      <CardContent>
        <h2 className="text-xl mb-2">Needs attention</h2>

        {!scheduled2Qry.isPending && scheduled2Qry.data > 0 && (
          <Item className="mb-1" variant="outline" size="sm" asChild>
            <a href="#">
              <ItemContent>
                <ItemTitle>
                  {scheduled2Qry.data} audits scheduled to be in the next two
                  days have not been assigned auditors.
                </ItemTitle>
              </ItemContent>
              <ItemActions>
                <ChevronRightIcon className="size-4" />
              </ItemActions>
            </a>
          </Item>
        )}

        {!pending7Qry.isPending && pending7Qry.data > 0 && (
          <Item variant="outline" size="sm" asChild>
            <a href="#">
              <ItemContent>
                <ItemTitle>
                  {pending7Qry.data} audits have been pending for more than a
                  week now.
                </ItemTitle>
              </ItemContent>
              <ItemActions>
                <ChevronRightIcon className="size-4" />
              </ItemActions>
            </a>
          </Item>
        )}
      </CardContent>
    </Card>
  );
};

export default NeedsAttention;
