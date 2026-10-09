import {
  useUpdateMany,
  useNotify,
  useUnselectAll,
  useListContext,
  type Identifier,
} from "ra-core";
import { Button } from "@/components/ui/button";
import { ThumbsUp } from "lucide-react";

const noSelection: Identifier[] = [];

export const BulkApproveButton = () => {
  const { selectedIds = noSelection } = useListContext();
  const notify = useNotify();
  const unselectAll = useUnselectAll("reviews");

  const [updateMany, { isPending }] = useUpdateMany(
    "reviews",
    { ids: selectedIds, data: { status: "accepted" } },
    {
      mutationMode: "undoable",
      onSuccess: () => {
        notify("Review approved", {
          type: "info",
          undoable: true,
        });
        unselectAll();
      },
      onError: () => {
        notify("Error: Review not approved", {
          type: "error",
        });
      },
    },
  );

  return (
    <Button onClick={() => updateMany()} disabled={isPending}>
      <ThumbsUp />
      Approve
    </Button>
  );
};
