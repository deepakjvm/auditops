import { useMemo, useState } from "react";
import { Link, useNavigate } from "react-router";
import { DirectoryHeader } from "@/components/DirectoryHeader";
import { Confirm } from "@/components/admin/confirm";
import { useTheme } from "@/components/admin/use-theme";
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
import { UserCheck, UserX, Eye, Pencil } from "lucide-react";
import { useDataProvider, useGetList, useNotify, usePermissions } from "ra-core";
import { clientsExporter } from "@/lib/exportUtils";
import { Client } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

interface ClientGridProps {
  data: Client[];
  isPending: boolean;
  isBusinessHead: boolean;
  onOpenToggleActive: (client: Client, status: boolean) => void;
}

const ClientGrid = ({
  data,
  isPending,
  isBusinessHead,
  onOpenToggleActive,
}: ClientGridProps) => {
  const navigate = useNavigate();
  const { theme } = useTheme();

  const gridThemeClass =
    theme === "dark" ? "ag-theme-alpine-dark" : "ag-theme-alpine";

  const columnDefs = useMemo<ColDef<Client>[]>(
    () => [
      {
        field: "name",
        headerName: "Client Name",
        minWidth: 170,
        flex: 1.2,
        valueGetter: (params) => params.data?.name || "—",
      },
      {
        field: "regionalBizMgr",
        headerName: "Regional Business Manager",
        minWidth: 180,
        flex: 1,
        valueGetter: (params) => params.data?.regionalBizMgr || "—",
      },
      {
        field: "rbmNum",
        headerName: "Phone No.",
        minWidth: 130,
        valueGetter: (params) => params.data?.rbmNum || "—",
      },
      {
        headerName: "Brands",
        minWidth: 200,
        flex: 1.5,
        valueGetter: (params) => {
          const brands = params.data?.brands || [];
          const names = brands.map((b) => b.name).filter(Boolean);
          return names.length > 0 ? names.join(", ") : "—";
        },
      },
      ...(isBusinessHead
        ? [
            {
              headerName: "Created By",
              minWidth: 130,
              valueGetter: (params: { data?: Client }) =>
                params.data?.createdByPm?.name ||
                params.data?.createdByPm?.email ||
                params.data?.createdByBh?.name ||
                params.data?.createdByBh?.email ||
                "—",
            } satisfies ColDef<Client>,
          ]
        : []),
      {
        field: "active",
        headerName: "Status",
        minWidth: 100,
        valueGetter: (params) =>
          params.data?.active === false ? "Inactive" : "Active",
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
                    <Link to={`/clients/${record.id}/show`} onClick={(e) => e.stopPropagation()}>
                      <Eye className="w-3.5 h-3.5" />
                    </Link>
                  </Button>
                </TooltipTrigger>
                <TooltipContent side="top">
                  <p className="text-xs">View Details</p>
                </TooltipContent>
              </Tooltip>

              <Tooltip>
                <TooltipTrigger asChild>
                  <Button variant="outline" size="icon" className="h-7 w-7" asChild>
                    <Link to={`/clients/${record.id}`} onClick={(e) => e.stopPropagation()}>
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
                        Cannot mark inactive: audits for this client are still not completed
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
            </div>
          );
        },
      },
    ],
    [isBusinessHead, onOpenToggleActive]
  );

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const onRowDoubleClicked = (event: RowDoubleClickedEvent<Client>) => {
    if (event.data?.id) {
      navigate(`/clients/${event.data.id}/show`);
    }
  };

  return (
    <div className="w-full space-y-2 mb-4">
      <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<Client>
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
        <span>Tip: Double-click any row to view full client details and brands.</span>
        <span>Showing {data.length} client(s)</span>
      </div>
    </div>
  );
};

export const ClientList = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";

  const { data = [], isPending, refetch } = useGetList<Client>("clients", {
    pagination: { page: 1, perPage: 1000 },
    sort: { field: "name", order: "ASC" },
  });

  const [activeConfirmOpen, setActiveConfirmOpen] = useState(false);
  const [clientToToggle, setClientToToggle] = useState<Client | null>(null);
  const [targetStatus, setTargetStatus] = useState<boolean>(true);
  const [isUpdatingStatus, setIsUpdatingStatus] = useState(false);

  const handleOpenToggleActive = (client: Client, newStatus: boolean) => {
    if (!newStatus && client.hasOngoingAudits) {
      notify(
        "Cannot mark client inactive because they have audits that are not completed.",
        { type: "warning" }
      );
      return;
    }
    setClientToToggle(client);
    setTargetStatus(newStatus);
    setActiveConfirmOpen(true);
  };

  const handleConfirmToggleActive = async () => {
    if (!clientToToggle) return;
    setIsUpdatingStatus(true);
    try {
      await dataProvider.update("clients", {
        id: clientToToggle.id,
        data: { ...clientToToggle, active: targetStatus },
        previousData: clientToToggle,
      });
      notify(
        `Client "${clientToToggle.name}" marked as ${targetStatus ? "active" : "inactive"}.`,
        { type: "info" }
      );
      setActiveConfirmOpen(false);
      setClientToToggle(null);
      refetch();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.body?.message || errorObj?.message || "Failed to update client status";
      notify(msg, { type: "warning" });
    } finally {
      setIsUpdatingStatus(false);
    }
  };

  return (
    <div>
      <DirectoryHeader
        title="Clients"
        resource="clients"
        createTo="/clients/create"
        sort={{ field: "name", order: "ASC" }}
        exporter={clientsExporter}
        isPending={isPending}
        onRefresh={refetch}
      />

      <ClientGrid
        data={data}
        isPending={isPending}
        isBusinessHead={isBusinessHead}
        onOpenToggleActive={handleOpenToggleActive}
      />

      <Confirm
        isOpen={activeConfirmOpen}
        loading={isUpdatingStatus}
        title={targetStatus ? "Mark Client as Active" : "Mark Client as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active status for client "${clientToToggle?.name}"?`
            : `Are you sure you want to mark client "${clientToToggle?.name}" as inactive?`
        }
        onConfirm={handleConfirmToggleActive}
        onClose={() => setActiveConfirmOpen(false)}
      />
    </div>
  );
};
