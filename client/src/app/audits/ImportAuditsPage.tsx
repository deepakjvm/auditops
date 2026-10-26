import { useCallback, useMemo, useRef, useState } from "react";
import { Link, useNavigate } from "react-router";
import { useNotify } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  GridApi,
  GridReadyEvent,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import {
  AlertCircle,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  FileText,
  Filter,
  Loader2,
  Paperclip,
  RefreshCw,
  Upload,
  X,
} from "lucide-react";
import { apiUrl } from "../dataProvider";
import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";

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

export interface AuditsValidationResponse {
  valid: boolean;
  totalRows: number;
  errorCount: number;
  fileErrors: string[];
  errors: AuditCellError[];
  rows: Record<string, any>[];
  columns: string[];
}

const normalizeInvoiceNumber = (num?: string) => {
  return (num || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
};

export const ImportAuditsPage = () => {
  const navigate = useNavigate();
  const notify = useNotify();
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [file, setFile] = useState<File | null>(null);
  const [validating, setValidating] = useState(false);
  const [validationResult, setValidationResult] =
    useState<AuditsValidationResponse | null>(null);
  const [validationError, setValidationError] = useState<string | null>(null);

  const [piFiles, setPiFiles] = useState<Record<string, File>>({});
  const [isImporting, setIsImporting] = useState(false);
  const [downloadingTemplate, setDownloadingTemplate] = useState(false);
  const [filterErrorsOnly, setFilterErrorsOnly] = useState(false);
  const [gridApi, setGridApi] = useState<GridApi | null>(null);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const handleDownloadTemplate = async () => {
    setDownloadingTemplate(true);
    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }
      let res = await fetch(`${apiUrl}/audits/audits-template`, { headers });
      if (!res.ok) {
        res = await fetch(`${apiUrl}/proformas/audits-template`, { headers });
      }
      if (!res.ok) throw new Error("Failed to download template");
      const blob = await res.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.setAttribute("download", "audits_template.xlsx");
      document.body.appendChild(link);
      link.click();
      link.parentNode?.removeChild(link);
      window.URL.revokeObjectURL(url);
    } catch (err) {
      console.error("Failed to download audits template:", err);
      notify("Failed to download audits template", { type: "warning" });
    } finally {
      setDownloadingTemplate(false);
    }
  };

  const handleValidateFile = useCallback(async (selectedFile: File) => {
    setValidating(true);
    setValidationError(null);
    setValidationResult(null);
    setPiFiles({});

    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const formData = new FormData();
      formData.append("auditsFile", selectedFile);

      const res = await fetch(`${apiUrl}/audits/validate-import`, {
        method: "POST",
        headers,
        body: formData,
      });

      if (!res.ok) {
        const text = await res.text();
        throw new Error(text || `Validation failed with status ${res.status}`);
      }

      const data: AuditsValidationResponse = await res.json();
      setValidationResult(data);
    } catch (err: unknown) {
      console.error("Failed to validate audits file:", err);
      const message =
        err instanceof Error
          ? err.message
          : "Failed to validate audit file. Please check server connection.";
      setValidationError(message);
    } finally {
      setValidating(false);
    }
  }, []);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const selected = e.target.files?.[0];
    if (selected) {
      setFile(selected);
      handleValidateFile(selected);
    }
  };

  const handleRemoveAuditsFile = () => {
    setFile(null);
    setValidationResult(null);
    setValidationError(null);
    setPiFiles({});
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
  };

  const handlePiFileSelect = useCallback((proformaNum: string, piFile: File) => {
    const norm = normalizeInvoiceNumber(proformaNum);
    if (!norm) return;
    setPiFiles((prev) => {
      const next = { ...prev, [norm]: piFile };
      return next;
    });
    setTimeout(() => {
      gridApi?.refreshCells({ force: true, columns: ["piDocument"] });
    }, 50);
  }, [gridApi]);

  const handleRemovePiFile = useCallback((proformaNum: string) => {
    const norm = normalizeInvoiceNumber(proformaNum);
    setPiFiles((prev) => {
      const next = { ...prev };
      delete next[norm];
      return next;
    });
    setTimeout(() => {
      gridApi?.refreshCells({ force: true, columns: ["piDocument"] });
    }, 50);
  }, [gridApi]);

  const onGridReady = (params: GridReadyEvent) => {
    setGridApi(params.api);
  };

  const rowData = useMemo(() => {
    if (!validationResult || !validationResult.rows) return [];
    if (!filterErrorsOnly) return validationResult.rows;
    return validationResult.rows.filter((r) => r._hasError);
  }, [validationResult, filterErrorsOnly]);

  const columnDefs = useMemo<ColDef[]>(() => {
    return [
      {
        headerName: "#",
        field: "_rowNumber",
        width: 75,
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
        headerName: "Client*",
        field: "client",
        minWidth: 140,
      },
      {
        headerName: "RBM",
        field: "rbm",
        minWidth: 130,
      },
      {
        headerName: "RMB No.",
        field: "rbmNum",
        minWidth: 120,
      },
      {
        headerName: "Proforma No.*",
        field: "proformaNum",
        minWidth: 140,
        cellRenderer: (params: ICellRendererParams) => {
          return (
            <span className="font-mono font-medium text-xs">
              {params.value || ""}
            </span>
          );
        },
      },
      {
        headerName: "Proforma Amount*",
        field: "proformaAmount",
        minWidth: 140,
        cellRenderer: (params: ICellRendererParams) => {
          if (!params.value) return "";
          return (
            <span className="font-mono text-xs">
              {typeof params.value === "number"
                ? `₹${params.value.toLocaleString("en-IN")}`
                : String(params.value)}
            </span>
          );
        },
      },
      {
        headerName: "PI Document",
        field: "piDocument",
        minWidth: 165,
        sortable: false,
        filter: false,
        cellRenderer: (params: ICellRendererParams) => {
          const proformaNum = params.data?.proformaNum;
          const norm = normalizeInvoiceNumber(proformaNum);
          const hasExisting = Boolean(params.data?.hasPiDocument);
          const piDocUrl = params.data?.piDocumentUrl;
          const selectedFile = norm ? piFiles[norm] : undefined;

          if (hasExisting && piDocUrl) {
            return (
              <div className="flex items-center gap-1.5 h-full">
                <a
                  href={piDocUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline"
                  title="View uploaded PI Document"
                >
                  <FileText className="w-3.5 h-3.5 text-primary shrink-0" />
                  <span>View Doc</span>
                </a>
                <Badge
                  variant="outline"
                  className="text-[10px] py-0 px-1 border-emerald-500/40 text-emerald-600 bg-emerald-50/50 dark:bg-emerald-950/20"
                >
                  Uploaded
                </Badge>
              </div>
            );
          }

          if (selectedFile) {
            return (
              <div className="flex items-center gap-1.5 h-full max-w-full">
                <Badge
                  variant="outline"
                  className="max-w-[110px] truncate text-[11px] font-mono py-0 px-1.5 border-emerald-500/50 bg-emerald-50 dark:bg-emerald-950/30 text-emerald-700 dark:text-emerald-300"
                  title={selectedFile.name}
                >
                  <Paperclip className="w-3 h-3 mr-1 shrink-0" />
                  {selectedFile.name}
                </Badge>
                <button
                  type="button"
                  onClick={() => handleRemovePiFile(proformaNum)}
                  className="text-muted-foreground hover:text-destructive p-0.5 rounded cursor-pointer transition-colors"
                  title="Remove selected PI file"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>
            );
          }

          return (
            <div className="flex items-center h-full">
              <label
                className="cursor-pointer inline-flex items-center gap-1 text-xs font-medium text-primary hover:text-primary/80 border border-dashed border-primary/40 rounded px-2 py-0.5 bg-primary/5 hover:bg-primary/10 transition-colors"
                title={`Upload PI document for ${proformaNum || "this proforma"}`}
              >
                <Upload className="w-3 h-3 shrink-0" />
                <span>Upload PI</span>
                <input
                  type="file"
                  accept=".pdf,image/*,.doc,.docx"
                  className="hidden"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f && proformaNum) {
                      handlePiFileSelect(proformaNum, f);
                    }
                  }}
                />
              </label>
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
        headerName: "Store Code",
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
  }, [piFiles, handlePiFileSelect, handleRemovePiFile]);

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
      },
      tooltipValueGetter: (params) => {
        const field = (params.colDef as ColDef)?.field;
        const err = field ? params.data?._errors?.[field] : undefined;
        if (err) {
          return `⚠️ Error: ${err}`;
        }
        return params.value != null ? String(params.value) : "";
      },
      cellRenderer: (params: ICellRendererParams) => {
        const field = (params.colDef as ColDef)?.field || "";
        const err = params.data?._errors?.[field];
        const val = params.value != null ? String(params.value) : "";

        if (err) {
          return (
            <div
              className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden text-destructive font-medium"
              title={err}
            >
              <span className="truncate">{val !== "" ? val : "—"}</span>
              <AlertCircle className="w-3.5 h-3.5 shrink-0 text-destructive" />
            </div>
          );
        }

        return <span className="truncate">{val}</span>;
      },
    };
  }, []);

  const handleImport = async () => {
    if (!file) return;
    if (validationResult && !validationResult.valid) {
      notify("Please resolve all validation errors before importing.", {
        type: "warning",
      });
      return;
    }

    setIsImporting(true);
    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const formData = new FormData();
      formData.append("auditsFile", file);

      // Append any uploaded PI documents
      Object.entries(piFiles).forEach(([normPiNum, piDocFile]) => {
        formData.append(`piDoc_${normPiNum}`, piDocFile);
      });

      const res = await fetch(`${apiUrl}/audits/import`, {
        method: "POST",
        headers,
        body: formData,
      });

      if (!res.ok) {
        const text = await res.text();
        throw new Error(text || `Import failed with status ${res.status}`);
      }

      const json = await res.json();
      notify(json.message || "Audits imported successfully!", {
        type: "info",
      });

      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["proformas"] });
      queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] });
      queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] });
      queryClient.invalidateQueries({ queryKey: ["audits/pending"] });
      queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] });

      navigate("/audits");
    } catch (err: unknown) {
      console.error("Failed to import audits:", err);
      const message =
        err instanceof Error ? err.message : "Failed to import audits.";
      notify(message, { type: "warning" });
    } finally {
      setIsImporting(false);
    }
  };

  return (
    <div className="space-y-4 max-w-7xl mx-auto pb-10">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/audits">Audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Import audits</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      {/* Header bar */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-foreground flex items-center gap-2">
            <Upload className="w-6 h-6 text-primary" />
            Import audits
          </h1>
          <p className="text-sm text-muted-foreground mt-0.5">
            Download the audit format Excel file, fill in the audit schedules and
            proforma invoice details, and upload below.
          </p>
        </div>

        <Button
          variant="outline"
          onClick={handleDownloadTemplate}
          disabled={downloadingTemplate}
          className="shrink-0 gap-2 text-xs"
        >
          {downloadingTemplate ? (
            <Loader2 className="h-4 w-4 animate-spin text-primary" />
          ) : (
            <Download className="h-4 w-4 text-primary" />
          )}
          Download audits format excel file
        </Button>
      </div>

      {/* File Upload Box */}
      <div className="rounded-xl border border-dashed border-border bg-card p-6 text-center hover:border-primary/50 transition-colors">
        <input
          ref={fileInputRef}
          type="file"
          id="audits-file-input"
          accept=".xlsx,.xls"
          onChange={handleFileChange}
          className="hidden"
        />

        {!file ? (
          <label
            htmlFor="audits-file-input"
            className="flex flex-col items-center justify-center cursor-pointer space-y-2 py-4"
          >
            <div className="p-3 rounded-full bg-primary/10 text-primary">
              <FileSpreadsheet className="h-7 w-7" />
            </div>
            <div className="text-sm font-semibold text-foreground">
              Click to select or drag and drop your audits Excel file
            </div>
            <div className="text-xs text-muted-foreground">
              Supports .xlsx and .xls formats with client, proforma, and audit
              details
            </div>
            <Button
              type="button"
              variant="secondary"
              size="sm"
              className="mt-2 text-xs"
              onClick={() => fileInputRef.current?.click()}
            >
              Browse file
            </Button>
          </label>
        ) : (
          <div className="flex items-center justify-between p-3 rounded-lg bg-muted/40 border max-w-xl mx-auto">
            <div className="flex items-center gap-3">
              <div className="p-2 rounded-md bg-primary/10 text-primary">
                <FileSpreadsheet className="h-5 w-5" />
              </div>
              <div className="text-left">
                <div className="text-sm font-semibold truncate max-w-sm">
                  {file.name}
                </div>
                <div className="text-xs text-muted-foreground">
                  {(file.size / 1024).toFixed(1)} KB
                </div>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => handleValidateFile(file)}
                disabled={validating}
                className="h-8 text-xs gap-1"
              >
                <RefreshCw
                  className={`h-3 w-3 ${validating ? "animate-spin" : ""}`}
                />
                Re-validate
              </Button>
              <Button
                variant="ghost"
                size="sm"
                onClick={handleRemoveAuditsFile}
                className="h-8 w-8 p-0 text-muted-foreground hover:text-destructive"
                title="Remove file"
              >
                <X className="h-4 w-4" />
              </Button>
            </div>
          </div>
        )}
      </div>

      {/* Validation progress */}
      {validating && (
        <div className="flex items-center justify-center gap-2 p-6 rounded-lg border bg-card text-sm text-muted-foreground">
          <Loader2 className="h-5 w-5 animate-spin text-primary" />
          <span>Validating audits file structure and data validity...</span>
        </div>
      )}

      {/* Error Alert */}
      {validationError && (
        <Alert variant="destructive">
          <AlertCircle className="h-4 w-4" />
          <AlertTitle>Validation Error</AlertTitle>
          <AlertDescription>{validationError}</AlertDescription>
        </Alert>
      )}

      {/* Validation Summary and AG Grid Table */}
      {validationResult && !validating && (
        <div className="space-y-4">
          {/* Status summary banner */}
          <div
            className={`p-4 rounded-lg border flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 ${
              validationResult.valid
                ? "bg-emerald-500/10 border-emerald-500/30 text-emerald-950 dark:text-emerald-200"
                : "bg-destructive/10 border-destructive/30 text-destructive-foreground"
            }`}
          >
            <div className="flex items-center gap-3">
              {validationResult.valid ? (
                <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
              ) : (
                <AlertCircle className="h-5 w-5 text-destructive shrink-0" />
              )}
              <div>
                <div className="font-semibold text-sm">
                  {validationResult.valid
                    ? `All ${validationResult.totalRows} audits are valid and ready to import!`
                    : `Found ${validationResult.errorCount} error${
                        validationResult.errorCount > 1 ? "s" : ""
                      } in ${validationResult.totalRows} rows.`}
                </div>
                <div className="text-xs text-muted-foreground mt-0.5">
                  {validationResult.valid
                    ? "Verify the details below and click 'Import audits' to proceed."
                    : "Review the highlighted red cells below to correct errors before importing."}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-2">
              {validationResult.errorCount > 0 && (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setFilterErrorsOnly(!filterErrorsOnly)}
                  className={`h-8 text-xs gap-1.5 ${
                    filterErrorsOnly
                      ? "border-destructive text-destructive bg-destructive/10"
                      : ""
                  }`}
                >
                  <Filter className="h-3 w-3" />
                  {filterErrorsOnly
                    ? "Show all rows"
                    : `Show errors only (${validationResult.errorCount})`}
                </Button>
              )}
            </div>
          </div>

          {/* AG Grid validity preview */}
          <div className="rounded-xl border overflow-hidden shadow-xs bg-card">
            <style>{`
              .cell-has-error {
                background-color: rgba(239, 68, 68, 0.15) !important;
                border: 1px solid rgba(239, 68, 68, 0.4) !important;
                color: #ef4444 !important;
              }
            `}</style>
            <div
              className={`${gridThemeClass} w-full h-[520px] font-sans text-xs`}
            >
              <AgGridReact
                rowData={rowData}
                columnDefs={columnDefs}
                defaultColDef={defaultColDef}
                onGridReady={onGridReady}
                pagination={true}
                paginationPageSize={50}
                paginationPageSizeSelector={[25, 50, 100, 200]}
                rowSelection={{
                  mode: "singleRow",
                  checkboxes: false,
                  enableClickSelection: false,
                }}
              />
            </div>
          </div>

          {/* Action buttons bar */}
          <div className="flex items-center justify-between border-t pt-4">
            <Button
              variant="outline"
              onClick={() => navigate("/audits")}
              disabled={isImporting}
              className="text-xs"
            >
              Cancel
            </Button>

            <div className="flex items-center gap-3">
              <Button
                variant="default"
                onClick={handleImport}
                disabled={!validationResult.valid || isImporting}
                className="gap-2 text-xs font-semibold px-6"
              >
                {isImporting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Importing audits...</span>
                  </>
                ) : (
                  <>
                    <Upload className="h-4 w-4" />
                    <span>Import audits</span>
                  </>
                )}
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
