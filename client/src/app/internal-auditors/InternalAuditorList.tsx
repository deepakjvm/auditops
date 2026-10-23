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
import { UserCheck, UserX } from "lucide-react";
import { useDataProvider, useNotify, useRefresh } from "ra-core";
import { InternalAuditor } from "../types";

const internalAuditorFilters = [
  <SearchInput
    source="q"
    placeholder="Search by name, code, phone, or location..."
    alwaysOn
    key="q"
  />,
];

export const InternalAuditorList = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const refresh = useRefresh();

  const [confirmOpen, setConfirmOpen] = useState(false);
  const [targetAuditor, setTargetAuditor] = useState<InternalAuditor | null>(null);
  const [targetStatus, setTargetStatus] = useState<boolean>(true);
  const [isUpdating, setIsUpdating] = useState(false);

  const handleOpenToggle = (auditor: InternalAuditor, newStatus: boolean) => {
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
    if (!targetAuditor) return;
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
          <DataTable.Col source="location" label="Location" />
          <DataTable.Col
            source="vehicle"
            label="Vehicle"
            render={(record: InternalAuditor) =>
              record?.vehicle ? (
                <Badge variant="secondary" className="text-xs">
                  {record.vehicle}
                </Badge>
              ) : (
                <span className="text-muted-foreground text-xs">-</span>
              )
            }
          />
          <DataTable.Col
            source="active"
            label="Status"
            render={(record: InternalAuditor) =>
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
            render={(record: InternalAuditor) => (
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
                        Cannot mark inactive: assigned to ongoing audits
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
              </div>
            )}
          />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>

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
