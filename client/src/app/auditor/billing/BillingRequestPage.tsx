import React, { useState, useEffect, useMemo, useRef } from "react";
import { useParams, useNavigate, Link } from "react-router";
import { useGetIdentity } from "ra-core";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { format } from "date-fns";
import {
  AlertCircle,
  AlertTriangle,
  ArrowLeft,
  Check,
  CheckCircle2,
  Clock,
  ExternalLink,
  Eye,
  FileCheck,
  Info,
  Loader2,
  Plus,
  Receipt,
  Save,
  Trash2,
  Upload,
} from "lucide-react";
import { toast } from "sonner";

import { apiUrl, httpClient } from "../../dataProvider";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { RadioGroup, RadioGroupItem } from "@/components/ui/radio-group";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { Breadcrumb } from "@/components/admin";
import { isPdfFile } from "@/lib/imageCompression";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  AuditorOption,
  FOOD_TYPE_OPTIONS,
  SharedAuditorsMultiSelect,
  VehicleCombobox,
} from "./BillingItemControls";

export type BillingSectionCategory = "TRAVEL" | "FOOD" | "ACCOMMODATION" | "OTHER";

export interface BillItem {
  localKey: string;
  id?: number;
  category: BillingSectionCategory;
  expenseType?: string;
  amount: number | string;
  originalAmount?: number | string;
  advanceAmount: number | string;
  billProvided: boolean;
  sharedWithOthers: boolean;
  sharedAuditorIds: number[];
  travelFrom: string;
  travelTo: string;
  vehicle: string;
  foodType: string;
  accommodationName: string;
  accommodationAddress: string;
  productService: string;
  pmStatus?: "INVALID" | "AMOUNT_DISPUTED" | "VALID" | string | null;
  pmAmount?: number | null;
  pmNotes?: string | null;
  auditorNotes?: string;
  fileUrl?: string;
  fileName?: string;
  billDate: string;
  billNumber?: string;
  isUploading?: boolean;
}

const SECTION_CONFIG: Array<{
  category: BillingSectionCategory;
  label: string;
  addLabel: string;
  emptyText: string;
}> = [
  {
    category: "TRAVEL",
    label: "Travel",
    addLabel: "Add travel bill",
    emptyText: "No travel bills added yet.",
  },
  {
    category: "FOOD",
    label: "Food",
    addLabel: "Add food bill",
    emptyText: "No food bills added yet.",
  },
  {
    category: "ACCOMMODATION",
    label: "Accommodation",
    addLabel: "Add accommodation bill",
    emptyText: "No accommodation bills added yet.",
  },
  {
    category: "OTHER",
    label: "Other",
    addLabel: "Add other bill",
    emptyText: "No other bills added yet.",
  },
];

const SECTION_ORDER: Record<BillingSectionCategory, number> = {
  TRAVEL: 0,
  FOOD: 1,
  ACCOMMODATION: 2,
  OTHER: 3,
};

let nextLocalKeySeq = 1;
const generateLocalKey = (prefix = "new") => `${prefix}-${nextLocalKeySeq++}`;

const normalizeCategory = (
  category?: string | null,
  expenseType?: string | null
): BillingSectionCategory => {
  const cat = (category || "OTHER").toUpperCase().trim();
  if (cat === "OTHER" && (expenseType || "").toUpperCase().trim() === "FOOD") {
    return "FOOD";
  }
  if (cat === "TRAVEL" || cat === "FOOD" || cat === "ACCOMMODATION" || cat === "OTHER") {
    return cat;
  }
  return "OTHER";
};

const sortItemsBySectionAndDate = (items: BillItem[]): BillItem[] => {
  return [...items].sort((a, b) => {
    const sectionDiff = SECTION_ORDER[a.category] - SECTION_ORDER[b.category];
    if (sectionDiff !== 0) return sectionDiff;
    const dateA = a.billDate || "";
    const dateB = b.billDate || "";
    if (!dateA && !dateB) return 0;
    if (!dateA) return 1;
    if (!dateB) return -1;
    return dateA.localeCompare(dateB);
  });
};

const createEmptyItem = (category: BillingSectionCategory): BillItem => ({
  localKey: generateLocalKey(category.toLowerCase()),
  category,
  expenseType: category,
  amount: "",
  advanceAmount: "",
  billProvided: true,
  sharedWithOthers: false,
  sharedAuditorIds: [],
  travelFrom: "",
  travelTo: "",
  vehicle: "",
  foodType: "",
  accommodationName: "",
  accommodationAddress: "",
  productService: "",
  fileUrl: "",
  fileName: "",
  billDate: "",
  auditorNotes: "",
  isUploading: false,
});

const formatCurrency = (val: number | string | null | undefined) => {
  const num = Number(val);
  if (val === null || val === undefined || isNaN(num)) return "₹0";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(num);
};

export const BillingRequestPage: React.FC = () => {
  const { id, billingId } = useParams<{ id?: string; billingId?: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { data: identity } = useGetIdentity();

  const [notes, setNotes] = useState<string>("");
  const [activeItems, setActiveItems] = useState<BillItem[]>([]);
  const [formInitialized, setFormInitialized] = useState<boolean>(false);
  const [previewImageUrl, setPreviewImageUrl] = useState<{ url: string; title: string } | null>(
    null
  );
  const [noClaimDialogOpen, setNoClaimDialogOpen] = useState<boolean>(false);
  const [discardDialogOpen, setDiscardDialogOpen] = useState<boolean>(false);
  const [noClaimNotes, setNoClaimNotes] = useState<string>("");

  // 1. Fetch audit details (single-audit route only)
  const auditQuery = useQuery({
    queryKey: ["auditorAudit", id],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/audits/${id}`);
      return json;
    },
    enabled: !!id && !billingId,
  });

  // 2. Fetch existing billing request (by billingId or by audit id)
  const billingQuery = useQuery({
    queryKey: billingId
      ? ["auditorBillingRequestById", billingId]
      : ["auditorBillingRequest", id],
    queryFn: async () => {
      const url = billingId
        ? `${apiUrl}/auditor/billing/requests/${billingId}`
        : `${apiUrl}/auditor/billing/${id}/request`;
      const { json } = await httpClient(url);
      return json;
    },
    enabled: !!billingId || !!id,
  });

  const audit = auditQuery.data;
  const existingBilling = billingQuery.data;
  const resolvedBillingId: number | null = billingId
    ? Number(billingId)
    : existingBilling?.id ?? null;
  const primaryAuditId: number | null = id
    ? Number(id)
    : existingBilling?.auditId ?? existingBilling?.audits?.[0]?.auditId ?? null;

  // Fellow internal auditors assigned to the audit(s)
  const fellowAssignedAuditors: AuditorOption[] = useMemo(() => {
    const raw: any[] = Array.isArray(existingBilling?.assignedInternalAuditors)
      ? existingBilling.assignedInternalAuditors
      : [];
    const currentEmail = (identity?.email || "").toLowerCase().trim();
    const seen = new Set<number>();
    const result: AuditorOption[] = [];
    for (const ia of raw) {
      if (!ia || ia.id == null || seen.has(ia.id)) continue;
      if (currentEmail && ia.email && ia.email.toLowerCase().trim() === currentEmail) {
        continue;
      }
      seen.add(ia.id);
      result.push({
        id: Number(ia.id),
        name: ia.name || `Auditor ${ia.id}`,
        email: ia.email || null,
      });
    }
    return result;
  }, [existingBilling?.assignedInternalAuditors, identity?.email]);

  // Initialize form state when existing data is loaded
  useEffect(() => {
    if (existingBilling && !formInitialized) {
      if (existingBilling.notes) {
        setNotes(existingBilling.notes);
      }
      if (existingBilling.items && existingBilling.items.length > 0) {
        const rawItems: BillItem[] = existingBilling.items.map((item: any) => {
          const cat = normalizeCategory(item.category, item.expenseType);
          const sharedIds: number[] = Array.isArray(item.sharedAuditorIds)
            ? item.sharedAuditorIds.map((v: any) => Number(v)).filter((v: number) => !isNaN(v))
            : Array.isArray(item.sharedAuditors)
              ? item.sharedAuditors
                  .map((s: any) => Number(s?.id))
                  .filter((v: number) => !isNaN(v))
              : [];
          return {
            localKey: item.id ? `db-${item.id}` : generateLocalKey(cat.toLowerCase()),
            id: item.id,
            category: cat,
            expenseType: item.expenseType ?? cat,
            amount: item.amount ?? "",
            originalAmount: item.originalAmount ?? item.amount ?? "",
            advanceAmount: item.advanceAmount ?? "",
            billProvided: item.billProvided !== false,
            sharedWithOthers: Boolean(item.sharedWithOthers),
            sharedAuditorIds: sharedIds,
            travelFrom: item.travelFrom ?? "",
            travelTo: item.travelTo ?? "",
            vehicle: item.vehicle ?? "",
            foodType: item.foodType ?? "",
            accommodationName: item.accommodationName ?? "",
            accommodationAddress: item.accommodationAddress ?? "",
            productService: item.productService ?? "",
            pmStatus: item.pmStatus ?? null,
            pmAmount: item.pmAmount ?? null,
            pmNotes: item.pmNotes ?? null,
            auditorNotes: item.auditorNotes ?? "",
            fileUrl: item.fileUrl ?? "",
            fileName: item.fileName ?? "",
            billDate: item.billDate ?? "",
            billNumber: item.billNumber ?? "",
            isUploading: false,
          };
        });

        setActiveItems(sortItemsBySectionAndDate(rawItems));
      } else {
        setActiveItems([]);
      }
      setFormInitialized(true);
    }
  }, [existingBilling, formInitialized]);

  // Upload file directly to MinIO
  const handleUploadFile = async (localKey: string, file: File) => {
    if (!isPdfFile(file)) {
      toast.warning(
        `File "${file.name}" is not a PDF. Only PDF documents are allowed for bill receipts.`
      );
      return;
    }

    setActiveItems((prev) =>
      prev.map((item) => (item.localKey === localKey ? { ...item, isUploading: true } : item))
    );

    try {
      const formData = new FormData();
      formData.append("file", file);

      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const response = await fetch(`${apiUrl}/auditor/billing/upload`, {
        method: "POST",
        headers,
        body: formData,
      });

      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to upload file to MinIO");
      }

      const resData = await response.json();
      setActiveItems((prev) =>
        prev.map((item) =>
          item.localKey === localKey
            ? {
                ...item,
                fileUrl: resData.url,
                fileName: resData.fileName || file.name,
                isUploading: false,
              }
            : item
        )
      );

      toast.success(`Bill proof "${file.name}" uploaded successfully.`);
    } catch (err: any) {
      setActiveItems((prev) =>
        prev.map((item) => (item.localKey === localKey ? { ...item, isUploading: false } : item))
      );
      toast.error(err.message || "Failed to upload file.");
    }
  };

  const handleAddBill = (category: BillingSectionCategory) => {
    setActiveItems((prev) => [...prev, createEmptyItem(category)]);
  };

  const handleRemoveBill = (localKey: string) => {
    setActiveItems((prev) => prev.filter((item) => item.localKey !== localKey));
  };

  const handleItemChange = (localKey: string, field: keyof BillItem, value: any) => {
    setActiveItems((prev) =>
      prev.map((item) => (item.localKey === localKey ? { ...item, [field]: value } : item))
    );
  };

  // 1. Accept Invalidation: Remove the bill from the claim
  const handleAcceptInvalidation = (localKey: string) => {
    setActiveItems((prev) => prev.filter((item) => item.localKey !== localKey));
    toast.success("Bill invalidation accepted and bill removed from claim.");
  };

  // 2. Accept Re-amounting: Bill amount is adjusted to PM verified amount
  const handleAcceptReAmounting = (localKey: string) => {
    setActiveItems((prev) =>
      prev.map((item) => {
        if (item.localKey !== localKey) return item;
        if (item.pmAmount === undefined || item.pmAmount === null) return item;
        const original = item.originalAmount || item.amount;
        toast.success(`Accepted PM verified amount of ₹${item.pmAmount}. Claim amount updated.`);
        return {
          ...item,
          amount: item.pmAmount,
          originalAmount: original,
          pmStatus: null,
          auditorNotes: item.auditorNotes || `Accepted PM verified amount of ₹${item.pmAmount}.`,
        };
      })
    );
  };

  const serializeItem = (item: BillItem, forDraft: boolean) => ({
    id: item.id,
    category: item.category,
    expenseType: item.expenseType || item.category,
    amount:
      item.amount !== "" && item.amount != null
        ? Math.round(Number(item.amount))
        : forDraft
          ? 0
          : Math.round(Number(item.amount)),
    originalAmount:
      item.originalAmount !== "" && item.originalAmount != null
        ? Math.round(Number(item.originalAmount))
        : item.amount !== "" && item.amount != null
          ? Math.round(Number(item.amount))
          : 0,
    advanceAmount:
      item.advanceAmount !== "" && item.advanceAmount != null
        ? Math.max(0, Math.round(Number(item.advanceAmount)))
        : null,
    billProvided: item.billProvided,
    sharedWithOthers: item.sharedWithOthers,
    sharedAuditorIds: item.sharedWithOthers ? item.sharedAuditorIds : [],
    travelFrom: item.category === "TRAVEL" ? item.travelFrom.trim() || null : null,
    travelTo: item.category === "TRAVEL" ? item.travelTo.trim() || null : null,
    vehicle: item.category === "TRAVEL" ? item.vehicle.trim() || null : null,
    foodType: item.category === "FOOD" ? item.foodType.trim() || null : null,
    accommodationName:
      item.category === "ACCOMMODATION" ? item.accommodationName.trim() || null : null,
    accommodationAddress:
      item.category === "ACCOMMODATION" ? item.accommodationAddress.trim() || null : null,
    productService: item.category === "OTHER" ? item.productService.trim() || null : null,
    pmStatus: item.pmStatus,
    pmAmount: item.pmAmount,
    pmNotes: item.pmNotes,
    auditorNotes: item.auditorNotes ? item.auditorNotes.trim() : null,
    fileUrl: item.billProvided ? item.fileUrl || null : null,
    fileName: item.billProvided ? item.fileName || null : null,
    billDate: item.billDate || null,
    billNumber: item.billNumber || null,
  });

  // Mutation to submit the billing request
  const submitMutation = useMutation({
    mutationFn: async () => {
      if (activeItems.length === 0) {
        throw new Error("Please add at least one bill to submit claim.");
      }

      const sortedItems = sortItemsBySectionAndDate(activeItems);

      for (const section of SECTION_CONFIG) {
        const sectionItems = sortedItems.filter((i) => i.category === section.category);
        for (let i = 0; i < sectionItems.length; i++) {
          const item = sectionItems[i];
          const label = `${section.label} bill #${i + 1}`;
          if (item.isUploading) {
            throw new Error(`${label} is still uploading. Please wait.`);
          }
          if (!item.billDate) {
            throw new Error(`Please select a date for ${label}.`);
          }
          if (!item.amount || Number(item.amount) <= 0) {
            throw new Error(`Please enter a valid amount for ${label}.`);
          }
          if (item.category === "TRAVEL") {
            if (!item.travelFrom.trim()) {
              throw new Error(`Please enter From location for ${label}.`);
            }
            if (!item.travelTo.trim()) {
              throw new Error(`Please enter To location for ${label}.`);
            }
            if (!item.vehicle.trim()) {
              throw new Error(`Please select or enter Vehicle for ${label}.`);
            }
          }
          if (item.billProvided && !item.fileUrl) {
            throw new Error(
              `Please attach the bill document for ${label} or select "No" for Bill provided.`
            );
          }
        }
      }

      setActiveItems(sortedItems);

      const payload = {
        notes,
        items: sortedItems.map((item) => serializeItem(item, false)),
      };

      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const submitUrl = resolvedBillingId
        ? `${apiUrl}/auditor/billing/requests/${resolvedBillingId}/submit`
        : `${apiUrl}/auditor/billing/${primaryAuditId}/request`;

      const response = await fetch(submitUrl, {
        method: "POST",
        headers,
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to submit billing request");
      }

      return response.json();
    },
    onSuccess: () => {
      toast.success(
        isInReview
          ? "Revised bills submitted to Project Manager for review."
          : "Billing request submitted successfully to Project Manager for approval!"
      );
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequest"] });
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequestById"] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudit"] });
      queryClient.invalidateQueries({ queryKey: ["auditor/billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditor", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditor/in-review-billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudits"] });
      navigate("/auditor/in-review-billing");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to submit billing request.");
    },
  });

  // Compute whether user provided any remark or bill data for saving a draft
  const hasDraftContent =
    notes.trim().length > 0 ||
    activeItems.some((item) => {
      const hasAmount = item.amount !== "" && item.amount != null && Number(item.amount) > 0;
      const hasAdvance =
        item.advanceAmount !== "" &&
        item.advanceAmount != null &&
        Number(item.advanceAmount) > 0;
      const hasFile = Boolean(item.fileUrl && item.fileUrl.trim().length > 0);
      const hasBillNum = Boolean(item.billNumber && item.billNumber.trim().length > 0);
      const hasBillDate = Boolean(item.billDate);
      const hasNotes = Boolean(item.auditorNotes && item.auditorNotes.trim().length > 0);
      const hasTravel =
        Boolean(item.travelFrom.trim()) ||
        Boolean(item.travelTo.trim()) ||
        Boolean(item.vehicle.trim());
      const hasFood = Boolean(item.foodType.trim());
      const hasStay =
        Boolean(item.accommodationName.trim()) || Boolean(item.accommodationAddress.trim());
      const hasOther = Boolean(item.productService.trim());
      return (
        hasAmount ||
        hasAdvance ||
        hasFile ||
        hasBillNum ||
        hasBillDate ||
        hasNotes ||
        hasTravel ||
        hasFood ||
        hasStay ||
        hasOther ||
        item.sharedWithOthers
      );
    });

  // Mutation to save draft billing request (allows partial items / no receipts yet)
  const saveDraftMutation = useMutation({
    mutationFn: async () => {
      if (!hasDraftContent) {
        throw new Error("Add at least one bill or remark before saving a draft.");
      }
      if (activeItems.some((i) => i.isUploading)) {
        throw new Error("Please wait for uploads to finish before saving draft.");
      }

      const sortedItems = sortItemsBySectionAndDate(activeItems);
      setActiveItems(sortedItems);
      const draftItems = sortedItems.map((item) => serializeItem(item, true));

      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      if (resolvedBillingId) {
        const response = await fetch(
          `${apiUrl}/auditor/billing/requests/${resolvedBillingId}/draft`,
          {
            method: "PUT",
            headers,
            body: JSON.stringify({ notes, items: draftItems }),
          }
        );
        if (!response.ok) {
          const err = await response.json().catch(() => null);
          throw new Error(err?.message || "Failed to save draft");
        }
        return response.json();
      }

      if (!primaryAuditId) {
        throw new Error("Audit ID is missing.");
      }

      const response = await fetch(`${apiUrl}/auditor/billing/draft`, {
        method: "POST",
        headers,
        body: JSON.stringify({
          auditIds: [primaryAuditId],
          notes,
          items: draftItems,
        }),
      });
      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to create draft");
      }
      return response.json();
    },
    onSuccess: (saved) => {
      toast.success("Draft saved.");
      queryClient.invalidateQueries({ queryKey: ["auditor/billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequest"] });
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequestById"] });
      if (!billingId && saved?.id) {
        navigate(`/auditor/billing/requests/${saved.id}`, { replace: true });
      }
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to save draft.");
    },
  });

  // Mutation to discard a draft billing request
  const discardDraftMutation = useMutation({
    mutationFn: async () => {
      if (!resolvedBillingId) {
        throw new Error("No draft billing request to discard.");
      }
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }
      const response = await fetch(`${apiUrl}/auditor/billing/requests/${resolvedBillingId}`, {
        method: "DELETE",
        headers,
      });
      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to discard draft");
      }
    },
    onSuccess: () => {
      toast.success("Draft billing request discarded.");
      setDiscardDialogOpen(false);
      queryClient.invalidateQueries({ queryKey: ["auditor/billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditor", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequest"] });
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequestById"] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudits"] });
      navigate("/auditor/billing");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to discard draft.");
    },
  });

  // Mutation to submit no reimbursement claim
  const noClaimMutation = useMutation({
    mutationFn: async (customNotes?: string) => {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const payload = {
        notes: (customNotes || notes || "").trim() || "No reimbursements claimed by auditor",
      };

      const response = await fetch(`${apiUrl}/auditor/billing/${primaryAuditId}/no-claim`, {
        method: "POST",
        headers,
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to submit no-claim request");
      }

      return response.json();
    },
    onSuccess: () => {
      toast.success(
        "Billing completed with no reimbursement claims! Audit moved directly to Completed Audits and PM's Completed Billing."
      );
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequest", id] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudit", id] });
      queryClient.invalidateQueries({ queryKey: ["auditor", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditor", "completed"] });
      queryClient.invalidateQueries({ queryKey: ["auditor/completed-billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudits"] });
      queryClient.invalidateQueries({ queryKey: ["audits/billing"] });
      queryClient.invalidateQueries({ queryKey: ["audits/completed-billing"] });
      queryClient.invalidateQueries({ queryKey: ["pm", "billing"] });
      navigate("/auditor/completed-billing");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to submit no-claim billing request.");
    },
  });

  const billedAmount = activeItems.reduce(
    (sum, item) => sum + (item.billProvided ? Number(item.amount) || 0 : 0),
    0
  );
  const unbilledAmount = activeItems.reduce(
    (sum, item) => sum + (!item.billProvided ? Number(item.amount) || 0 : 0),
    0
  );
  const totalAmount = billedAmount + unbilledAmount;

  const currentStatus = existingBilling?.status || "NOT_SUBMITTED";
  const isDraft = currentStatus === "DRAFT";
  const canSaveDraft = isDraft || currentStatus === "NOT_SUBMITTED";
  const isApproved = currentStatus === "APPROVED";
  const isPending = currentStatus === "PENDING_APPROVAL";
  const isInReview = currentStatus === "DISPUTED";
  const isDisputed = isInReview;
  const isRejected = currentStatus === "REJECTED";
  const isDisputedResponded =
    isDisputed && existingBilling?.disputeStatus === "RESPONDED_BY_AUDITOR";
  const isInReviewTab = isPending || isInReview || isRejected;
  const isLocked = isApproved || isPending || isDisputedResponded;
  const isNoClaim =
    isApproved &&
    (existingBilling?.totalAmount === 0 || !existingBilling?.totalAmount) &&
    (!existingBilling?.items || existingBilling.items.length === 0);

  const linkedAudits: any[] =
    existingBilling?.audits && existingBilling.audits.length > 0
      ? existingBilling.audits
      : audit
        ? [
            {
              auditId: audit.id ?? primaryAuditId,
              storeName:
                audit?.hotel?.oyoName || audit?.hotel?.name || audit?.store?.name || "—",
              storeCode: audit?.hotel?.code || audit?.store?.code || "—",
              clientName: audit?.hotel ? "Oyo" : audit?.store?.brand?.client?.name || "—",
              brandName: audit?.hotel ? null : audit?.store?.brand?.name || null,
              cityName:
                audit?.hotel?.address?.city?.name || audit?.store?.city?.name || "—",
              state:
                audit?.hotel?.address?.city?.state || audit?.store?.city?.state || null,
              address:
                audit?.hotel?.address?.fullAddress || audit?.store?.address || "—",
              scheduledDate: audit?.scheduledDate || null,
              projectManagerName:
                audit?.projectManager?.name ||
                existingBilling?.projectManagerName ||
                "Adjectus Operations",
              projectManagerPhone: audit?.projectManager?.phoneNum || null,
            },
          ]
        : [];
  const isMultiAudit = linkedAudits.length > 1;
  const pmApprovals: any[] = existingBilling?.pmApprovals || [];

  if ((!billingId && auditQuery.isLoading) || billingQuery.isLoading) {
    return (
      <div className="flex h-96 items-center justify-center space-x-2">
        <Loader2 className="size-6 animate-spin text-primary" />
        <span className="text-muted-foreground text-sm">Loading billing request details...</span>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-5xl mx-auto space-y-6 pb-20">
      {/* Breadcrumb Navigation */}
      <div>
        <Breadcrumb>
          <Breadcrumb.Item>
            <Link to="/">Home</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Link
              to={
                isApproved
                  ? "/auditor/completed-billing"
                  : isInReviewTab
                    ? "/auditor/in-review-billing"
                    : "/auditor/billing"
              }
            >
              {isApproved
                ? "Completed billing"
                : isInReviewTab
                  ? "In-review billing"
                  : "Billing"}
            </Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Breadcrumb.PageItem>
              {resolvedBillingId
                ? `Billing ID ${resolvedBillingId}`
                : `Audit ID ${primaryAuditId ?? ""}`}
            </Breadcrumb.PageItem>
          </Breadcrumb.Item>
        </Breadcrumb>

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mt-3">
          <div className="flex items-center gap-3">
            <Button
              variant="outline"
              size="sm"
              className="gap-1.5"
              onClick={() =>
                navigate(
                  isApproved
                    ? "/auditor/completed-billing"
                    : isInReviewTab
                      ? "/auditor/in-review-billing"
                      : "/auditor/billing"
                )
              }
            >
              <ArrowLeft className="size-4" />
              <span>
                {isApproved
                  ? "Back to Completed billing"
                  : isInReviewTab
                    ? "Back to In-review billing"
                    : "Back to Billing"}
              </span>
            </Button>
            <div>
              <h1 className="text-2xl font-bold tracking-tight">Billing Request</h1>
            </div>
          </div>

          <div className="flex items-center gap-2 flex-wrap">
            {isDraft && (
              <Badge
                variant="outline"
                className="bg-muted text-foreground font-medium px-3 py-1 text-xs"
              >
                Draft
              </Badge>
            )}
            {isDisputed && !isDisputedResponded && (
              <Badge className="bg-rose-600 text-white font-medium px-3 py-1 text-xs gap-1.5 shadow-xs">
                <AlertCircle className="size-3.5" />
                In-review
              </Badge>
            )}
            {isDisputedResponded && (
              <Badge className="bg-amber-600 text-white font-medium px-3 py-1 text-xs gap-1.5 shadow-xs">
                <Clock className="size-3.5" />
                Under PM Review
              </Badge>
            )}
            {isApproved && (
              <Badge className="bg-emerald-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <CheckCircle2 className="size-3.5" />
                {isNoClaim ? "Completed (No Claim)" : "Approved & Reimbursed"}
              </Badge>
            )}
            {isPending && (
              <Badge className="bg-blue-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <Clock className="size-3.5" />
                Pending PM Approval
              </Badge>
            )}
            {isRejected && (
              <Badge variant="destructive" className="font-medium px-3 py-1 text-xs gap-1.5">
                <AlertCircle className="size-3.5" />
                Revision Requested
              </Badge>
            )}
            {currentStatus === "NOT_SUBMITTED" && (
              <Badge
                variant="outline"
                className="bg-amber-50 text-amber-800 border-amber-300 font-medium px-3 py-1 text-xs gap-1.5"
              >
                <Clock className="size-3.5" />
                Not Submitted
              </Badge>
            )}
          </div>
        </div>
      </div>

      {/* Disputed Status Callout Banner */}
      {isDisputed && (
        <div
          className={`${
            isDisputedResponded
              ? "bg-amber-50 dark:bg-amber-950/40 border-2 border-amber-300 dark:border-amber-900 text-amber-950 dark:text-amber-100"
              : "bg-rose-50 dark:bg-rose-950/40 border-2 border-rose-300 dark:border-rose-900 text-rose-950 dark:text-rose-100"
          } rounded-xl p-4 flex items-start gap-3.5 shadow-sm`}
        >
          {isDisputedResponded ? (
            <Clock className="size-6 text-amber-600 shrink-0 mt-0.5" />
          ) : (
            <AlertCircle className="size-6 text-rose-600 shrink-0 mt-0.5" />
          )}
          <div className="text-xs space-y-2 flex-1">
            <div>
              <p className="font-bold text-sm flex items-center gap-2">
                {isDisputedResponded
                  ? "Revised Claim Submitted — Awaiting PM Review"
                  : "Billing Claim In-review"}
              </p>
              <p
                className={
                  isDisputedResponded
                    ? "text-amber-800 dark:text-amber-200 mt-0.5"
                    : "text-rose-700 dark:text-rose-300 mt-0.5"
                }
              >
                {isDisputedResponded
                  ? "You have submitted your revised bills and responses to the PM dispute. The billing request is pending project manager review and cannot be modified."
                  : "The project manager has raised discrepancies on specific bills below. You can accept PM invalidations or verified amounts, edit amounts, leave remarks on problematic bills, add new bills, and re-submit."}
              </p>
            </div>

            {existingBilling?.rejectionReason && (
              <div className="bg-white/80 dark:bg-black/40 p-2.5 rounded-lg border border-rose-200 dark:border-rose-900 text-rose-800 dark:text-rose-200">
                <span className="font-semibold block text-[11px] uppercase tracking-wider text-rose-600">
                  Project Manager Remarks:
                </span>
                <p className="italic text-xs mt-0.5 font-medium">
                  &quot;{existingBilling.rejectionReason}&quot;
                </p>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Rejection / Status Notice Banner for other statuses */}
      {isRejected && existingBilling?.rejectionReason && (
        <div className="bg-rose-50 dark:bg-rose-950/40 border border-rose-300 dark:border-rose-900 rounded-lg p-4 text-rose-900 dark:text-rose-200 flex items-start gap-3">
          <AlertCircle className="size-5 text-rose-600 mt-0.5 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">Revision Requested by Project Manager</p>
            <p className="text-xs text-rose-700 dark:text-rose-300 mt-1 bg-white/70 dark:bg-black/30 p-2 rounded border border-rose-200">
              &quot;{existingBilling.rejectionReason}&quot;
            </p>
            <p className="text-xs text-rose-700 dark:text-rose-300 mt-1">
              Please update the amounts or attach clearer bill receipts below and re-submit.
            </p>
          </div>
        </div>
      )}

      {isPending && (
        <div className="bg-blue-50 dark:bg-blue-950/40 border border-blue-200 dark:border-blue-900 rounded-lg p-4 text-blue-900 dark:text-blue-200 flex items-start gap-3">
          <Info className="size-5 text-blue-600 mt-0.5 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">Billing request submitted for Project Manager review</p>
            <p className="text-xs text-blue-700 dark:text-blue-300 mt-0.5">
              Submitted on{" "}
              {existingBilling?.submittedAt
                ? format(new Date(existingBilling.submittedAt), "dd MMM yyyy, hh:mm a")
                : "recently"}{" "}
              for a total of{" "}
              <span className="font-bold">{formatCurrency(existingBilling?.totalAmount)}</span>.
              This claim is under review and cannot be edited while pending PM approval.
            </p>
          </div>
        </div>
      )}

      {isApproved && (
        <div className="bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded-lg p-4 text-emerald-900 dark:text-emerald-200 flex items-start gap-3">
          <CheckCircle2 className="size-5 text-emerald-600 mt-0.5 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">
              {isNoClaim
                ? "Billing Completed — No Reimbursements Claimed"
                : "Claim Approved for Reimbursement"}
            </p>
            <p className="text-xs text-emerald-700 dark:text-emerald-300 mt-0.5">
              {isNoClaim ? (
                "You opted not to claim any travel or accommodation expenses for this audit. The billing was completed with ₹0 and is finalized in Completed billing."
              ) : (
                <>
                  Verified and approved for{" "}
                  <span className="font-bold">
                    {formatCurrency(existingBilling?.totalAmount)}
                  </span>{" "}
                  by the Project Manager.
                </>
              )}
            </p>
          </div>
        </div>
      )}

      {/* Audits Details */}
      <Card>
        <CardHeader className="pb-2">
          <CardTitle className="text-sm font-semibold flex items-center justify-between gap-2">
            <span>{isMultiAudit ? `Audits (${linkedAudits.length})` : "Audit details"}</span>
            <span className="text-xs font-mono font-normal text-muted-foreground">
              {resolvedBillingId
                ? `Billing ID ${resolvedBillingId}`
                : primaryAuditId
                  ? `Audit ID ${primaryAuditId}`
                  : ""}
            </span>
          </CardTitle>
        </CardHeader>
        <CardContent className="space-y-3">
          {linkedAudits.map((a, idx) => (
            <div
              key={a.auditId ?? idx}
              className={`grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 text-xs ${
                idx > 0 ? "pt-3 border-t" : ""
              }`}
            >
              <div className="space-y-0.5">
                <span className="text-muted-foreground block">
                  Party{" "}
                  {isMultiAudit && <span className="font-mono">· Audit ID {a.auditId}</span>}
                </span>
                <p className="font-medium text-sm text-foreground">{a.storeName || "—"}</p>
                <p className="text-muted-foreground">{a.storeCode || "—"}</p>
                <p className="text-muted-foreground">
                  {a.brandName
                    ? `${a.clientName || "—"} · ${a.brandName}`
                    : a.clientName || "—"}
                </p>
              </div>

              <div className="space-y-0.5">
                <span className="text-muted-foreground block">Location</span>
                <p className="font-medium text-foreground">
                  {[a.cityName, a.state].filter(Boolean).join(", ") || "—"}
                </p>
                <p className="text-muted-foreground line-clamp-2" title={a.address || undefined}>
                  {a.address || "—"}
                </p>
              </div>

              <div className="space-y-0.5">
                <span className="text-muted-foreground block">Audit date</span>
                <p className="font-medium text-foreground">{a.scheduledDate || "—"}</p>
              </div>

              <div className="space-y-0.5">
                <span className="text-muted-foreground block">Project manager</span>
                <p className="font-medium text-foreground">
                  {a.projectManagerName || "Adjectus Operations"}
                </p>
                {a.projectManagerPhone && (
                  <p className="text-muted-foreground">{a.projectManagerPhone}</p>
                )}
              </div>
            </div>
          ))}

          {pmApprovals.length > 1 && (
            <div className="pt-3 border-t space-y-1.5 text-xs">
              <span className="text-muted-foreground font-medium block">
                PM approvals required ({pmApprovals.length})
              </span>
              <div className="flex flex-wrap gap-2">
                {pmApprovals.map((ap) => (
                  <Badge
                    key={ap.projectManagerId}
                    variant="outline"
                    className={
                      ap.status === "APPROVED"
                        ? "bg-emerald-50 text-emerald-700 border-emerald-300 font-medium"
                        : "font-normal"
                    }
                  >
                    {ap.projectManagerName || `PM ${ap.projectManagerId}`} —{" "}
                    {ap.status === "APPROVED" ? "Approved" : "Pending"}
                  </Badge>
                ))}
              </div>
            </div>
          )}
        </CardContent>
      </Card>

      {/* 4 Expense Sections: Travel, Food, Accommodation, Other */}
      <div className="space-y-6">
        {SECTION_CONFIG.map((section) => {
          const sectionItems = activeItems.filter((item) => item.category === section.category);
          const sectionTotal = sectionItems.reduce(
            (sum, item) => sum + (Number(item.amount) || 0),
            0
          );
          const distinctDates = new Set(
            sectionItems.map((item) => item.billDate).filter((d) => Boolean(d))
          ).size;

          return (
            <section key={section.category} className="space-y-3">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 border-b pb-2">
                <div className="flex items-center gap-2.5 flex-wrap">
                  <h2 className="text-lg font-bold tracking-tight">{section.label}</h2>
                  <Badge variant="secondary" className="font-mono text-xs font-semibold">
                    {formatCurrency(sectionTotal)}
                  </Badge>
                  <Badge variant="outline" className="text-xs font-normal text-muted-foreground">
                    {distinctDates} date{distinctDates === 1 ? "" : "s"} covered
                  </Badge>
                </div>

                {!isLocked && (
                  <Button
                    type="button"
                    onClick={() => handleAddBill(section.category)}
                    variant="outline"
                    size="sm"
                    className="gap-1.5 border-dashed cursor-pointer self-start sm:self-auto"
                  >
                    <Plus className="size-4" />
                    <span>{section.addLabel}</span>
                  </Button>
                )}
              </div>

              {sectionItems.length === 0 ? (
                <div className="p-6 border border-dashed rounded-lg text-center bg-muted/15 space-y-2">
                  <p className="text-xs text-muted-foreground">{section.emptyText}</p>
                </div>
              ) : (
                <div className="space-y-4">
                  {sectionItems.map((item, idx) => (
                    <BillItemCard
                      key={item.localKey}
                      index={idx}
                      sectionLabel={section.label}
                      item={item}
                      fellowAuditors={fellowAssignedAuditors}
                      canDelete={!isLocked}
                      readOnly={isLocked}
                      onChange={(field, value) =>
                        handleItemChange(item.localKey, field, value)
                      }
                      onUploadFile={(file) => handleUploadFile(item.localKey, file)}
                      onRemove={() => handleRemoveBill(item.localKey)}
                      onAcceptInvalidation={() => handleAcceptInvalidation(item.localKey)}
                      onAcceptReAmounting={() => handleAcceptReAmounting(item.localKey)}
                      onPreview={(url, title) => setPreviewImageUrl({ url, title })}
                    />
                  ))}
                </div>
              )}
            </section>
          );
        })}
      </div>

      {/* Remarks */}
      <Card className="border">
        <CardHeader>
          <CardTitle className="text-sm font-semibold">Remarks</CardTitle>
        </CardHeader>
        <CardContent>
          <Textarea
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            disabled={isLocked}
            placeholder={isLocked ? "No additional remarks submitted." : "Any remarks."}
            rows={3}
            className="text-xs"
          />
        </CardContent>
      </Card>

      {/* Clearance for sticky footer */}
      <div className="h-12 sm:h-10" aria-hidden="true" />

      {/* Bottom Sticky Action Bar */}
      <div className="fixed bottom-0 right-0 left-0 md:left-[var(--sidebar-width,16rem)] peer-data-[state=collapsed]:md:left-[calc(var(--sidebar-width-icon,3rem)+1rem)] z-20 bg-background/95 backdrop-blur-md border-t p-3 sm:p-4 shadow-lg transition-[left] duration-200 ease-linear">
        <div className="max-w-5xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
          <div className="text-xs text-muted-foreground flex items-center gap-x-4 gap-y-1 flex-wrap">
            <div className="flex items-center gap-1.5">
              <span>Total claim:</span>
              <span className="text-base font-bold text-foreground">
                {formatCurrency(totalAmount)}
              </span>
            </div>
            <div className="flex items-center gap-1.5">
              <span>Billed claim:</span>
              <span className="text-sm font-semibold text-foreground">
                {formatCurrency(billedAmount)}
              </span>
            </div>
            <div className="flex items-center gap-1.5">
              <span>Unbilled claim:</span>
              <span className="text-sm font-semibold text-foreground">
                {formatCurrency(unbilledAmount)}
              </span>
            </div>
            {isDisputed && !isDisputedResponded && (
              <Badge
                variant="outline"
                className="bg-rose-50 text-rose-700 border-rose-300 text-[10px]"
              >
                Resolving Dispute
              </Badge>
            )}
            {isDisputedResponded && (
              <Badge
                variant="outline"
                className="bg-amber-50 text-amber-800 border-amber-300 text-[10px]"
              >
                Revised Claim Under PM Review
              </Badge>
            )}
            {isPending && (
              <Badge className="bg-blue-600 text-white font-medium px-2.5 py-0.5 text-xs gap-1">
                <Clock className="size-3" />
                Pending PM Review
              </Badge>
            )}
            {isApproved && (
              <Badge className="bg-emerald-600 text-white font-medium px-2.5 py-0.5 text-xs gap-1">
                <CheckCircle2 className="size-3" />
                Approved by PM
              </Badge>
            )}
          </div>

          <div className="flex items-center gap-2 flex-wrap w-full sm:w-auto">
            {isLocked && (
              <Button
                type="button"
                variant="outline"
                onClick={() =>
                  navigate(
                    isApproved
                      ? "/auditor/completed-billing"
                      : isInReviewTab
                        ? "/auditor/in-review-billing"
                        : "/auditor/billing"
                  )
                }
                className="flex-1 sm:flex-initial gap-1.5"
              >
                <ArrowLeft className="size-4" />
                <span>
                  {isApproved
                    ? "Back to Completed billing"
                    : isInReviewTab
                      ? "Back to In-review billing"
                      : "Back to Billing"}
                </span>
              </Button>
            )}

            {isDraft && (
              <Button
                type="button"
                variant="outline"
                onClick={() => setDiscardDialogOpen(true)}
                disabled={discardDraftMutation.isPending}
                className="gap-1.5 text-destructive border-destructive/40 hover:bg-destructive/10 cursor-pointer"
              >
                <Trash2 className="size-4" />
                <span>Discard</span>
              </Button>
            )}

            {!isLocked && canSaveDraft && (
              <span
                title={
                  !hasDraftContent
                    ? "Add at least one bill or remark before saving a draft"
                    : undefined
                }
                className="inline-flex"
              >
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => saveDraftMutation.mutate()}
                  disabled={
                    !hasDraftContent ||
                    saveDraftMutation.isPending ||
                    activeItems.some((i) => i.isUploading)
                  }
                  className="gap-1.5 cursor-pointer"
                >
                  {saveDraftMutation.isPending ? (
                    <Loader2 className="size-4 animate-spin" />
                  ) : (
                    <Save className="size-4" />
                  )}
                  <span>Save draft</span>
                </Button>
              </span>
            )}

            {!isLocked && (
              <>
                {activeItems.length === 0 && !isMultiAudit && (
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => setNoClaimDialogOpen(true)}
                    disabled={noClaimMutation.isPending}
                    className="flex-1 sm:flex-initial gap-1.5 border-emerald-400/80 text-emerald-700 hover:bg-emerald-50 dark:hover:bg-emerald-950/60 font-medium cursor-pointer"
                  >
                    <CheckCircle2 className="size-4 text-emerald-600" />
                    <span>Don&apos;t claim reimbursements</span>
                  </Button>
                )}
                <Button
                  type="button"
                  disabled={
                    activeItems.length === 0 ||
                    submitMutation.isPending ||
                    activeItems.some((i) => i.isUploading)
                  }
                  onClick={() => submitMutation.mutate()}
                  className={`flex-1 sm:flex-initial gap-2 px-6 font-semibold shadow-xs cursor-pointer ${
                    isDisputed
                      ? "bg-rose-600 hover:bg-rose-700 text-white"
                      : "bg-primary hover:bg-primary/90 text-primary-foreground"
                  }`}
                >
                  {submitMutation.isPending ? (
                    <>
                      <Loader2 className="size-4 animate-spin" />
                      <span>Submitting Claim...</span>
                    </>
                  ) : isDisputed ? (
                    <>
                      <Receipt className="size-4" />
                      <span>Re-submit Revised Bills for Approval</span>
                    </>
                  ) : (
                    <>
                      <Receipt className="size-4" />
                      <span>Submit for Approval</span>
                    </>
                  )}
                </Button>
              </>
            )}
          </div>
        </div>
      </div>

      {/* Bill Proof Image / Document Lightbox Preview Modal */}
      <Dialog open={!!previewImageUrl} onOpenChange={(open) => !open && setPreviewImageUrl(null)}>
        <DialogContent className="max-w-3xl max-h-[90vh] flex flex-col p-4">
          <DialogHeader className="pb-2 border-b">
            <DialogTitle className="text-sm font-semibold flex items-center justify-between">
              <span>{previewImageUrl?.title || "Bill Proof Receipt"}</span>
              {previewImageUrl?.url && (
                <a
                  href={previewImageUrl.url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-xs text-primary hover:underline flex items-center gap-1 mr-6"
                >
                  <ExternalLink className="size-3" />
                  Open Original
                </a>
              )}
            </DialogTitle>
          </DialogHeader>
          <div className="flex-1 overflow-auto flex items-center justify-center p-2 min-h-[300px] bg-muted/20 rounded-md">
            {previewImageUrl?.url?.toLowerCase().endsWith(".pdf") ? (
              <iframe
                src={previewImageUrl.url}
                title="Bill PDF Preview"
                className="w-full h-[600px] border rounded"
              />
            ) : (
              <img
                src={previewImageUrl?.url}
                alt="Bill Receipt"
                className="max-h-[70vh] max-w-full object-contain rounded shadow-xs"
              />
            )}
          </div>
        </DialogContent>
      </Dialog>

      {/* Dialog for "Do not claim reimbursements" */}
      <Dialog open={noClaimDialogOpen} onOpenChange={setNoClaimDialogOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Confirmation dialog</DialogTitle>
          </DialogHeader>
          <div className="py-2 space-y-1.5">
            <Label htmlFor="no-claim-notes" className="text-xs">
              Reason <span className="text-destructive">*</span>
            </Label>
            <Textarea
              id="no-claim-notes"
              placeholder="e.g., Local audit, no travel or stay expenses incurred"
              value={noClaimNotes}
              onChange={(e) => setNoClaimNotes(e.target.value)}
              rows={2}
              required
            />
          </div>
          <DialogFooter>
            <Button
              type="button"
              className="bg-black text-white hover:bg-black/90 dark:bg-white dark:text-black dark:hover:bg-white/90 cursor-pointer"
              disabled={noClaimMutation.isPending || !noClaimNotes.trim()}
              onClick={() => {
                const reason = noClaimNotes.trim();
                if (!reason) return;
                noClaimMutation.mutate(reason);
                setNoClaimDialogOpen(false);
              }}
            >
              Confirm
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* Dialog for discarding a draft billing request */}
      <Dialog open={discardDialogOpen} onOpenChange={setDiscardDialogOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <Trash2 className="size-5 text-destructive" />
              Discard draft billing?
            </DialogTitle>
          </DialogHeader>
          <p className="text-sm text-muted-foreground py-1">
            This will permanently remove draft{" "}
            <span className="font-semibold text-foreground">
              Billing ID {resolvedBillingId}
            </span>{" "}
            and all saved bills, freeing its {linkedAudits.length} audit
            {linkedAudits.length === 1 ? "" : "s"} to be included in a new billing request.
          </p>
          <DialogFooter className="gap-2 sm:gap-0">
            <Button
              type="button"
              variant="outline"
              onClick={() => setDiscardDialogOpen(false)}
              disabled={discardDraftMutation.isPending}
            >
              Cancel
            </Button>
            <Button
              type="button"
              variant="destructive"
              disabled={discardDraftMutation.isPending}
              onClick={() => discardDraftMutation.mutate()}
              className="gap-1.5 cursor-pointer"
            >
              {discardDraftMutation.isPending ? (
                <>
                  <Loader2 className="size-4 animate-spin" />
                  <span>Discarding...</span>
                </>
              ) : (
                <>
                  <Trash2 className="size-4" />
                  <span>Discard</span>
                </>
              )}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
};

interface BillItemCardProps {
  index: number;
  sectionLabel: string;
  item: BillItem;
  fellowAuditors: AuditorOption[];
  canDelete: boolean;
  readOnly?: boolean;
  onChange: (field: keyof BillItem, value: any) => void;
  onUploadFile: (file: File) => void;
  onRemove: () => void;
  onAcceptInvalidation: () => void;
  onAcceptReAmounting: () => void;
  onPreview: (url: string, title: string) => void;
}

const BillItemCard: React.FC<BillItemCardProps> = ({
  index,
  sectionLabel,
  item,
  fellowAuditors,
  canDelete,
  readOnly = false,
  onChange,
  onUploadFile,
  onRemove,
  onAcceptInvalidation,
  onAcceptReAmounting,
  onPreview,
}) => {
  const fileInputRef = useRef<HTMLInputElement>(null);

  const isPdf =
    item.fileUrl?.toLowerCase().endsWith(".pdf") || item.fileName?.toLowerCase().endsWith(".pdf");

  const isInvalidDisputed = item.pmStatus === "INVALID";
  const isAmountDisputed = item.pmStatus === "AMOUNT_DISPUTED";
  const isProblematic = isInvalidDisputed || isAmountDisputed;

  return (
    <Card
      className={`border shadow-xs transition-colors ${
        isInvalidDisputed
          ? "border-rose-300 dark:border-rose-900 bg-rose-50/15"
          : isAmountDisputed
            ? "border-amber-300 dark:border-amber-900 bg-amber-50/15"
            : "hover:border-primary/40"
      }`}
    >
      {/* Bill Card Header */}
      <div
        className={`px-4 py-2.5 border-b flex flex-wrap items-center justify-between gap-2 ${
          isInvalidDisputed
            ? "bg-rose-100/50 dark:bg-rose-950/40"
            : isAmountDisputed
              ? "bg-amber-100/50 dark:bg-amber-950/40"
              : "bg-muted/30"
        }`}
      >
        <div className="flex items-center gap-2 flex-wrap">
          <span className="font-semibold text-xs tracking-tight">
            {sectionLabel} Bill #{index + 1}
          </span>

          {item.amount !== "" && Number(item.amount) > 0 && (
            <Badge variant="secondary" className="text-xs font-mono font-bold text-foreground">
              {formatCurrency(item.amount)}
            </Badge>
          )}

          {!item.billProvided && (
            <Badge variant="outline" className="text-[10px] font-medium text-muted-foreground">
              Unbilled
            </Badge>
          )}

          {/* PM Dispute Badges */}
          {isInvalidDisputed && (
            <Badge
              variant="destructive"
              className="text-[10px] bg-rose-600 text-white gap-1 font-semibold"
            >
              <AlertCircle className="size-3" />
              PM Marked as Invalid
            </Badge>
          )}

          {isAmountDisputed && (
            <Badge
              variant="outline"
              className="text-[10px] bg-amber-100 text-amber-800 border-amber-300 gap-1 font-semibold"
            >
              <AlertTriangle className="size-3 text-amber-600" />
              Claim Amount Discrepancy
            </Badge>
          )}

          {item.billProvided && item.fileUrl && !isProblematic && (
            <Badge
              variant="outline"
              className="text-[10px] bg-emerald-50 text-emerald-700 border-emerald-300 gap-1"
            >
              <CheckCircle2 className="size-3" />
              Proof Uploaded
            </Badge>
          )}
        </div>

        {canDelete && !readOnly && (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            className="h-7 w-7 p-0 text-muted-foreground hover:text-destructive cursor-pointer"
            onClick={onRemove}
            title="Remove this bill"
          >
            <Trash2 className="size-3.5" />
          </Button>
        )}
      </div>

      <CardContent className="p-4 space-y-4">
        {/* Disputed Alert Callout & Action Strip for Problematic Bills */}
        {isInvalidDisputed && !readOnly && (
          <div className="bg-rose-50 dark:bg-rose-950/50 border border-rose-200 dark:border-rose-900 rounded-lg p-3 text-xs space-y-2">
            <div className="flex items-start gap-2 text-rose-900 dark:text-rose-200">
              <AlertCircle className="size-4 text-rose-600 shrink-0 mt-0.5" />
              <div>
                <span className="font-bold">Project Manager Flagged this Bill as Invalid:</span>
                <p className="mt-0.5 italic text-rose-800 dark:text-rose-300">
                  &quot;
                  {item.pmNotes || "Bill does not meet expense guidelines or proof is invalid."}
                  &quot;
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-rose-200/60 dark:border-rose-900/60">
              <span className="text-[11px] text-rose-700 dark:text-rose-400">
                You can accept the invalidation to discard this bill, or clarify with remarks /
                updated proof below.
              </span>
              <Button
                type="button"
                size="sm"
                variant="destructive"
                className="h-7 text-xs gap-1.5 font-semibold bg-rose-600 hover:bg-rose-700"
                onClick={onAcceptInvalidation}
              >
                <Trash2 className="size-3" />
                <span>Accept Invalidation (Discard Bill)</span>
              </Button>
            </div>
          </div>
        )}

        {isAmountDisputed && !readOnly && (
          <div className="bg-amber-50 dark:bg-amber-950/50 border border-amber-200 dark:border-amber-900 rounded-lg p-3 text-xs space-y-2">
            <div className="flex items-start gap-2 text-amber-950 dark:text-amber-200">
              <AlertTriangle className="size-4 text-amber-600 shrink-0 mt-0.5" />
              <div className="space-y-0.5 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-bold">Claimed Amount Differs from Receipt:</span>
                  <span className="line-through text-muted-foreground">
                    Claimed: {formatCurrency(item.originalAmount || item.amount)}
                  </span>
                  <span className="font-extrabold text-amber-900 dark:text-amber-100 bg-amber-200/60 px-1.5 py-0.5 rounded">
                    PM Verified: {formatCurrency(item.pmAmount)}
                  </span>
                </div>
                <p className="italic text-amber-900 dark:text-amber-300">
                  &quot;
                  {item.pmNotes ||
                    "Amount written on bill differs from claimed reimbursement."}
                  &quot;
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-amber-200/60 dark:border-amber-900/60">
              <span className="text-[11px] text-amber-800 dark:text-amber-400">
                Click below to accept the PM&apos;s verified amount, or adjust the amount manually.
              </span>
              <Button
                type="button"
                size="sm"
                variant="outline"
                className="h-7 text-xs gap-1.5 font-semibold border-amber-500 text-amber-900 bg-amber-100 hover:bg-amber-200 dark:bg-amber-950"
                onClick={onAcceptReAmounting}
              >
                <Check className="size-3 text-amber-700" />
                <span>Accept PM Amount ({formatCurrency(item.pmAmount)})</span>
              </Button>
            </div>
          </div>
        )}

        <div className="grid grid-cols-1 md:grid-cols-12 gap-4 items-start">
          {/* Bill Provided Radio + Document Upload Box (Col 1-4) */}
          <div className="md:col-span-4 space-y-3">
            <div className="space-y-1.5">
              <Label className="text-xs font-medium">Bill provided</Label>
              <RadioGroup
                value={item.billProvided ? "yes" : "no"}
                disabled={readOnly}
                onValueChange={(val) => onChange("billProvided", val === "yes")}
                className="flex items-center gap-4"
              >
                <div className="flex items-center gap-1.5">
                  <RadioGroupItem
                    value="yes"
                    id={`${item.localKey}-bill-provided-yes`}
                  />
                  <Label
                    htmlFor={`${item.localKey}-bill-provided-yes`}
                    className="text-xs font-normal cursor-pointer"
                  >
                    Yes
                  </Label>
                </div>
                <div className="flex items-center gap-1.5">
                  <RadioGroupItem
                    value="no"
                    id={`${item.localKey}-bill-provided-no`}
                  />
                  <Label
                    htmlFor={`${item.localKey}-bill-provided-no`}
                    className="text-xs font-normal cursor-pointer"
                  >
                    No
                  </Label>
                </div>
              </RadioGroup>
            </div>

            {item.billProvided ? (
              <div className="space-y-1.5">
                <Label className="text-xs font-medium flex items-center justify-between">
                  <span>Bill Photo / Proof</span>
                  {!readOnly && item.fileUrl && (
                    <button
                      type="button"
                      onClick={() => fileInputRef.current?.click()}
                      className="text-[11px] text-primary hover:underline cursor-pointer"
                    >
                      Change Proof
                    </button>
                  )}
                </Label>

                <input
                  type="file"
                  ref={fileInputRef}
                  accept=".pdf,application/pdf"
                  className="hidden"
                  onChange={(e) => {
                    const file = e.target.files?.[0];
                    if (file) {
                      onUploadFile(file);
                    }
                  }}
                />

                {item.isUploading ? (
                  <div className="h-32 border-2 border-dashed rounded-lg flex flex-col items-center justify-center p-3 text-center bg-muted/20">
                    <Loader2 className="size-6 animate-spin text-primary mb-2" />
                    <span className="text-xs font-medium">Uploading...</span>
                    <span className="text-[10px] text-muted-foreground mt-0.5">Please wait</span>
                  </div>
                ) : item.fileUrl ? (
                  <div className="relative group border rounded-lg overflow-hidden bg-muted/20 h-32 flex flex-col">
                    <div
                      className="flex-1 w-full flex items-center justify-center cursor-pointer overflow-hidden p-1"
                      onClick={() =>
                        onPreview(
                          item.fileUrl!,
                          `${sectionLabel} Bill #${index + 1} - ${item.fileName || "Receipt"}`
                        )
                      }
                    >
                      {isPdf ? (
                        <div className="flex flex-col items-center justify-center text-muted-foreground p-2">
                          <FileCheck className="size-8 text-primary mb-1" />
                          <span className="text-[11px] font-medium line-clamp-1 max-w-[180px]">
                            {item.fileName || "PDF Document"}
                          </span>
                        </div>
                      ) : (
                        <img
                          src={item.fileUrl}
                          alt={item.fileName || "Bill Receipt"}
                          className="h-full w-full object-cover rounded"
                        />
                      )}
                    </div>

                    <div className="bg-background/90 border-t px-2 py-1 flex items-center justify-between text-[11px]">
                      <span
                        className="truncate max-w-[150px] font-mono text-muted-foreground"
                        title={item.fileName}
                      >
                        {item.fileName || "receipt"}
                      </span>
                      <div className="flex items-center gap-1 shrink-0">
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          className="h-6 w-6 p-0"
                          title="View Proof"
                          onClick={() =>
                            onPreview(
                              item.fileUrl!,
                              `${sectionLabel} Bill #${index + 1} - ${item.fileName || "Receipt"}`
                            )
                          }
                        >
                          <Eye className="size-3.5" />
                        </Button>
                        <a
                          href={item.fileUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="p-1 text-muted-foreground hover:text-primary"
                          title="Open Original"
                        >
                          <ExternalLink className="size-3" />
                        </a>
                      </div>
                    </div>
                  </div>
                ) : readOnly ? (
                  <div className="h-32 border-2 border-dashed border-muted-foreground/20 rounded-lg flex flex-col items-center justify-center p-3 text-center bg-muted/10 text-muted-foreground">
                    <Receipt className="size-6 text-muted-foreground/40 mb-1" />
                    <span className="text-xs font-medium">No Proof Attached</span>
                  </div>
                ) : (
                  <div
                    onClick={() => fileInputRef.current?.click()}
                    className="h-32 border-2 border-dashed border-muted-foreground/30 hover:border-primary/60 rounded-lg flex flex-col items-center justify-center p-3 text-center cursor-pointer transition-colors bg-muted/10 hover:bg-primary/5"
                  >
                    <Upload className="size-6 text-muted-foreground/70 mb-1" />
                    <span className="text-xs font-semibold text-foreground">
                      Click to upload bill proof
                    </span>
                    <span className="text-[10px] text-muted-foreground mt-0.5">PDF document</span>
                  </div>
                )}
              </div>
            ) : (
              <div className="rounded-lg border border-dashed bg-muted/20 p-3 text-[11px] text-muted-foreground">
                No bill document required (unbilled claim).
              </div>
            )}
          </div>

          {/* Bill Details Inputs (Col 5-12) */}
          <div className="md:col-span-8 space-y-3">
            {/* Row 1: Date + Amount */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="space-y-1">
                <Label className="text-xs font-medium">
                  Date <span className="text-destructive">*</span>
                </Label>
                <Input
                  type="date"
                  value={item.billDate}
                  disabled={readOnly}
                  required
                  onChange={(e) => onChange("billDate", e.target.value)}
                  className="text-xs h-9"
                />
              </div>

              <div className="space-y-1">
                <Label className="text-xs font-medium">
                  Amount (₹) <span className="text-destructive">*</span>
                </Label>
                <div className="relative">
                  <span className="absolute left-2.5 top-2.5 text-xs text-muted-foreground font-semibold">
                    ₹
                  </span>
                  <Input
                    type="number"
                    min="1"
                    step="1"
                    placeholder="e.g. 1450"
                    value={item.amount}
                    disabled={readOnly}
                    onChange={(e) => onChange("amount", e.target.value)}
                    className="pl-7 text-sm h-9"
                  />
                </div>
              </div>
            </div>

            {/* Category-Specific Fields */}
            {item.category === "TRAVEL" && (
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <div className="space-y-1">
                  <Label className="text-xs font-medium">
                    From <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    type="text"
                    placeholder="Origin"
                    value={item.travelFrom}
                    disabled={readOnly}
                    required
                    onChange={(e) => onChange("travelFrom", e.target.value)}
                    className="text-xs h-9"
                  />
                </div>

                <div className="space-y-1">
                  <Label className="text-xs font-medium">
                    To <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    type="text"
                    placeholder="Destination"
                    value={item.travelTo}
                    disabled={readOnly}
                    required
                    onChange={(e) => onChange("travelTo", e.target.value)}
                    className="text-xs h-9"
                  />
                </div>

                <div className="space-y-1">
                  <Label className="text-xs font-medium">
                    Vehicle <span className="text-destructive">*</span>
                  </Label>
                  <VehicleCombobox
                    value={item.vehicle}
                    disabled={readOnly}
                    onChange={(val) => onChange("vehicle", val)}
                  />
                </div>
              </div>
            )}

            {item.category === "FOOD" && (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div className="space-y-1">
                  <Label className="text-xs font-medium">Type of food</Label>
                  <Select
                    value={item.foodType || undefined}
                    disabled={readOnly}
                    onValueChange={(val) => onChange("foodType", val)}
                  >
                    <SelectTrigger className="w-full h-9 text-xs">
                      <SelectValue placeholder="Select type of food" />
                    </SelectTrigger>
                    <SelectContent>
                      {FOOD_TYPE_OPTIONS.map((option) => (
                        <SelectItem key={option} value={option} className="text-xs">
                          {option}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              </div>
            )}

            {item.category === "ACCOMMODATION" && (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div className="space-y-1">
                  <Label className="text-xs font-medium">Accommodation place name</Label>
                  <Input
                    type="text"
                    placeholder="e.g. Hotel / Lodge name"
                    value={item.accommodationName}
                    disabled={readOnly}
                    onChange={(e) => onChange("accommodationName", e.target.value)}
                    className="text-xs h-9"
                  />
                </div>

                <div className="space-y-1">
                  <Label className="text-xs font-medium">Address</Label>
                  <Input
                    type="text"
                    placeholder="Accommodation address"
                    value={item.accommodationAddress}
                    disabled={readOnly}
                    onChange={(e) => onChange("accommodationAddress", e.target.value)}
                    className="text-xs h-9"
                  />
                </div>
              </div>
            )}

            {item.category === "OTHER" && (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div className="space-y-1">
                  <Label className="text-xs font-medium">Product/service</Label>
                  <Input
                    type="text"
                    placeholder="e.g. Printing, courier, stationery"
                    value={item.productService}
                    disabled={readOnly}
                    onChange={(e) => onChange("productService", e.target.value)}
                    className="text-xs h-9"
                  />
                </div>
              </div>
            )}

            {/* Advance amt received + Shared with other auditor(s) */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 items-start">
              <div className="space-y-1">
                <Label className="text-xs font-medium">
                  Advance amt received (if applicable)
                </Label>
                <div className="relative">
                  <span className="absolute left-2.5 top-2.5 text-xs text-muted-foreground font-semibold">
                    ₹
                  </span>
                  <Input
                    type="number"
                    min="0"
                    step="1"
                    placeholder="0"
                    value={item.advanceAmount}
                    disabled={readOnly}
                    onChange={(e) => onChange("advanceAmount", e.target.value)}
                    className="pl-7 text-xs h-9"
                  />
                </div>
              </div>

              <div className="space-y-1.5">
                <Label className="text-xs font-medium">Shared with other auditor(s)</Label>
                <RadioGroup
                  value={item.sharedWithOthers ? "yes" : "no"}
                  disabled={readOnly}
                  onValueChange={(val) => onChange("sharedWithOthers", val === "yes")}
                  className="flex items-center gap-4 h-9"
                >
                  <div className="flex items-center gap-1.5">
                    <RadioGroupItem
                      value="yes"
                      id={`${item.localKey}-shared-yes`}
                    />
                    <Label
                      htmlFor={`${item.localKey}-shared-yes`}
                      className="text-xs font-normal cursor-pointer"
                    >
                      Yes
                    </Label>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <RadioGroupItem
                      value="no"
                      id={`${item.localKey}-shared-no`}
                    />
                    <Label
                      htmlFor={`${item.localKey}-shared-no`}
                      className="text-xs font-normal cursor-pointer"
                    >
                      No
                    </Label>
                  </div>
                </RadioGroup>
              </div>
            </div>

            {item.sharedWithOthers && (
              <div className="space-y-1">
                <Label className="text-xs font-medium">Fellow internal auditor(s)</Label>
                <SharedAuditorsMultiSelect
                  options={fellowAuditors}
                  selectedIds={item.sharedAuditorIds}
                  disabled={readOnly}
                  onChange={(ids) => onChange("sharedAuditorIds", ids)}
                />
              </div>
            )}

            {/* Remarks */}
            <div className="space-y-1">
              <Label className="text-xs font-medium">Remarks</Label>
              <Textarea
                placeholder="Any remarks."
                value={item.auditorNotes || ""}
                disabled={readOnly}
                onChange={(e) => onChange("auditorNotes", e.target.value)}
                rows={2}
                className="text-xs resize-none"
              />
            </div>
          </div>
        </div>
      </CardContent>
    </Card>
  );
};
