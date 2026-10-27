import { useCallback, useEffect, useMemo, useState } from "react";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  FileSpreadsheet,
  Filter,
  Loader2,
  RefreshCw,
  Sparkles,
  ChevronDown,
  ChevronUp,
} from "lucide-react";
import { apiUrl } from "../dataProvider";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";

// Register AG Grid Community Modules
ModuleRegistry.registerModules([AllCommunityModule]);

export interface AuditCellError {
  rowIndex: number;
  rowNumber: number;
  field: string;
  columnHeader: string;
  message: string;
  rawValue?: string;
  suggestions?: string[];
}

export interface AuditModification {
  rowIndex: number;
  rowNumber: number;
  field: string;
  columnHeader: string;
  originalValue: string;
  modifiedValue: string;
  reason: string;
}

export interface AuditsValidationResponse {
  valid: boolean;
  totalRows: number;
  errorCount: number;
  fileErrors: string[];
  errors: AuditCellError[];
  modifications?: AuditModification[];
  rows: Record<string, unknown>[];
  columns: string[];
}

interface AuditsFilePreviewProps {
  file: File | null;
  clientId?: number | string | null;
  clientName?: string | null;
  onValidationChange?: (isValid: boolean | null, errorCount: number) => void;
}

export const AuditsFilePreview = ({
  file,
  clientId,
  clientName,
  onValidationChange,
}: AuditsFilePreviewProps) => {
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<AuditsValidationResponse | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [filterErrorsOnly, setFilterErrorsOnly] = useState(false);
  const [showErrorDrawer, setShowErrorDrawer] = useState(true);
  const [showModificationsDrawer, setShowModificationsDrawer] = useState(true);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const validateFile = useCallback(async () => {
    if (!file) {
      setResult(null);
      setErrorMsg(null);
      onValidationChange?.(null, 0);
      return;
    }

    setLoading(true);
    setErrorMsg(null);

    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const formData = new FormData();
      formData.append("auditsFile", file);
      if (clientId) {
        formData.append("clientId", String(clientId));
      }
      if (clientName) {
        formData.append("client", clientName);
      }

      const res = await fetch(`${apiUrl}/proformas/validate-audits`, {
        method: "POST",
        headers,
        body: formData,
      });

      if (!res.ok) {
        const text = await res.text();
        throw new Error(text || `Validation failed with status ${res.status}`);
      }

      const data: AuditsValidationResponse = await res.json();
      setResult(data);
      onValidationChange?.(data.valid, data.errorCount);
    } catch (err: unknown) {
      console.error("Failed to validate audits file:", err);
      const message =
        err instanceof Error
          ? err.message
          : "Failed to validate audit file. Please check server connection.";
      setErrorMsg(message);
      onValidationChange?.(false, 1);
    } finally {
      setLoading(false);
    }
  }, [file, clientId, clientName, onValidationChange]);

  useEffect(() => {
    validateFile();
  }, [validateFile]);

  // Define AG Grid Column Definitions
  const columnDefs = useMemo<ColDef[]>(() => {
    const baseCols: ColDef[] = [
      {
        headerName: "#",
        field: "_rowNumber",
        width: 80,
        pinned: "left",
        sortable: true,
        cellRenderer: (params: ICellRendererParams) => {
          const hasError = params.data?._hasError;
          return (
            <div className="flex items-center gap-1.5 font-mono text-xs font-semibold">
              {hasError ? (
                <AlertCircle className="w-3.5 h-3.5 text-destructive shrink-0" />
              ) : (
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400 shrink-0" />
              )}
              <span>{params.value}</span>
            </div>
          );
        },
      },
      {
        headerName: "Type (Warehouse, Store, ...)*",
        field: "storeType",
        minWidth: 130,
      },
      {
        headerName: "Brand*",
        field: "brand",
        minWidth: 130,
      },
      {
        headerName: "City*",
        field: "city",
        minWidth: 130,
      },
      {
        headerName: "Shift*",
        field: "shift",
        minWidth: 110,
      },
      {
        headerName: "Party name",
        field: "store",
        minWidth: 140,
      },
      {
        headerName: "Party Code",
        field: "storeCode",
        minWidth: 140,
      },
      {
        headerName: "Phone",
        field: "phone",
        minWidth: 130,
      },
      {
        headerName: "Email",
        field: "email",
        minWidth: 160,
      },
      {
        headerName: "Super/Sub-stockist (Warehouse)",
        field: "stockistType",
        minWidth: 140,
      },
      {
        headerName: "Address",
        field: "address",
        minWidth: 180,
      },
      {
        headerName: "SOH",
        field: "soh",
        minWidth: 100,
      },
      {
        headerName: "Stock Value",
        field: "stockValue",
        minWidth: 120,
      },
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        minWidth: 140,
      },
      {
        headerName: "From Time",
        field: "fromTime",
        minWidth: 120,
      },
      {
        headerName: "To Time",
        field: "toTime",
        minWidth: 120,
      },
      {
        headerName: "Internal Team",
        field: "internalTeam",
        minWidth: 160,
      },
      {
        headerName: "Vendor",
        field: "vendor",
        minWidth: 140,
      },
      {
        headerName: "Vendor Phone No.s",
        field: "vendorPhone",
        minWidth: 150,
      },
      {
        headerName: "Vendor Fee",
        field: "vendorFee",
        minWidth: 120,
      },
      {
        headerName: "Vendor Agents",
        field: "vendorAgents",
        minWidth: 140,
      },
      {
        headerName: "Vendor Agent Phone No.s",
        field: "vendorAgentPhone",
        minWidth: 170,
      },
      {
        headerName: "Freelancers",
        field: "freelancers",
        minWidth: 140,
      },
      {
        headerName: "Freelancers Phone No.s",
        field: "freelancersPhone",
        minWidth: 160,
      },
      {
        headerName: "Freelancers Fee",
        field: "freelancersFee",
        minWidth: 130,
      },
    ];

    // If file has legacy format columns, adjust accordingly
    if (result && result.columns.includes("clientName")) {
      return [
        baseCols[0], // # row number
        { headerName: "Party name", field: "store", minWidth: 140 },
        { headerName: "Party Code*", field: "storeCode", minWidth: 140 },
        { headerName: "Phone", field: "phone", minWidth: 130 },
        { headerName: "Email", field: "email", minWidth: 160 },
        { headerName: "Stockist Type", field: "stockistType", minWidth: 140 },
        { headerName: "City*", field: "city", minWidth: 130 },
        { headerName: "Client RBM", field: "clientRbm", minWidth: 140 },
        { headerName: "RBM No.", field: "clientRbmNum", minWidth: 130 },
        { headerName: "Client Name", field: "clientName", minWidth: 150 },
        { headerName: "Address*", field: "address", minWidth: 180 },
      ];
    }

    return baseCols;
  }, [result]);

  const defaultColDef = useMemo<ColDef>(() => {
    return {
      sortable: true,
      filter: true,
      resizable: true,
      flex: 1,
      minWidth: 110,
      cellClassRules: {
        "cell-has-error": (params) => {
          const field = (params.colDef as ColDef)?.field;
          return Boolean(field && params.data?._errors?.[field]);
        },
        "cell-has-modification": (params) => {
          const field = (params.colDef as ColDef)?.field;
          return Boolean(
            field &&
              !params.data?._errors?.[field] &&
              params.data?._modifications?.[field]
          );
        },
      },
      tooltipValueGetter: (params) => {
        const field = (params.colDef as ColDef)?.field;
        const err = field ? params.data?._errors?.[field] : undefined;
        if (err) {
          return `⚠️ Error: ${err}`;
        }
        const mod = field ? params.data?._modifications?.[field] : undefined;
        if (mod) {
          return `✨ Auto-modified: was "${mod.originalValue}" → "${mod.modifiedValue}" (${mod.reason})`;
        }
        return params.value != null ? String(params.value) : "";
      },
      cellRenderer: (params: ICellRendererParams) => {
        const field = (params.colDef as ColDef)?.field || "";
        const err = params.data?._errors?.[field];
        const mod = params.data?._modifications?.[field];
        const val = params.value != null ? String(params.value) : "";

        if (err) {
          return (
            <div
              className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
              title={err}
            >
              <span className="truncate font-medium">
                {val.trim() !== "" ? (
                  val
                ) : (
                  <span className="italic opacity-60 text-xs">(Empty)</span>
                )}
              </span>
              <AlertCircle className="w-3.5 h-3.5 text-destructive shrink-0" />
            </div>
          );
        }

        if (mod) {
          return (
            <div
              className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
              title={`Auto-modified from "${mod.originalValue}": ${mod.reason}`}
            >
              <span className="truncate font-medium text-foreground">{val}</span>
              <Badge
                variant="outline"
                className="text-[10px] px-1 py-0 h-4 border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 font-normal shrink-0 flex items-center gap-0.5"
              >
                <Sparkles className="w-2.5 h-2.5 text-amber-500 shrink-0" />
                <span className="truncate max-w-[120px]">was: {mod.originalValue}</span>
              </Badge>
            </div>
          );
        }

        return <span className="truncate">{val}</span>;
      },
    };
  }, []);

  const rowData = useMemo(() => {
    if (!result?.rows) return [];
    if (filterErrorsOnly) {
      return result.rows.filter((r) => r._hasError);
    }
    return result.rows;
  }, [result, filterErrorsOnly]);

  if (!file) {
    return null;
  }

  const rowsWithErrorsCount = result?.rows
    ? result.rows.filter((r) => r._hasError).length
    : 0;

  return (
    <div className="flex flex-col gap-3 rounded-lg border bg-card p-4 shadow-xs mt-2 w-full">
      {/* Header bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 pb-2 border-b">
        <div className="flex items-center gap-2">
          <FileSpreadsheet className="h-5 w-5 text-primary shrink-0" />
          <div>
            <div className="text-sm font-semibold text-foreground flex items-center gap-2">
              <span>Audits File Tabular Preview</span>
              <span className="text-xs font-normal text-muted-foreground">
                ({file.name} — {(file.size / 1024).toFixed(1)} KB)
              </span>
            </div>
            <div className="text-xs text-muted-foreground">
              Review table contents and verify mistakes before submitting
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2">
          {loading ? (
            <Badge variant="outline" className="flex items-center gap-1.5 py-1">
              <Loader2 className="h-3.5 w-3.5 animate-spin text-primary" />
              <span>Validating file...</span>
            </Badge>
          ) : result ? (
            result.valid ? (
              <Badge className="bg-emerald-600 dark:bg-emerald-700 text-white flex items-center gap-1.5 py-1">
                <CheckCircle2 className="h-3.5 w-3.5" />
                <span>All {result.totalRows} rows valid</span>
              </Badge>
            ) : (
              <Badge variant="destructive" className="flex items-center gap-1.5 py-1 font-semibold">
                <AlertTriangle className="h-3.5 w-3.5" />
                <span>
                  {result.errorCount} problem{result.errorCount > 1 ? "s" : ""}{" "}
                  in {rowsWithErrorsCount} row{rowsWithErrorsCount > 1 ? "s" : ""}
                </span>
              </Badge>
            )
          ) : null}

          {/* Filter toggle */}
          {result && result.errorCount > 0 && (
            <Button
              type="button"
              variant={filterErrorsOnly ? "destructive" : "outline"}
              size="sm"
              onClick={() => setFilterErrorsOnly(!filterErrorsOnly)}
              className="h-8 text-xs gap-1.5 cursor-pointer"
            >
              <Filter className="h-3.5 w-3.5" />
              {filterErrorsOnly
                ? `Showing Errors Only (${rowsWithErrorsCount})`
                : `Filter to Errors (${rowsWithErrorsCount})`}
            </Button>
          )}

          {/* Revalidate button */}
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={validateFile}
            disabled={loading}
            className="h-8 text-xs gap-1.5 cursor-pointer"
            title="Re-run validation"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            Re-validate
          </Button>
        </div>
      </div>

      {/* General error / file structure alert */}
      {errorMsg && (
        <Alert variant="destructive">
          <AlertCircle className="h-4 w-4" />
          <AlertTitle>Validation Error</AlertTitle>
          <AlertDescription>{errorMsg}</AlertDescription>
        </Alert>
      )}

      {result?.fileErrors && result.fileErrors.length > 0 && (
        <Alert variant="destructive">
          <AlertCircle className="h-4 w-4" />
          <AlertTitle>File Structure Mistakes Found</AlertTitle>
          <AlertDescription>
            <ul className="list-disc pl-4 space-y-0.5 mt-1">
              {result.fileErrors.map((fe, i) => (
                <li key={i}>{fe}</li>
              ))}
            </ul>
          </AlertDescription>
        </Alert>
      )}

      {/* AG Grid Visual Table */}
      <div className="relative rounded-md border overflow-hidden">
        {loading && (
          <div className="absolute inset-0 bg-background/60 z-10 flex items-center justify-center backdrop-blur-xs">
            <div className="flex flex-col items-center gap-2 p-4 bg-card rounded-lg shadow-md border">
              <Loader2 className="h-6 w-6 animate-spin text-primary" />
              <span className="text-xs font-medium text-foreground">
                Analyzing audit rows & validating data...
              </span>
            </div>
          </div>
        )}

        <div className={`${gridThemeClass} w-full h-[400px]`}>
          <AgGridReact
            rowData={rowData}
            columnDefs={columnDefs}
            defaultColDef={defaultColDef}
            pagination={true}
            paginationPageSize={20}
            paginationPageSizeSelector={[10, 20, 50, 100]}
            enableCellTextSelection={true}
            animateRows={true}
            rowClassRules={{
              "row-has-error": (params) => Boolean(params.data?._hasError),
            }}
          />
        </div>
      </div>

      {/* Legend & Instructions */}
      <div className="flex flex-wrap items-center justify-between text-xs text-muted-foreground gap-2 pt-1">
        <div className="flex items-center gap-4">
          <div className="flex items-center gap-1.5">
            <span className="inline-block w-3 h-3 rounded-xs bg-red-500/20 border-b-2 border-red-500" />
            <span>Red cell = Invalid data (hover to see why)</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="inline-block w-3 h-3 rounded-xs bg-amber-500/20 border-b-2 border-amber-500" />
            <span>Amber cell = Auto-modified (typo / first-name expansion)</span>
          </div>
          <div className="flex items-center gap-1.5">
            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400" />
            <span>Green row = Valid audit</span>
          </div>
        </div>
        <div>
          Showing {rowData.length} of {result?.totalRows || 0} row(s)
        </div>
      </div>

      {/* Auto-Modifications Applied Drawer */}
      {result && result.modifications && result.modifications.length > 0 && (
        <div className="rounded-md border border-amber-500/30 bg-amber-500/5 p-3 flex flex-col gap-2">
          <div
            className="flex items-center justify-between cursor-pointer select-none"
            onClick={() => setShowModificationsDrawer(!showModificationsDrawer)}
          >
            <div className="flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
              <span className="text-sm font-semibold text-amber-800 dark:text-amber-300">
                Auto-Modifications Applied ({result.modifications.length} value
                {result.modifications.length > 1 ? "s" : ""})
              </span>
            </div>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="h-6 px-2 text-xs text-muted-foreground"
            >
              {showModificationsDrawer ? (
                <>
                  <ChevronUp className="h-3.5 w-3.5 mr-1" /> Hide List
                </>
              ) : (
                <>
                  <ChevronDown className="h-3.5 w-3.5 mr-1" /> Show List
                </>
              )}
            </Button>
          </div>

          {showModificationsDrawer && (
            <div className="flex flex-col gap-1.5 max-h-56 overflow-y-auto pr-1 mt-1 text-xs divide-y divide-amber-500/10">
              {result.modifications.map((mod, idx) => (
                <div
                  key={idx}
                  className="flex items-center gap-2 pt-1.5 pb-1 text-foreground flex-wrap"
                >
                  <Badge variant="outline" className="font-mono text-[11px] px-1.5 py-0 shrink-0">
                    Row {mod.rowNumber}
                  </Badge>
                  <Badge variant="secondary" className="text-[11px] px-1.5 py-0 shrink-0">
                    {mod.columnHeader}
                  </Badge>
                  <div className="flex items-center gap-1.5 flex-1 min-w-0">
                    <span className="line-through text-muted-foreground">{mod.originalValue}</span>
                    <ArrowRight className="w-3 h-3 text-amber-600 dark:text-amber-400 shrink-0" />
                    <span className="font-semibold text-emerald-700 dark:text-emerald-400">
                      {mod.modifiedValue}
                    </span>
                    <span className="text-muted-foreground text-[11px]">({mod.reason})</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Detailed Issues Breakdown Drawer */}
      {result && result.errors.length > 0 && (
        <div className="rounded-md border border-destructive/30 bg-destructive/5 p-3 flex flex-col gap-2">
          <div
            className="flex items-center justify-between cursor-pointer select-none"
            onClick={() => setShowErrorDrawer(!showErrorDrawer)}
          >
            <div className="flex items-center gap-2">
              <AlertTriangle className="h-4 w-4 text-destructive shrink-0" />
              <span className="text-sm font-semibold text-destructive">
                Detailed Mistakes Breakdown ({result.errors.length} issue
                {result.errors.length > 1 ? "s" : ""})
              </span>
            </div>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="h-6 px-2 text-xs text-muted-foreground"
            >
              {showErrorDrawer ? (
                <>
                  <ChevronUp className="h-3.5 w-3.5 mr-1" /> Hide List
                </>
              ) : (
                <>
                  <ChevronDown className="h-3.5 w-3.5 mr-1" /> Show List
                </>
              )}
            </Button>
          </div>

          {showErrorDrawer && (
            <div className="flex flex-col gap-1.5 max-h-56 overflow-y-auto pr-1 mt-1 text-xs divide-y divide-destructive/10">
              {result.errors.map((err, idx) => (
                <div
                  key={idx}
                  className="flex items-start gap-2 pt-1.5 pb-1 text-foreground"
                >
                  <Badge variant="outline" className="font-mono text-[11px] px-1.5 py-0 shrink-0">
                    Row {err.rowNumber}
                  </Badge>
                  <Badge variant="secondary" className="text-[11px] px-1.5 py-0 shrink-0">
                    {err.columnHeader}
                  </Badge>
                  <div className="flex-1 min-w-0">
                    <span className="text-destructive font-medium">{err.message}</span>
                    {err.rawValue && err.rawValue.trim() !== "" && (
                      <span className="text-muted-foreground ml-1.5">
                        (Provided: "{err.rawValue}")
                      </span>
                    )}
                    {err.suggestions && err.suggestions.length > 0 && (
                      <div className="flex flex-wrap items-center gap-1.5 mt-1">
                        <span className="text-[11px] font-medium text-muted-foreground">
                          Suggested correction{err.suggestions.length > 1 ? "s" : ""}:
                        </span>
                        {err.suggestions.map((suggestion, sIdx) => (
                          <Badge
                            key={sIdx}
                            variant="outline"
                            className="text-[11px] font-normal border-primary/30 bg-primary/5 text-primary"
                          >
                            {suggestion}
                          </Badge>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
