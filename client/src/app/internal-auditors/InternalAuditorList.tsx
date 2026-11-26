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
import { UserCheck, UserX, Pencil } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, useListContext, usePermissions } from "ra-core";
import { internalAuditorsExporter } from "@/lib/exportUtils";
import { InternalAuditor } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

const internalAuditorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, code, phone, or location..."
    alwaysOn
    key="q"
  />,
];

const InternalAuditorGrid = ({
  onOpenToggle,
  isReadOnly,
}: {
  onOpenToggle: (auditor: InternalAuditor, newStatus: boolean) => void;
  isReadOnly?: boolean;
}) => {
  const { data = [], isPending } = useListContext<InternalAuditor>();
  const navigate = useNavigate();
  const { theme } = useTheme();

  const gridThemeClass =
    theme === "dark" ? "ag-theme-alpine-dark" : "ag-theme-alpine";

  const columnDefs = useMemo<ColDef<InternalAuditor>[]>(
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
        field: "location",
        headerName: "Location",
        flex: 1,
        minWidth: 120,
        cellRenderer: (params: any) => (
          <span className="text-xs">{params.value || "—"}</span>
        ),
      },
      {
        field: "vehicle",
        headerName: "Vehicle",
        minWidth: 90,
        cellRenderer: (params: any) =>
          params.value ? (
            <Badge variant="secondary" className="text-xs">
              {params.value}
            </Badge>
          ) : (
            <span className="text-muted-foreground text-xs">—</span>
          ),
      },
      {
        field: "isOyo",
        headerName: "Pool",
        minWidth: 85,
        cellRenderer: (params: any) =>
          params.value === true ? (
            <Badge
              variant="outline"
              className="text-rose-700 bg-rose-50 border-rose-200 dark:bg-rose-950/40 dark:text-rose-400 text-[11px] font-normal"
            >
              Oyo
            </Badge>
          ) : (
            <Badge
              variant="outline"
              className="text-blue-700 bg-blue-50 border-blue-200 dark:bg-blue-950/40 dark:text-blue-400 text-[11px] font-normal"
            >
              Retail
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
      ...(!isReadOnly
        ? [
            {
              headerName: "Actions",
              width: 100,
              minWidth: 95,
              pinned: "right" as const,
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
                          <Link to={`/internal-auditors/${record.id}`} onClick={(e) => e.stopPropagation()}>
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
                  </div>
                );
              },
            },
          ]
        : []),
    ],
    [onOpenToggle, isReadOnly]
  );

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const onRowDoubleClicked = (event: RowDoubleClickedEvent<InternalAuditor>) => {
    if (!isReadOnly && event.data?.id) {
      navigate(`/internal-auditors/${event.data.id}`);
    }
  };

  return (
    <div className="w-full space-y-2">
      <div
        className={`${gridThemeClass} w-full rounded-md border overflow-hidden`}
        style={{ height: "620px" }}
      >
        <AgGridReact<InternalAuditor>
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
        <span>
          {!isReadOnly
            ? "Tip: Double-click any row to edit internal auditor details."
            : "Read-only view of internal auditors."}
        </span>
        <span>Showing {data.length} internal auditor(s)</span>
      </div>
    </div>
  );
};

export const InternalAuditorList = () => {
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const refresh = useRefresh();

  const [confirmOpen, setConfirmOpen] = useState(false);
  const [targetAuditor, setTargetAuditor] = useState<InternalAuditor | null>(null);
  const [targetStatus, setTargetStatus] = useState<boolean>(true);
  const [isUpdating, setIsUpdating] = useState(false);

  const handleOpenToggle = (auditor: InternalAuditor, newStatus: boolean) => {
    if (!isBusinessHead) return;
    if (!newStatus && auditor.hasOngoingAudits) {
      notify(
        "Cannot mark internal auditor inactive because they are assigned to ongoing audits.",
        { type: "warning" }
      );
      return;
    }
    setTargetAuditor(auditor);
    setTargetStatus(newStatus);
    setConfirmOpen(true);
  };

  const handleConfirmToggle = async () => {
    if (!targetAuditor || !isBusinessHead) return;
    setIsUpdating(true);
    try {
      await dataProvider.update("internal-auditors", {
        id: targetAuditor.id,
        data: { ...targetAuditor, active: targetStatus },
        previousData: targetAuditor,
      });
      notify(
        `Internal Auditor "${targetAuditor.name}" marked as ${targetStatus ? "active" : "inactive"}.`,
        { type: "info" }
      );
      setConfirmOpen(false);
      setTargetAuditor(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.body?.message ||
        errorObj?.message ||
        "Failed to update internal auditor status";
      notify(msg, { type: "warning" });
    } finally {
      setIsUpdating(false);
    }
  };

  return (
    <List
      filters={internalAuditorFilters}
      perPage={1000}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      exporter={internalAuditorsExporter}
      actions={
        <div className="flex items-center gap-2">
          {isBusinessHead && <CreateButton />}
          <ExportButton exporter={internalAuditorsExporter} label="Export" />
        </div>
      }
    >
      <InternalAuditorGrid onOpenToggle={handleOpenToggle} isReadOnly={!isBusinessHead} />

      <Confirm
        isOpen={confirmOpen}
        loading={isUpdating}
        title={targetStatus ? "Mark Internal Auditor as Active" : "Mark Internal Auditor as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active association with internal auditor "${targetAuditor?.name}"?`
            : `Are you sure you want to mark internal auditor "${targetAuditor?.name}" as inactive? They will no longer be eligible to log in or be assigned to upcoming audits.`
        }
        onConfirm={handleConfirmToggle}
        onClose={() => setConfirmOpen(false)}
      />
    </List>
  );
};
