import { useState } from "react";
import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
  SearchInput,
  EditButton,
} from "@/components/admin";
import { Confirm } from "@/components/admin/confirm";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { Trash2, Ban } from "lucide-react";
import { useDataProvider, useNotify, useRefresh } from "ra-core";
import { Freelancer } from "../types";

const freelancerFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, phone, location, email..."
    alwaysOn
    key="q"
  />,
];

export const FreelancerList = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const refresh = useRefresh();

  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [freelancerToDelete, setFreelancerToDelete] = useState<Freelancer | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const handleOpenDelete = (fl: Freelancer) => {
    if (fl.hasCompletedAudits) {
      notify("Cannot delete freelancer who has completed audits", {
        type: "warning",
      });
      return;
    }
    setFreelancerToDelete(fl);
    setDeleteConfirmOpen(true);
  };

  const handleConfirmDelete = async () => {
    if (!freelancerToDelete) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("freelancers", {
        id: freelancerToDelete.id,
        previousData: freelancerToDelete,
      });
      notify("Freelancer deleted successfully", { type: "info" });
      setDeleteConfirmOpen(false);
      setFreelancerToDelete(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.message || errorObj?.body?.message || "Cannot delete freelancer";
      notify(msg, { type: "warning" });
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <List
      filters={freelancerFilters}
      perPage={25}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ExportButton />
        </div>
      }
    >
      <div className="w-full min-w-0 max-w-full mb-4">
        <DataTable rowClick="edit">
          <DataTable.Col source="name" label="Name" />
          <DataTable.Col source="phoneNum" label="Phone No." />
          <DataTable.Col
            source="location"
            label="Location"
            render={(record: Freelancer) => (
              <span className="text-xs">
                {record?.location || (
                  <span className="text-muted-foreground italic">None</span>
                )}
              </span>
            )}
          />
          <DataTable.Col
            source="fee"
            label="Audit Fee"
            render={(record: Freelancer) => (
              <span className="text-xs font-semibold">
                {record?.fee !== undefined && record?.fee !== null
                  ? `₹${record.fee}`
                  : "-"}
              </span>
            )}
          />
          <DataTable.Col
            source="email"
            label="Email"
            render={(record: Freelancer) => (
              <span className="text-xs text-muted-foreground">
                {record?.email || "-"}
              </span>
            )}
          />
          <DataTable.Col
            label="Created By"
            render={(record: Freelancer) => {
              const creator = record?.createdByName || record?.createdByEmail;
              return (
                <span className="text-xs text-muted-foreground">
                  {creator || "-"}
                </span>
              );
            }}
          />
          <DataTable.Col
            label="Created Date"
            render={(record: Freelancer) => {
              if (!record?.createdAt) {
                return <span className="text-xs text-muted-foreground">-</span>;
              }
              const d = new Date(record.createdAt);
              const dateFormatted = isNaN(d.getTime())
                ? record.createdAt
                : d.toLocaleDateString("en-IN", {
                    day: "numeric",
                    month: "short",
                    year: "numeric",
                  });
              return (
                <span className="text-xs text-muted-foreground">
                  {dateFormatted}
                </span>
              );
            }}
          />
          <DataTable.Col
            label="Audits"
            render={(record: Freelancer) =>
              record?.hasCompletedAudits ? (
                <Badge
                  variant="secondary"
                  className="text-[10px] font-normal text-emerald-700 bg-emerald-50 dark:bg-emerald-950/40"
                >
                  Completed
                </Badge>
              ) : (
                <span className="text-xs text-muted-foreground italic">
                  None
                </span>
              )
            }
          />
          <DataTable.Col
            label="Actions"
            className="text-right"
            render={(record: Freelancer) => (
              <div
                className="flex items-center justify-end gap-1"
                onClick={(e) => e.stopPropagation()}
              >
                <EditButton record={record} />
                {record?.hasCompletedAudits ? (
                  <Tooltip>
                    <TooltipTrigger asChild>
                      <span className="inline-flex p-1.5 text-muted-foreground/40 cursor-not-allowed">
                        <Ban className="w-4 h-4" />
                      </span>
                    </TooltipTrigger>
                    <TooltipContent side="top">
                      <p className="text-xs">
                        Cannot delete freelancer who has completed audits
                      </p>
                    </TooltipContent>
                  </Tooltip>
                ) : (
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => handleOpenDelete(record)}
                    className="h-8 w-8 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                    title="Delete freelancer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </Button>
                )}
              </div>
            )}
          />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>

      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Freelancer"
        content={`Are you sure you want to delete freelancer "${freelancerToDelete?.name}"? This action cannot be undone.`}
        onConfirm={handleConfirmDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </List>
  );
};
