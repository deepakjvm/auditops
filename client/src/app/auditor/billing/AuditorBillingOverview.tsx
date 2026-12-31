import { useCallback, useMemo, useState } from "react";
import { useGetList } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { useTheme } from "@/components/admin/use-theme";
import { Button } from "@/components/ui/button";
import { FilePenLine, FilePlus2, Loader2, ReceiptText } from "lucide-react";
import { format, parseISO } from "date-fns";
import { useNavigate } from "react-router";
import { toast } from "sonner";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
  SelectionChangedEvent,
} from "ag-grid-community";

import { agDateFilterParams } from "@/lib/agGridDateFilter";
import {
  getAuditBrandName,
  getAuditCityName,
  getAuditClientName,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";
import { apiUrl, httpClient } from "../../dataProvider";

ModuleRegistry.registerModules([AllCommunityModule]);

const formatDateDisplay = (val: string | undefined | null) => {
  if (!val) return "—";
  try {
    return format(parseISO(val), "dd MMM yyyy");
  } catch {
    return String(val);
  }
};

const AuditorBillingGrid = ({
  data,
  isPending,
  onSelectionChange,
}: {
  data: any[];
  isPending: boolean;
  onSelectionChange: (rows: any[]) => void;
}) => {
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

  const openBillingForRow = useCallback(
    (record: any) => {
      if (!record) return;
      if (record.billing?.id) {
        navigate(`/auditor/billing/requests/${record.billing.id}`);
      } else {
        navigate(`/auditor/billing/${record.id}`);
      }
    },
    [navigate]
  );

  const columnDefs = useMemo<ColDef<any>[]>(
    () => [
      {
        headerName: "Audit ID",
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
        headerName: "Billing ID",
        field: "billing.id",
        minWidth: 105,
        width: 110,
        type: "numericColumn",
        filter: "agNumberColumnFilter",
        valueGetter: (params) => params.data?.billing?.id ?? null,
        cellRenderer: (params: ICellRendererParams) =>
          params.value != null ? (
            <span className="font-mono text-xs">{params.value}</span>
          ) : (
            <span className="text-muted-foreground">—</span>
          ),
      },
      {
        headerName: "Audit date",
        field: "scheduledDate",
        minWidth: 130,
        flex: 0.9,
        filter: "agDateColumnFilter",
        filterParams: agDateFilterParams,
        valueGetter: (params) => params.data?.scheduledDate || null,
        valueFormatter: (params) => formatDateDisplay(params.value),
      },
      {
        headerName: "Party name",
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
        headerName: "Client",
        field: "store.brand.client.name",
        minWidth: 130,
        flex: 0.9,
        filter: "agTextColumnFilter",
        valueGetter: (params) => getAuditClientName(params.data) || "-",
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
          const billingId = record.billing?.id;
          const isDraft =
            billingId != null &&
            String(record.billing?.status || "").toUpperCase() === "DRAFT";
          const label = isDraft
            ? "Open draft billing"
            : billingId != null
              ? "Open billing"
              : "Create billing";
          return (
            <div
              className="flex items-center justify-center h-full"
              onClick={(e) => e.stopPropagation()}
            >
              <Button
                size="sm"
                variant="outline"
                className="h-7 w-7 p-0 cursor-pointer text-muted-foreground hover:text-foreground"
                onClick={() => openBillingForRow(record)}
                title={label}
                aria-label={label}
              >
                {isDraft ? (
                  <FilePenLine className="size-3.5" />
                ) : billingId != null ? (
                  <ReceiptText className="size-3.5" />
                ) : (
                  <FilePlus2 className="size-3.5" />
                )}
              </Button>
            </div>
          );
        },
      },
    ],
    [openBillingForRow]
  );

  const handleSelectionChanged = useCallback(
    (event: SelectionChangedEvent<any>) => {
      onSelectionChange(event.api.getSelectedRows());
    },
    [onSelectionChange]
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
        rowSelection={{
          mode: "multiRow",
          headerCheckbox: true,
          checkboxes: true,
          enableClickSelection: false,
        }}
        selectionColumnDef={{
          width: 48,
          maxWidth: 48,
          pinned: "left",
          sortable: false,
          resizable: false,
          suppressHeaderMenuButton: true,
        }}
        getRowId={(params) => String(params.data.id)}
        onSelectionChanged={handleSelectionChanged}
        suppressCellFocus={true}
        pagination={true}
        paginationPageSize={25}
        paginationPageSizeSelector={[10, 25, 50, 100]}
        enableCellTextSelection={true}
        animateRows={true}
        loading={isPending}
        onRowDoubleClicked={(e) => {
          if (e.data) openBillingForRow(e.data);
        }}
      />
    </div>
  );
};

export const AuditorBillingOverview = () => {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [selectedRows, setSelectedRows] = useState<any[]>([]);
  const [isCreating, setIsCreating] = useState(false);

  const { data = [], isPending } = useGetList<any>("auditor/billing", {
    pagination: { page: 1, perPage: 500 },
    sort: { field: "scheduledDate", order: "DESC" },
    filter: { billingStatus: "NON_IN_REVIEW" },
  });

  const hasDraftSelected = useMemo(
    () =>
      selectedRows.some(
        (r) =>
          r?.billing?.id != null &&
          String(r.billing.status || "").toUpperCase() === "DRAFT"
      ),
    [selectedRows]
  );

  const hasExistingNonDraftSelected = useMemo(
    () =>
      selectedRows.some(
        (r) =>
          r?.billing?.id != null &&
          String(r.billing.status || "").toUpperCase() !== "DRAFT"
      ),
    [selectedRows]
  );

  const isBulkDisabled =
    selectedRows.length === 0 ||
    hasDraftSelected ||
    hasExistingNonDraftSelected ||
    isCreating;

  const bulkTooltip = hasDraftSelected
    ? "An audit has draft billing data"
    : hasExistingNonDraftSelected
      ? "An audit already has submitted billing data"
      : undefined;

  const handleBulkSubmitBilling = async () => {
    if (isBulkDisabled) return;
    setIsCreating(true);
    try {
      const { json } = await httpClient(`${apiUrl}/auditor/billing/draft`, {
        method: "POST",
        body: JSON.stringify({
          auditIds: selectedRows.map((r) => r.id),
        }),
      });
      await queryClient.invalidateQueries({ queryKey: ["auditor/billing"] });
      navigate(`/auditor/billing/requests/${json.id}`);
    } catch (err: any) {
      toast.error(err?.message || "Failed to create billing request.");
    } finally {
      setIsCreating(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-2xl font-bold tracking-tight my-2">Billing</h2>
        {selectedRows.length > 0 && (
          <span title={bulkTooltip} className="inline-flex">
            <Button
              type="button"
              onClick={handleBulkSubmitBilling}
              disabled={isBulkDisabled}
              className="gap-2 cursor-pointer"
            >
              {isCreating ? (
                <Loader2 className="size-4 animate-spin" />
              ) : (
                <ReceiptText className="size-4" />
              )}
              <span>
                Submit billing ({selectedRows.length})
              </span>
            </Button>
          </span>
        )}
      </div>
      <AuditorBillingGrid
        data={data}
        isPending={isPending}
        onSelectionChange={setSelectedRows}
      />
    </div>
  );
};
