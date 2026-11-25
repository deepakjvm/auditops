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
import { Trash2, Ban, UserCheck, UserX, Pencil } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, usePermissions, useListContext } from "ra-core";
import { freelancersExporter } from "@/lib/exportUtils";
import { Freelancer } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

const freelancerFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, phone, location, email..."
    alwaysOn
    key="q"
  />,
];

interface FreelancerGridProps {
  isBusinessHead: boolean;
  onOpenToggleActive: (fl: Freelancer, status: boolean) => void;
  onOpenDelete: (fl: Freelancer) => void;
}

const FreelancerGrid = ({
  isBusinessHead,
  onOpenToggleActive,
  onOpenDelete,
}: FreelancerGridProps) => {
  const { data = [], isPending } = useListContext<Freelancer>();
  const navigate = useNavigate();
  const { theme } = useTheme();

  const gridThemeClass =
    theme === "dark" ? "ag-theme-alpine-dark" : "ag-theme-alpine";

  const columnDefs = useMemo<ColDef<Freelancer>[]>(
    () => [
      {
        field: "name",
        headerName: "Name",
        minWidth: 160,
        flex: 1.2,
        cellRenderer: (params: any) => (
          <span className="font-medium text-foreground">{params.value || "—"}</span>
        ),
      },
      {
        field: "phoneNum",
        headerName: "Phone No.",
        minWidth: 130,
        cellRenderer: (params: any) => (
          params.value ? (
            <a
              href={`tel:${params.value}`}
              onClick={(e) => e.stopPropagation()}
              className="hover:underline text-foreground text-xs"
            >
              {params.value}
            </a>
          ) : (
            <span className="text-muted-foreground italic text-xs">None</span>
          )
        ),
      },
      {
        field: "location",
        headerName: "Location",
        minWidth: 130,
        cellRenderer: (params: any) => (
          <span className="text-xs">
            {params.value || <span className="text-muted-foreground italic">None</span>}
          </span>
        ),
      },
      {
        field: "fee",
        headerName: "Audit Fee",
        minWidth: 110,
        cellRenderer: (params: any) => (
          <span className="text-xs font-semibold">
            {params.value !== undefined && params.value !== null
              ? `₹${Number(params.value).toLocaleString("en-IN")}`
              : "—"}
          </span>
        ),
      },
      {
        field: "email",
        headerName: "Email",
        minWidth: 160,
        cellRenderer: (params: any) => (
          <span className="text-xs text-muted-foreground">{params.value || "—"}</span>
        ),
      },
      {
        headerName: "Created By",
        minWidth: 130,
        valueGetter: (params) =>
          params.data?.createdByName || params.data?.createdByEmail || "—",
        cellRenderer: (params: any) => (
          <span className="text-xs text-muted-foreground">{params.value}</span>
        ),
      },
      {
        field: "createdAt",
        headerName: "Created Date",
        minWidth: 120,
        cellRenderer: (params: any) => {
          if (!params.value) return <span className="text-xs text-muted-foreground">—</span>;
          const d = new Date(params.value);
          const formatted = isNaN(d.getTime())
            ? params.value
            : d.toLocaleDateString("en-IN", {
                day: "numeric",
                month: "short",
                year: "numeric",
              });
          return <span className="text-xs text-muted-foreground">{formatted}</span>;
        },
      },
      {
        field: "hasCompletedAudits",
        headerName: "Audits",
        minWidth: 110,
        cellRenderer: (params: any) =>
          params.value ? (
            <Badge
              variant="secondary"
              className="text-[10px] font-normal text-emerald-700 bg-emerald-50 dark:bg-emerald-950/40"
            >
              Completed
            </Badge>
          ) : (
            <span className="text-xs text-muted-foreground italic">None</span>
          ),
      },
      {
        field: "active",
        headerName: "Status",
        minWidth: 100,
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
        width: isBusinessHead ? 135 : 100,
        minWidth: isBusinessHead ? 130 : 95,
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
                    <Link to={`/freelancers/${record.id}`} onClick={(e) => e.stopPropagation()}>
                      <Pencil className="w-3.5 h-3.5" />
                    </Link>
                  </Button>
                </TooltipTrigger>
                <TooltipContent side="top">
                  <p className="text-xs">Edit</p>
                </TooltipContent>
              </Tooltip>

              {isBusinessHead && (
                record?.active === false ? (
                  <Tooltip>
                    <TooltipTrigger asChild>
                      <Button
                        variant="outline"
                        size="icon"
                        onClick={() => onOpenToggleActive(record, true)}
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
                        Cannot mark inactive: assigned to ongoing audits
                      </p>
                    </TooltipContent>
                  </Tooltip>
                ) : (
                  <Tooltip>
                    <TooltipTrigger asChild>
                      <Button
                        variant="outline"
                        size="icon"
                        onClick={() => onOpenToggleActive(record, false)}
                        className="h-7 w-7 text-amber-700 border-amber-200 hover:bg-amber-50 hover:text-amber-800 dark:text-amber-400 dark:border-amber-800"
                      >
                        <UserX className="w-3.5 h-3.5" />
                      </Button>
                    </TooltipTrigger>
                    <TooltipContent side="top">
                      <p className="text-xs">Mark Inactive</p>
                    </TooltipContent>
                  </Tooltip>
                )
              )}
              {record?.hasCompletedAudits ? (
                <Tooltip>
                  <TooltipTrigger asChild>
                    <span className="inline-flex items-center p-1.5 text-muted-foreground/40 cursor-not-allowed">
                      <Ban className="w-4 h-4" />
                    </span>
                  </TooltipTrigger>
                  <TooltipContent side="top">
                    <p className="text-xs">
                      Cannot delete: freelancer has completed audits
                    </p>
                  </TooltipContent>
                </Tooltip>
              ) : (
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
                    <p className="text-xs">Delete Freelancer</p>
                  </TooltipContent>
                </Tooltip>
              )}
            </div>
          );
        },
      },
    ],
    [isBusinessHead, onOpenToggleActive, onOpenDelete]
  );

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const onRowDoubleClicked = (event: RowDoubleClickedEvent<Freelancer>) => {
    if (event.data?.id) {
      navigate(`/freelancers/${event.data.id}`);
    }
  };

  return (
    <div className="w-full space-y-2 mb-4">
      <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<Freelancer>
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
        <span>Tip: Double-click any row to edit freelancer details.</span>
        <span>Showing {data.length} freelancer(s)</span>
      </div>
    </div>
  );
};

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
      perPage={1000}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      exporter={freelancersExporter}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ExportButton exporter={freelancersExporter} label="Export" />
        </div>
      }
    >
      <FreelancerGrid
        isBusinessHead={isBusinessHead}
        onOpenToggleActive={handleOpenToggleActive}
        onOpenDelete={handleOpenDelete}
      />

      <Confirm
        isOpen={activeConfirmOpen}
        loading={isUpdatingStatus}
        title={targetStatus ? "Mark Freelancer as Active" : "Mark Freelancer as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active association with freelancer "${freelancerToToggle?.name}"?`
            : `Are you sure you want to mark freelancer "${freelancerToToggle?.name}" as inactive? They will not appear for new audit assignments.`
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
