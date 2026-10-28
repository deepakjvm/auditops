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
import { UserCheck, UserX, Trash2 } from "lucide-react";
import { useDataProvider, useNotify, useRefresh } from "ra-core";
import { ProjectManager } from "../types";

const projectManagerFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, code, phone, or email..."
    alwaysOn
    key="q"
  />,
];

export const ProjectManagerList = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const refresh = useRefresh();

  const [activeConfirmOpen, setActiveConfirmOpen] = useState(false);
  const [targetPm, setTargetPm] = useState<ProjectManager | null>(null);
  const [targetStatus, setTargetStatus] = useState<boolean>(true);
  const [isUpdatingStatus, setIsUpdatingStatus] = useState(false);

  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [pmToDelete, setPmToDelete] = useState<ProjectManager | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const handleOpenToggle = (pm: ProjectManager, newStatus: boolean) => {
    if (!newStatus && pm.hasOngoingAudits) {
      notify(
        "Cannot mark project manager inactive because they have created audits that are not completed.",
        { type: "warning" }
      );
      return;
    }
    setTargetPm(pm);
    setTargetStatus(newStatus);
    setActiveConfirmOpen(true);
  };

  const handleConfirmToggle = async () => {
    if (!targetPm) return;
    setIsUpdatingStatus(true);
    try {
      await dataProvider.update("project-managers", {
        id: targetPm.id,
        data: { ...targetPm, active: targetStatus },
        previousData: targetPm,
      });
      notify(
        `Project Manager "${targetPm.name}" marked as ${targetStatus ? "active" : "inactive"}.`,
        { type: "info" }
      );
      setActiveConfirmOpen(false);
      setTargetPm(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.body?.message ||
        errorObj?.message ||
        "Failed to update project manager status";
      notify(msg, { type: "warning" });
    } finally {
      setIsUpdatingStatus(false);
    }
  };

  const handleOpenDelete = (pm: ProjectManager) => {
    setPmToDelete(pm);
    setDeleteConfirmOpen(true);
  };

  const handleConfirmDelete = async () => {
    if (!pmToDelete) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("project-managers", {
        id: pmToDelete.id,
        previousData: pmToDelete,
      });
      notify("Project Manager deleted successfully", { type: "info" });
      setDeleteConfirmOpen(false);
      setPmToDelete(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.message ||
        errorObj?.body?.message ||
        "Cannot delete project manager";
      notify(msg, { type: "warning" });
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <List
      filters={projectManagerFilters}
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
          <DataTable.Col source="employeeCode" label="Employee Code" />
          <DataTable.Col source="phoneNum" label="Phone no." />
          <DataTable.Col source="email" label="Email" />
          <DataTable.Col
            source="isOyo"
            label="Department"
            render={(record: ProjectManager) =>
              record?.isOyo ? (
                <Badge
                  variant="outline"
                  className="text-red-700 bg-red-50 border-red-200 dark:bg-red-950/40 dark:text-red-400 dark:border-red-800 text-[11px] font-semibold"
                >
                  Oyo
                </Badge>
              ) : (
                <Badge
                  variant="outline"
                  className="text-muted-foreground bg-muted/60 border-border text-[11px] font-normal"
                >
                  Standard
                </Badge>
              )
            }
          />
          <DataTable.Col
            source="active"
            label="Status"
            render={(record: ProjectManager) =>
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
            render={(record: ProjectManager) => (
              <div
                className="flex items-center justify-end gap-1"
                onClick={(e) => e.stopPropagation()}
              >
                <EditButton record={record} />
                {record?.active === false ? (
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => handleOpenToggle(record, true)}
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
                        Cannot mark inactive: has audits that are not completed
                      </p>
                    </TooltipContent>
                  </Tooltip>
                ) : (
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => handleOpenToggle(record, false)}
                    className="h-7 text-xs text-amber-700 border-amber-200 hover:bg-amber-50 hover:text-amber-800 dark:text-amber-400 dark:border-amber-800"
                  >
                    <UserX className="w-3.5 h-3.5 mr-1" />
                    Mark Inactive
                  </Button>
                )}
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => handleOpenDelete(record)}
                  className="h-7 w-7 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                  title="Delete project manager"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </Button>
              </div>
            )}
          />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>

      <Confirm
        isOpen={activeConfirmOpen}
        loading={isUpdatingStatus}
        title={targetStatus ? "Mark Project Manager as Active" : "Mark Project Manager as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active association with project manager "${targetPm?.name}"?`
            : `Are you sure you want to mark project manager "${targetPm?.name}" as inactive? The user will no longer be permitted to log in or manage projects while inactive.`
        }
        onConfirm={handleConfirmToggle}
        onClose={() => setActiveConfirmOpen(false)}
      />

      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Project Manager"
        content={`Are you sure you want to delete project manager "${pmToDelete?.name}"? This action cannot be undone.`}
        onConfirm={handleConfirmDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </List>
  );
};
