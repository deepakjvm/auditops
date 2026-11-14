import { useMemo } from "react";
import {
  AutocompleteInput,
  List,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  AlertCircle,
  Mail,
} from "lucide-react";
import { format, parseISO } from "date-fns";
import { useListContext } from "ra-core";
import { useNavigate } from "react-router";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";

import { AuditorBillingAggregates } from "./AuditorBillingAggregates";
import { DateRangeInput } from "@/components/admin";

ModuleRegistry.registerModules([AllCommunityModule]);

const filters = [
  <SearchInput source="q" placeholder="Search store, code, client, city..." alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by client" label={false} optionText="name" />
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

const formatCurrency = (val: number | null | undefined) => {
  if (val === null || val === undefined) return "—";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};

const formatDateDisplay = (val: string | undefined | null) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

const AuditorBillingDisputedGrid = () => {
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
        headerName: "Dispute Status",
        field: "billing.disputeStatus",
        minWidth: 180,
        flex: 1.2,
        filter: "agTextColumnFilter",
        cellRenderer: (params: ICellRendererParams) => {
          const billing = params.data?.billing;
          const disputedCount = billing?.disputedItemsCount ?? 0;
          const isResponded = billing?.disputeStatus === "RESPONDED_BY_AUDITOR";
          return (
            <div className="flex flex-col gap-0.5 justify-center h-full">
              {isResponded ? (
                <Badge
                  variant="outline"
                  className="bg-blue-50 text-blue-700 border-blue-300 font-semibold gap-1 text-[11px] w-fit"
                >
                  Responded (Under PM Review)
                </Badge>
              ) : (
                <Badge
                  variant="outline"
                  className="bg-rose-50 text-rose-700 border-rose-300 font-semibold gap-1 text-[11px] w-fit"
                >
                  <AlertCircle className="size-3 text-rose-600 inline shrink-0" />
                  Disputed by PM
                </Badge>
              )}
              {disputedCount > 0 && (
                <span className="text-[10px] font-medium text-rose-600">
                  {disputedCount} bill{disputedCount !== 1 ? "s" : ""} flagged
                </span>
              )}
            </div>
          );
        },
      },
      {
        headerName: "Last Interaction",
        field: "billing.lastInteractionAt",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueGetter: (params) =>
          params.data?.billing?.lastInteractionAt || params.data?.billing?.disputedAt || null,
        valueFormatter: (params) => formatDateDisplay(params.value),
      },
      {
        headerName: "Completed date",
        field: "completed.date",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        valueGetter: (params) => params.data?.completed?.date || null,
        valueFormatter: (params) => formatDateDisplay(params.value),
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
        headerName: "Client",
        field: "store.brand.client.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.store?.brand?.client?.name || "-",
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
        headerName: "Total Claim",
        field: "billing.totalAmount",
        minWidth: 130,
        flex: 0.9,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        cellRenderer: (params: ICellRendererParams) => (
          <div className="flex flex-col justify-center h-full text-xs font-semibold text-foreground">
            <span>{formatCurrency(params.data?.billing?.totalAmount)}</span>
            <span className="text-[10px] font-normal text-muted-foreground">
              {params.data?.billing?.itemsCount ?? 0} bill
              {params.data?.billing?.itemsCount !== 1 ? "s" : ""}
            </span>
          </div>
        ),
      },
      {
        headerName: "PM Remarks / Reason",
        field: "billing.rejectionReason",
        minWidth: 160,
        flex: 1.2,
        filter: "agTextColumnFilter",
        valueGetter: (params) => params.data?.billing?.rejectionReason || "",
        cellRenderer: (params: ICellRendererParams) => {
          const reason = params.value;
          return (
            <span
              className="text-xs text-rose-700 dark:text-rose-300 italic truncate block"
              title={reason}
            >
              "{reason || "Discrepancy flagged on bills"}"
            </span>
          );
        },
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
        headerName: "Action",
        minWidth: 135,
        width: 140,
        sortable: false,
        filter: false,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams) => {
          const record = params.data;
          if (!record) return null;
          return (
            <div
              className="flex items-center justify-center h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                size="sm"
                className="bg-rose-600 hover:bg-rose-700 text-white text-xs h-7 px-2.5 gap-1.5 shadow-xs font-semibold cursor-pointer"
                onClick={() => navigate(`/auditor/billing/${record.id}`)}
              >
                <AlertCircle className="size-3.5" />
                <span>Resolve Dispute</span>
              </Button>
            </div>
          );
        },
      },
    ],
    [navigate]
  );

  return (
    <div
      className={`w-full rounded-lg border border-border shadow-2xs overflow-hidden mb-4 ${gridThemeClass}`}
      style={{ height: "600px" }}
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
          if (e.data?.id) navigate(`/auditor/billing/${e.data.id}`);
        }}
      />
    </div>
  );
};

export const AuditorBillingDisputed = () => {
  return (
    <div className="space-y-4">
      <List
        resource="auditor/billing"
        disableBreadcrumb
        filter={{ billingStatus: "DISPUTED" }}
        perPage={50000}
        sort={{ field: "billing.lastInteractionAt", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Disputed Billing"
      >
        <AuditorBillingAggregates />
        <AuditorBillingDisputedGrid />
      </List>
    </div>
  );
};
