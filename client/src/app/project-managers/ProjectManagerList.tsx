import { useMemo, useState } from "react";
import { Link, useNavigate } from "react-router";
import {
  ExportButton,
  List,
  CreateButton,
  SearchInput,
} from "@/components/admin";
import { Confirm } from "@/components/admin/confirm";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ModuleRegistry,
  RowDoubleClickedEvent,
} from "ag-grid-community";
import { UserCheck, UserX, Trash2, Pencil } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, useListContext } from "ra-core";
import { projectManagersExporter } from "@/lib/exportUtils";
import { ProjectManager } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

const projectManagerFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, code, phone, or email..."
    alwaysOn
    key="q"
  />,
];

const ProjectManagerGrid = ({
  onOpenToggle,
  onOpenDelete,
}: {
  onOpenToggle: (pm: ProjectManager, newStatus: boolean) => void;
  onOpenDelete: (pm: ProjectManager) => void;
}) => {
  const { data = [], isPending } = useListContext<ProjectManager>();
  const navigate = useNavigate();
  const { theme } = useTheme();

  const gridThemeClass =
    theme === "dark" ? "ag-theme-alpine-dark" : "ag-theme-alpine";

  const columnDefs = useMemo<ColDef<ProjectManager>[]>(
    () => [
      {
        field: "name",
        headerName: "Name",
        flex: 1.5,
        minWidth: 150,
        pinned: "left",
        cellRenderer: (params: any) => (
          <span className="font-medium text-foreground text-xs">
            {params.value || "—"}
          </span>
        ),
      },
      {
        field: "employeeCode",
        headerName: "Employee Code",
        flex: 1,
        minWidth: 120,
        cellRenderer: (params: any) => (
          <span className="text-xs font-mono">{params.value || "—"}</span>
        ),
      },
      {
        field: "phoneNum",
        headerName: "Phone no.",
        minWidth: 120,
        cellRenderer: (params: any) => (
          <span className="text-xs">{params.value || "—"}</span>
        ),
      },
      {
        field: "email",
        headerName: "Email",
        flex: 1.5,
        minWidth: 160,
        cellRenderer: (params: any) => (
          <span className="text-xs">{params.value || "—"}</span>
        ),
      },
      {
        field: "isOyo",
        headerName: "Department",
        minWidth: 100,
        cellRenderer: (params: any) =>
          params.value ? (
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
          ),
      },
      {
        field: "active",
        headerName: "Status",
        minWidth: 90,
        cellRenderer: (params: any) =>
          params.value === false ? (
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
          ),
      },
      {
        headerName: "Actions",
        width: 135,
        minWidth: 130,
        pinned: "right",
        sortable: false,
        filter: false,
        resizable: false,
        cellStyle: {
          display: "flex",
          alignItems: "center",
          justifyContent: "flex-end",
          paddingLeft: "4px",
          paddingRight: "8px",
        },
        cellRenderer: (params: any) => {
          const record = params.data;
          if (!record) return null;
          return (
            <div
              className="flex items-center justify-end gap-1 h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <Tooltip>
                <TooltipTrigger asChild>
                  <Button variant="outline" size="icon" className="h-7 w-7" asChild>
                    <Link to={`/project-managers/${record.id}`} onClick={(e) => e.stopPropagation()}>
                      <Pencil className="w-3.5 h-3.5" />
                    </Link>
                  </Button>
                </TooltipTrigger>
                <TooltipContent side="top">
                  <p className="text-xs">Edit</p>
                </TooltipContent>
              </Tooltip>

              {record?.active === false ? (
                <Tooltip>
                  <TooltipTrigger asChild>
                    <Button
                      variant="outline"
                      size="icon"
                      onClick={() => onOpenToggle(record, true)}
                      className="h-7 w-7 text-emerald-700 border-emerald-200 hover:bg-emerald-50 hover:text-emerald-800 dark:text-emerald-400 dark:border-emerald-800"
                    >
                      <UserCheck className="w-3.5 h-3.5" />
                    </Button>
                  </TooltipTrigger>
                  <TooltipContent side="top">
                    <p className="text-xs">Mark Active</p>
                  </TooltipContent>
                </Tooltip>
              ) : record?.hasOngoingAudits ? (
                <Tooltip>
                  <TooltipTrigger asChild>
                    <span className="inline-block cursor-not-allowed">
                      <Button
                        variant="outline"
                        size="icon"
                        disabled
                        className="h-7 w-7 text-amber-700/50 border-amber-200/50 dark:text-amber-400/50 dark:border-amber-800/50 pointer-events-none"
                      >
                        <UserX className="w-3.5 h-3.5" />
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
                <Tooltip>
                  <TooltipTrigger asChild>
                    <Button
                      variant="outline"
                      size="icon"
                      onClick={() => onOpenToggle(record, false)}
                      className="h-7 w-7 text-amber-700 border-amber-200 hover:bg-amber-50 hover:text-amber-800 dark:text-amber-400 dark:border-amber-800"
                    >
                      <UserX className="w-3.5 h-3.5" />
                    </Button>
                  </TooltipTrigger>
                  <TooltipContent side="top">
                    <p className="text-xs">Mark Inactive</p>
                  </TooltipContent>
                </Tooltip>
              )}

              <Tooltip>
                <TooltipTrigger asChild>
                  <Button
                    variant="ghost"
                    size="icon"
                    onClick={() => onOpenDelete(record)}
                    className="h-7 w-7 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </Button>
                </TooltipTrigger>
                <TooltipContent side="top">
                  <p className="text-xs">Delete project manager</p>
                </TooltipContent>
              </Tooltip>
            </div>
          );
        },
      },
    ],
    [onOpenToggle, onOpenDelete]
  );

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const onRowDoubleClicked = (event: RowDoubleClickedEvent<ProjectManager>) => {
    if (event.data?.id) {
      navigate(`/project-managers/${event.data.id}`);
    }
  };

  return (
    <div className="w-full space-y-2">
      <div
        className={`${gridThemeClass} w-full rounded-md border overflow-hidden`}
        style={{ height: "620px" }}
      >
        <AgGridReact<ProjectManager>
          rowData={data}
          columnDefs={columnDefs}
          defaultColDef={defaultColDef}
          suppressCellFocus={true}
          pagination={true}
          paginationPageSize={25}
          paginationPageSizeSelector={[10, 25, 50, 100]}
          enableCellTextSelection={true}
          animateRows={true}
          loading={isPending}
          onRowDoubleClicked={onRowDoubleClicked}
        />
      </div>
      <div className="flex items-center justify-between text-xs text-muted-foreground px-1">
        <span>Tip: Double-click any row to edit project manager details.</span>
        <span>Showing {data.length} project manager(s)</span>
      </div>
    </div>
  );
};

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
      perPage={1000}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      exporter={projectManagersExporter}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ExportButton exporter={projectManagersExporter} label="Export" />
        </div>
      }
    >
      <ProjectManagerGrid
        onOpenToggle={handleOpenToggle}
        onOpenDelete={handleOpenDelete}
      />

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
