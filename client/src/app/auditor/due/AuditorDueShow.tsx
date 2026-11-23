import * as React from "react";
import { useMemo } from "react";
import {
  AutocompleteInput,
  List,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { CalendarCheck, Camera, Eye, Mail } from "lucide-react";
import { format } from "date-fns";
import { useListContext } from "ra-core";
import { useNavigate, useParams } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { ClientAuditBreadcrumb } from "../../audits/ClientAuditBreadcrumb";
import { isDueToday } from "./dueUtils";
import { DateRangeInput } from "@/components/admin";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

ModuleRegistry.registerModules([AllCommunityModule]);

const filters = [
  <SearchInput source="q" placeholder="Search store, code..." alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by city"
      label={false}
      optionText="name"
    />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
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
];

interface AuditorDueClientGridProps {
  onSelectAudit: (id: number | string) => void;
  onExecuteAudit: (audit: any) => void;
}

const AuditorDueClientGrid = ({
  onSelectAudit,
  onExecuteAudit,
}: AuditorDueClientGridProps) => {
  const { data = [], isPending } = useListContext<any>();
  const navigate = useNavigate();
  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const defaultColDef = useMemo<ColDef>(
    () => ({
      sortable: true,
      filter: true,
      resizable: true,
    }),
    []
  );

  const columnDefs = useMemo<ColDef<any>[]>(
    () => [
      {
        headerName: "Audit #",
        field: "id",
        minWidth: 95,
        width: 100,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        pinned: "left",
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-mono text-xs">#{params.value}</span>
        ),
      },
      {
        headerName: "Status",
        field: "status",
        minWidth: 120,
        width: 130,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const todayStr = format(new Date(), "yyyy-MM-dd");
          const isToday =
            params.data?.scheduledDate === todayStr ||
            isDueToday(
              params.data?.scheduledDate,
              params.data?.status,
              params.data?.store?.shift,
              params.data?.timeFrom,
              params.data?.timeTo,
            );
          if (isToday) return "Due Today";
          return "Overdue";
        },
        cellRenderer: (params: ICellRendererParams) => {
          const val = params.value;
          if (val === "Due Today") {
            return (
              <Badge
                variant="outline"
                className="bg-amber-50 text-amber-700 border-amber-300 font-semibold"
              >
                Due Today
              </Badge>
            );
          }
          return (
            <Badge
              variant="outline"
              className="bg-rose-50 text-rose-700 border-rose-300 font-semibold"
            >
              Overdue
            </Badge>
          );
        },
      },
      {
        headerName: "Audit date",
        field: "scheduledDate",
        minWidth: 120,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueGetter: (params) => params.data?.scheduledDate || "-",
      },
      {
        headerName: "Store",
        field: "store.name",
        minWidth: 160,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.name || "-",
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-medium text-foreground truncate">{params.value}</span>
        ),
      },
      {
        headerName: "Party Code",
        field: "store.code",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.code || "-",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.city?.name || "-",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 120,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.brand?.name || "-",
      },
      {
        headerName: "Project Manager",
        field: "projectManager.name",
        minWidth: 150,
        flex: 1.0,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.projectManager?.name || "-",
        cellRenderer: (params: ICellRendererParams) => {
          const pm = params.data?.projectManager;
          if (!pm?.name) return <span className="text-muted-foreground">—</span>;
          return (
            <span className="flex items-center gap-1.5 text-xs text-muted-foreground truncate h-full">
              <span className="truncate">{pm.name}</span>
              {pm.email && (
                <a
                  href={`mailto:${pm.email}`}
                  className="text-primary hover:underline inline-flex items-center shrink-0"
                  onClick={(e) => e.stopPropagation()}
                  title={pm.email}
                >
                  <Mail className="size-3" />
                </a>
              )}
            </span>
          );
        },
      },
      {
        headerName: "Actions",
        minWidth: 110,
        width: 115,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams) => {
          const record = params.data;
          if (!record) return null;
          return (
            <div
              className="flex items-center gap-1.5 h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                size="sm"
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer"
                onClick={() => navigate(`/audits/${record.id}/selfies`)}
                title="In-out selfies"
                aria-label="In-out selfies"
              >
                <Camera className="size-3.5" />
              </Button>
              <Button
                size="sm"
                variant="default"
                className="h-7 w-7 p-0 bg-emerald-600 hover:bg-emerald-700 text-white cursor-pointer"
                onClick={() => onExecuteAudit(record)}
                title="Submit report"
                aria-label="Submit report"
              >
                <CalendarCheck className="size-3.5" />
              </Button>
              <Button
                size="sm"
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
                onClick={() => onSelectAudit(record.id)}
                title="View Details"
                aria-label="View Details"
              >
                <Eye className="size-3.5" />
              </Button>
            </div>
          );
        },
      },
    ],
    [navigate, onExecuteAudit, onSelectAudit]
  );

  return (
    <div
      className={`w-full rounded-lg border border-border shadow-2xs overflow-hidden mb-4 ${gridThemeClass}`}
      style={{ height: "550px" }}
    >
      <AgGridReact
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
        onRowDoubleClicked={(e) => {
          if (e.data?.id) onSelectAudit(e.data.id);
        }}
      />
    </div>
  );
};

export const AuditorDueShow = () => {
  const { clientId } = useParams<{ clientId: string }>();
  const [selectedAuditId, setSelectedAuditId] = React.useState<
    number | string | null
  >(null);
  const [executingAudit, setExecutingAudit] = React.useState<any | null>(null);

  return (
    <div className="space-y-4">
      <ClientAuditBreadcrumb
        clientId={clientId}
        parentTitle="Running audits"
        parentPath="/auditor/due"
      />

      <Show
        id={clientId}
        resource="clients"
        actions={false}
        disableAuthentication
      >
        <div className="bg-card p-4 rounded-lg border shadow-xs space-y-2">
          <RecordField
            source="name"
            label="Client"
            className="font-semibold text-lg"
          />
          <div className="flex gap-6 text-sm text-muted-foreground">
            <RecordField
              label="Regional business manager"
              source="regionalBizMgr"
            />
            <RecordField source="rbmNum" label="RBM phone no." />
          </div>
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        pagination={false}
        perPage={50000}
        resource={`auditor/due/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Running audits for client"
      >
        <AuditorDueClientGrid
          onSelectAudit={setSelectedAuditId}
          onExecuteAudit={setExecutingAudit}
        />
      </List>

      <AuditExecutionModal
        audit={executingAudit}
        isOpen={!!executingAudit}
        onClose={() => setExecutingAudit(null)}
        onCompleted={() => {
          setExecutingAudit(null);
          window.location.reload();
        }}
      />

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
        canReschedule={false}
      />
    </div>
  );
};
