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
import { UserCheck, UserX } from "lucide-react";
import { useDataProvider, useNotify, useRefresh, usePermissions } from "ra-core";
import { Client } from "../types";

const clientFilters = [
  <SearchInput
    source="q"
    placeholder="Search by client or manager..."
    alwaysOn
    key="q"
  />,
];

export const ClientList = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const refresh = useRefresh();
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";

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
      refresh();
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
    <List
      filters={clientFilters}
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
          <DataTable.Col source="name" label="Client Name" />
          <DataTable.Col
            source="regionalBizMgr"
            label="Regional Business Manager"
          />
          <DataTable.Col source="rbmNum" label="Phone No." />
          <DataTable.Col
            label="Brands"
            render={(record: Client) => {
              const brands = record?.brands || [];
              if (brands.length === 0) {
                return (
                  <span className="text-muted-foreground text-xs italic">
                    No brands
                  </span>
                );
              }
              return (
                <div className="flex flex-wrap gap-1.5 max-w-sm py-1">
                  {brands.map((b: { id?: number; name: string }, i: number) => (
                    <Badge
                      key={b.id ?? i}
                      variant="secondary"
                      className="text-xs font-normal"
                    >
                      {b.name}
                    </Badge>
                  ))}
                </div>
              );
            }}
          />
          <DataTable.Col
            source="active"
            label="Status"
            render={(record: Client) =>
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
            render={(record: Client) => (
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
                          Cannot mark inactive: audits for this client are still not completed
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
              </div>
            )}
          />
        </DataTable>
        <ListPagination className="justify-start mt-2" />
      </div>

      <Confirm
        isOpen={activeConfirmOpen}
        loading={isUpdatingStatus}
        title={targetStatus ? "Mark Client as Active" : "Mark Client as Inactive"}
        content={
          targetStatus
            ? `Are you sure you want to restore active association with client "${clientToToggle?.name}"?`
            : `Are you sure you want to mark client "${clientToToggle?.name}" as inactive? The company will no longer maintain active association with this client.`
        }
        onConfirm={handleConfirmToggleActive}
        onClose={() => setActiveConfirmOpen(false)}
      />
    </List>
  );
};
