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
  FileSpreadsheet,
  Filter,
  HelpCircle,
  Loader2,
  RefreshCw,
  Sparkles,
  Upload,
} from "lucide-react";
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

export const UPDATE_TEMPLATE_HEADERS_DOCS: HeaderDoc[] = [
  {
    header: "Audit ID",
    requirement: "required",
    format: "Numeric ID",
    description: "Unique system identifier for the audit to update. Received from the application and must not be changed.",
    notes: "Audit ID is received from the application and it need not be changed.",
  },
  {
    header: "PI No.*",
    requirement: "required",
    format: "Alphanumeric text",
    description: "Proforma Invoice identifier of the audit.",
    notes: "New PI number is strictly disallowed.",
  },
  {
    header: "PI Amount",
    requirement: "conditional",
    format: "Number (INR)",
    description: "Total invoice base amount.",
    notes: "New PI amount is strictly disallowed.",
  },
  {
    header: "Party Code",
    requirement: "optional",
    format: "Alphanumeric code",
    description: "Unique store / party code. Can be updated.",
  },
  {
    header: "Party Name",
    requirement: "optional",
    format: "Text",
    description: "Store, warehouse, or destination party name. Can be updated.",
  },
  {
    header: "From Date*",
    requirement: "required",
    format: "YYYY-MM-DD or DD/MM/YYYY",
    description: "Scheduled target start date. Can be set to any date (past, present, or future).",
    notes: "Rescheduling an audit (changing an existing date) gets logged and reflected in the BH Rescheduled audits view.",
  },
  {
    header: "To Date*",
    requirement: "required",
    format: "YYYY-MM-DD or DD/MM/YYYY",
    description: "Scheduled target end date. Can be set to any date (past, present, or future).",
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
    description: "Audit shift (Day Shift, Night Shift).",
  },
  {
    header: "Brand*",
    requirement: "required",
    format: "Text",
    description: "Brand associated with the audit location.",
    notes: "The brand must already exist in the Client Directory under your client. Cannot create new brands through bulk update.",
  },
  {
    header: "City*",
    requirement: "required",
    format: "Text",
    description: "City where the audit will take place.",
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
    requirement: "optional",
    format: "Integer number",
    description: "Stock On Hand count of items.",
  },
  {
    header: "Stock Value",
    requirement: "optional",
    format: "Number (INR)",
    description: "Total monetary stock value at the store.",
  },
  {
    header: "Sub/Super-stockist (Distributor)",
    requirement: "optional",
    format: "Text",
    description: "Distributor classification (Super-stockist, Sub-stockist).",
  },
  {
    header: "Internal Team",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Names of assigned internal auditors. If an auditor assignment is removed, the audit appears in their 'Assignment removed' view with read-only access.",
  },
  {
    header: "Vendor",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Vendor agency name(s). Existing vendors matched by name/phone or fuzzy match; new ones are created.",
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
    description: "Names of vendor agents / variable staff.",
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
    description: "Names of freelance auditors.",
  },
  {
    header: "Freelancers Phone No.s",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Phone numbers for each freelance auditor.",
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
    description: "Special remarks or instructions for the audit.",
  },
  {
    header: "Update note",
    requirement: "conditional",
    format: "Text",
    description: "Description of the changes made and reason for update.",
    notes: "Mandatory when changing an existing audit date or modifying completed audits; optional otherwise.",
  },
];

export const OYO_UPDATE_TEMPLATE_HEADERS_DOCS: HeaderDoc[] = [
  {
    header: "Audit ID",
    requirement: "required",
    format: "Numeric ID",
    description: "Unique system identifier for the audit to update. Received from the application and must not be changed.",
    notes: "Audit ID is received from the application and it need not be changed.",
  },
  {
    header: "PI No.*",
    requirement: "required",
    format: "Alphanumeric text",
    description: "Proforma Invoice identifier of the audit.",
    notes: "New PI number is strictly disallowed.",
  },
  {
    header: "PI Amount",
    requirement: "conditional",
    format: "Number (INR)",
    description: "Total invoice base amount.",
    notes: "New PI amount is strictly disallowed.",
  },
  {
    header: "Code*",
    requirement: "required",
    format: "Alphanumeric text",
    description: "Unique Oyo property store code.",
  },
  {
    header: "Oyo Name*",
    requirement: "required",
    format: "Text",
    description: "Property name registered with Oyo.",
  },
  {
    header: "Hotel Name",
    requirement: "optional",
    format: "Text",
    description: "Local name of the hotel property.",
  },
  {
    header: "Operator",
    requirement: "optional",
    format: "Text",
    description: "Operator or property manager name.",
  },
  {
    header: "Total Rooms",
    requirement: "optional",
    format: "Integer",
    description: "Total room inventory of the property.",
  },
  {
    header: "City*",
    requirement: "required",
    format: "Text",
    description: "City where the hotel is located.",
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
    description: "Oyo operational cluster code or name.",
  },
  {
    header: "Hub*",
    requirement: "required",
    format: "Text",
    description: "Oyo regional operational hub.",
  },
  {
    header: "Landmark",
    requirement: "optional",
    format: "Text",
    description: "Nearby landmark or navigation reference.",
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
    description: "Property reception or manager contact phone number.",
  },
  {
    header: "Internal Auditor(s)",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Assigned internal auditor name(s).",
  },
  {
    header: "Vendor(s)",
    requirement: "optional",
    format: "Comma-separated text",
    description: "Vendor agency name(s).",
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
    description: "Names of vendor agents / variable staff.",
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
    description: "Names of freelance auditors.",
  },
  {
    header: "Freelancer phones",
    requirement: "optional",
    format: "Comma-separated phone numbers",
    description: "Phone numbers for each freelance auditor.",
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
    description: "Special remarks or instructions for the audit.",
  },
  {
    header: "Update note*",
    requirement: "required",
    format: "Text",
    description: "Description of the changes made and reason for update.",
  },
];

export const BulkUpdatePage = () => {
  const navigate = useNavigate();
  const notify = useNotify();
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [file, setFile] = useState<File | null>(null);
  const [showGuide, setShowGuide] = useState(false);
  const [validating, setValidating] = useState(false);
  const [validationResult, setValidationResult] =
    useState<AuditsValidationResponse | null>(null);
  const [validationError, setValidationError] = useState<string | null>(null);
  const [cityOverrides, setCityOverrides] = useState<Record<number, string>>({});
  const [auditorOverrides, setAuditorOverrides] = useState<Record<number, string>>({});
  const [isUpdating, setIsUpdating] = useState(false);
  const [filterErrorsOnly, setFilterErrorsOnly] = useState(false);
  const [showModificationsDrawer, setShowModificationsDrawer] = useState(true);
  const [showErrorDrawer, setShowErrorDrawer] = useState(true);
  const [gridApi, setGridApi] = useState<GridApi | null>(null);

  const { data: identity } = useGetIdentity();
  const isOyoUser = Boolean(identity?.isOyo);
  const isOyo =
    isOyoUser ||
    Boolean(
      validationResult?.columns?.includes("hub") ||
        validationResult?.columns?.includes("hotelName") ||
        validationResult?.columns?.includes("cluster")
    );

  const handleDownloadTemplate = async () => {
    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) headers["Authorization"] = `Bearer ${token}`;
      const query = isOyo ? "?isOyo=true" : "";
      const res = await fetch(`${apiUrl}/audits/export-update-template${query}`, { headers });
      if (!res.ok) throw new Error("Failed to download update template");
      const blob = await res.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.setAttribute("download", isOyo ? "oyo_audits_update_template.xlsx" : "audits_update_template.xlsx");
      document.body.appendChild(link);
      link.click();
      link.parentNode?.removeChild(link);
      window.URL.revokeObjectURL(url);
    } catch {
      notify("Failed to download update template", { type: "error" });
    }
  };

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const handleValidateFile = useCallback(async (selectedFile: File) => {
    setValidating(true);
    setValidationError(null);
    setValidationResult(null);

    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const formData = new FormData();
      formData.append("auditsFile", selectedFile);

      const res = await fetch(`${apiUrl}/audits/validate-update`, {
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
    const files = e.target.files;
    if (files && files.length > 0) {
      const selected = files[0];
      setFile(selected);
      handleValidateFile(selected);
    }
  };

  const handleDrop = (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      const selected = e.dataTransfer.files[0];
      setFile(selected);
      handleValidateFile(selected);
    }
  };

  const handleReset = () => {
    setFile(null);
    setValidationResult(null);
    setValidationError(null);
    setCityOverrides({});
    setAuditorOverrides({});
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
          (e) => !(e.rowNumber === rowNumber && e.field === "city")
        );

        const existingModIdx = (prev.modifications || []).findIndex(
          (m) => m.rowNumber === rowNumber && m.field === "city"
        );
        const originalVal =
          prev.errors.find((e) => e.rowNumber === rowNumber && e.field === "city")
            ?.rawValue || "";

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

        const valid = updatedErrors.length === 0 && prev.fileErrors.length === 0;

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
    [gridApi, notify]
  );

  const handleApplyAuditorCorrection = useCallback(
    (rowNumber: number, selectedAuditor: string) => {
      setAuditorOverrides((prev) => ({ ...prev, [rowNumber]: selectedAuditor }));

      setValidationResult((prev) => {
        if (!prev) return null;

        const updatedRows = prev.rows.map((r) => {
          if (r._rowNumber === rowNumber) {
            const originalVal =
              r._modifications?.internalTeam?.originalValue || r.internalTeam || "";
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
          (e) => !(e.rowNumber === rowNumber && e.field === "internalTeam")
        );

        const existingModIdx = (prev.modifications || []).findIndex(
          (m) => m.rowNumber === rowNumber && m.field === "internalTeam"
        );
        const originalVal =
          prev.errors.find((e) => e.rowNumber === rowNumber && e.field === "internalTeam")
            ?.rawValue || "";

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

        const valid = updatedErrors.length === 0 && prev.fileErrors.length === 0;

        return {
          ...prev,
          rows: updatedRows,
          errors: updatedErrors,
          errorCount: updatedErrors.length,
          modifications: updatedModifications,
          valid,
        };
      });

      notify(`Row ${rowNumber}: Internal Team updated to "${selectedAuditor}"`, {
        type: "info",
      });

      setTimeout(() => {
        gridApi?.refreshCells({ force: true });
      }, 50);
    },
    [gridApi, notify]
  );

  const columnDefs: ColDef[] = useMemo(() => {
    if (!validationResult || !validationResult.columns) return [];
    const isOyoCols =
      isOyo ||
      validationResult.columns.includes("hub") ||
      validationResult.columns.includes("hotelName") ||
      validationResult.columns.includes("cluster");

    const baseCols: ColDef[] = [
      {
        headerName: "#",
        field: "_rowNumber",
        width: 65,
        pinned: "left",
        cellClass: "font-mono text-center text-xs text-muted-foreground",
      },
    ];

    const dataCols: ColDef[] = validationResult.columns.map((colKey) => {
      let displayName = colKey;
      if (colKey === "auditId") displayName = "Audit ID";
      else if (colKey === "updateNote") displayName = "Update note*";
      else if (colKey === "client") displayName = "Client*";
      else if (colKey === "rbm") displayName = "RBM";
      else if (colKey === "rbmNum") displayName = "RBM No.";
      else if (colKey === "piNum" || colKey === "proformaNum") displayName = "PI No.*";
      else if (colKey === "piAmount" || colKey === "proformaAmount") displayName = "PI Amount";
      else if (colKey === "partyCode") displayName = isOyoCols ? "Code*" : "Party Code";
      else if (colKey === "partyName") displayName = isOyoCols ? "Oyo Name*" : "Party Name";
      else if (colKey === "hotelName") displayName = "Hotel Name";
      else if (colKey === "operator") displayName = "Operator";
      else if (colKey === "totalRooms") displayName = "Total Rooms";
      else if (colKey === "city") displayName = "City*";
      else if (colKey === "isMetro") displayName = "Metro/Non-Metro*";
      else if (colKey === "gstin") displayName = "GSTIN*";
      else if (colKey === "cluster") displayName = "Cluster";
      else if (colKey === "hub") displayName = "Hub*";
      else if (colKey === "landmark") displayName = "Landmark";
      else if (colKey === "address") displayName = isOyoCols ? "Address*" : "Address";
      else if (colKey === "pin") displayName = "PIN";
      else if (colKey === "mapLink") displayName = "Map Link";
      else if (colKey === "fromDate") displayName = "From Date*";
      else if (colKey === "toDate") displayName = "To Date*";
      else if (colKey === "auditDate") displayName = "From Date*";
      else if (colKey === "shift") displayName = "Shift*";
      else if (colKey === "fromTime") displayName = "From Time*";
      else if (colKey === "toTime") displayName = "To Time*";
      else if (colKey === "brand") displayName = "Brand*";
      else if (colKey === "phone") displayName = "Phone";
      else if (colKey === "email") displayName = "Email";
      else if (colKey === "type") displayName = "Type (Store, Distributor, Warehouse)*";
      else if (colKey === "commercial") displayName = "Commercial*";
      else if (colKey === "soh") displayName = "SOH";
      else if (colKey === "stockValue") displayName = "Stock Value";
      else if (colKey === "stockistType") displayName = "Sub/Super-stockist";
      else if (colKey === "internalTeam") displayName = isOyoCols ? "Internal Auditor(s)" : "Internal Team";
      else if (colKey === "vendor") displayName = isOyoCols ? "Vendor(s)" : "Vendor";
      else if (colKey === "vendorPhone") displayName = isOyoCols ? "Vendor Phone(s)" : "Vendor Phone";
      else if (colKey === "vendorDayFee") displayName = isOyoCols ? "Vendor day fee" : "Vendor Day Fee";
      else if (colKey === "vendorNightFee") displayName = isOyoCols ? "Vendor night fee" : "Vendor Night Fee";
      else if (colKey === "vendorFee") displayName = isOyoCols ? "Vendor fee" : "Vendor Fee";
      else if (colKey === "vendorAgents") displayName = isOyoCols ? "Vendor agent(s)" : "Vendor Agents";
      else if (colKey === "vendorAgentPhones" || colKey === "vendorAgentPhone") displayName = isOyoCols ? "Vendor agent phones" : "Vendor Agent Phone";
      else if (colKey === "freelancers") displayName = isOyoCols ? "Freelancer(s)" : "Freelancers";
      else if (colKey === "freelancersPhone" || colKey === "freelancerPhone") displayName = isOyoCols ? "Freelancer phones" : "Freelancers Phone";
      else if (colKey === "freelancersFee" || colKey === "freelancerFee") displayName = isOyoCols ? "Freelancers fee" : "Freelancers Fee";
      else if (colKey === "note") displayName = "Note";

      return {
        headerName: displayName,
        field: colKey,
        minWidth: colKey === "address" ? 220 : colKey === "updateNote" ? 250 : 130,
        flex: colKey === "updateNote" || colKey === "address" ? 2 : 1,
        cellRenderer: (params: ICellRendererParams) => {
          const rowData = params.data;
          const cellError: AuditCellError | undefined =
            rowData?._errors?.[colKey];
          const modification: AuditModification | undefined =
            rowData?._modifications?.[colKey];
          const val = params.value;

          return (
            <div className="flex items-center justify-between w-full h-full px-1 overflow-hidden">
              <span
                className={`truncate ${
                  cellError
                    ? "text-destructive font-medium"
                    : modification
                    ? "text-primary font-medium"
                    : ""
                }`}
                title={cellError ? cellError.message : val != null ? String(val) : ""}
              >
                {val != null ? String(val) : "-"}
              </span>

              {cellError && (
                <span title={cellError.message} className="shrink-0 ml-1">
                  <AlertCircle className="w-4 h-4 text-destructive" />
                </span>
              )}
            </div>
          );
        },
      };
    });

    return [...baseCols, ...dataCols];
  }, [validationResult]);

  const rowData = useMemo(() => {
    if (!validationResult) return [];
    if (!filterErrorsOnly) return validationResult.rows;
    return validationResult.rows.filter((r) => r._hasError);
  }, [validationResult, filterErrorsOnly]);

  const handleUpdate = async () => {
    if (!file || !validationResult || !validationResult.valid) return;

    setIsUpdating(true);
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

      const res = await fetch(`${apiUrl}/audits/update-from-excel`, {
        method: "POST",
        headers,
        body: formData,
      });

      if (!res.ok) {
        const text = await res.text();
        throw new Error(text || `Update failed with status ${res.status}`);
      }

      const json = await res.json();
      notify(json.message || "Audits updated successfully!", {
        type: "info",
      });

      queryClient.invalidateQueries({ queryKey: ["audits"] });
      queryClient.invalidateQueries({ queryKey: ["audits/pending"] });
      queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] });
      queryClient.invalidateQueries({ queryKey: ["audits/rescheduled"] });
      queryClient.invalidateQueries({ queryKey: ["audits/post-completion-changes"] });
      queryClient.invalidateQueries({ queryKey: ["dashboardStats"] });

      navigate("/audits");
    } catch (err: unknown) {
      console.error("Failed to update audits:", err);
      const message =
        err instanceof Error ? err.message : "Failed to update audits.";
      notify(message, { type: "warning" });
    } finally {
      setIsUpdating(false);
    }
  };

  const onGridReady = (params: GridReadyEvent) => {
    setGridApi(params.api);
  };

  return (
    <div className="space-y-4 max-w-7xl mx-auto pb-10">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/audits">Audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>Update Audits</Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Update Audits via Excel</h1>
          <p className="text-sm text-muted-foreground mt-1">
            Upload the updated Excel spreadsheet with an &quot;Audit ID&quot; and mandatory &quot;Update note*&quot; to update audit details.
          </p>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          <Button
            variant="outline"
            size="sm"
            onClick={handleDownloadTemplate}
            className="shrink-0 gap-1.5 text-xs font-medium cursor-pointer"
          >
            <FileSpreadsheet className="h-4 w-4 text-primary" />
            {isOyo ? "Download Oyo update template" : "Download update template"}
          </Button>

          <Button
            variant="outline"
            size="sm"
            onClick={() => setShowGuide(!showGuide)}
            className="shrink-0 gap-1.5 text-xs font-medium cursor-pointer"
          >
            <HelpCircle className="h-4 w-4 text-primary" />
            {showGuide ? "Hide Column Guide" : "Update excel column guide"}
          </Button>
        </div>
      </div>

      {/* Guide Section */}
      {showGuide && (
        <Card className="border shadow-xs overflow-hidden">
          <CardHeader className="p-4 pb-3 bg-muted/30 border-b">
            <div>
              <CardTitle className="text-base font-semibold flex items-center gap-2">
                <FileSpreadsheet className="w-4 h-4 text-primary" />
                {isOyo ? "Oyo Audits Update Column Reference" : "Audits Update Column Reference"}
              </CardTitle>
              <CardDescription className="text-xs mt-0.5">
                {isOyo
                  ? "Complete guide for all Oyo update template headers, required fields, and rules."
                  : "Complete guide for all update template headers, required fields, and change rules."}
              </CardDescription>
            </div>
          </CardHeader>
          <CardContent className="p-0">
            <div className="bg-amber-500/10 border-b border-amber-500/20 px-4 py-2.5 text-xs text-amber-700 dark:text-amber-400 flex items-center gap-2">
              <HelpCircle className="h-4 w-4 shrink-0" />
              <span>
                <strong>Note on Audit ID:</strong> Audit ID is received from the application and it need not be changed. Consequently, that is how the application recognises which audit these updated values are for.
              </span>
            </div>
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
                  {(isOyo ? OYO_UPDATE_TEMPLATE_HEADERS_DOCS : UPDATE_TEMPLATE_HEADERS_DOCS).map((doc, idx) => (
                    <tr key={idx} className="hover:bg-muted/20 transition-colors">
                      <td className="py-2 px-4 font-mono font-semibold text-foreground">
                        {doc.header}
                      </td>
                      <td className="py-2 px-3">
                        {doc.requirement === "required" ? (
                          <Badge variant="destructive" className="text-[10px] py-0 px-1.5">
                            Required *
                          </Badge>
                        ) : doc.requirement === "conditional" ? (
                          <Badge variant="secondary" className="text-[10px] py-0 px-1.5 border border-amber-500/40 text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/20">
                            Conditional
                          </Badge>
                        ) : (
                          <Badge variant="outline" className="text-[10px] py-0 px-1.5 text-muted-foreground">
                            Optional
                          </Badge>
                        )}
                      </td>
                      <td className="py-2 px-3 font-mono text-[11px] text-muted-foreground">
                        {doc.format}
                      </td>
                      <td className="py-2 px-4 text-muted-foreground">
                        {doc.description}
                        {doc.notes && (
                          <span className="block mt-0.5 text-amber-600 dark:text-amber-400 font-medium text-[11px]">
                            {doc.notes}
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

      {/* Upload Zone */}
      {!validationResult && !validating && (
        <Card
          className="border-2 border-dashed border-muted-foreground/25 hover:border-primary/50 transition-colors cursor-pointer bg-muted/5"
          onDragOver={(e) => e.preventDefault()}
          onDrop={handleDrop}
          onClick={() => fileInputRef.current?.click()}
        >
          <CardContent className="flex flex-col items-center justify-center py-12 text-center">
            <div className="p-4 rounded-full bg-primary/10 text-primary mb-4">
              <Upload className="w-8 h-8" />
            </div>
            <h3 className="text-lg font-semibold mb-1">
              {file ? file.name : "Select or drag updated audits spreadsheet"}
            </h3>
            <p className="text-sm text-muted-foreground max-w-sm mb-4">
              Upload the .xlsx or .xls file containing your updated audit rows with Audit ID and Update note*.
            </p>
            <input
              ref={fileInputRef}
              type="file"
              accept=".xlsx,.xls"
              className="hidden"
              onChange={handleFileChange}
            />
            <Button variant="default" size="sm">
              Browse Excel File
            </Button>
          </CardContent>
        </Card>
      )}

      {/* Loading state */}
      {validating && (
        <Card className="p-12 text-center">
          <div className="flex flex-col items-center justify-center gap-3">
            <Loader2 className="w-8 h-8 animate-spin text-primary" />
            <p className="text-sm font-medium">Validating audit updates...</p>
            <p className="text-xs text-muted-foreground">
              Checking client RBM constraints, audit dates, immutability, and external matching.
            </p>
          </div>
        </Card>
      )}

      {/* Error state */}
      {validationError && (
        <Alert variant="destructive">
          <AlertCircle className="h-4 w-4" />
          <AlertTitle>Validation Error</AlertTitle>
          <AlertDescription className="text-xs">{validationError}</AlertDescription>
        </Alert>
      )}

      {/* Validation Results Grid & Action Bar */}
      {validationResult && (
        <div className="space-y-4">
          {/* Status summary */}
          <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 p-4 rounded-lg bg-card border shadow-xs">
            <div className="flex items-center gap-3">
              {validationResult.valid ? (
                <div className="p-2 rounded-full bg-emerald-500/10 text-emerald-600">
                  <CheckCircle2 className="w-5 h-5" />
                </div>
              ) : (
                <div className="p-2 rounded-full bg-destructive/10 text-destructive">
                  <AlertCircle className="w-5 h-5" />
                </div>
              )}
              <div>
                <h4 className="text-sm font-semibold flex items-center gap-2">
                  {validationResult.valid
                    ? "Update File Verified - Ready to Apply"
                    : `Found ${validationResult.errorCount} Error(s) in Update File`}
                </h4>
                <p className="text-xs text-muted-foreground">
                  File: <span className="font-medium text-foreground">{file?.name}</span> • {validationResult.totalRows} row(s) detected
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2 w-full sm:w-auto justify-end">
              <Button
                variant="outline"
                size="sm"
                onClick={handleReset}
                className="gap-1.5 text-xs"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Choose Different File
              </Button>

              <Button
                size="sm"
                disabled={!validationResult.valid || isUpdating}
                onClick={handleUpdate}
                className="gap-2 bg-emerald-600 hover:bg-emerald-700 text-white"
              >
                {isUpdating ? (
                  <Loader2 className="w-4 h-4 animate-spin" />
                ) : (
                  <CheckCircle2 className="w-4 h-4" />
                )}
                Apply Updates
              </Button>
            </div>
          </div>

          {/* Suggestions and error list drawers */}
          {validationResult.errors.length > 0 && (
            <Card className="border border-destructive/30 bg-destructive/5">
              <CardHeader
                className="p-3 cursor-pointer flex flex-row items-center justify-between border-b border-destructive/20"
                onClick={() => setShowErrorDrawer(!showErrorDrawer)}
              >
                <div className="flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 text-destructive" />
                  <span className="text-xs font-semibold text-destructive">
                    Validation Errors ({validationResult.errors.length})
                  </span>
                </div>
                {showErrorDrawer ? (
                  <ChevronUp className="w-4 h-4 text-muted-foreground" />
                ) : (
                  <ChevronDown className="w-4 h-4 text-muted-foreground" />
                )}
              </CardHeader>
              {showErrorDrawer && (
                <CardContent className="p-3 max-h-60 overflow-y-auto space-y-2">
                  {validationResult.errors.map((err, idx) => (
                    <div
                      key={idx}
                      className="p-2.5 rounded bg-background border text-xs flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2"
                    >
                      <div>
                        <span className="font-semibold text-foreground mr-2">
                          Row {err.rowNumber} [{err.columnHeader}]:
                        </span>
                        <span className="text-muted-foreground">{err.message}</span>
                        {err.rawValue && (
                          <span className="ml-1 text-destructive font-mono">
                            (Provided: &quot;{err.rawValue}&quot;)
                          </span>
                        )}
                      </div>

                      {/* Suggestions resolution buttons */}
                      {err.suggestions && err.suggestions.length > 0 && (
                        <div className="flex items-center gap-1.5 shrink-0 flex-wrap">
                          <span className="text-[11px] font-medium text-primary flex items-center gap-1">
                            <Sparkles className="w-3 h-3" /> Suggestion:
                          </span>
                          {err.suggestions.map((sug, sIdx) => (
                            <Button
                              key={sIdx}
                              variant="outline"
                              size="sm"
                              className="h-6 text-[11px] px-2 border-primary/40 hover:bg-primary/10 text-primary"
                              onClick={() => {
                                if (err.field === "city") {
                                  handleApplyCityCorrection(err.rowNumber, sug);
                                } else if (err.field === "internalTeam") {
                                  handleApplyAuditorCorrection(err.rowNumber, sug);
                                }
                              }}
                            >
                              Use &quot;{sug}&quot;
                            </Button>
                          ))}
                        </div>
                      )}
                    </div>
                  ))}
                </CardContent>
              )}
            </Card>
          )}

          {/* Modifications Drawer */}
          {(validationResult.modifications?.length ?? 0) > 0 && (
            <Card className="border border-primary/30 bg-primary/5">
              <CardHeader
                className="p-3 cursor-pointer flex flex-row items-center justify-between border-b border-primary/20"
                onClick={() => setShowModificationsDrawer(!showModificationsDrawer)}
              >
                <div className="flex items-center gap-2">
                  <Sparkles className="w-4 h-4 text-primary" />
                  <span className="text-xs font-semibold text-primary">
                    Auto-Corrected / Adjusted Values ({validationResult.modifications?.length})
                  </span>
                </div>
                {showModificationsDrawer ? (
                  <ChevronUp className="w-4 h-4 text-muted-foreground" />
                ) : (
                  <ChevronDown className="w-4 h-4 text-muted-foreground" />
                )}
              </CardHeader>
              {showModificationsDrawer && (
                <CardContent className="p-3 max-h-48 overflow-y-auto space-y-1.5">
                  {validationResult.modifications?.map((mod, idx) => (
                    <div
                      key={idx}
                      className="p-2 rounded bg-background border text-xs flex items-center justify-between"
                    >
                      <div>
                        <span className="font-semibold text-foreground mr-2">
                          Row {mod.rowNumber} [{mod.columnHeader}]:
                        </span>
                        <span className="line-through text-muted-foreground mr-1.5">
                          {mod.originalValue || "(blank)"}
                        </span>
                        <ArrowRight className="inline w-3 h-3 text-muted-foreground mx-1" />
                        <span className="font-semibold text-primary ml-1.5">
                          {mod.modifiedValue}
                        </span>
                      </div>
                      <Badge variant="outline" className="text-[10px]">
                        {mod.reason}
                      </Badge>
                    </div>
                  ))}
                </CardContent>
              )}
            </Card>
          )}

          {/* Toolbar filter */}
          <div className="flex items-center justify-between text-xs text-muted-foreground">
            <span>Showing preview of {rowData.length} rows</span>
            {validationResult.errorCount > 0 && (
              <Button
                variant={filterErrorsOnly ? "secondary" : "ghost"}
                size="sm"
                onClick={() => setFilterErrorsOnly(!filterErrorsOnly)}
                className="h-7 text-xs gap-1.5"
              >
                <Filter className="w-3.5 h-3.5" />
                {filterErrorsOnly ? "Show All Rows" : "Show Error Rows Only"}
              </Button>
            )}
          </div>

          {/* AG Grid Preview */}
          <div
            className={`${gridThemeClass} w-full h-[480px] rounded-lg border shadow-xs overflow-hidden`}
          >
            <AgGridReact
              rowData={rowData}
              columnDefs={columnDefs}
              onGridReady={onGridReady}
              defaultColDef={{
                resizable: true,
                sortable: true,
              }}
            />
          </div>
        </div>
      )}
    </div>
  );
};
export default BulkUpdatePage;
