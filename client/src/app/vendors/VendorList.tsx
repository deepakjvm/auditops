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
import { FileText, Trash2, Ban, UserCheck, UserX, Eye, Pencil } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, usePermissions, useListContext } from "ra-core";
import { vendorsExporter } from "@/lib/exportUtils";
import { Vendor } from "../types";

ModuleRegistry.registerModules([AllCommunityModule]);

const vendorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by vendor name or phone..."
    alwaysOn
    key="q"
  />,
];

interface VendorGridProps {
  isBusinessHead: boolean;
  onOpenToggleActive: (vendor: Vendor, status: boolean) => void;
  onOpenDelete: (vendor: Vendor) => void;
}

const VendorGrid = ({
  isBusinessHead,
  onOpenToggleActive,
  onOpenDelete,
}: VendorGridProps) => {
  const { data = [], isPending } = useListContext<Vendor>();
  const navigate = useNavigate();
  const { theme } = useTheme();

  const gridThemeClass =
    theme === "dark" ? "ag-theme-alpine-dark" : "ag-theme-alpine";

  const columnDefs = useMemo<ColDef<Vendor>[]>(
    () => [
      {
        field: "name",
        headerName: "Vendor Name",
        minWidth: 170,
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
        headerName: "Day Fee",
        minWidth: 110,
        valueGetter: (params) => {
          const rec = params.data;
          if (!rec) return null;
          return rec.dayFee != null ? rec.dayFee : rec.fee != null ? rec.fee : null;
        },
        cellRenderer: (params: any) => (
          <span className="text-xs font-medium">
            {params.value != null
              ? `₹${Number(params.value).toLocaleString("en-IN")}`
              : <span className="text-muted-foreground italic">—</span>}
          </span>
        ),
      },
      {
        field: "nightFee",
        headerName: "Night Fee",
        minWidth: 110,
        cellRenderer: (params: any) => (
          <span className="text-xs font-medium">
            {params.value != null
              ? `₹${Number(params.value).toLocaleString("en-IN")}`
              : <span className="text-muted-foreground italic">—</span>}
          </span>
        ),
      },
      {
        headerName: "Vendor Agents",
        minWidth: 200,
        flex: 1.5,
        sortable: false,
        filter: false,
        cellRenderer: (params: any) => {
          const variables = params.data?.variables || [];
          if (variables.length === 0) {
            return (
              <span className="text-muted-foreground text-xs italic">
                No vendor agents
              </span>
            );
          }
          const display = variables.slice(0, 3);
          const remaining = variables.length - display.length;
          return (
            <div className="flex flex-wrap items-center gap-1 py-1">
              {display.map((v: { id?: number; name: string }, i: number) => (
                <Badge
                  key={v.id ?? i}
                  variant="secondary"
                  className="text-[11px] font-normal"
                >
                  {v.name}
                </Badge>
              ))}
              {remaining > 0 && (
                <span className="text-[11px] text-muted-foreground font-medium">
                  +{remaining} more
                </span>
              )}
            </div>
          );
        },
      },
      {
        field: "lastUsedForAuditingDate",
        headerName: "Last Used",
        minWidth: 130,
        cellRenderer: (params: any) => {
          if (!params.value) {
            return <span className="text-xs text-muted-foreground italic">Never</span>;
          }
          const d = new Date(params.value);
          const formatted = isNaN(d.getTime())
            ? params.value
            : d.toLocaleDateString("en-IN", {
                day: "numeric",
                month: "short",
                year: "numeric",
              });
          return <span className="text-xs font-medium text-foreground">{formatted}</span>;
        },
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
        field: "agreementUrl",
        headerName: "Agreement",
        minWidth: 110,
        sortable: false,
        filter: false,
        cellRenderer: (params: any) => {
          if (!params.value) {
            return <span className="text-xs text-muted-foreground italic">None</span>;
          }
          return (
            <a
              href={params.value}
              target="_blank"
              rel="noopener noreferrer"
              onClick={(e) => e.stopPropagation()}
              className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
            >
              <FileText className="w-3.5 h-3.5" />
              View
            </a>
          );
        },
      },
      {
        field: "commercialUrl",
        headerName: "Commercial",
        minWidth: 110,
        sortable: false,
        filter: false,
        cellRenderer: (params: any) => {
          if (!params.value) {
            return <span className="text-xs text-muted-foreground italic">None</span>;
          }
          return (
            <a
              href={params.value}
              target="_blank"
              rel="noopener noreferrer"
              onClick={(e) => e.stopPropagation()}
              className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
            >
              <FileText className="w-3.5 h-3.5" />
              View
            </a>
          );
        },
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
                    <Link to={`/vendors/${record.id}/show`} onClick={(e) => e.stopPropagation()}>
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
                    <Link to={`/vendors/${record.id}`} onClick={(e) => e.stopPropagation()}>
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
                      Cannot delete: vendor agents have completed audits
                    </p>
                  </TooltipContent>
                </Tooltip>
              ) : (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => onOpenDelete(record)}
                  className="h-8 w-8 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                  title="Delete vendor"
                >
                  <Trash2 className="w-4 h-4" />
                </Button>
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

  const onRowDoubleClicked = (event: RowDoubleClickedEvent<Vendor>) => {
    if (event.data?.id) {
      navigate(`/vendors/${event.data.id}/show`);
    }
  };

  return (
    <div className="w-full space-y-2 mb-4">
      <div className={`w-full h-[620px] rounded-md border shadow-xs ${gridThemeClass}`}>
        <AgGridReact<Vendor>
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
        <span>Tip: Double-click any row to view full vendor profile and agents.</span>
        <span>Showing {data.length} vendor(s)</span>
      </div>
    </div>
  );
};

export const VendorList = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const refresh = useRefresh();
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";

  const [activeConfirmOpen, setActiveConfirmOpen] = useState(false);
  const [vendorToToggle, setVendorToToggle] = useState<Vendor | null>(null);
  const [targetStatus, setTargetStatus] = useState<boolean>(true);
  const [isUpdatingStatus, setIsUpdatingStatus] = useState(false);

  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [vendorToDelete, setVendorToDelete] = useState<Vendor | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const handleOpenToggleActive = (vendor: Vendor, newStatus: boolean) => {
    if (!newStatus && vendor.hasOngoingAudits) {
      notify(
        "Cannot mark vendor inactive because they are assigned to ongoing audits.",
        { type: "warning" }
      );
      return;
    }
    setVendorToToggle(vendor);
    setTargetStatus(newStatus);
    setActiveConfirmOpen(true);
  };

  const handleConfirmToggleActive = async () => {
    if (!vendorToToggle) return;
    setIsUpdatingStatus(true);
    try {
      await dataProvider.update("vendors", {
        id: vendorToToggle.id,
        data: { ...vendorToToggle, active: targetStatus },
        previousData: vendorToToggle,
      });
      notify(
        `Vendor "${vendorToToggle.name}" marked as ${targetStatus ? "active" : "inactive"}.`,
        { type: "info" }
      );
      setActiveConfirmOpen(false);
      setVendorToToggle(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.body?.message || errorObj?.message || "Failed to update vendor status";
      notify(msg, { type: "warning" });
    } finally {
      setIsUpdatingStatus(false);
    }
  };

  const handleOpenDelete = (vendor: Vendor) => {
    if (vendor.hasCompletedAudits) {
      notify("Cannot delete vendor whose agents have completed audits", {
        type: "warning",
      });
      return;
    }
    setVendorToDelete(vendor);
    setDeleteConfirmOpen(true);
  };

  const handleConfirmDelete = async () => {
    if (!vendorToDelete) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("vendors", {
        id: vendorToDelete.id,
        previousData: vendorToDelete,
      });
      notify("Vendor deleted successfully", { type: "info" });
      setDeleteConfirmOpen(false);
      setVendorToDelete(null);
      refresh();
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.message || errorObj?.body?.message || "Cannot delete vendor";
      notify(msg, { type: "warning" });
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <List
      filters={vendorFilters}
      perPage={1000}
      sort={{ field: "name", order: "ASC" }}
      pagination={false}
      exporter={vendorsExporter}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ExportButton exporter={vendorsExporter} label="Export" />
        </div>
      }
    >
      <VendorGrid
        isBusinessHead={isBusinessHead}
        onOpenToggleActive={handleOpenToggleActive}
        onOpenDelete={handleOpenDelete}
      />

      <Confirm
        isOpen={activeConfirmOpen}
        loading={isUpdatingStatus}
        title={targetStatus ? "Mark Vendor as Active" : "Mark Vendor as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active association with vendor "${vendorToToggle?.name}"?`
            : `Are you sure you want to mark vendor "${vendorToToggle?.name}" as inactive? Associated vendor agents will also become inactive for new audits.`
        }
        onConfirm={handleConfirmToggleActive}
        onClose={() => setActiveConfirmOpen(false)}
      />

      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Vendor"
        content={`Are you sure you want to delete vendor "${vendorToDelete?.name}"? All associated vendor agents will also be removed. This action cannot be undone.`}
        onConfirm={handleConfirmDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </List>
  );
};
