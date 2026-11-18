import { useState } from "react";
import {
  DataTable,
  ExportButton,
  List,
  ListPagination,
  CreateButton,
  SearchInput,
  EditButton,
  ShowButton,
} from "@/components/admin";
import { Confirm } from "@/components/admin/confirm";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { FileText, Trash2, Ban, UserCheck, UserX } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, usePermissions } from "ra-core";
import { Vendor } from "../types";

const vendorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by vendor name or phone..."
    alwaysOn
    key="q"
  />,
];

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
        <DataTable rowClick="show">
          <DataTable.Col source="name" label="Vendor Name" />
          <DataTable.Col
            source="phoneNum"
            label="Phone No."
            render={(record: Vendor) => (
              <span className="text-xs">
                {record?.phoneNum ? (
                  <a
                    href={`tel:${record.phoneNum}`}
                    onClick={(e) => e.stopPropagation()}
                    className="hover:underline text-foreground"
                  >
                    {record.phoneNum}
                  </a>
                ) : (
                  <span className="text-muted-foreground italic">None</span>
                )}
              </span>
            )}
          />
          <DataTable.Col
            label="Day Fee"
            render={(record: Vendor) => (
              <span className="text-xs font-medium">
                {record?.dayFee != null
                  ? `₹${Number(record.dayFee).toLocaleString("en-IN")}`
                  : record?.fee != null
                  ? `₹${Number(record.fee).toLocaleString("en-IN")}`
                  : <span className="text-muted-foreground italic">-</span>}
              </span>
            )}
          />
          <DataTable.Col
            label="Night Fee"
            render={(record: Vendor) => (
              <span className="text-xs font-medium">
                {record?.nightFee != null
                  ? `₹${Number(record.nightFee).toLocaleString("en-IN")}`
                  : <span className="text-muted-foreground italic">-</span>}
              </span>
            )}
          />
          <DataTable.Col
            label="Vendor Agents"
            render={(record: Vendor) => {
              const variables = record?.variables || [];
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
                <div className="flex flex-wrap items-center gap-1.5 max-w-sm py-1">
                  {display.map(
                    (v: { id?: number; name: string }, i: number) => (
                      <Badge
                        key={v.id ?? i}
                        variant="secondary"
                        className="text-xs font-normal"
                      >
                        {v.name}
                      </Badge>
                    )
                  )}
                  {remaining > 0 && (
                    <span className="text-xs text-muted-foreground font-medium">
                      +{remaining} more
                    </span>
                  )}
                </div>
              );
            }}
          />
          <DataTable.Col
            label="Last Used for Auditing"
            render={(record: Vendor) => {
              if (!record?.lastUsedForAuditingDate) {
                return (
                  <span className="text-xs text-muted-foreground italic">
                    Never
                  </span>
                );
              }
              const d = new Date(record.lastUsedForAuditingDate);
              const dateFormatted = isNaN(d.getTime())
                ? record.lastUsedForAuditingDate
                : d.toLocaleDateString("en-IN", {
                    day: "numeric",
                    month: "short",
                    year: "numeric",
                  });
              return (
                <span className="text-xs font-medium text-foreground">
                  {dateFormatted}
                </span>
              );
            }}
          />
          <DataTable.Col
            label="Created By"
            render={(record: Vendor) => {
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
            render={(record: Vendor) => {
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
            label="Agreement"
            render={(record: Vendor) => {
              if (!record?.agreementUrl) {
                return (
                  <span className="text-xs text-muted-foreground italic">
                    None
                  </span>
                );
              }
              return (
                <a
                  href={record.agreementUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={(e) => e.stopPropagation()}
                  className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
                >
                  <FileText className="w-3.5 h-3.5" />
                  View
                </a>
              );
            }}
          />
          <DataTable.Col
            label="Commercial"
            render={(record: Vendor) => {
              if (!record?.commercialUrl) {
                return (
                  <span className="text-xs text-muted-foreground italic">
                    None
                  </span>
                );
              }
              return (
                <a
                  href={record.commercialUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={(e) => e.stopPropagation()}
                  className="inline-flex items-center gap-1 text-xs text-primary hover:underline font-medium"
                >
                  <FileText className="w-3.5 h-3.5" />
                  View
                </a>
              );
            }}
          />
          <DataTable.Col
            source="active"
            label="Status"
            render={(record: Vendor) =>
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
            render={(record: Vendor) => (
              <div
                className="flex items-center justify-end gap-1"
                onClick={(e) => e.stopPropagation()}
              >
                <ShowButton record={record} />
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
                    onClick={() => handleOpenDelete(record)}
                    className="h-8 w-8 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                    title="Delete vendor"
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
