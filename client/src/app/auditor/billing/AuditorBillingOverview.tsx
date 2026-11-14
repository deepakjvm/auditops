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
  CheckCircle2,
  Clock,
  Eye,
  FilePlus2,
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

const AuditorBillingGrid = () => {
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
        headerName: "Billing Status",
        field: "billing.status",
        minWidth: 160,
        flex: 1.1,
        filter: "agTextColumnFilter",
        valueGetter: (params) => {
          const billing = params.data?.billing;
          if (!billing || billing.status === "NOT_SUBMITTED") return "Not Submitted";
          if (billing.status === "APPROVED") return "Approved";
          if (billing.status === "REJECTED") return "Revision Needed";
          return "Pending PM";
        },
        cellRenderer: (params: ICellRendererParams) => {
          const billing = params.data?.billing;
          if (!billing || billing.status === "NOT_SUBMITTED") {
            return (
              <Badge
                variant="outline"
                className="bg-amber-50 text-amber-700 border-amber-300 font-medium"
              >
                <FilePlus2 className="size-3 mr-1 inline" />
                Not Submitted
              </Badge>
            );
          }
          if (billing.status === "APPROVED") {
            return (
              <Badge
                variant="outline"
                className="bg-emerald-50 text-emerald-700 border-emerald-300 font-medium"
              >
                <CheckCircle2 className="size-3 mr-1 inline" />
                Approved ({formatCurrency(billing.totalAmount)})
              </Badge>
            );
          }
          if (billing.status === "REJECTED") {
            return (
              <Badge
                variant="outline"
                className="bg-rose-50 text-rose-700 border-rose-300 font-medium"
              >
                <AlertCircle className="size-3 mr-1 inline" />
                Revision Needed
              </Badge>
            );
          }
          return (
            <Badge
              variant="outline"
              className="bg-blue-50 text-blue-700 border-blue-300 font-medium"
            >
              <Clock className="size-3 mr-1 inline" />
              Pending PM ({formatCurrency(billing.totalAmount)})
            </Badge>
          );
        },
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
        minWidth: 70,
        width: 75,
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
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
                onClick={() => navigate(`/auditor/billing/${record.id}`)}
                title="View / Submit Billing"
                aria-label="View / Submit Billing"
              >
                <Eye className="size-3.5" />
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

export const AuditorBillingOverview = () => {
  return (
    <List
      resource="auditor/billing"
      disableBreadcrumb
      filter={{ billingStatus: "NON_DISPUTED" }}
      perPage={50000}
      sort={{ field: "scheduledDate", order: "DESC" }}
      pagination={false}
      disableSyncWithLocation
      filters={filters}
      title="Billing"
    >
      <AuditorBillingAggregates />
      <AuditorBillingGrid />
    </List>
  );
};
