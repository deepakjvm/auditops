import {
  useUpdateMany,
  useNotify,
  useUnselectAll,
  useListContext,
  type Identifier,
} from "ra-core";
import { Button } from "@/components/ui/button";
import { ThumbsDown } from "lucide-react";

const noSelection: Identifier[] = [];

export const BulkRejectButton = () => {
  const { selectedIds = noSelection } = useListContext();
  const notify = useNotify();
  const unselectAll = useUnselectAll("reviews");

  const [updateMany, { isPending }] = useUpdateMany(
    "reviews",
    { ids: selectedIds, data: { status: "rejected" } },
    {
      mutationMode: "undoable",
      onSuccess: () => {
        notify("Review rejected", {
          type: "info",
          undoable: true,
        });
        unselectAll();
      },
      onError: () => {
        notify("Error: Review not rejected", {
          type: "error",
        });
      },
    },
  );

  return (
    <Button onClick={() => updateMany()} disabled={isPending}>
      <ThumbsDown />
      Reject
    </Button>
  );
};
