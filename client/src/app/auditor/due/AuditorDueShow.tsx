import * as React from "react";
import { useMemo, useState } from "react";
import { RecordField, Show } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Button } from "@/components/ui/button";
import { CalendarCheck, Camera, Eye, Mail } from "lucide-react";
import { useGetList } from "ra-core";
import { useNavigate, useParams } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { AuditorFilterBar } from "../AuditorFilterBar";
import { ClientAuditBreadcrumb } from "../../audits/ClientAuditBreadcrumb";
import { agDateFilterParams } from "@/lib/agGridDateFilter";
import {
  getAuditBrandName,
  getAuditCityName,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

ModuleRegistry.registerModules([AllCommunityModule]);

interface AuditorDueClientGridProps {
  data: any[];
  isPending: boolean;
  onSelectAudit: (id: number | string) => void;
  onExecuteAudit: (audit: any) => void;
}

const AuditorDueClientGrid = ({
  data,
  isPending,
  onSelectAudit,
  onExecuteAudit,
}: AuditorDueClientGridProps) => {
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
          <span className="font-mono text-xs">{params.value}</span>
        ),
      },
      {
        headerName: "Audit date",
        field: "scheduledDate",
        minWidth: 120,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueGetter: (params) => params.data?.scheduledDate || "-",
      },
      {
        headerName: "Store",
        field: "store.name",
        minWidth: 160,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditLocationName(params.data) || "-",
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
        valueGetter: (params) => getAuditLocationCode(params.data) || "-",
      },
      {
        headerName: "City",
        field: "store.city.name",
        minWidth: 110,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditCityName(params.data) || "-",
      },
      {
        headerName: "Brand",
        field: "store.brand.name",
        minWidth: 120,
        flex: 0.8,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditBrandName(params.data) || "-",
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
        minWidth: 130,
        width: 140,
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
  const [filterValues, setFilterValues] = useState<Record<string, any>>({});

  const { data = [], isPending } = useGetList<any>(
    `auditor/due/forClient/${clientId}`,
    {
      pagination: { page: 1, perPage: 500 },
      sort: { field: "scheduledDate", order: "ASC" },
      filter: filterValues,
    }
  );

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

      <div className="space-y-4">
        <h2 className="text-2xl font-bold tracking-tight my-2">
          Running audits for client
        </h2>
        <AuditorFilterBar filterValues={filterValues} onChange={setFilterValues} />
        <AuditorDueClientGrid
          data={data}
          isPending={isPending}
          onSelectAudit={setSelectedAuditId}
          onExecuteAudit={setExecutingAudit}
        />
      </div>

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
