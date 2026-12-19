import type { RaRecord } from "ra-core";

export type ThemeName = "light" | "dark";

// ==========================================
// Audit Ops Domain Types & Interfaces
// ==========================================

export interface City extends RaRecord {
  id: number;
  name: string;
  state: string;
}

export interface Commercial {
  id?: number;
  commercialNo?: string;
  commercialAgreementUrl?: string;
  commercialType?: "fixed" | "per-piece" | "min-fixed-per-piece" | "slab" | "mandays" | string;
  fixedPrice?: number;
  fixedPriceMetro?: number;
  fixedPriceNonMetro?: number;
  perPieceMetro?: number;
  perPieceNonMetro?: number;
  stockThreshold?: number;
  perAuditorPrice?: number;
  perAuditorPriceMetro?: number;
  perAuditorPriceNonMetro?: number;
  commercialSlabs?: string;
  commercialCreatedAt?: string;
  createdByPm?: { id: number; name?: string; email?: string };
  createdByBh?: { id: number; name?: string; email?: string };
}

export interface Brand extends RaRecord {
  id: number;
  name: string;
  client?: Client;
  clientName?: string;
  currentCommercial?: Commercial;
  commercialAgreementUrl?: string;
  commercialNo?: string;
  commercialType?: "fixed" | "per-piece" | "min-fixed-per-piece" | "slab" | "mandays" | string;
  fixedPrice?: number;
  fixedPriceMetro?: number;
  fixedPriceNonMetro?: number;
  perPieceMetro?: number;
  perPieceNonMetro?: number;
  stockThreshold?: number;
  perAuditorPrice?: number;
  perAuditorPriceMetro?: number;
  perAuditorPriceNonMetro?: number;
  commercialSlabs?: string;
}

export interface Client extends RaRecord {
  id: number;
  name: string;
  regionalBizMgr: string;
  rbmNum: string;
  active?: boolean;
  hasOngoingAudits?: boolean;
  brands?: Brand[];
  auditsCnt?: number;
  latestScheduledAt?: string;
  createdByPm?: { id: number; name?: string; email?: string };
  createdByBh?: { id: number; name?: string; email?: string };
}

export type StoreType = "STORE" | "DISTRIBUTOR" | "WAREHOUSE" | (string & {});

export interface Store extends RaRecord {
  id: number;
  name: string;
  code?: string;
  gstin?: string | null;
  address?: string;
  phoneNum?: string;
  email?: string;
  city?: City;
  brand?: Brand;
  storeType?: StoreType | null;
  stockistType?: string;
  shift?: string;
  commercial?: string;
}

export interface Address {
  id: number;
  city?: City;
  cluster?: string | null;
  hub?: string | null;
  landmark?: string | null;
  fullAddress?: string | null;
  pin?: string | null;
  mapLink?: string | null;
}

export interface Hotel extends RaRecord {
  id: number;
  code?: string | null;
  oyoName?: string | null;
  name?: string | null;
  operator?: string | null;
  roomCnt?: number | null;
  phone?: string | null;
  note?: string | null;
  address?: Address | null;
}

export interface Employee extends RaRecord {
  id: number;
  name: string;
  employeeCode?: string;
  phoneNum?: string;
  email: string;
  role?: string;
  avatar?: string;
  active?: boolean;
  hasOngoingAudits?: boolean;
  auditingThatDay?: boolean;
}

export interface InternalAuditor extends Employee {
  employeeCode: string;
  phoneNum: string;
  location: string;
  vehicle?: "Car" | "Bike" | "None" | string;
  isOyo?: boolean;
}

export interface GanttAssignmentItem {
  auditId: number;
  scheduledDate: string;
  mandays?: number;
  timeFrom?: string;
  timeTo?: string;
  shift?: string;
  status?: string;
  partyCode?: string;
  partyName?: string;
  hotelName?: string;
  operator?: string;
  brandName?: string;
  clientName?: string;
  cityName?: string;
  isOyo?: boolean;
  pmId?: number;
  pmEmail?: string;
  pmName?: string;
  canViewAudit?: boolean;
}

export interface InternalAuditorGanttRow {
  id: number;
  name: string;
  employeeCode?: string;
  phoneNum?: string;
  email?: string;
  location?: string;
  vehicle?: string;
  isOyo?: boolean;
  active?: boolean;
  isProjectManager?: boolean;
  assignments: GanttAssignmentItem[];
}

export interface BusinessHeadUser extends Employee {}
export interface ProjectManagerUser extends Employee {}

export interface ProjectManager extends Employee {
  employeeCode?: string;
  phoneNum?: string;
  isOyo?: boolean;
}

export interface Variable extends RaRecord {
  id: number;
  name: string;
  phoneNum: string;
  email?: string;
  vendor?: Vendor;
  vendorId?: number;
  location?: string;
  hasCompletedAudits?: boolean;
  auditingThatDay?: boolean;
}

// Vendor Agent (vendor employee/agent; under company lingo, vendor agents and freelancers are both variables)
export type VendorAgent = Variable;

export interface Vendor extends RaRecord {
  id: number;
  name: string;
  phoneNum?: string;
  active?: boolean;
  hasOngoingAudits?: boolean;
  variables?: Variable[];
  availableVariablesCount?: number;
  totalVariablesCount?: number;
  displayName?: string;
  agreementUrl?: string;
  commercialUrl?: string;
  fee?: number;
  dayFee?: number;
  nightFee?: number;
  hasCompletedAudits?: boolean;
  lastUsedForAuditingDate?: string;
  createdAt?: string;
  createdByPm?: { id: number; name?: string; email?: string };
  createdByBh?: { id: number; name?: string; email?: string };
}

export interface Freelancer extends RaRecord {
  id: number;
  name: string;
  phoneNum: string;
  email?: string;
  location?: string;
  fee: number;
  active?: boolean;
  hasOngoingAudits?: boolean;
  hasCompletedAudits?: boolean;
  avatar?: string;
  auditingThatDay?: boolean;
  createdAt?: string;
  createdByPm?: { id: number; name?: string; email?: string };
  createdByBh?: { id: number; name?: string; email?: string };
}

export interface AssignedEmployee {
  id: number;
  employee: Employee;
  assignedAt?: string;
  reachedSelfieUrl?: string;
  reachedAt?: string;
  leavingSelfieUrl?: string;
  leavingAt?: string;
}

export interface AssignedFreelancer {
  id: number;
  freelancer: Freelancer;
  assignedAt?: string;
  reachedSelfieUrl?: string;
  reachedAt?: string;
  leavingSelfieUrl?: string;
  leavingAt?: string;
}

export interface AssignedVendor {
  id: number;
  vendor: Vendor;
  assignedAt?: string;
  fee?: number;
  dayFee?: number;
  nightFee?: number;
}

export interface AssignedAgent {
  id: number;
  variable: Variable;
  assignedAt?: string;
  reachedSelfieUrl?: string;
  reachedAt?: string;
  leavingSelfieUrl?: string;
  leavingAt?: string;
}

export type AssignedVariable = AssignedAgent;
export type AssignedVendorAgent = AssignedAgent;

export interface CompletedAudit {
  id: number;
  notes?: string;
  signOffCopyUrl?: string;
  varianceReportUrl?: string;
  status?: string;
  submittedAt?: string;
  approvedAt?: string;
  approvedBy?: string;
  approvedByName?: string;
  approvedByEmail?: string;
  rejectionReason?: string;
  rejectedAt?: string;
  rejectedBy?: string;
  rejectedByName?: string;
  rejectedByEmail?: string;
  varianceReportUploadedByAuditor?: boolean;
  signOffCopyUploadedByAuditor?: boolean;
  varianceReportUploadedAt?: string;
  signOffCopyUploadedAt?: string;
  physicalStockQty?: number;
  physicalStockValue?: number;
  employee?: Employee;
  internalAuditor?: Employee;
  completedAt?: string;
  conductedBy?: string;
  reportUrl?: string;
}

export interface CancelledAudit {
  id: number;
  date?: string;
  reason: string;
  cancelledAt?: string;
}

export interface ProformaInvoice extends RaRecord {
  id: number;
  number: string;
  amount: number;
  creationDate: string;
  client: Client;
  invoiceDocumentUrl?: string;
  purchaseOrderDocumentUrl?: string;
  auditsCnt?: number;
  cancelled?: CancelledAudit | null;
  projectManager?: ProjectManager;
}

export type AuditStatus =
  | "pending"
  | "unscheduled"
  | "unassigned"
  | "running"
  | "completed"
  | "cancelled"
  | "missed"
  | "in_review";

export interface Audit extends RaRecord {
  id: number;
  store?: Store | null;
  hotel?: Hotel | null;
  proforma?: ProformaInvoice;
  projectManagerName?: string;
  scheduledDate?: string;
  endDate?: string;
  timeFrom?: string;
  timeTo?: string;
  assignedAt?: string;
  stockQty?: number;
  stockValue?: number;
  auditType?: string;
  commercial?: string;
  mandays?: number;
  status?: AuditStatus;
  vendor?: Vendor | null;
  vendors?: Vendor[];
  assignedEmps?: AssignedEmployee[];
  assignedAgents?: AssignedAgent[];
  assignedVars?: AssignedAgent[];
  assignedFreelancers?: AssignedFreelancer[];
  assignedVendors?: AssignedVendor[];
  internalEmployees?: string[];
  freelancers?: string[];
  freelancer?: string;
  completed?: CompletedAudit | null;
  cancelled?: CancelledAudit | null;
  latestScheduledAt?: string;
  isRescheduled?: boolean;
  rescheduledCount?: number;
  note?: string | null;
  isMetro?: boolean | null;
  createdAt?: string;
}

export interface AuditDetailBilling {
  status?: string;
  totalAmount?: number;
  travelAmount?: number;
  accommodationAmount?: number;
  rejectionReason?: string;
}

export interface AuditDetailResponse {
  id: number;
  status?: string;
  store?: Store | null;
  hotel?: Hotel | null;
  proforma?: ProformaInvoice;
  scheduledDate?: string;
  endDate?: string;
  timeFrom?: string;
  timeTo?: string;
  assignedAt?: string;
  stockQty?: number;
  stockValue?: number;
  commercial?: string;
  mandays?: number;
  vendor?: Vendor | null;
  vendors?: Vendor[];
  assignedEmps?: AssignedEmployee[];
  assignedAgents?: AssignedAgent[];
  assignedVars?: AssignedAgent[];
  assignedFreelancers?: AssignedFreelancer[];
  assignedVendors?: AssignedVendor[];
  internalEmployees?: string[];
  freelancers?: string[];
  freelancer?: string;
  completed?: CompletedAudit | null;
  cancelled?: CancelledAudit | null;
  billing?: AuditDetailBilling | null;
  externalAccessToken?: string;
  canRejectFieldActivity?: boolean;
  note?: string | null;
  physicalStockQty?: number;
  physicalStockValue?: number;
  clientBillingAmount?: number;
  clientBillingExplanation?: string;
  auditCommercial?: Commercial | null;
  isMetro?: boolean | null;
}

export type BillingStatus = "REQUESTED" | "APPROVED" | "DISPUTED";
export type AuditorType = "EMPLOYEE" | "VARIABLE" | "FREELANCER";

export interface BillingItem {
  id: number;
  category?: string;
  expenseType?: string;
  amount: number;
  originalAmount?: number;
  pmStatus?: "APPROVED" | "INVALID" | "AMOUNT_DISPUTED" | string | null;
  pmAmount?: number;
  pmNotes?: string;
  auditorNotes?: string;
  isDiscarded?: boolean;
  reAmounted?: boolean;
  billDate?: string;
  billNumber?: string;
  description?: string;
  fileUrl?: string;
  fileName?: string;
  receiptUrl?: string;
  status?: BillingStatus;
  disputeReason?: string;
}

export interface BillingRequest extends RaRecord {
  id: number;
  auditId: number;
  auditorId?: number;
  auditorType?: AuditorType;
  freelancer?: Freelancer;
  freelancerId?: number;
  status: BillingStatus | string;
  disputeStatus?: string;
  totalAmount: number;
  travelAmount?: number;
  accommodationAmount?: number;
  otherAmount?: number;
  notes?: string;
  rejectionReason?: string;
  submittedAt?: string;
  approvedAt?: string;
  disputedAt?: string;
  lastInteractionAt?: string;
  items: BillingItem[];
  auditorName?: string;
  projectManagerName?: string;
  storeName?: string;
  storeCode?: string;
  clientName?: string;
  brandName?: string;
  cityName?: string;
  disputeReason?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface AppNotification extends RaRecord {
  id: number;
  message: string;
  read: boolean;
  createdAt: string;
  auditId?: number;
}

export interface InternalAuditorWorkload extends RaRecord {
  id: number;
  name: string;
  today: number;
  future: number;
  completed: number;
  total: number;
}

export type EmployeeWorkload = InternalAuditorWorkload;

export interface VendorWorkload extends RaRecord {
  id: number;
  name: string;
  assigned: number;
  variables: number;
  today: number;
  completed: number;
  total: number;
}

export interface AuditSummaryResponse {
  total: number;
  completed: number;
  pending: number;
  scheduled: number;
  assigned: number;
  cancelled: number;
}

export interface AuditRescheduling extends RaRecord {
  id: number;
  auditId: number;
  storeName?: string;
  storeCode?: string;
  address?: string;
  cityName?: string;
  clientName?: string;
  brandName?: string;
  projectManagerName?: string;
  currentStatus?: string;
  previousDate?: string;
  newDate?: string;
  reason: string;
  rescheduledByName?: string;
  rescheduledByEmail?: string;
  rescheduledAt?: string;
  audit?: Audit;
}
