import {
  AutocompleteInput,
  DataTable,
  EditButton,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";

import { useCallback, useState } from "react";
import {
  matchPath,
  useLocation,
  useParams,
  useNavigate,
} from "react-router";
import { Clock, UserPlus, X } from "lucide-react";
import { format } from "date-fns";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { formatStockistType } from "@/lib/formatters";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { BulkCancelButton } from "../audits/BulkCancelButton";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";
import { getScheduledDaysDiff, isTomorrowOrDayAfter } from "./scheduledUtils";
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";

import { AssignAuditors } from "./AssignAuditors";
import { DateRangeInput } from "./DateRangeInput";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    dateRestriction="future"
    format={(v: any) => {
      if (v) {
        return {
          from: v.from ? new Date(v.from) : undefined,
          to: v.to ? new Date(v.to) : undefined,
        };
      }
    }}
    parse={(v: any) => {
      if (!v || (!v.from && !v.to)) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const ScheduledShow = () => {
  const { clientId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const match =
    matchPath(
      "/audits/unassigned/forClient/:clientId/assignAuditors",
      location.pathname,
    ) ||
    matchPath(
      "/audits/scheduled/forClient/:clientId/assignAuditors",
      location.pathname,
    );

  const handleClose = useCallback(() => {
    navigate(`/audits/unassigned/forClient/${clientId}`);
  }, [navigate, clientId]);

  return (
    <div>
      <ClientAuditBreadcrumb
        parentPath="/audits/unassigned"
        parentTitle="Unassigned audits"
        clientId={clientId}
      />

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-4 mb-4">
          <RecordField label="Client" source="name" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField label="RBM phone no." source="rbmNum" />
        </div>
      </Show>

      <List
        resource="audits/unassigned"
        disableBreadcrumb
        disableSyncWithLocation
        filter={{ clientId }}
        filters={filters}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Unassigned audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              bulkActionButtons={
                <div className="flex items-center gap-2">
                  <Button
                    variant="outline"
                    onClick={() => {
                      navigate(`/audits/unassigned/forClient/${clientId}/assignAuditors`);
                    }}
                    className="cursor-pointer"
                  >
                    <UserPlus />
                    {"Assign auditors"}
                  </Button>
                  <BulkCancelButton type="audit" />
                </div>
              }
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
              rowClassName={(record: any) =>
                isTomorrowOrDayAfter(record?.scheduledDate)
                  ? "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10] dark:hover:bg-amber-500/[0.16] transition-colors"
                  : undefined
              }
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col
                label="Stockist type"
                source="store.stockistType"
                render={(record: any) =>
                  formatStockistType(record?.store?.stockistType)
                }
              />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Zone" source="store.city.zone" />
              <DataTable.Col
                label="Audit date"
                source="scheduledDate"
                render={(record: any) => {
                  const diff = getScheduledDaysDiff(record?.scheduledDate);
                  if (diff === 1 || diff === 2) {
                    return (
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-amber-900 dark:text-amber-200">
                          {record.scheduledDate}
                        </span>
                        <Badge
                          variant="outline"
                          className="bg-amber-50 text-amber-800 border-amber-300 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium gap-1 shrink-0"
                        >
                          <Clock className="size-3 text-amber-600 dark:text-amber-400" />
                          <span>{diff === 1 ? "Tomorrow" : "Day after tomorrow"}</span>
                        </Badge>
                      </div>
                    );
                  }
                  return <span>{record?.scheduledDate}</span>;
                }}
              />
              <DataTable.Col
                label="Actions"
                className="text-right"
                render={(record) => (
                  <div
                    className="flex items-center justify-end gap-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <EditButton record={record} />
                  </div>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
        </div>
      </List>

      <SidebarProvider
        open={!!match}
        style={{
          // @ts-ignore
          "--sidebar-width": "25rem",
          "--sidebar-width-mobile": "20rem",
        }}
        className="min-h-0 h-auto"
      >
        <Sidebar collapsible="offcanvas" variant="sidebar" side="right">
          {!!match && (
            <>
              <SidebarHeader>
                <h3 className="flex justify-between items-center text-lg font-semibold mb-1 ml-1">
                  {"Assign auditors"}
                  <Button
                    variant="ghost"
                    size="icon"
                    onClick={handleClose}
                    className="cursor-pointer"
                  >
                    <X className="h-4 w-4" />
                  </Button>
                </h3>
              </SidebarHeader>
              <SidebarContent className="px-4 pt-1 pb-4">
                <AssignAuditors
                  redirectLocation="forClient"
                  onCancel={handleClose}
                />
              </SidebarContent>
            </>
          )}
        </Sidebar>
      </SidebarProvider>
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </div>
  );
};
