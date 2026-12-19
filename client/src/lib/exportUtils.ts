import { format } from "date-fns";
import type { DataProvider, Exporter } from "ra-core";
import { downloadCSV } from "ra-core";
import type { Audit, City, Client, Freelancer, Vendor } from "@/app/types";

/**
 * Fetches all matching records across backend pagination pages in batches.
 */
export async function fetchAllListRecords<T = any>(
  dataProvider: DataProvider,
  resource: string,
  params: {
    sort?: { field: string; order: "ASC" | "DESC" };
    filter?: Record<string, any>;
    meta?: any;
    batchSize?: number;
  } = {}
): Promise<T[]> {
  const batchSize = params.batchSize ?? 1000;
  const allRecords: T[] = [];
  let page = 1;
  while (true) {
    const response = await dataProvider.getList<any>(resource, {
      pagination: { page, perPage: batchSize },
      sort: params.sort ?? { field: "id", order: "DESC" },
      filter: params.filter ?? {},
      meta: params.meta,
    });
    allRecords.push(...(response.data as T[]));
    const expectedTotal = response.total;
    if (
      response.data.length < batchSize ||
      (expectedTotal != null && allRecords.length >= expectedTotal)
    ) {
      break;
    }
    page += 1;
  }
  return allRecords;
}
import { calculateClientBilling } from "@/lib/clientBilling";
import { formatStoreType } from "@/lib/formatters";

/**
 * Escapes a cell value and wraps it in quotes if needed according to RFC 4180.
 */
function escapeCsvCell(value: any): string {
  if (value === null || value === undefined) {
    return '""';
  }
  const str = String(value);
  // Replace internal quotes with double-quotes
  return `"${str.replace(/"/g, '""')}"`;
}

/**
 * Builds standard CSV content from headers and rows with UTF-8 BOM.
 */
export function buildCsvString(
  headers: string[],
  rows: (string | number | boolean | null | undefined)[][]
): string {
  const headerLine = headers.map(escapeCsvCell).join(",");
  const rowLines = rows.map((row) => row.map(escapeCsvCell).join(","));
  return [headerLine, ...rowLines].join("\r\n");
}

/**
 * Triggers browser download of a CSV file.
 */
export function triggerCsvDownload(csvContent: string, filename: string) {
  // \uFEFF is UTF-8 Byte Order Mark (BOM) so Excel opens UTF-8 files correctly
  const fullContent = `\uFEFF${csvContent}`;
  downloadCSV(fullContent, filename.replace(/\.csv$/i, ""));
}

/**
 * Formats a date string safely.
 */
function safeFormatDate(val?: string | null): string {
  if (!val) return "";
  try {
    const parts = val.split("-").map(Number);
    if (parts.length === 3 && parts[0] && parts[1] && parts[2]) {
      return format(new Date(parts[0], parts[1] - 1, parts[2]), "dd MMM yyyy");
    }
    const d = new Date(val);
    if (isNaN(d.getTime())) return val;
    return format(d, "dd MMM yyyy");
  } catch {
    return val;
  }
}

// ==========================================
// 1. Vendors Exporter
// ==========================================
export const vendorsExporter: Exporter<Vendor> = (records) => {
  const headers = [
    "ID",
    "Vendor Name",
    "Phone Number",
    "Day Fee",
    "Night Fee",
    "Status",
    "Category",
    "Total Agents",
    "Agent Names",
    "Agent Phone Numbers",
    "Agent Emails",
    "Agreement URL",
    "Commercial URL",
    "Created Date",
    "Created By Name",
    "Created By Email",
    "Has Ongoing Audits",
    "Has Completed Audits",
    "Last Used For Auditing Date",
  ];

  const rows = (records || []).map((v) => {
    const agents = v.variables || [];
    const agentNames = agents.map((a) => a.name).filter(Boolean).join(", ");
    const agentPhones = agents.map((a) => a.phoneNum).filter(Boolean).join(", ");
    const agentEmails = agents.map((a) => a.email).filter(Boolean).join(", ");

    return [
      v.id,
      v.name || "",
      v.phoneNum || "",
      v.dayFee != null ? v.dayFee : v.fee ?? "",
      v.nightFee != null ? v.nightFee : "",
      v.active ? "Active" : "Inactive",
      (v as any).isOyo ? "Oyo" : "Retail",
      agents.length,
      agentNames,
      agentPhones,
      agentEmails,
      v.agreementUrl || "",
      v.commercialUrl || "",
      safeFormatDate(v.createdAt),
      v.createdByName || "",
      v.createdByEmail || "",
      v.hasOngoingAudits ? "Yes" : "No",
      v.hasCompletedAudits ? "Yes" : "No",
      safeFormatDate(v.lastUsedForAuditingDate),
    ];
  });

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `vendors-${format(new Date(), "yyyy-MM-dd")}`);
};

// ==========================================
// 2. Freelancers Exporter (NO password hashes!)
// ==========================================
export const freelancersExporter: Exporter<Freelancer> = (records) => {
  const headers = [
    "ID",
    "Name",
    "Email",
    "Phone Number",
    "Fee (Per Day)",
    "Location",
    "Status",
    "Category",
    "Created Date",
    "Created By Name",
    "Created By Email",
    "Has Ongoing Audits",
    "Has Completed Audits",
  ];

  const rows = (records || []).map((f) => [
    f.id,
    f.name || "",
    f.email || "",
    f.phoneNum || "",
    f.fee != null ? f.fee : "",
    f.location || "",
    f.active ? "Active" : "Inactive",
    (f as any).isOyo ? "Oyo" : "Retail",
    safeFormatDate(f.createdAt),
    f.createdByName || "",
    f.createdByEmail || "",
    f.hasOngoingAudits ? "Yes" : "No",
    f.hasCompletedAudits ? "Yes" : "No",
  ]);

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `freelancers-${format(new Date(), "yyyy-MM-dd")}`);
};

// ==========================================
// 3. Clients Exporter
// ==========================================
export const clientsExporter: Exporter<Client> = (records) => {
  const headers = [
    "ID",
    "Client Name",
    "Regional Business Manager (RBM)",
    "RBM Contact Number",
    "Status",
    "Brands Count",
    "Brand Names",
    "Brand Commercial Details",
    "Has Ongoing Audits",
    "Created By Name",
    "Created By Email",
  ];

  const rows = (records || []).map((c) => {
    const brands = c.brands || [];
    const brandNames = brands.map((b) => b.name).filter(Boolean).join(", ");
    const commercialDetails = brands
      .map((b) => {
        const comm = b.currentCommercial || b;
        if (!comm.commercialType) return `${b.name} (No commercial)`;
        if (comm.commercialType === "fixed") return `${b.name} (Fixed: ₹${comm.fixedPrice ?? 0})`;
        if (comm.commercialType === "per-piece") {
          return `${b.name} (Per-piece: Metro ₹${comm.perPieceMetro ?? 0}, Non-Metro ₹${comm.perPieceNonMetro ?? 0}${
            comm.stockThreshold ? `, Base up to ${comm.stockThreshold} pcs: ₹${comm.fixedPrice ?? 0}` : ""
          })`;
        }
        if (comm.commercialType === "mandays") return `${b.name} (Mandays: ₹${comm.perAuditorPrice ?? 0}/auditor)`;
        if (comm.commercialType === "slab") return `${b.name} (Slab tiers)`;
        return `${b.name} (${comm.commercialType})`;
      })
      .join("; ");

    return [
      c.id,
      c.name || "",
      c.regionalBizMgr || "",
      c.rbmNum || "",
      c.active ? "Active" : "Inactive",
      brands.length,
      brandNames,
      commercialDetails,
      c.hasOngoingAudits ? "Yes" : "No",
      c.createdByPm?.name || c.createdByBh?.name || "",
      c.createdByPm?.email || c.createdByBh?.email || "",
    ];
  });

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `clients-${format(new Date(), "yyyy-MM-dd")}`);
};

// ==========================================
// 4. Cities Exporter
// ==========================================
export const citiesExporter: Exporter<City> = (records) => {
  const headers = [
    "ID",
    "City Name",
    "State",
    "Zone",
    "State Level / Capital",
  ];

  const rows = (records || []).map((city) => [
    city.id,
    city.name || "",
    city.state || "",
    (city as any).zone || "",
    (city as any).isState ? "Yes" : "No",
  ]);

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `cities-${format(new Date(), "yyyy-MM-dd")}`);
};

// ==========================================
// 5. Internal Auditors & Project Managers Exporters
// ==========================================
export const internalAuditorsExporter: Exporter<any> = (records) => {
  const headers = [
    "ID",
    "Name",
    "Employee Code",
    "Email",
    "Phone Number",
    "Location",
    "Vehicle",
    "Status",
    "Auditing Today",
  ];

  const rows = (records || []).map((e) => [
    e.id,
    e.name || "",
    e.employeeCode || "",
    e.email || "",
    e.phoneNum || "",
    e.location || "",
    e.vehicle || "None",
    e.active ? "Active" : "Inactive",
    e.auditingThatDay ? "Yes" : "No",
  ]);

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `internal-auditors-${format(new Date(), "yyyy-MM-dd")}`);
};

export const projectManagersExporter: Exporter<any> = (records) => {
  const headers = [
    "ID",
    "Name",
    "Employee Code",
    "Email",
    "Phone Number",
    "Category",
    "Status",
  ];

  const rows = (records || []).map((pm) => [
    pm.id,
    pm.name || "",
    pm.employeeCode || "",
    pm.email || "",
    pm.phoneNum || "",
    pm.isOyo ? "Oyo" : "Retail",
    pm.active ? "Active" : "Inactive",
  ]);

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `project-managers-${format(new Date(), "yyyy-MM-dd")}`);
};

// ==========================================
// 6. Proforma Invoices Exporter
// ==========================================
export function exportProformasCsv(proformas: any[]) {
  const headers = [
    "PI No.",
    "Client Name",
    "Regional Business Manager (RBM)",
    "RBM Contact Number",
    "Project Manager Name",
    "Project Manager Email",
    "Creation Date",
    "PI Amount (Excl. GST)",
    "GST Amount",
    "Total Amount (Incl. GST)",
    "Brands",
    "Audit Types",
    "Audits Count",
    "Status",
    "Active Status",
    "Notes",
  ];

  const rows = (proformas || []).map((p) => {
    const brands = Array.isArray(p.brands) ? p.brands.join(", ") : p.brands || "";
    const auditTypes = Array.isArray(p.auditTypes) ? p.auditTypes.join(", ") : p.auditTypes || "";
    const amt = Number(p.proformaAmt) || 0;
    const gst = Number(p.proformaGst) || 0;
    const total = amt + gst;

    return [
      p.proformaNum || "",
      p.clientName || "",
      p.regionalBizMgr || "",
      p.rbmNum || "",
      p.projectManagerName || p.projectManager?.name || "",
      p.projectManagerEmail || p.projectManager?.email || "",
      safeFormatDate(p.creationDate),
      amt,
      gst,
      total,
      brands,
      auditTypes,
      p.auditsCnt != null ? p.auditsCnt : (p.auditsCount ?? 0),
      p.status || "Active",
      p.active ? "Active" : "Inactive",
      p.note || "",
    ];
  });

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `proforma-invoices-${format(new Date(), "yyyy-MM-dd")}`);
}

// ==========================================
// 7. Retail & Oyo Audits Exporter
// ==========================================
export function exportAuditsCsv(audits: Audit[], isOyo = false) {
  if (isOyo) {
    const headers = [
      "Audit ID",
      "Date Added",
      "PI No.",
      "PI Amount",
      "Code",
      "Oyo Name",
      "Hotel Name",
      "Operator",
      "Total Rooms",
      "City",
      "Metro/Non-Metro",
      "Cluster",
      "Hub",
      "Landmark",
      "Address",
      "PIN",
      "Map Link",
      "Phone",
      "PM Name",
      "PM Email",
      "Status",
      "Audit Date",
      "Audit Time",
      "Commercial Model",
      "Client Billing Amount",
      "Mandays",
      "Internal Auditors",
      "Freelancers",
      "Vendor",
      "Vendor Agents",
      "Notes",
      "Cancellation Reason",
    ];

    const rows = (audits || []).map((a) => {
      const hotel = a.hotel;
      const addr = hotel?.address;
      const store = a.store;
      const pi = a.proforma;
      const emps = (a.assignedEmps || [])
        .map((e: any) => e.employee?.name || e.internalAuditor?.name || e.name)
        .filter(Boolean)
        .join(", ");
      const free = (a.assignedFreelancers || [])
        .map((f: any) => f.freelancer?.name || f.name)
        .filter(Boolean)
        .join(", ");
      const vendorName =
        (a.vendors || []).map((v: any) => v?.name).filter(Boolean).join(", ") ||
        ((a.assignedAgents || a.assignedVars || [])).map((av: any) => av.variable?.vendor?.name).filter(Boolean).filter((n: string, i: number, arr: string[]) => arr.indexOf(n) === i).join(", ") ||
        a.vendor?.name ||
        "";
      const agents = ((a.assignedAgents || a.assignedVars || []))
        .map((v: any) => v.variable?.name || v.name)
        .filter(Boolean)
        .join(", ");

      const timeStr = a.timeFrom && a.timeTo ? `${a.timeFrom} - ${a.timeTo}` : (a.timeFrom || "");
      const billing = calculateClientBilling(store?.brand, store ?? undefined, a);

      return [
        a.id,
        safeFormatDate(a.createdAt),
        pi?.number || (pi as any)?.proformaNum || "",
        pi?.amount != null ? pi.amount : "",
        hotel?.code || store?.code || "",
        hotel?.oyoName || store?.name || "",
        hotel?.name || "",
        hotel?.operator || "",
        hotel?.roomCnt != null ? hotel.roomCnt : "",
        addr?.city?.name || store?.city?.name || "",
        a.isMetro ? "Metro" : "Non-Metro",
        addr?.cluster || "",
        addr?.hub || "",
        addr?.landmark || "",
        addr?.fullAddress || store?.address || "",
        addr?.pin || "",
        addr?.mapLink || "",
        hotel?.phone || store?.phoneNum || "",
        pi?.projectManager?.name || "",
        pi?.projectManager?.email || "",
        formatAuditStatus(a),
        safeFormatDate(a.scheduledDate),
        timeStr,
        billing.commercialType || a.commercial || "",
        billing.amount != null ? billing.amount : "",
        a.mandays != null ? a.mandays : "",
        emps,
        free,
        vendorName,
        agents,
        a.note || a.completed?.notes || "",
        a.cancelled?.reason || "",
      ];
    });

    const csv = buildCsvString(headers, rows);
    triggerCsvDownload(csv, `oyo-audits-${format(new Date(), "yyyy-MM-dd")}`);
  } else {
    // Retail Audits
    const headers = [
      "Audit ID",
      "Date Added",
      "PI No.",
      "PI Amount",
      "Party Code",
      "Party Name",
      "Client",
      "Brand",
      "City",
      "Metro/Non-Metro",
      "GSTIN",
      "State",
      "Zone",
      "Address",
      "Store Type",
      "Shift",
      "Store Contact Name",
      "Store Contact Phone",
      "PM Name",
      "PM Email",
      "Status",
      "Scheduled Date",
      "Scheduled Time",
      "Commercial Model",
      "Client Billing Amount",
      "SOH (System Stock Qty)",
      "Stock Value",
      "Physical Stock Qty",
      "Physical Stock Value",
      "Mandays",
      "Internal Auditors",
      "Freelancers",
      "Vendor",
      "Vendor Agents",
      "Notes",
      "Cancellation Reason",
    ];

    const rows = (audits || []).map((a) => {
      const store = a.store;
      const pi = a.proforma;
      const emps = (a.assignedEmps || [])
        .map((e: any) => e.employee?.name || e.internalAuditor?.name || e.name)
        .filter(Boolean)
        .join(", ");
      const free = (a.assignedFreelancers || [])
        .map((f: any) => f.freelancer?.name || f.name)
        .filter(Boolean)
        .join(", ");
      const vendorName =
        (a.vendors || []).map((v: any) => v?.name).filter(Boolean).join(", ") ||
        ((a.assignedAgents || a.assignedVars || [])).map((av: any) => av.variable?.vendor?.name).filter(Boolean).filter((n: string, i: number, arr: string[]) => arr.indexOf(n) === i).join(", ") ||
        a.vendor?.name ||
        "";
      const agents = ((a.assignedAgents || a.assignedVars || []))
        .map((v: any) => v.variable?.name || v.name)
        .filter(Boolean)
        .join(", ");

      const timeStr = a.timeFrom && a.timeTo ? `${a.timeFrom} - ${a.timeTo}` : (a.timeFrom || "");
      const billing = calculateClientBilling(store?.brand, store ?? undefined, a);

      return [
        a.id,
        safeFormatDate(a.createdAt),
        pi?.number || (pi as any)?.proformaNum || "",
        pi?.amount != null ? pi.amount : "",
        store?.code || a.hotel?.code || "",
        store?.name || a.hotel?.oyoName || a.hotel?.name || "",
        a.hotel ? "Oyo" : (store?.brand?.client?.name || ""),
        a.hotel ? "Oyo" : (store?.brand?.name || ""),
        store?.city?.name || a.hotel?.address?.city?.name || "",
        a.isMetro ? "Metro" : "Non-Metro",
        store?.gstin || "",
        store?.city?.state || a.hotel?.address?.city?.state || "",
        (store?.city as any)?.zone || (a.hotel?.address?.city as any)?.zone || "",
        store?.address || a.hotel?.address?.fullAddress || "",
        store?.storeType ? formatStoreType(store.storeType) : "",
        store?.shift || "",
        (a as any).storeContactName || store?.phoneNum || "",
        (a as any).storeContactPhone || "",
        pi?.projectManager?.name || "",
        pi?.projectManager?.email || "",
        formatAuditStatus(a),
        safeFormatDate(a.scheduledDate),
        timeStr,
        billing.commercialType || a.commercial || "",
        billing.amount != null ? billing.amount : "",
        a.stockQty != null ? a.stockQty : "",
        a.stockValue != null ? a.stockValue : "",
        a.physicalStockQty != null ? a.physicalStockQty : "",
        a.physicalStockValue != null ? a.physicalStockValue : "",
        a.mandays != null ? a.mandays : "",
        emps,
        free,
        vendorName,
        agents,
        a.note || a.completed?.notes || "",
        a.cancelled?.reason || "",
      ];
    });

    const csv = buildCsvString(headers, rows);
    triggerCsvDownload(csv, `retail-audits-${format(new Date(), "yyyy-MM-dd")}`);
  }
}

function formatAuditStatus(a: Audit): string {
  const s = a.status?.toLowerCase();
  if (s === "running") return "Running";
  if (s === "unassigned") return "Unassigned";
  if (s === "pending") return "Pending";
  if (s === "in_review" || s === "in-review" || s === "inreview") return "In Review";
  if (s === "completed") return "Completed";
  if (s === "cancelled") return "Cancelled";
  if (s === "unscheduled") return "Unscheduled";
  return s ? s.charAt(0).toUpperCase() + s.slice(1) : "Unscheduled";
}

// ==========================================
// 8. Rescheduled Audits Exporter
// ==========================================
export function exportRescheduledAuditsCsv(items: any[]) {
  const headers = [
    "Reschedule ID",
    "Audit ID",
    "Party Code",
    "Party Name",
    "City",
    "Client",
    "Brand",
    "Previous Audit Date",
    "Rescheduled Date",
    "Reason For Rescheduling",
    "Current Status",
  ];

  const rows = (items || []).map((r) => [
    r.id,
    r.auditId,
    r.storeCode || "",
    r.storeName || "",
    r.cityName || "",
    r.clientName || "",
    r.brandName || "",
    safeFormatDate(r.previousDate),
    safeFormatDate(r.newDate),
    r.reason || "",
    r.currentStatus || "",
  ]);

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `rescheduled-audits-${format(new Date(), "yyyy-MM-dd")}`);
}

// ==========================================
// 9. Billing Audits Exporter
// ==========================================
export function exportBillingCsv(items: any[]) {
  const headers = [
    "Audit ID",
    "Billing Status",
    "Client Name",
    "Brand Name",
    "City",
    "Store Name",
    "Party Code",
    "Completed Date",
    "Billing Received Date",
    "Approval Date",
    "Assigned Auditor",
    "Auditor Billing Amount",
    "Travel Amount",
    "Accommodation Amount",
    "Total Auditor Expense",
    "Revision / Dispute Reason",
  ];

  const rows = (items || []).map((b) => {
    const billing = b.billing;
    const emp = b.assignedEmps?.[0]?.employee;
    const vVar = (b.assignedAgents || b.assignedVars)?.[0]?.variable;
    const vendor = b.vendor;
    let auditorStr = "—";
    if (emp) auditorStr = `${emp.name} (Internal)`;
    else if (vVar) auditorStr = `${vVar.name} (${vendor?.name || "Vendor Agent"})`;
    else if (vendor) auditorStr = vendor.name;

    return [
      b.id,
      billing?.status || "NOT_SUBMITTED",
      b.hotel ? "Oyo" : (b.store?.brand?.client?.name || ""),
      b.hotel ? "Oyo" : (b.store?.brand?.name || ""),
      b.hotel?.address?.city?.name || b.store?.city?.name || b.city?.name || "",
      b.hotel?.oyoName || b.hotel?.name || b.store?.name || "",
      b.hotel?.code || b.store?.code || "",
      safeFormatDate(b.completed?.approvedAt || b.completed?.submittedAt),
      safeFormatDate(billing?.submittedAt),
      safeFormatDate(billing?.approvedAt),
      auditorStr,
      billing?.totalAmount != null ? billing.totalAmount : "",
      billing?.travelAmount != null ? billing.travelAmount : "",
      billing?.accommodationAmount != null ? billing.accommodationAmount : "",
      billing?.totalAmount != null ? billing.totalAmount : "",
      billing?.rejectionReason || "",
    ];
  });

  const csv = buildCsvString(headers, rows);
  triggerCsvDownload(csv, `auditor-billing-${format(new Date(), "yyyy-MM-dd")}`);
}
