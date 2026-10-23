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
import { Trash2, Ban, UserCheck, UserX } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, usePermissions } from "ra-core";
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
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";

  const [activeConfirmOpen, setActiveConfirmOpen] = useState(false);
  const [freelancerToToggle, setFreelancerToToggle] = useState<Freelancer | null>(null);
  const [targetStatus, setTargetStatus] = useState<boolean>(true);
  const [isUpdatingStatus, setIsUpdatingStatus] = useState(false);

  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [freelancerToDelete, setFreelancerToDelete] = useState<Freelancer | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const handleOpenToggleActive = (fl: Freelancer, newStatus: boolean) => {
    if (!newStatus && fl.hasOngoingAudits) {
      notify(
        "Cannot mark freelancer inactive because they are assigned to ongoing audits.",
        { type: "warning" }
      );
      return;
    }
    setFreelancerToToggle(fl);
    setTargetStatus(newStatus);
    setActiveConfirmOpen(true);
  };

  const handleConfirmToggleActive = async () => {
    if (!freelancerToToggle) return;
    setIsUpdatingStatus(true);
    try {
      await dataProvider.update("freelancers", {
        id: freelancerToToggle.id,
        data: { ...freelancerToToggle, active: targetStatus },
        previousData: freelancerToToggle,
      });
      notify(
        `Freelancer "${freelancerToToggle.name}" marked as ${targetStatus ? "active" : "inactive"}.`,
        { type: "info" }
      );
      setActiveConfirmOpen(false);
      setFreelancerToToggle(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.body?.message || errorObj?.message || "Failed to update freelancer status";
      notify(msg, { type: "warning" });
    } finally {
      setIsUpdatingStatus(false);
    }
  };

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
            source="active"
            label="Status"
            render={(record: Freelancer) =>
              record?.active === false ? (
                <Badge
                  variant="outline"
                  className="text-muted-foreground bg-muted/60 border-border text-[11px] font-normal"
                >
                  Inactive
                </Badge>
              ) : (
                <Badge
                  variant="outline"
                  className="text-emerald-700 bg-emerald-50 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-400 dark:border-emerald-800 text-[11px] font-normal"
                >
                  Active
                </Badge>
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
                {isBusinessHead && (
                  record?.active === false ? (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => handleOpenToggleActive(record, true)}
                      className="h-7 text-xs text-emerald-700 border-emerald-200 hover:bg-emerald-50 hover:text-emerald-800 dark:text-emerald-400 dark:border-emerald-800"
                      title="Mark Active"
                    >
                      <UserCheck className="w-3.5 h-3.5 mr-1" />
                      Mark Active
                    </Button>
                  ) : record?.hasOngoingAudits ? (
                    <Tooltip>
                      <TooltipTrigger asChild>
                        <span className="inline-block cursor-not-allowed">
                          <Button
                            variant="outline"
                            size="sm"
                            disabled
                            className="h-7 text-xs text-amber-700/50 border-amber-200/50 dark:text-amber-400/50 dark:border-amber-800/50 pointer-events-none"
                          >
                            <UserX className="w-3.5 h-3.5 mr-1" />
                            Mark Inactive
                          </Button>
                        </span>
                      </TooltipTrigger>
                      <TooltipContent side="top">
                        <p className="text-xs">
                          Cannot mark inactive: assigned to ongoing audits
                        </p>
                      </TooltipContent>
                    </Tooltip>
                  ) : (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => handleOpenToggleActive(record, false)}
                      className="h-7 text-xs text-amber-700 border-amber-200 hover:bg-amber-50 hover:text-amber-800 dark:text-amber-400 dark:border-amber-800"
                    >
                      <UserX className="w-3.5 h-3.5 mr-1" />
                      Mark Inactive
                    </Button>
                  )
                )}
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
        isOpen={activeConfirmOpen}
        loading={isUpdatingStatus}
        title={targetStatus ? "Mark Freelancer as Active" : "Mark Freelancer as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active association with freelancer "${freelancerToToggle?.name}"?`
            : `Are you sure you want to mark freelancer "${freelancerToToggle?.name}" as inactive? The freelancer will no longer be available for upcoming audit assignments.`
        }
        onConfirm={handleConfirmToggleActive}
        onClose={() => setActiveConfirmOpen(false)}
      />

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
