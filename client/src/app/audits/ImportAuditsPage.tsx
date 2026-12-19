import { useCallback, useMemo, useRef, useState } from "react";
import { Link, useNavigate } from "react-router";
import { useGetIdentity, useNotify } from "ra-core";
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
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Download,
  FileSpreadsheet,
  FileText,
  Filter,
  HelpCircle,
  Loader2,
  Paperclip,
  RefreshCw,
  Sparkles,
  Upload,
  X,
} from "lucide-react";
import { isPdfFile } from "@/lib/imageCompression";
import { apiUrl } from "../dataProvider";
import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardHeader,
  CardTitle,
  CardDescription,
  CardContent,
} from "@/components/ui/card";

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
  rows: Record<string, any>[];
  columns: string[];
}

export interface HeaderDoc {
  header: string;
  requirement: "required" | "conditional" | "optional";
  format: string;
  description: string;
  notes?: string;
}

export const TEMPLATE_HEADERS_DOCS: HeaderDoc[] = [
  {
    header: "Audit ID",
    requirement: "optional",
    format: "Numeric ID",
    description:
      "Unique system identifier for the audit (used in update templates).",
    notes:
      "Audit ID is received from the application and it need not be changed.",
  },
  {
    header: "PI No.*",
    requirement: "required",
    format: "Alphanumeric text",
    description: "Unique Proforma Invoice identifier (e.g. PI-2026-001).",
    notes: "Case-insensitive unique invoice code.",
  },
  {
    header: "PI Amount",
    requirement: "conditional",
    format: "Number (INR)",
    description: "Total invoice base amount without GST (base taxable amount).",
    notes:
      "The PI amount is meant to be the amount without GST. Required only for new PIs.",
  },
  {
    header: "Party Code",
    requirement: "optional",
    format: "Alphanumeric code",
    description: "Unique store / party code (e.g. STR-1049).",
    notes: "Recommended for exact party matching across re-audits.",
  },
  {
    header: "Party Name",
    requirement: "optional",
    format: "Text",
    description: "Store, warehouse, or destination party name.",
  },
  {
    header: "From Date*",
    requirement: "required",
    format: "YYYY-MM-DD or DD/MM/YYYY",
    description: "Scheduled audit start date.",
    notes: "If To Date is omitted, a one-day audit is assumed.",
  },
  {
    header: "To Date",
    requirement: "optional",
    format: "YYYY-MM-DD or DD/MM/YYYY",
    description: "Scheduled audit end date.",
    notes: "Must be on or after From Date.",
  },
  {
    header: "From Time*",
    requirement: "required",
    format: "HH:MM or HH:MM AM/PM",
    description: "Scheduled start or arrival time.",
  },
  {
    header: "To Time*",
    requirement: "required",
    format: "HH:MM or HH:MM AM/PM",
    description: "Scheduled end or departure time.",
  },
  {
    header: "Shift*",
    requirement: "required",
    format: "Text",
    description: "Audit shift (Day shift, Night shift).",
  },
  {
    header: "Brand*",
    requirement: "required",
    format: "Text",
    description: "Brand associated with the audit location.",
    notes:
      "Must match an existing Brand created in the Client Directory under your client (client and commercial terms are automatically derived from the brand).",
  },
  {
    header: "City*",
    requirement: "required",
    format: "Text",
    description: "City where the audit will take place.",
    notes:
      "Historical city names (e.g. Mohali, Bangalore, Gurgaon) are automatically mapped.",
  },
  {
    header: "Metro/Non-Metro*",
    requirement: "required",
    format: "Metro or Non-Metro",
    description: "Audit billing & city classification: Metro or Non-Metro.",
  },
  {
    header: "GSTIN*",
    requirement: "required",
    format: "Alphanumeric GSTIN",
    description: "Store / party GST Identification Number (e.g. 27AABCU9603R1ZM).",
  },
  {
    header: "Phone",
    requirement: "optional",
    format: "Phone number",
    description: "Contact phone number for the store / party.",
  },
  {
    header: "Email",
    requirement: "optional",
    format: "Email address",
    description: "Contact email for the store / party.",
  },
  {
    header: "Address",
    requirement: "optional",
    format: "Text",
    description: "Physical street address of the audit location.",
  },
  {
    header: "Type (Store, Distributor, Warehouse)*",
    requirement: "required",
    format: "Store, Distributor, or Warehouse",
    description: "Facility type: Store, Distributor, or Warehouse (DB and WH are also accepted).",
  },
  {
    header: "SOH",
    requirement: "conditional",
    format: "Integer number",
    description: "Stock On Hand count of items.",
    notes:
      "Mandatory when the brand has per-piece, min fixed / per-piece, or slab with per-piece commercial pricing.",
  },
  {
    header: "Stock Value",
    requirement: "conditional",
    format: "Number (INR)",
    description: "Total monetary stock value at the store.",
    notes:
      "Mandatory when the brand has per-piece, min fixed / per-piece, or slab with per-piece commercial pricing.",
  },
  {
    header: "Sub/Super-stockist (Distributor)",
    requirement: "optional",
    format: "Text",
    description:
      "Distributor classification (Super-stockist, Sub-stockist).",
    notes: "Only allowed when Type is Distributor.",
  },
  {
    header: "Internal Team",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Names or email addresses of internal auditors.",
    notes: "Requires an Audit Date to be specified if assigned.",
  },
  {
    header: "Vendor",
    requirement: "optional",
    format: "Comma-separated text",
    description:
      "Vendor agency name(s) assigned to the audit. New vendors will be added to the database directly.",
  },
  {
    header: "Vendor Phone No.s",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Contact phone number(s) corresponding to each vendor.",
  },
  {
    header: "Vendor Day Fee",
    requirement: "optional",
    format: "Comma-separated numbers",
    description: "Agreed vendor payout fee(s) for day shifts.",
  },
  {
    header: "Vendor Night Fee",
    requirement: "optional",
    format: "Comma-separated numbers",
    description: "Agreed vendor payout fee(s) for night shifts.",
  },
  {
    header: "Vendor Agents",
    requirement: "optional",
    format: "Comma-separated text",
    description:
      "Names of vendor agents / variable staff. New vendor agents can be added directly if only one vendor is specified for the audit.",
  },
  {
    header: "Vendor Agent Phone No.s",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Phone numbers for each assigned vendor agent.",
  },
  {
    header: "Freelancers",
    requirement: "optional",
    format: "Comma-separated text",
    description:
      "Names of freelance auditors assigned to the audit. New freelancers will be added to the database directly.",
  },
  {
    header: "Freelancers Phone No.s",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Phone numbers for each assigned freelance auditor.",
  },
  {
    header: "Freelancers Fee",
    requirement: "optional",
    format: "Comma-separated numbers",
    description: "Agreed fee for each freelancer.",
  },
  {
    header: "Note",
    requirement: "optional",
    format: "Text",
    description: "Special remarks, instructions, or notes for the audit.",
  },
];

export const OYO_TEMPLATE_HEADERS_DOCS: HeaderDoc[] = [
  {
    header: "PI No.*",
    requirement: "required",
    format: "Alphanumeric text",
    description: "Unique Proforma Invoice identifier (e.g. PI-2026-001).",
    notes: "Case-insensitive unique invoice code.",
  },
  {
    header: "PI Amount",
    requirement: "conditional",
    format: "Number (INR)",
    description: "Total invoice base amount without GST (base taxable amount).",
    notes:
      "The PI amount is meant to be the amount without GST. Required only for new PIs.",
  },
  {
    header: "Code*",
    requirement: "required",
    format: "Alphanumeric code",
    description: "Unique Oyo property code (e.g. DL1049).",
    notes: "Must be unique within the file.",
  },
  {
    header: "Oyo Name*",
    requirement: "required",
    format: "Text",
    description: "Standard Oyo property name identifier.",
  },
  {
    header: "Hotel Name",
    requirement: "optional",
    format: "Text",
    description: "Commercial / physical hotel display name.",
  },
  {
    header: "Operator",
    requirement: "optional",
    format: "Text",
    description: "Property operator or franchised partner name.",
  },
  {
    header: "Total Rooms",
    requirement: "optional",
    format: "Integer number",
    description: "Total room inventory at the hotel.",
  },
  {
    header: "City*",
    requirement: "required",
    format: "Text",
    description: "City where the Oyo hotel is located.",
    notes: "Historical city names are automatically mapped.",
  },
  {
    header: "Metro/Non-Metro*",
    requirement: "required",
    format: "Metro or Non-Metro",
    description: "Audit location classification: Metro or Non-Metro.",
  },
  {
    header: "Cluster",
    requirement: "optional",
    format: "Text",
    description: "Oyo geographical cluster name.",
  },
  {
    header: "Hub*",
    requirement: "required",
    format: "Text",
    description: "Oyo operational hub responsible for this property.",
  },
  {
    header: "Landmark",
    requirement: "optional",
    format: "Text",
    description: "Nearest landmark or navigation reference.",
  },
  {
    header: "Address*",
    requirement: "required",
    format: "Text",
    description: "Complete physical street address of the hotel.",
  },
  {
    header: "PIN",
    requirement: "optional",
    format: "6-digit postal code",
    description: "Optional 6-digit postal code of the property location.",
  },
  {
    header: "Map Link",
    requirement: "optional",
    format: "URL / Link",
    description: "Google Maps URL link to property location.",
  },
  {
    header: "Phone",
    requirement: "optional",
    format: "Phone number",
    description: "Property contact telephone or mobile number.",
  },
  {
    header: "Internal Auditor(s)",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Names of internal auditors assigned to the audit.",
  },
  {
    header: "Vendor(s)",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Vendor agency name(s) assigned to the audit.",
  },
  {
    header: "Vendor Phone(s)",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Contact phone number(s) corresponding to each vendor.",
  },
  {
    header: "Vendor day fee",
    requirement: "optional",
    format: "Comma-separated numbers",
    description: "Agreed vendor payout fee(s) for day shifts.",
  },
  {
    header: "Vendor night fee",
    requirement: "optional",
    format: "Comma-separated numbers",
    description: "Agreed vendor payout fee(s) for night shifts.",
  },
  {
    header: "Vendor agent(s)",
    requirement: "optional",
    format: "Comma-separated text",
    description:
      "Names of vendor agents / variable staff. Added directly if only one vendor is specified.",
  },
  {
    header: "Vendor agent phones",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Phone numbers for each assigned vendor agent.",
  },
  {
    header: "Freelancer(s)",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Names of freelance auditors assigned to the audit.",
  },
  {
    header: "Freelancer phones",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Phone numbers for each assigned freelance auditor.",
  },
  {
    header: "Freelancers fee",
    requirement: "optional",
    format: "Comma-separated numbers",
    description: "Agreed fee for each freelancer.",
  },
  {
    header: "Note",
    requirement: "optional",
    format: "Text",
    description: "Special remarks, instructions, or notes for the audit.",
  },
];

const normalizeInvoiceNumber = (num?: string) => {
  return (num || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
};

const formatCurrency = (val: number | null | undefined) => {
  if (val == null) return "-";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};

export const ImportAuditsPage = () => {
  const navigate = useNavigate();
  const notify = useNotify();
  const queryClient = useQueryClient();
  const { data: identity } = useGetIdentity();
  const isOyoUser = Boolean(identity?.isOyo);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [file, setFile] = useState<File | null>(null);
  const [showGuide, setShowGuide] = useState(false);
  const [validating, setValidating] = useState(false);
  const [validationResult, setValidationResult] =
    useState<AuditsValidationResponse | null>(null);
  const [validationError, setValidationError] = useState<string | null>(null);
  const [cityOverrides, setCityOverrides] = useState<Record<number, string>>(
    {},
  );

  const isOyo =
    isOyoUser ||
    Boolean(
      validationResult?.columns?.includes("oyoName") ||
      validationResult?.columns?.includes("totalRooms") ||
      validationResult?.columns?.includes("hub"),
    );

  const [piFiles, setPiFiles] = useState<Record<string, File>>({});
  const [selectedRowsCount, setSelectedRowsCount] = useState(0);
  const [auditorOverrides, setAuditorOverrides] = useState<
    Record<number, string>
  >({});
  const [isImporting, setIsImporting] = useState(false);
  const [downloadingTemplate, setDownloadingTemplate] = useState(false);
  const [filterErrorsOnly, setFilterErrorsOnly] = useState(false);
  const [showModificationsDrawer, setShowModificationsDrawer] = useState(true);
  const [showErrorDrawer, setShowErrorDrawer] = useState(true);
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
      const queryParam = isOyo ? "?isOyo=true" : "";
      let res = await fetch(`${apiUrl}/audits/audits-template${queryParam}`, {
        headers,
      });
      if (!res.ok) {
        res = await fetch(`${apiUrl}/proformas/audits-template${queryParam}`, {
          headers,
        });
      }
      if (!res.ok) throw new Error("Failed to download template");
      const blob = await res.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.setAttribute(
        "download",
        isOyo ? "oyo_audits_template.xlsx" : "audits_template.xlsx",
      );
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
      setCityOverrides({});
      setAuditorOverrides({});
      handleValidateFile(selected);
    }
  };

  const handleRemoveAuditsFile = () => {
    setFile(null);
    setValidationResult(null);
    setValidationError(null);
    setPiFiles({});
    setCityOverrides({});
    setAuditorOverrides({});
    setSelectedRowsCount(0);
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
  };

  const handleApplyCityCorrection = useCallback(
    (rowNumber: number, selectedCity: string) => {
      setCityOverrides((prev) => ({ ...prev, [rowNumber]: selectedCity }));

      setValidationResult((prev) => {
        if (!prev) return null;

        const updatedRows = prev.rows.map((r) => {
          if (r._rowNumber === rowNumber) {
            const originalVal =
              r._modifications?.city?.originalValue || r.city || "";
            const nextErrors = { ...r._errors };
            delete nextErrors.city;
            const hasError = Object.keys(nextErrors).length > 0;

            const nextModifications = {
              ...r._modifications,
              city: {
                originalValue: originalVal,
                modifiedValue: selectedCity,
                reason: `Selected correction (${selectedCity})`,
              },
            };

            return {
              ...r,
              city: selectedCity,
              _errors: nextErrors,
              _hasError: hasError,
              _modifications: nextModifications,
            };
          }
          return r;
        });

        const updatedErrors = prev.errors.filter(
          (e) => !(e.rowNumber === rowNumber && e.field === "city"),
        );

        const existingModIdx = (prev.modifications || []).findIndex(
          (m) => m.rowNumber === rowNumber && m.field === "city",
        );
        const originalVal =
          prev.errors.find(
            (e) => e.rowNumber === rowNumber && e.field === "city",
          )?.rawValue || "";

        const newMod: AuditModification = {
          rowIndex: rowNumber - 2,
          rowNumber,
          field: "city",
          columnHeader: "City*",
          originalValue: originalVal,
          modifiedValue: selectedCity,
          reason: `Selected correction (${selectedCity})`,
        };

        const updatedModifications = [...(prev.modifications || [])];
        if (existingModIdx >= 0) {
          updatedModifications[existingModIdx] = newMod;
        } else {
          updatedModifications.push(newMod);
        }

        const valid =
          updatedErrors.length === 0 && prev.fileErrors.length === 0;

        return {
          ...prev,
          rows: updatedRows,
          errors: updatedErrors,
          errorCount: updatedErrors.length,
          modifications: updatedModifications,
          valid,
        };
      });

      notify(`Row ${rowNumber}: City updated to "${selectedCity}"`, {
        type: "info",
      });

      setTimeout(() => {
        gridApi?.refreshCells({ force: true });
      }, 50);
    },
    [gridApi, notify],
  );

  const handleApplyAuditorCorrection = useCallback(
    (rowNumber: number, selectedAuditor: string) => {
      setAuditorOverrides((prev) => ({
        ...prev,
        [rowNumber]: selectedAuditor,
      }));

      setValidationResult((prev) => {
        if (!prev) return null;

        const updatedRows = prev.rows.map((r) => {
          if (r._rowNumber === rowNumber) {
            const originalVal =
              r._modifications?.internalTeam?.originalValue ||
              r.internalTeam ||
              "";
            const nextErrors = { ...r._errors };
            delete nextErrors.internalTeam;
            const hasError = Object.keys(nextErrors).length > 0;

            const nextModifications = {
              ...r._modifications,
              internalTeam: {
                originalValue: originalVal,
                modifiedValue: selectedAuditor,
                reason: `Selected auditor suggestion (${selectedAuditor})`,
              },
            };

            return {
              ...r,
              internalTeam: selectedAuditor,
              _errors: nextErrors,
              _hasError: hasError,
              _modifications: nextModifications,
            };
          }
          return r;
        });

        const updatedErrors = prev.errors.filter(
          (e) => !(e.rowNumber === rowNumber && e.field === "internalTeam"),
        );

        const existingModIdx = (prev.modifications || []).findIndex(
          (m) => m.rowNumber === rowNumber && m.field === "internalTeam",
        );
        const originalVal =
          prev.errors.find(
            (e) => e.rowNumber === rowNumber && e.field === "internalTeam",
          )?.rawValue || "";

        const newMod: AuditModification = {
          rowIndex: rowNumber - 2,
          rowNumber,
          field: "internalTeam",
          columnHeader: "Internal Team",
          originalValue: originalVal,
          modifiedValue: selectedAuditor,
          reason: `Selected auditor suggestion (${selectedAuditor})`,
        };

        const updatedModifications = [...(prev.modifications || [])];
        if (existingModIdx >= 0) {
          updatedModifications[existingModIdx] = newMod;
        } else {
          updatedModifications.push(newMod);
        }

        const valid =
          updatedErrors.length === 0 && prev.fileErrors.length === 0;

        return {
          ...prev,
          rows: updatedRows,
          errors: updatedErrors,
          errorCount: updatedErrors.length,
          modifications: updatedModifications,
          valid,
        };
      });

      notify(
        `Row ${rowNumber}: Internal Auditor updated to "${selectedAuditor}"`,
        {
          type: "info",
        },
      );

      setTimeout(() => {
        gridApi?.refreshCells({ force: true });
      }, 50);
    },
    [gridApi, notify],
  );

  const handlePiFileSelect = useCallback(
    (proformaNum: string, piFile: File) => {
      if (!isPdfFile(piFile)) {
        notify(
          "Only PDF documents are allowed for PI documents. Please upload a .pdf file.",
          {
            type: "warning",
          },
        );
        return;
      }
      const norm = normalizeInvoiceNumber(proformaNum);
      if (!norm) return;
      setPiFiles((prev) => {
        const next = { ...prev, [norm]: piFile };
        return next;
      });
      setTimeout(() => {
        gridApi?.refreshCells({ force: true, columns: ["piDocument"] });
      }, 50);
    },
    [gridApi, notify],
  );

  const handleApplyPiDocToSelectedAudits = useCallback(
    (piFile: File) => {
      if (!isPdfFile(piFile)) {
        notify(
          "Only PDF documents are allowed for PI documents. Please upload a .pdf file.",
          {
            type: "warning",
          },
        );
        return;
      }
      const selectedNodes = gridApi?.getSelectedNodes() || [];
      if (selectedNodes.length === 0) {
        notify("Please select one or more audits to attach this PI document.", {
          type: "warning",
        });
        return;
      }

      const affectedPiNums = new Set<string>();
      const updatedPiFiles: Record<string, File> = {};

      selectedNodes.forEach((node) => {
        const rawPi = node.data?.proformaNum;
        const norm = normalizeInvoiceNumber(rawPi);
        if (norm) {
          updatedPiFiles[norm] = piFile;
          affectedPiNums.add(rawPi ? String(rawPi).trim() : norm);
        }
      });

      setPiFiles((prev) => ({ ...prev, ...updatedPiFiles }));
      notify(
        `Attached PI document "${piFile.name}" to ${selectedNodes.length} selected audit(s) across ${affectedPiNums.size} PI(s)!`,
        { type: "info" },
      );

      setTimeout(() => {
        gridApi?.refreshCells({ force: true, columns: ["piDocument"] });
      }, 50);
    },
    [gridApi, notify],
  );

  const handleApplyPiDocToAll = useCallback(
    (piFile: File) => {
      if (!validationResult?.rows) return;
      const updatedPiFiles: Record<string, File> = {};
      for (const row of validationResult.rows) {
        const norm = normalizeInvoiceNumber(row.proformaNum);
        if (norm) {
          updatedPiFiles[norm] = piFile;
        }
      }
      setPiFiles(updatedPiFiles);
      notify(`Applied PI document "${piFile.name}" to all proforma invoices!`, {
        type: "info",
      });
      setTimeout(() => {
        gridApi?.refreshCells({ force: true, columns: ["piDocument"] });
      }, 50);
    },
    [gridApi, validationResult, notify],
  );

  const handleRemovePiFile = useCallback(
    (proformaNum: string) => {
      const norm = normalizeInvoiceNumber(proformaNum);
      setPiFiles((prev) => {
        const next = { ...prev };
        delete next[norm];
        return next;
      });
      setTimeout(() => {
        gridApi?.refreshCells({ force: true, columns: ["piDocument"] });
      }, 50);
    },
    [gridApi],
  );

  const onGridReady = (params: GridReadyEvent) => {
    setGridApi(params.api);
  };

  const onSelectionChanged = useCallback(() => {
    const selectedCount = gridApi?.getSelectedNodes().length || 0;
    setSelectedRowsCount(selectedCount);
  }, [gridApi]);

  const missingPiDocNumbers = useMemo<string[]>(() => {
    if (!validationResult?.rows) return [];
    const missingSet = new Set<string>();
    for (const row of validationResult.rows) {
      const norm = normalizeInvoiceNumber(row.proformaNum);
      if (!norm) continue;
      const hasExisting = Boolean(row.hasPiDocument);
      if (!hasExisting && !piFiles[norm]) {
        missingSet.add(row.proformaNum ? String(row.proformaNum).trim() : norm);
      }
    }
    return Array.from(missingSet);
  }, [validationResult, piFiles]);

  const rowData = useMemo(() => {
    if (!validationResult || !validationResult.rows) return [];
    if (!filterErrorsOnly) return validationResult.rows;
    return validationResult.rows.filter((r) => r._hasError);
  }, [validationResult, filterErrorsOnly]);

  const columnDefs = useMemo<ColDef[]>(() => {
    if (isOyo) {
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
          headerName: "PI No.*",
          field: "proformaNum",
          minWidth: 130,
        },
        {
          headerName: "PI Amount",
          field: "proformaAmount",
          minWidth: 120,
          valueFormatter: (params) => {
            if (params.value == null || params.value === "") return "-";
            const num = Number(params.value);
            return isNaN(num) ? String(params.value) : formatCurrency(num);
          },
        },
        {
          headerName: "PI Document*",
          field: "piDocument",
          minWidth: 165,
          sortable: false,
          filter: false,
          cellRenderer: (params: ICellRendererParams) => {
            const proformaNum = params.data?.proformaNum;
            const norm = normalizeInvoiceNumber(proformaNum);
            const hasExisting = Boolean(params.data?.hasPiDocument);
            const piDocUrl = params.data?.piDocumentUrl;
            const finalDocUrl = piDocUrl
              ? piDocUrl.startsWith("http")
                ? piDocUrl
                : `${apiUrl}${piDocUrl.startsWith("/") ? "" : "/"}${piDocUrl}`
              : undefined;
            const selectedFile = norm ? piFiles[norm] : undefined;

            if (hasExisting && finalDocUrl) {
              return (
                <div className="flex items-center gap-1.5 h-full">
                  <a
                    href={finalDocUrl}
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
                    {selectedFile.name}
                  </Badge>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      handleApplyPiDocToAll(selectedFile);
                    }}
                    className="inline-flex items-center px-1 py-0.5 rounded text-[9px] font-semibold bg-emerald-500/10 hover:bg-emerald-500 hover:text-white text-emerald-700 dark:text-emerald-300 border border-emerald-500/30 transition-colors cursor-pointer shrink-0"
                    title="Apply this same document to all proforma invoices in this import"
                  >
                    Apply to all
                  </button>
                  <Button
                    variant="ghost"
                    size="sm"
                    className="h-6 w-6 p-0 text-muted-foreground hover:text-destructive cursor-pointer shrink-0"
                    onClick={(e) => {
                      e.stopPropagation();
                      if (norm) handleRemovePiFile(norm);
                    }}
                    title="Remove selected document"
                  >
                    <X className="w-3.5 h-3.5" />
                  </Button>
                </div>
              );
            }

            return (
              <div className="flex items-center gap-1.5 h-full">
                <label className="inline-flex items-center gap-1 cursor-pointer text-xs font-semibold text-amber-700 dark:text-amber-400 hover:text-amber-800 dark:hover:text-amber-300 transition-colors bg-amber-500/10 hover:bg-amber-500/20 px-2 py-0.5 rounded border border-amber-500/40">
                  <Upload className="w-3.5 h-3.5" />
                  <span>Attach PDF *</span>
                  <input
                    type="file"
                    accept=".pdf,application/pdf"
                    className="hidden"
                    onChange={(e) => {
                      const file = e.target.files?.[0];
                      if (file && norm) {
                        handlePiFileSelect(norm, file);
                      }
                    }}
                  />
                </label>
              </div>
            );
          },
        },
        {
          headerName: "Code*",
          field: "code",
          minWidth: 120,
        },
        {
          headerName: "Oyo Name*",
          field: "oyoName",
          minWidth: 160,
        },
        {
          headerName: "Hotel Name",
          field: "hotelName",
          minWidth: 150,
        },
        {
          headerName: "Operator",
          field: "operator",
          minWidth: 130,
        },
        {
          headerName: "Total Rooms",
          field: "totalRooms",
          minWidth: 110,
        },
        {
          headerName: "City*",
          field: "city",
          minWidth: 170,
          cellRenderer: (params: ICellRendererParams) => {
            const err = params.data?._errors?.city;
            const mod = params.data?._modifications?.city;
            const val = params.value != null ? String(params.value) : "";
            const rowNum = params.data?._rowNumber;

            if (err) {
              const cellErr = validationResult?.errors?.find(
                (e) => e.rowNumber === rowNum && e.field === "city",
              );
              const suggestions = cellErr?.suggestions || [];

              return (
                <div className="flex items-center justify-between w-full h-full gap-1 overflow-hidden">
                  <span
                    className="truncate text-destructive font-medium line-through text-xs"
                    title={err}
                  >
                    {val !== "" ? val : "—"}
                  </span>
                  {suggestions.length > 0 ? (
                    <div className="flex items-center gap-1 shrink-0">
                      {suggestions.slice(0, 2).map((s) => (
                        <button
                          key={s}
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            handleApplyCityCorrection(rowNum, s);
                          }}
                          className="inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-semibold bg-primary/10 hover:bg-primary hover:text-primary-foreground text-primary border border-primary/30 transition-colors cursor-pointer"
                          title={`Click to set city for Row ${rowNum} to "${s}"`}
                        >
                          Use {s}
                        </button>
                      ))}
                    </div>
                  ) : (
                    <AlertCircle className="w-3.5 h-3.5 shrink-0 text-destructive" />
                  )}
                </div>
              );
            }

            if (mod) {
              return (
                <div
                  className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
                  title={`Auto-modified from "${mod.originalValue}": ${mod.reason}`}
                >
                  <span className="truncate font-medium text-foreground">
                    {val}
                  </span>
                  <Badge
                    variant="outline"
                    className="text-[10px] px-1 py-0 h-4 border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 font-normal shrink-0 flex items-center gap-0.5"
                  >
                    <Sparkles className="w-2.5 h-2.5 text-amber-500 shrink-0" />
                    <span className="truncate max-w-[120px]">
                      was: {mod.originalValue}
                    </span>
                  </Badge>
                </div>
              );
            }

            return <span className="truncate">{val}</span>;
          },
        },
        {
          headerName: "Metro/Non-Metro*",
          field: "isMetro",
          minWidth: 150,
          cellRenderer: (params: ICellRendererParams) => {
            const err = params.data?._errors?.isMetro;
            const val = params.value != null ? String(params.value) : "";
            if (err) {
              return (
                <span
                  className="truncate text-destructive font-medium text-xs"
                  title={err}
                >
                  {val || "Missing Metro/Non-Metro"}
                </span>
              );
            }
            return <span className="truncate">{val}</span>;
          },
        },
        {
          headerName: "Cluster",
          field: "cluster",
          minWidth: 120,
        },
        {
          headerName: "Hub*",
          field: "hub",
          minWidth: 120,
        },
        {
          headerName: "Landmark",
          field: "landmark",
          minWidth: 130,
        },
        {
          headerName: "Address*",
          field: "address",
          minWidth: 180,
        },
        {
          headerName: "PIN",
          field: "pin",
          minWidth: 100,
        },
        {
          headerName: "Map Link",
          field: "mapLink",
          minWidth: 140,
        },
        {
          headerName: "Phone",
          field: "phone",
          minWidth: 120,
        },
        {
          headerName: "Internal Auditor(s)",
          field: "internalTeam",
          minWidth: 180,
          cellRenderer: (params: ICellRendererParams) => {
            const err = params.data?._errors?.internalTeam;
            const mod = params.data?._modifications?.internalTeam;
            const val = params.value != null ? String(params.value) : "";
            const rowNum = params.data?._rowNumber;

            if (err) {
              const cellErr = validationResult?.errors?.find(
                (e) => e.rowNumber === rowNum && e.field === "internalTeam",
              );
              const suggestions = cellErr?.suggestions || [];

              return (
                <div className="flex items-center justify-between w-full h-full gap-1 overflow-hidden">
                  <span
                    className="truncate text-destructive font-medium line-through text-xs"
                    title={err}
                  >
                    {val !== "" ? val : "—"}
                  </span>
                  {suggestions.length > 0 ? (
                    <div className="flex items-center gap-1 shrink-0">
                      {suggestions.slice(0, 2).map((s) => (
                        <button
                          key={s}
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            handleApplyAuditorCorrection(rowNum, s);
                          }}
                          className="inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-semibold bg-primary/10 hover:bg-primary hover:text-primary-foreground text-primary border border-primary/30 transition-colors cursor-pointer"
                          title={`Click to set internal auditor for Row ${rowNum} to "${s}"`}
                        >
                          Use {s}
                        </button>
                      ))}
                    </div>
                  ) : (
                    <AlertCircle className="w-3.5 h-3.5 shrink-0 text-destructive" />
                  )}
                </div>
              );
            }

            if (mod) {
              return (
                <div
                  className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
                  title={`Auto-modified from "${mod.originalValue}": ${mod.reason}`}
                >
                  <span className="truncate font-medium text-foreground">
                    {val}
                  </span>
                  <Badge
                    variant="outline"
                    className="text-[10px] px-1 py-0 h-4 border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 font-normal shrink-0 flex items-center gap-0.5"
                  >
                    <Sparkles className="w-2.5 h-2.5 text-amber-500 shrink-0" />
                    <span className="truncate max-w-[120px]">
                      was: {mod.originalValue}
                    </span>
                  </Badge>
                </div>
              );
            }

            return <span className="truncate">{val}</span>;
          },
        },
        {
          headerName: "Vendor(s)",
          field: "vendor",
          minWidth: 140,
        },
        {
          headerName: "Vendor Phone(s)",
          field: "vendorPhone",
          minWidth: 150,
        },
        {
          headerName: "Vendor day fee",
          field: "vendorDayFee",
          minWidth: 130,
        },
        {
          headerName: "Vendor night fee",
          field: "vendorNightFee",
          minWidth: 130,
        },
        {
          headerName: "Vendor agent(s)",
          field: "vendorAgents",
          minWidth: 140,
        },
        {
          headerName: "Vendor agent phones",
          field: "vendorAgentPhone",
          minWidth: 160,
        },
        {
          headerName: "Freelancer(s)",
          field: "freelancers",
          minWidth: 140,
        },
        {
          headerName: "Freelancer phones",
          field: "freelancersPhone",
          minWidth: 160,
        },
        {
          headerName: "Freelancers fee",
          field: "freelancersFee",
          minWidth: 130,
        },
        {
          headerName: "Note",
          field: "note",
          minWidth: 160,
        },
      ];
    }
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
        headerName: "RBM No.",
        field: "rbmNum",
        minWidth: 120,
      },
      {
        headerName: "PI No.*",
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
        headerName: "PI Amount",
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
        headerName: "PI Document*",
        field: "piDocument",
        minWidth: 165,
        sortable: false,
        filter: false,
        cellRenderer: (params: ICellRendererParams) => {
          const proformaNum = params.data?.proformaNum;
          const norm = normalizeInvoiceNumber(proformaNum);
          const hasExisting = Boolean(params.data?.hasPiDocument);
          const piDocUrl = params.data?.piDocumentUrl;
          const finalDocUrl = piDocUrl
            ? piDocUrl.startsWith("http")
              ? piDocUrl
              : `${apiUrl}${piDocUrl.startsWith("/") ? "" : "/"}${piDocUrl}`
            : undefined;
          const selectedFile = norm ? piFiles[norm] : undefined;

          if (hasExisting && finalDocUrl) {
            return (
              <div className="flex items-center gap-1.5 h-full">
                <a
                  href={finalDocUrl}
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
                  onClick={(e) => {
                    e.stopPropagation();
                    handleApplyPiDocToAll(selectedFile);
                  }}
                  className="inline-flex items-center px-1 py-0.5 rounded text-[9px] font-semibold bg-emerald-500/10 hover:bg-emerald-500 hover:text-white text-emerald-700 dark:text-emerald-300 border border-emerald-500/30 transition-colors cursor-pointer shrink-0"
                  title="Apply this same document to all proforma invoices in this import"
                >
                  Apply to all
                </button>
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
            <div className="flex items-center gap-1.5 h-full">
              <label
                className="cursor-pointer inline-flex items-center gap-1 text-xs font-semibold text-amber-700 dark:text-amber-400 hover:text-amber-800 dark:hover:text-amber-300 border border-amber-500/50 rounded px-2 py-0.5 bg-amber-500/10 hover:bg-amber-500/20 transition-colors"
                title={`Upload mandatory PI document for ${proformaNum || "this PI"}`}
              >
                <Upload className="w-3 h-3 shrink-0" />
                <span>Attach PDF *</span>
                <input
                  type="file"
                  accept=".pdf,application/pdf"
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
        headerName: "Party Code",
        field: "storeCode",
        minWidth: 140,
      },
      {
        headerName: "Party Name",
        field: "store",
        minWidth: 140,
      },
      {
        headerName: "From Date*",
        field: "fromDate",
        minWidth: 140,
        valueGetter: (params: any) =>
          params.data?.fromDate || params.data?.scheduledDate || "",
      },
      {
        headerName: "To Date",
        field: "toDate",
        minWidth: 140,
      },
      {
        headerName: "From Time*",
        field: "fromTime",
        minWidth: 120,
      },
      {
        headerName: "To Time*",
        field: "toTime",
        minWidth: 120,
      },
      {
        headerName: "Shift*",
        field: "shift",
        minWidth: 110,
      },
      {
        headerName: "Brand*",
        field: "brand",
        minWidth: 130,
      },
      {
        headerName: "City*",
        field: "city",
        minWidth: 170,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.city;
          const mod = params.data?._modifications?.city;
          const val = params.value != null ? String(params.value) : "";
          const rowNum = params.data?._rowNumber;

          if (err) {
            const cellErr = validationResult?.errors?.find(
              (e) => e.rowNumber === rowNum && e.field === "city",
            );
            const suggestions = cellErr?.suggestions || [];

            return (
              <div className="flex items-center justify-between w-full h-full gap-1 overflow-hidden">
                <span
                  className="truncate text-destructive font-medium line-through text-xs"
                  title={err}
                >
                  {val !== "" ? val : "—"}
                </span>
                {suggestions.length > 0 ? (
                  <div className="flex items-center gap-1 shrink-0">
                    {suggestions.slice(0, 2).map((s) => (
                      <button
                        key={s}
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          handleApplyCityCorrection(rowNum, s);
                        }}
                        className="inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-semibold bg-primary/10 hover:bg-primary hover:text-primary-foreground text-primary border border-primary/30 transition-colors cursor-pointer"
                        title={`Click to set city for Row ${rowNum} to "${s}"`}
                      >
                        Use {s}
                      </button>
                    ))}
                  </div>
                ) : (
                  <AlertCircle className="w-3.5 h-3.5 shrink-0 text-destructive" />
                )}
              </div>
            );
          }

          if (mod) {
            return (
              <div
                className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
                title={`Auto-modified from "${mod.originalValue}": ${mod.reason}`}
              >
                <span className="truncate font-medium text-foreground">
                  {val}
                </span>
                <Badge
                  variant="outline"
                  className="text-[10px] px-1 py-0 h-4 border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 font-normal shrink-0 flex items-center gap-0.5"
                >
                  <Sparkles className="w-2.5 h-2.5 text-amber-500 shrink-0" />
                  <span className="truncate max-w-[120px]">
                    was: {mod.originalValue}
                  </span>
                </Badge>
              </div>
            );
          }

          return <span className="truncate">{val}</span>;
        },
      },
      {
        headerName: "Metro/Non-Metro*",
        field: "isMetro",
        minWidth: 150,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.isMetro;
          const val = params.value != null ? String(params.value) : "";
          if (err) {
            return (
              <span
                className="truncate text-destructive font-medium text-xs"
                title={err}
              >
                {val || "Missing Metro/Non-Metro"}
              </span>
            );
          }
          return <span className="truncate">{val}</span>;
        },
      },
      {
        headerName: "GSTIN*",
        field: "gstin",
        minWidth: 165,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.gstin;
          const val = params.value != null ? String(params.value) : "";
          if (err) {
            return (
              <span
                className="truncate text-destructive font-medium text-xs"
                title={err}
              >
                {val || "Missing GSTIN"}
              </span>
            );
          }
          return <span className="truncate font-mono text-xs">{val}</span>;
        },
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
        headerName: "Address",
        field: "address",
        minWidth: 180,
      },
      {
        headerName: "Type (Store, Distributor, Warehouse)*",
        field: "storeType",
        minWidth: 160,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.storeType;
          const val = params.value != null ? String(params.value) : "";
          if (err) {
            return (
              <span
                className="truncate text-destructive font-medium text-xs"
                title={err}
              >
                {val || "Missing Store Type"}
              </span>
            );
          }
          return <span className="truncate">{val}</span>;
        },
      },
      {
        headerName: "Commercial",
        field: "commercial",
        minWidth: 130,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.commercial;
          const val = params.value != null ? String(params.value) : "";
          if (err) {
            return (
              <span
                className="truncate text-destructive font-medium text-xs"
                title={err}
              >
                {val || "Missing Commercial"}
              </span>
            );
          }
          return <span className="truncate">{val}</span>;
        },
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
        headerName: "Sub/Super-stockist (Distributor)",
        field: "stockistType",
        minWidth: 140,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.stockistType;
          const val = params.value != null ? String(params.value) : "";
          if (err) {
            return (
              <span
                className="truncate text-destructive font-medium text-xs"
                title={err}
              >
                {val || "Invalid Stockist Type"}
              </span>
            );
          }
          return <span className="truncate">{val}</span>;
        },
      },
      {
        headerName: "Internal Team",
        field: "internalTeam",
        minWidth: 180,
        cellRenderer: (params: ICellRendererParams) => {
          const err = params.data?._errors?.internalTeam;
          const mod = params.data?._modifications?.internalTeam;
          const val = params.value != null ? String(params.value) : "";
          const rowNum = params.data?._rowNumber;

          if (err) {
            const cellErr = validationResult?.errors?.find(
              (e) => e.rowNumber === rowNum && e.field === "internalTeam",
            );
            const suggestions = cellErr?.suggestions || [];

            return (
              <div className="flex items-center justify-between w-full h-full gap-1 overflow-hidden">
                <span
                  className="truncate text-destructive font-medium line-through text-xs"
                  title={err}
                >
                  {val !== "" ? val : "—"}
                </span>
                {suggestions.length > 0 ? (
                  <div className="flex items-center gap-1 shrink-0">
                    {suggestions.slice(0, 2).map((s) => (
                      <button
                        key={s}
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          handleApplyAuditorCorrection(rowNum, s);
                        }}
                        className="inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-semibold bg-primary/10 hover:bg-primary hover:text-primary-foreground text-primary border border-primary/30 transition-colors cursor-pointer"
                        title={`Click to set internal auditor for Row ${rowNum} to "${s}"`}
                      >
                        Use {s}
                      </button>
                    ))}
                  </div>
                ) : (
                  <AlertCircle className="w-3.5 h-3.5 shrink-0 text-destructive" />
                )}
              </div>
            );
          }

          if (mod) {
            return (
              <div
                className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
                title={`Auto-modified from "${mod.originalValue}": ${mod.reason}`}
              >
                <span className="truncate font-medium text-foreground">
                  {val}
                </span>
                <Badge
                  variant="outline"
                  className="text-[10px] px-1 py-0 h-4 border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 font-normal shrink-0 flex items-center gap-0.5"
                >
                  <Sparkles className="w-2.5 h-2.5 text-amber-500 shrink-0" />
                  <span className="truncate max-w-[120px]">
                    was: {mod.originalValue}
                  </span>
                </Badge>
              </div>
            );
          }

          return <span className="truncate">{val}</span>;
        },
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
        headerName: "Vendor Day Fee",
        field: "vendorDayFee",
        minWidth: 130,
      },
      {
        headerName: "Vendor Night Fee",
        field: "vendorNightFee",
        minWidth: 130,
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
      {
        headerName: "Note",
        field: "note",
        minWidth: 160,
      },
    ];
  }, [
    isOyo,
    piFiles,
    validationResult,
    handlePiFileSelect,
    handleRemovePiFile,
    handleApplyPiDocToAll,
    handleApplyCityCorrection,
    handleApplyAuditorCorrection,
  ]);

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
            params.data?._modifications?.[field],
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
              className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden text-destructive font-medium"
              title={err}
            >
              <span className="truncate">{val !== "" ? val : "—"}</span>
              <AlertCircle className="w-3.5 h-3.5 shrink-0 text-destructive" />
            </div>
          );
        }

        if (mod) {
          return (
            <div
              className="flex items-center justify-between w-full h-full gap-1.5 overflow-hidden"
              title={`Auto-modified from "${mod.originalValue}": ${mod.reason}`}
            >
              <span className="truncate font-medium text-foreground">
                {val}
              </span>
              <Badge
                variant="outline"
                className="text-[10px] px-1 py-0 h-4 border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 font-normal shrink-0 flex items-center gap-0.5"
              >
                <Sparkles className="w-2.5 h-2.5 text-amber-500 shrink-0" />
                <span className="truncate max-w-[120px]">
                  was: {mod.originalValue}
                </span>
              </Badge>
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

    if (missingPiDocNumbers.length > 0) {
      notify(
        `Uploading all PI documents is mandatory. Please attach documents for: ${missingPiDocNumbers.join(", ")}`,
        { type: "warning" },
      );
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

      if (Object.keys(cityOverrides).length > 0) {
        formData.append("cityOverrides", JSON.stringify(cityOverrides));
      }

      if (Object.keys(auditorOverrides).length > 0) {
        formData.append("auditorOverrides", JSON.stringify(auditorOverrides));
      }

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
      queryClient.invalidateQueries({ queryKey: ["dashboardStats"] });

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
            {isOyo
              ? "Download the Oyo audits import template, fill in the hotel details and auditor assignments, and upload below."
              : "Download the audits import template, fill in the audit schedules and proforma invoice details, and upload below."}
          </p>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          <Button
            variant="outline"
            size="sm"
            onClick={() => setShowGuide(!showGuide)}
            className="shrink-0 gap-1.5 text-xs font-medium"
          >
            <HelpCircle className="h-4 w-4 text-primary" />
            {showGuide ? "Hide Column Guide" : "Template Column Guide"}
          </Button>

          <Button
            variant="outline"
            size="sm"
            onClick={handleDownloadTemplate}
            disabled={downloadingTemplate}
            className="shrink-0 gap-2 text-xs"
          >
            {downloadingTemplate ? (
              <Loader2 className="h-4 w-4 animate-spin text-primary" />
            ) : (
              <Download className="h-4 w-4 text-primary" />
            )}
            {isOyo
              ? "Download Oyo audits import template"
              : "Download audits import template"}
          </Button>
        </div>
      </div>

      {/* Template Headers Description Section */}
      {showGuide && (
        <Card className="border shadow-xs overflow-hidden">
          <CardHeader className="p-4 pb-3 bg-muted/30 border-b">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
              <div>
                <CardTitle className="text-base font-semibold flex items-center gap-2">
                  <FileSpreadsheet className="w-4 h-4 text-primary" />
                  {isOyo
                    ? "Oyo Audits Template Column Reference"
                    : "Audits Template Column Reference"}
                </CardTitle>
                <CardDescription className="text-xs mt-0.5">
                  {isOyo
                    ? "Complete guide for all 25 Oyo template headers, expected formats, and validation rules."
                    : "Complete guide for all 30 template headers, expected formats, and validation rules."}
                </CardDescription>
              </div>
              <div className="flex items-center gap-1.5 flex-wrap">
                <Badge
                  variant="destructive"
                  className="text-[10px] font-normal"
                >
                  {isOyo ? "* 7 Required Columns" : "* 6 Required Columns"}
                </Badge>
                <Badge
                  variant="secondary"
                  className="text-[10px] font-normal border border-amber-500/40 text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/20"
                >
                  1 Conditional (PI Amount)
                </Badge>
                <Badge variant="outline" className="text-[10px] font-normal">
                  {isOyo ? "16 Optional Columns" : "22 Optional Columns"}
                </Badge>
              </div>
            </div>
          </CardHeader>
          <CardContent className="p-0">
            <div className="bg-amber-500/10 border-b border-amber-500/20 px-4 py-2 text-xs text-amber-700 dark:text-amber-400 flex items-center gap-2">
              <HelpCircle className="h-4 w-4 shrink-0" />
              <span>
                <strong>Note on Audit ID:</strong> Audit ID is received from the
                application and it need not be changed. Consequently, that is
                how the application recognises which audit updated values are
                for.
              </span>
            </div>
            {!isOyo && (
              <div className="bg-blue-500/10 border-b border-blue-500/20 px-4 py-2 text-xs text-blue-700 dark:text-blue-400 flex items-center gap-2">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>
                  <strong>Mandatory SOH & Stock Value:</strong> When the audit
                  brand uses <strong>per-piece</strong>,{" "}
                  <strong>min fixed / per-piece</strong>, or{" "}
                  <strong>slab with per-piece</strong> commercial terms,
                  providing both <code>SOH</code> (Stock On Hand) and{" "}
                  <code>Stock Value</code> is strictly mandatory.
                </span>
              </div>
            )}
            <div className="max-h-[420px] overflow-y-auto">
              <table className="w-full text-xs text-left border-collapse">
                <thead className="bg-muted/50 sticky top-0 border-b text-[11px] font-semibold text-muted-foreground uppercase tracking-wider">
                  <tr>
                    <th className="py-2.5 px-4 w-[200px]">Header Name</th>
                    <th className="py-2.5 px-3 w-[110px]">Requirement</th>
                    <th className="py-2.5 px-3 w-[170px]">Expected Format</th>
                    <th className="py-2.5 px-4">Description & Rules</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {(isOyo
                    ? OYO_TEMPLATE_HEADERS_DOCS
                    : TEMPLATE_HEADERS_DOCS
                  ).map((doc, idx) => (
                    <tr
                      key={idx}
                      className="hover:bg-muted/20 transition-colors"
                    >
                      <td className="py-2 px-4 font-mono font-semibold text-foreground">
                        {doc.header}
                      </td>
                      <td className="py-2 px-3">
                        {doc.requirement === "required" ? (
                          <Badge
                            variant="destructive"
                            className="text-[10px] py-0 px-1.5"
                          >
                            Required *
                          </Badge>
                        ) : doc.requirement === "conditional" ? (
                          <Badge
                            variant="secondary"
                            className="text-[10px] py-0 px-1.5 border border-amber-500/40 text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/20"
                          >
                            Conditional
                          </Badge>
                        ) : (
                          <Badge
                            variant="outline"
                            className="text-[10px] py-0 px-1.5 text-muted-foreground"
                          >
                            Optional
                          </Badge>
                        )}
                      </td>
                      <td className="py-2 px-3 font-mono text-[11px] text-muted-foreground">
                        {doc.format}
                      </td>
                      <td className="py-2 px-4 text-muted-foreground">
                        <span className="text-foreground">
                          {doc.description}
                        </span>
                        {doc.notes && (
                          <span className="block text-[11px] text-primary/80 font-medium mt-0.5">
                            Note: {doc.notes}
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
      )}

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
              Supports .xlsx and .xls formats with client, PI, and audit details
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

          {/* Missing PI Documents Alert */}
          {missingPiDocNumbers.length > 0 && (
            <div className="p-3.5 rounded-lg border border-amber-500/40 bg-amber-500/10 text-amber-900 dark:text-amber-200 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 text-xs">
              <div className="flex items-start gap-3">
                <AlertCircle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                <div className="space-y-1">
                  <div className="font-semibold text-sm text-amber-800 dark:text-amber-300">
                    PI Document Upload Required ({missingPiDocNumbers.length}{" "}
                    proforma invoice{missingPiDocNumbers.length > 1 ? "s" : ""}{" "}
                    pending upload)
                  </div>
                  <div>
                    Uploading PI documents is mandatory for proforma invoices
                    that do not already have one stored. Please select audits to
                    attach a PI document, or attach individually in the{" "}
                    <strong>PI Document*</strong> column for:{" "}
                    <span className="font-mono font-medium">
                      {missingPiDocNumbers.join(", ")}
                    </span>{" "}
                    before importing.
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* Batch PI Document Toolbar for Selected Audits */}
          {selectedRowsCount > 0 && (
            <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between p-2.5 px-4 bg-primary/10 border border-primary/30 rounded-lg shadow-sm gap-3">
              <div className="flex items-center gap-2">
                <Badge variant="default" className="font-semibold text-xs">
                  {selectedRowsCount} Audit{selectedRowsCount > 1 ? "s" : ""}{" "}
                  Selected
                </Badge>
                <span className="text-xs text-muted-foreground hidden sm:inline">
                  Select audits and upload a single PI document to assign to all
                  of them together.
                </span>
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <label className="cursor-pointer inline-flex items-center gap-1.5 text-xs font-semibold px-3 py-1.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 shadow-xs transition-colors">
                  <Upload className="w-3.5 h-3.5" />
                  <span>Attach PI Doc to Selected ({selectedRowsCount})</span>
                  <input
                    type="file"
                    accept=".pdf,application/pdf"
                    className="hidden"
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      if (f) {
                        handleApplyPiDocToSelectedAudits(f);
                        e.target.value = "";
                      }
                    }}
                  />
                </label>
                <Button
                  variant="ghost"
                  size="sm"
                  className="h-8 text-xs text-muted-foreground hover:text-foreground cursor-pointer"
                  onClick={() => gridApi?.deselectAll()}
                >
                  <X className="w-3.5 h-3.5 mr-1" />
                  Deselect
                </Button>
              </div>
            </div>
          )}

          {/* AG Grid validity preview */}
          <div className="rounded-xl border overflow-hidden shadow-xs bg-card">
            <style>{`
              .cell-has-error {
                background-color: rgba(239, 68, 68, 0.15) !important;
                border: 1px solid rgba(239, 68, 68, 0.4) !important;
                color: #ef4444 !important;
              }
              .cell-has-modification {
                background-color: rgba(245, 158, 11, 0.12) !important;
                border-bottom: 2px solid #f59e0b !important;
              }
              .dark .cell-has-modification {
                background-color: rgba(245, 158, 11, 0.20) !important;
                border-bottom: 2px solid #fbbf24 !important;
              }
            `}</style>
            <div
              className={`${gridThemeClass} w-full h-[520px] font-sans text-xs`}
            >
              <AgGridReact
                rowData={rowData}
                columnDefs={columnDefs}
                defaultColDef={defaultColDef}
                suppressCellFocus={true}
                onGridReady={onGridReady}
                pagination={true}
                paginationPageSize={50}
                paginationPageSizeSelector={[25, 50, 100, 200]}
                rowSelection={{
                  mode: "multiRow",
                  headerCheckbox: true,
                  checkboxes: true,
                  enableClickSelection: false,
                }}
                selectionColumnDef={{
                  pinned: "left",
                  width: 50,
                  minWidth: 50,
                  maxWidth: 50,
                }}
                onSelectionChanged={onSelectionChanged}
              />
            </div>
          </div>

          {/* Legend & Summary Info */}
          <div className="flex flex-wrap items-center justify-between text-xs text-muted-foreground gap-2 pt-1">
            <div className="flex items-center gap-4">
              <div className="flex items-center gap-1.5">
                <span className="inline-block w-3 h-3 rounded-xs bg-red-500/20 border-b-2 border-red-500" />
                <span>Red cell = Invalid data (hover to see why)</span>
              </div>
              <div className="flex items-center gap-1.5">
                <span className="inline-block w-3 h-3 rounded-xs bg-amber-500/20 border-b-2 border-amber-500" />
                <span>
                  Amber cell = Auto-modified (historical / typo / first-name
                  expansion)
                </span>
              </div>
              <div className="flex items-center gap-1.5">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400" />
                <span>Valid audit row</span>
              </div>
            </div>
            <div>
              Showing {rowData.length} of {validationResult.totalRows} row(s)
            </div>
          </div>

          {/* Auto-Modifications Applied Drawer */}
          {validationResult.modifications &&
            validationResult.modifications.length > 0 && (
              <div className="rounded-md border border-amber-500/30 bg-amber-500/5 p-3 flex flex-col gap-2">
                <div
                  className="flex items-center justify-between cursor-pointer select-none"
                  onClick={() =>
                    setShowModificationsDrawer(!showModificationsDrawer)
                  }
                >
                  <div className="flex items-center gap-2">
                    <Sparkles className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                    <span className="text-sm font-semibold text-amber-800 dark:text-amber-300">
                      Auto-Modifications Applied (
                      {validationResult.modifications.length} value
                      {validationResult.modifications.length > 1 ? "s" : ""})
                    </span>
                  </div>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="h-6 px-2 text-xs text-muted-foreground cursor-pointer"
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
                    {validationResult.modifications.map((mod, idx) => (
                      <div
                        key={idx}
                        className="flex items-center gap-2 pt-1.5 pb-1 text-foreground flex-wrap"
                      >
                        <Badge
                          variant="outline"
                          className="font-mono text-[11px] px-1.5 py-0 shrink-0"
                        >
                          Row {mod.rowNumber}
                        </Badge>
                        <Badge
                          variant="secondary"
                          className="text-[11px] px-1.5 py-0 shrink-0"
                        >
                          {mod.columnHeader}
                        </Badge>
                        <div className="flex items-center gap-1.5 flex-1 min-w-0">
                          <span className="line-through text-muted-foreground">
                            {mod.originalValue}
                          </span>
                          <ArrowRight className="w-3 h-3 text-amber-600 dark:text-amber-400 shrink-0" />
                          <span className="font-semibold text-emerald-700 dark:text-emerald-400">
                            {mod.modifiedValue}
                          </span>
                          <span className="text-muted-foreground text-[11px]">
                            ({mod.reason})
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

          {/* Detailed Issues Breakdown Drawer */}
          {validationResult.errors && validationResult.errors.length > 0 && (
            <div className="rounded-md border border-destructive/30 bg-destructive/5 p-3 flex flex-col gap-2">
              <div
                className="flex items-center justify-between cursor-pointer select-none"
                onClick={() => setShowErrorDrawer(!showErrorDrawer)}
              >
                <div className="flex items-center gap-2">
                  <AlertTriangle className="h-4 w-4 text-destructive shrink-0" />
                  <span className="text-sm font-semibold text-destructive">
                    Detailed Mistakes Breakdown (
                    {validationResult.errors.length} issue
                    {validationResult.errors.length > 1 ? "s" : ""})
                  </span>
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-6 px-2 text-xs text-muted-foreground cursor-pointer"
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
                  {validationResult.errors.map((err, idx) => (
                    <div
                      key={idx}
                      className="flex items-start gap-2 pt-1.5 pb-1 text-foreground"
                    >
                      <Badge
                        variant="outline"
                        className="font-mono text-[11px] px-1.5 py-0 shrink-0"
                      >
                        Row {err.rowNumber}
                      </Badge>
                      <Badge
                        variant="secondary"
                        className="text-[11px] px-1.5 py-0 shrink-0"
                      >
                        {err.columnHeader}
                      </Badge>
                      <div className="flex-1 min-w-0">
                        <span className="text-destructive font-medium">
                          {err.message}
                        </span>
                        {err.rawValue && err.rawValue.trim() !== "" && (
                          <span className="text-muted-foreground ml-1.5">
                            (Provided: "{err.rawValue}")
                          </span>
                        )}
                        {err.suggestions && err.suggestions.length > 0 && (
                          <div className="flex flex-wrap items-center gap-1.5 mt-1">
                            <span className="text-[11px] font-medium text-muted-foreground">
                              Suggested correction
                              {err.suggestions.length > 1 ? "s" : ""}:
                            </span>
                            {err.suggestions.map((suggestion, sIdx) =>
                              err.field === "city" ? (
                                <button
                                  key={sIdx}
                                  type="button"
                                  onClick={() =>
                                    handleApplyCityCorrection(
                                      err.rowNumber,
                                      suggestion,
                                    )
                                  }
                                  className="inline-flex items-center gap-1 text-[11px] font-medium px-2 py-0.5 rounded border border-primary/40 bg-primary/10 hover:bg-primary hover:text-primary-foreground text-primary transition-colors cursor-pointer"
                                  title={`Click to set city for Row ${err.rowNumber} to "${suggestion}"`}
                                >
                                  <CheckCircle2 className="w-3 h-3 shrink-0" />
                                  <span>Use {suggestion}</span>
                                </button>
                              ) : err.field === "internalTeam" ? (
                                <button
                                  key={sIdx}
                                  type="button"
                                  onClick={() =>
                                    handleApplyAuditorCorrection(
                                      err.rowNumber,
                                      suggestion,
                                    )
                                  }
                                  className="inline-flex items-center gap-1 text-[11px] font-medium px-2 py-0.5 rounded border border-primary/40 bg-primary/10 hover:bg-primary hover:text-primary-foreground text-primary transition-colors cursor-pointer"
                                  title={`Click to set internal auditor for Row ${err.rowNumber} to "${suggestion}"`}
                                >
                                  <CheckCircle2 className="w-3 h-3 shrink-0" />
                                  <span>Use {suggestion}</span>
                                </button>
                              ) : (
                                <Badge
                                  key={sIdx}
                                  variant="outline"
                                  className="text-[11px] font-normal border-primary/30 bg-primary/5 text-primary"
                                >
                                  {suggestion}
                                </Badge>
                              ),
                            )}
                          </div>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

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
                disabled={
                  !validationResult.valid ||
                  isImporting ||
                  missingPiDocNumbers.length > 0
                }
                className="gap-2 text-xs font-semibold px-6"
                title={
                  missingPiDocNumbers.length > 0
                    ? `Please attach required PI documents for: ${missingPiDocNumbers.join(", ")}`
                    : undefined
                }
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
