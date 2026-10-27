import React, { useState, useEffect, useRef } from "react";
import { useParams, useNavigate, Link } from "react-router";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { format } from "date-fns";
import {
  ArrowLeft,
  Building,
  Calendar,
  Check,
  CheckCircle2,
  Clock,
  ExternalLink,
  Eye,
  FileCheck,
  FileText,
  History,
  IndianRupee,
  Info,
  Loader2,
  Mail,
  MapPin,
  Plus,
  Receipt,
  RotateCcw,
  Trash2,
  Upload,
  UserCheck,
  AlertCircle,
  AlertTriangle,
} from "lucide-react";
import { toast } from "sonner";

import { apiUrl, httpClient } from "../../dataProvider";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Breadcrumb } from "@/components/admin";
import {
  compressImageIfNeeded,
  isCompressibleImage,
  isPdfFile,
  MAX_FILE_UPLOAD_SIZE_BYTES,
} from "@/lib/imageCompression";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Accordion,
  AccordionContent,
  AccordionItem,
  AccordionTrigger,
} from "@/components/ui/accordion";

export interface BillItem {
  id?: number;
  category?: string;
  expenseType?: string;
  amount: number | string;
  originalAmount?: number | string;
  pmStatus?: "INVALID" | "AMOUNT_DISPUTED" | "VALID" | string | null;
  pmAmount?: number | null;
  pmNotes?: string | null;
  auditorNotes?: string;
  isDiscarded?: boolean;
  reAmounted?: boolean;
  description: string;
  fileUrl?: string;
  fileName?: string;
  billDate?: string | null;
  billNumber?: string;
  isUploading?: boolean;
}

const createEmptyItem = (): BillItem => ({
  amount: "",
  description: "",
  fileUrl: "",
  fileName: "",
  auditorNotes: "",
  isDiscarded: false,
  reAmounted: false,
  isUploading: false,
});

export const BillingRequestPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [notes, setNotes] = useState<string>("");
  const [activeItems, setActiveItems] = useState<BillItem[]>([]);
  const [historyItems, setHistoryItems] = useState<BillItem[]>([]);
  const [formInitialized, setFormInitialized] = useState<boolean>(false);
  const [previewImageUrl, setPreviewImageUrl] = useState<{ url: string; title: string } | null>(null);
  const [noClaimDialogOpen, setNoClaimDialogOpen] = useState<boolean>(false);
  const [noClaimNotes, setNoClaimNotes] = useState<string>("");

  // 1. Fetch audit details
  const auditQuery = useQuery({
    queryKey: ["auditorAudit", id],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/audits/${id}`);
      return json;
    },
    enabled: !!id,
  });

  // 2. Fetch existing billing request
  const billingQuery = useQuery({
    queryKey: ["auditorBillingRequest", id],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/billing/${id}/request`);
      return json;
    },
    enabled: !!id,
  });

  const audit = auditQuery.data;
  const existingBilling = billingQuery.data;

  // Initialize form state when existing data is loaded
  useEffect(() => {
    if (existingBilling && !formInitialized) {
      if (existingBilling.notes) {
        setNotes(existingBilling.notes);
      }
      if (existingBilling.items && existingBilling.items.length > 0) {
        const rawItems: BillItem[] = existingBilling.items.map((item: any) => ({
          id: item.id,
          category: item.category ?? "EXPENSE",
          expenseType: item.expenseType ?? "EXPENSE",
          amount: item.amount ?? "",
          originalAmount: item.originalAmount ?? item.amount ?? "",
          pmStatus: item.pmStatus ?? null,
          pmAmount: item.pmAmount ?? null,
          pmNotes: item.pmNotes ?? null,
          auditorNotes: item.auditorNotes ?? "",
          isDiscarded: Boolean(item.isDiscarded),
          reAmounted: Boolean(item.reAmounted),
          description: item.description ?? "",
          fileUrl: item.fileUrl ?? "",
          fileName: item.fileName ?? "",
          billDate: item.billDate ?? null,
          billNumber: item.billNumber ?? "",
          isUploading: false,
        }));

        const active = rawItems.filter((i) => !i.isDiscarded);
        setActiveItems(active);

        const history = rawItems.filter((i) => i.isDiscarded || i.reAmounted);
        setHistoryItems(history);
      } else {
        setActiveItems([]);
        setHistoryItems([]);
      }
      setFormInitialized(true);
    }
  }, [existingBilling, formInitialized]);

  // Upload file directly to MinIO
  const handleUploadFile = async (index: number, file: File) => {
    if (isPdfFile(file) && file.size > MAX_FILE_UPLOAD_SIZE_BYTES) {
      const sizeMb = (file.size / (1024 * 1024)).toFixed(1);
      toast.warning(
        `PDF file "${file.name}" exceeds the 5 MB limit (${sizeMb} MB). Please upload a PDF under 5 MB.`
      );
      return;
    }

    if (file.size > MAX_FILE_UPLOAD_SIZE_BYTES && !isCompressibleImage(file)) {
      const sizeMb = (file.size / (1024 * 1024)).toFixed(1);
      toast.warning(
        `File "${file.name}" exceeds the 5 MB limit (${sizeMb} MB). Please upload a file under 5 MB.`
      );
      return;
    }

    setActiveItems((prev) => {
      const copy = [...prev];
      copy[index] = { ...copy[index], isUploading: true };
      return copy;
    });

    try {
      const fileToUpload = await compressImageIfNeeded(file);

      const formData = new FormData();
      formData.append("file", fileToUpload);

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
      setActiveItems((prev) => {
        const copy = [...prev];
        copy[index] = {
          ...copy[index],
          fileUrl: resData.url,
          fileName: resData.fileName || fileToUpload.name,
          isUploading: false,
        };
        return copy;
      });

      toast.success(`Bill proof "${fileToUpload.name}" uploaded successfully to MinIO.`);
    } catch (err: any) {
      setActiveItems((prev) => {
        const copy = [...prev];
        copy[index] = { ...copy[index], isUploading: false };
        return copy;
      });
      toast.error(err.message || "Failed to upload file to MinIO.");
    }
  };

  const handleAddBill = () => {
    setActiveItems((prev) => [...prev, createEmptyItem()]);
  };

  const handleRemoveBill = (index: number) => {
    setActiveItems((prev) => prev.filter((_, i) => i !== index));
  };

  const handleItemChange = (index: number, field: keyof BillItem, value: any) => {
    setActiveItems((prev) => {
      const copy = [...prev];
      const item = { ...copy[index], [field]: value };
      if (field === "amount" && item.originalAmount && Number(value) !== Number(item.originalAmount)) {
        item.reAmounted = true;
      }
      copy[index] = item;
      return copy;
    });
  };

  // 1. Accept Invalidation: Bill is discarded and moved to history
  const handleAcceptInvalidation = (index: number) => {
    const itemToDiscard = activeItems[index];
    const discarded: BillItem = {
      ...itemToDiscard,
      isDiscarded: true,
      pmStatus: "INVALID",
      auditorNotes: itemToDiscard.auditorNotes || "Invalidation accepted by auditor.",
    };

    setActiveItems((prev) => prev.filter((_, i) => i !== index));
    setHistoryItems((prev) => [discarded, ...prev.filter((h) => h.id !== itemToDiscard.id)]);
    toast.success("Bill invalidation accepted. The bill has been moved to dispute history.");
  };

  // 2. Accept Re-amounting: Bill amount is adjusted to PM verified amount
  const handleAcceptReAmounting = (index: number) => {
    const item = activeItems[index];
    if (item.pmAmount === undefined || item.pmAmount === null) return;
    const original = item.originalAmount || item.amount;
    const updated: BillItem = {
      ...item,
      amount: item.pmAmount,
      originalAmount: original,
      reAmounted: true,
      pmStatus: null, // PM verified amount accepted, dispute resolved for this item
      auditorNotes: item.auditorNotes || `Accepted PM verified amount of ₹${item.pmAmount}.`,
    };

    setActiveItems((prev) => {
      const copy = [...prev];
      copy[index] = updated;
      return copy;
    });

    setHistoryItems((prev) => {
      const filtered = prev.filter((h) => h.id !== item.id);
      return [updated, ...filtered];
    });

    toast.success(`Accepted PM verified amount of ₹${item.pmAmount}. Claim amount updated.`);
  };

  // 3. Restore a discarded bill back to active bills
  const handleRestoreBill = (historyIndex: number) => {
    const itemToRestore = historyItems[historyIndex];
    if (!itemToRestore.isDiscarded) return;

    const restored: BillItem = {
      ...itemToRestore,
      isDiscarded: false,
    };

    setHistoryItems((prev) => prev.filter((_, i) => i !== historyIndex));
    setActiveItems((prev) => [...prev, restored]);
    toast.info("Bill restored to active reimbursement claim.");
  };

  // Mutation to submit the billing request
  const submitMutation = useMutation({
    mutationFn: async () => {
      if (activeItems.length === 0) {
        throw new Error("Please add at least one active bill to submit claim.");
      }

      for (let i = 0; i < activeItems.length; i++) {
        const item = activeItems[i];
        if (item.isUploading) {
          throw new Error(`Bill #${i + 1} is still uploading. Please wait.`);
        }
        if (!item.amount || Number(item.amount) <= 0) {
          throw new Error(`Please enter a valid amount for Bill #${i + 1}.`);
        }
        if (!item.fileUrl) {
          throw new Error(`Please upload a proof photo or receipt for Bill #${i + 1}.`);
        }
      }

      // Combine active items and discarded history items for persistent tracking
      const allItemsToSubmit = [
        ...activeItems.map((item) => ({
          id: item.id,
          category: item.category || "EXPENSE",
          expenseType: item.expenseType || "EXPENSE",
          amount: Math.round(Number(item.amount)),
          originalAmount: Math.round(Number(item.originalAmount || item.amount)),
          pmStatus: item.pmStatus,
          pmAmount: item.pmAmount,
          pmNotes: item.pmNotes,
          auditorNotes: item.auditorNotes ? item.auditorNotes.trim() : null,
          isDiscarded: false,
          reAmounted: Boolean(item.reAmounted),
          description: item.description ? item.description.trim() : null,
          fileUrl: item.fileUrl,
          fileName: item.fileName || "receipt",
          billDate: item.billDate,
          billNumber: item.billNumber,
        })),
        ...historyItems
          .filter((h) => h.isDiscarded)
          .map((item) => ({
            id: item.id,
            category: item.category || "EXPENSE",
            expenseType: item.expenseType || "EXPENSE",
            amount: Math.round(Number(item.amount || item.originalAmount || 0)),
            originalAmount: Math.round(Number(item.originalAmount || item.amount || 0)),
            pmStatus: "INVALID",
            pmAmount: 0,
            pmNotes: item.pmNotes,
            auditorNotes: item.auditorNotes ? item.auditorNotes.trim() : null,
            isDiscarded: true,
            reAmounted: Boolean(item.reAmounted),
            description: item.description ? item.description.trim() : null,
            fileUrl: item.fileUrl,
            fileName: item.fileName || "receipt",
            billDate: item.billDate,
            billNumber: item.billNumber,
          })),
      ];

      const payload = {
        notes,
        items: allItemsToSubmit,
      };

      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const response = await fetch(`${apiUrl}/auditor/billing/${id}/request`, {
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
        isDisputed
          ? "Dispute resolved and revised bills submitted to Project Manager! Audit moved back to non-disputed tabs (Pending PM)."
          : "Billing request submitted successfully to Project Manager for approval!"
      );
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequest", id] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudit", id] });
      queryClient.invalidateQueries({ queryKey: ["auditor", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudits"] });
      // Redirect to non-disputed tabs
      navigate("/auditor/billing?tab=overview");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to submit billing request.");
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

      const response = await fetch(`${apiUrl}/auditor/billing/${id}/no-claim`, {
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
      queryClient.invalidateQueries({ queryKey: ["auditorAudits"] });
      queryClient.invalidateQueries({ queryKey: ["audits/billing"] });
      queryClient.invalidateQueries({ queryKey: ["audits/completed-billing"] });
      queryClient.invalidateQueries({ queryKey: ["pm", "billing"] });
      navigate("/auditor/completed");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to submit no-claim billing request.");
    },
  });

  const totalAmount = activeItems.reduce((sum, item) => sum + (Number(item.amount) || 0), 0);

  const formatCurrency = (val: number | null | undefined) => {
    if (val === null || val === undefined) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(val);
  };

  const currentStatus = existingBilling?.status || "NOT_SUBMITTED";
  const isApproved = currentStatus === "APPROVED";
  const isPending = currentStatus === "PENDING_APPROVAL";
  const isDisputed = currentStatus === "DISPUTED";
  const isRejected = currentStatus === "REJECTED";
  const isDisputedResponded =
    isDisputed && existingBilling?.disputeStatus === "RESPONDED_BY_AUDITOR";
  const isLocked = isApproved || isPending || isDisputedResponded;
  const isNoClaim =
    isApproved &&
    (existingBilling?.totalAmount === 0 || !existingBilling?.totalAmount) &&
    (!existingBilling?.items || existingBilling.items.length === 0);

  if (auditQuery.isLoading || billingQuery.isLoading) {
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
                  ? "/auditor/completed"
                  : isDisputed
                    ? "/auditor/billing?tab=disputed"
                    : "/auditor/billing"
              }
            >
              {isApproved ? "Completed Audits" : "Billing"}
            </Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Breadcrumb.PageItem>
              Audit #{id} - {audit?.store?.name || "Store"}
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
                    ? "/auditor/completed"
                    : isDisputed
                      ? "/auditor/billing?tab=disputed"
                      : "/auditor/billing"
                )
              }
            >
              <ArrowLeft className="size-4" />
              <span>{isApproved ? "Back to Completed Audits" : "Back to Billing"}</span>
            </Button>
            <div>
              <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
                <Receipt className="size-6 text-primary" />
                Billing Request
              </h1>
              <p className="text-xs text-muted-foreground">
                Upload and manage bills for travel and accommodation expenses for Audit #{id}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 flex-wrap">
            {!isLocked && activeItems.length === 0 && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setNoClaimDialogOpen(true)}
                disabled={noClaimMutation.isPending}
                className="gap-1.5 border-emerald-400/80 text-emerald-700 hover:bg-emerald-50 dark:hover:bg-emerald-950/60 font-medium cursor-pointer"
              >
                <CheckCircle2 className="size-3.5 text-emerald-600" />
                <span>Don't claim reimbursements</span>
              </Button>
            )}
            {isDisputed && !isDisputedResponded && (
              <Badge className="bg-rose-600 text-white font-medium px-3 py-1 text-xs gap-1.5 shadow-xs">
                <AlertCircle className="size-3.5" />
                Disputed by PM
              </Badge>
            )}
            {isDisputedResponded && (
              <Badge className="bg-amber-600 text-white font-medium px-3 py-1 text-xs gap-1.5 shadow-xs">
                <Clock className="size-3.5" />
                Dispute Responded (Pending PM)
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
                  : "Billing Claims Disputed by Project Manager"}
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
                  : "The project manager has raised discrepancies on specific bills below. You can accept PM invalidations or verified amounts, edit amounts, leave notes on problematic bills, add new bills, and re-submit."}
              </p>
            </div>

            {existingBilling?.rejectionReason && (
              <div className="bg-white/80 dark:bg-black/40 p-2.5 rounded-lg border border-rose-200 dark:border-rose-900 text-rose-800 dark:text-rose-200">
                <span className="font-semibold block text-[11px] uppercase tracking-wider text-rose-600">
                  Project Manager Remarks:
                </span>
                <p className="italic text-xs mt-0.5 font-medium">"{existingBilling.rejectionReason}"</p>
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
              "{existingBilling.rejectionReason}"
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
              for a total of <span className="font-bold">{formatCurrency(existingBilling?.totalAmount)}</span>.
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
                "You opted not to claim any travel or accommodation expenses for this audit. The billing was completed with ₹0 and is finalized in Completed Audits."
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

      {/* Audit & PM Context Overview */}
      <Card className="border bg-card/60">
        <CardHeader className="pb-3">
          <CardTitle className="text-sm font-semibold flex items-center justify-between">
            <span className="flex items-center gap-2">
              <Building className="size-4 text-primary" />
              Audit Details
            </span>
            <Badge variant="outline" className="text-xs font-mono">
              Audit #{id}
            </Badge>
          </CardTitle>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 text-xs">
            <div className="space-y-1">
              <span className="text-muted-foreground block">Store & Client</span>
              <p className="font-semibold text-sm text-foreground">{audit?.store?.name || "—"}</p>
              <p className="text-muted-foreground">Party Code: {audit?.store?.code || "—"}</p>
              <p className="text-primary font-medium">
                {audit?.store?.brand?.client?.name} ({audit?.store?.brand?.name})
              </p>
            </div>

            <div className="space-y-1">
              <span className="text-muted-foreground block">Store Location</span>
              <p className="font-medium flex items-center gap-1 text-foreground">
                <MapPin className="size-3 text-muted-foreground" />
                {audit?.store?.city?.name}, {audit?.store?.city?.state}
              </p>
              <p className="text-muted-foreground line-clamp-2" title={audit?.store?.address}>
                {audit?.store?.address || "—"}
              </p>
            </div>

            <div className="space-y-1">
              <span className="text-muted-foreground block">Completed Date & Stock</span>
              <p className="flex items-center gap-1 font-medium">
                <Calendar className="size-3 text-muted-foreground" />
                {audit?.completed?.date || audit?.scheduledDate || "—"}
              </p>
            </div>

            <div className="space-y-1 bg-muted/40 p-2.5 rounded-md border">
              <span className="text-muted-foreground block flex items-center gap-1 font-medium">
                <UserCheck className="size-3 text-primary" />
                Approving Project Manager
              </span>
              <p className="font-semibold text-foreground">
                {audit?.projectManager?.name ||
                  existingBilling?.projectManagerName ||
                  "Adjectus Operations"}
              </p>
              {audit?.projectManager?.email && (
                <p className="text-muted-foreground flex items-center gap-1">
                  <Mail className="size-3" />
                  {audit.projectManager.email}
                </p>
              )}
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Grand Total Summary Callout */}
      <div className="bg-primary/5 border-2 border-primary/20 rounded-xl p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-lg bg-primary/10 text-primary">
            <IndianRupee className="size-6" />
          </div>
          <div>
            <span className="text-xs font-medium text-muted-foreground block uppercase tracking-wider">
              Active Claim Reimbursement Amount
            </span>
            <div className="text-2xl sm:text-3xl font-extrabold text-foreground tracking-tight">
              {formatCurrency(totalAmount)}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3 flex-wrap">
          <span className="text-xs text-muted-foreground font-medium bg-background px-3 py-1.5 rounded-md border">
            {activeItems.length} active bill{activeItems.length !== 1 ? "s" : ""}
          </span>
          {historyItems.length > 0 && (
            <span className="text-xs text-muted-foreground font-medium bg-background px-3 py-1.5 rounded-md border">
              {historyItems.filter((h) => h.isDiscarded).length} discarded in history
            </span>
          )}
          {!isLocked && (
            <Button
              type="button"
              onClick={handleAddBill}
              variant="outline"
              size="sm"
              className="gap-1.5 border-dashed"
            >
              <Plus className="size-4" />
              <span>{activeItems.length === 0 ? "Add Bill" : "Add More Bills"}</span>
            </Button>
          )}
        </div>
      </div>

      {/* Bill List Form (Active Bills) */}
      <div className="space-y-4">
        <div className="flex items-center justify-between border-b pb-2">
          <div>
            <h2 className="text-lg font-bold tracking-tight flex items-center gap-2">
              <Receipt className="size-5 text-primary" />
              Active Bills & Proofs
            </h2>
            <p className="text-xs text-muted-foreground">
              Review and adjust amounts, reply to PM remarks, attach bill proofs, or add additional bills.
            </p>
          </div>
        </div>

        {activeItems.length === 0 ? (
          <div className="p-10 border-2 border-dashed rounded-xl text-center space-y-3 bg-muted/20">
            <Receipt className="size-10 mx-auto text-muted-foreground/50" />
            <div className="space-y-1">
              <p className="font-semibold text-base">
                {isNoClaim
                  ? "No reimbursement expenses claimed for this audit"
                  : isApproved
                    ? "No bills recorded for this audit"
                    : isPending
                      ? "No active bills recorded"
                      : "No bills selected"}
              </p>
              <p className="text-xs text-muted-foreground max-w-md mx-auto">
                {isNoClaim
                  ? "The billing for this audit was finalized with ₹0 reimbursement claim."
                  : isApproved
                    ? "This audit was approved and closed without any active reimbursement claim bills."
                    : isPending
                      ? "This billing request was submitted without active reimbursement bills."
                      : "No bills have been added for this audit. You can add bills to claim expenses, or choose not to claim reimbursements."}
              </p>
            </div>
            {!isLocked && (
              <div className="flex items-center justify-center gap-3 pt-2 flex-wrap">
                <Button
                  type="button"
                  onClick={handleAddBill}
                  className="gap-1.5 cursor-pointer"
                >
                  <Plus className="size-4" />
                  Add Bill
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => setNoClaimDialogOpen(true)}
                  disabled={noClaimMutation.isPending}
                  className="gap-1.5 border-emerald-400/80 text-emerald-700 hover:bg-emerald-50 dark:hover:bg-emerald-950/60 font-medium cursor-pointer"
                >
                  <CheckCircle2 className="size-4 text-emerald-600" />
                  <span>Don't claim reimbursements</span>
                </Button>
              </div>
            )}
          </div>
        ) : (
          <div className="space-y-4">
            {activeItems.map((item, idx) => (
              <BillItemCard
                key={item.id ?? idx}
                index={idx}
                item={item}
                canDelete={!isLocked}
                readOnly={isLocked}
                onChange={(field, value) => handleItemChange(idx, field, value)}
                onUploadFile={(file) => handleUploadFile(idx, file)}
                onRemove={() => handleRemoveBill(idx)}
                onAcceptInvalidation={() => handleAcceptInvalidation(idx)}
                onAcceptReAmounting={() => handleAcceptReAmounting(idx)}
                onPreview={(url, title) => setPreviewImageUrl({ url, title })}
              />
            ))}

            {!isLocked && (
              <div className="flex justify-center pt-2">
                <Button
                  type="button"
                  variant="outline"
                  onClick={handleAddBill}
                  className="gap-2 border-dashed w-full sm:w-auto px-8"
                >
                  <Plus className="size-4" />
                  <span>Add Another Bill Receipt</span>
                </Button>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Collapsed Dispute & Adjustment History Section */}
      <Card className="border shadow-xs">
        <Accordion type="single" collapsible className="w-full">
          <AccordionItem value="dispute-history" className="border-none">
            <AccordionTrigger className="px-4 py-3 hover:no-underline">
              <div className="flex items-center gap-2.5 text-left">
                <div className="p-1.5 rounded-md bg-muted text-foreground">
                  <History className="size-4" />
                </div>
                <div>
                  <span className="font-bold text-sm tracking-tight block">
                    Dispute & Revision History
                    {historyItems.length > 0 && (
                      <span className="ml-2 font-normal text-xs text-muted-foreground">
                        ({historyItems.length} item{historyItems.length !== 1 ? "s" : ""})
                      </span>
                    )}
                  </span>
                  <span className="text-[11px] text-muted-foreground block font-normal">
                    Bills discarded or re-amounted after previous disputes with the Project Manager
                  </span>
                </div>
              </div>
            </AccordionTrigger>
            <AccordionContent className="px-4 pb-4 pt-1 space-y-3">
              {historyItems.length === 0 ? (
                <div className="text-center py-6 text-xs text-muted-foreground border rounded-lg bg-muted/10">
                  <History className="size-8 mx-auto text-muted-foreground/40 mb-1" />
                  <p>No discarded or re-amounted bills in history yet.</p>
                </div>
              ) : (
                <div className="space-y-3">
                  {historyItems.map((hItem, hIdx) => (
                    <HistoryItemCard
                      key={hItem.id ?? hIdx}
                      item={hItem}
                      index={hIdx}
                      readOnly={isLocked}
                      onRestore={() => handleRestoreBill(hIdx)}
                      onPreview={(url, title) => setPreviewImageUrl({ url, title })}
                    />
                  ))}
                </div>
              )}
            </AccordionContent>
          </AccordionItem>
        </Accordion>
      </Card>

      {/* General Notes for Project Manager */}
      <Card className="border">
        <CardHeader className="pb-3">
          <CardTitle className="text-sm font-semibold flex items-center gap-2">
            <FileText className="size-4 text-primary" />
            Notes for Project Manager
          </CardTitle>
          <CardDescription className="text-xs">
            Any comments, explanations, or special remarks regarding travel, stay, or dispute resolution for this audit
          </CardDescription>
        </CardHeader>
        <CardContent>
          <Textarea
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            disabled={isLocked}
            placeholder={
              isLocked
                ? "No additional remarks submitted."
                : "Add any additional remarks or overall dispute clarification for the project manager..."
            }
            rows={3}
            className="text-xs"
          />
        </CardContent>
      </Card>

      {/* Halved compact clearance */}
      <div className="h-10 sm:h-8" aria-hidden="true" />

      {/* Bottom Sticky Action Bar */}
      <div className="fixed bottom-0 right-0 left-0 md:left-[var(--sidebar-width,16rem)] peer-data-[state=collapsed]:md:left-[calc(var(--sidebar-width-icon,3rem)+1rem)] z-20 bg-background/95 backdrop-blur-md border-t p-3 sm:p-4 shadow-lg transition-[left] duration-200 ease-linear">
        <div className="max-w-5xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
          <div className="text-xs text-muted-foreground flex items-center gap-2 flex-wrap">
            <span>Total Claim:</span>
            <span className="text-lg font-bold text-foreground">
              {formatCurrency(totalAmount)}
            </span>
            <span>({activeItems.length} active bill{activeItems.length !== 1 ? "s" : ""})</span>
            {isDisputed && !isDisputedResponded && (
              <Badge variant="outline" className="bg-rose-50 text-rose-700 border-rose-300 text-[10px]">
                Resolving Dispute
              </Badge>
            )}
            {isDisputedResponded && (
              <Badge variant="outline" className="bg-amber-50 text-amber-800 border-amber-300 text-[10px]">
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

          <div className="flex items-center gap-2 w-full sm:w-auto">
            <Button
              type="button"
              variant="outline"
              onClick={() =>
                navigate(
                  isApproved
                    ? "/auditor/completed"
                    : isDisputed
                      ? "/auditor/billing?tab=disputed"
                      : "/auditor/billing"
                )
              }
              className="flex-1 sm:flex-initial gap-1.5"
            >
              <ArrowLeft className="size-4" />
              <span>{isLocked ? (isApproved ? "Back to Completed Audits" : "Back to Billing") : "Cancel"}</span>
            </Button>

            {!isLocked && (
              <>
                {activeItems.length === 0 ? (
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => setNoClaimDialogOpen(true)}
                    disabled={noClaimMutation.isPending}
                    className="flex-1 sm:flex-initial gap-1.5 border-emerald-400/80 text-emerald-700 hover:bg-emerald-50 dark:hover:bg-emerald-950/60 font-medium cursor-pointer"
                  >
                    <CheckCircle2 className="size-4 text-emerald-600" />
                    <span>Don't claim reimbursements</span>
                  </Button>
                ) : (
                  <Button
                    type="button"
                    disabled={submitMutation.isPending || activeItems.some((i) => i.isUploading)}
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
                        <span>Submit Billing for Approval</span>
                      </>
                    )}
                  </Button>
                )}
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
            <DialogTitle className="flex items-center gap-2">
              <CheckCircle2 className="size-5 text-emerald-600" />
              Confirm: Don't Claim Reimbursements
            </DialogTitle>
          </DialogHeader>
          <div className="space-y-3 py-2 text-sm text-muted-foreground">
            <p>
              Are you sure you want to proceed without claiming any reimbursements for{" "}
              <span className="font-semibold text-foreground">Audit #{id}</span>?
            </p>
            <div className="bg-muted/50 p-3 rounded-lg border text-xs space-y-1.5">
              <div className="flex items-center gap-2 font-medium text-foreground">
                <Check className="size-3.5 text-emerald-600" />
                <span>Total reimbursement claim amount will be ₹0</span>
              </div>
              <div className="flex items-center gap-2 font-medium text-foreground">
                <Check className="size-3.5 text-emerald-600" />
                <span>Audit will immediately move to your Completed Audits</span>
              </div>
              <div className="flex items-center gap-2 font-medium text-foreground">
                <Check className="size-3.5 text-emerald-600" />
                <span>Audit will immediately appear in the Project Manager's Completed Billing</span>
              </div>
            </div>
            <div className="space-y-1.5 pt-1">
              <Label htmlFor="no-claim-notes" className="text-xs">
                Notes / Remarks (Optional)
              </Label>
              <Textarea
                id="no-claim-notes"
                placeholder="e.g., Local audit, no travel or stay expenses incurred"
                value={noClaimNotes}
                onChange={(e) => setNoClaimNotes(e.target.value)}
                rows={2}
              />
            </div>
          </div>
          <DialogFooter className="gap-2 sm:gap-0">
            <Button
              type="button"
              variant="outline"
              onClick={() => setNoClaimDialogOpen(false)}
              disabled={noClaimMutation.isPending}
            >
              Back
            </Button>
            <Button
              type="button"
              className="bg-emerald-600 hover:bg-emerald-700 text-white font-semibold gap-1.5 cursor-pointer"
              disabled={noClaimMutation.isPending}
              onClick={() => {
                noClaimMutation.mutate(noClaimNotes);
                setNoClaimDialogOpen(false);
              }}
            >
              {noClaimMutation.isPending ? (
                <>
                  <Loader2 className="size-4 animate-spin" />
                  <span>Processing...</span>
                </>
              ) : (
                <>
                  <Check className="size-4" />
                  <span>Confirm (No Reimbursements)</span>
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
  item: BillItem;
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
  item,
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

  const formatCurrency = (val: number | string | null | undefined) => {
    const num = Number(val);
    if (!num || isNaN(num)) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(num);
  };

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
          <div
            className={`p-1 rounded ${
              isInvalidDisputed
                ? "bg-rose-200/60 text-rose-700"
                : isAmountDisputed
                  ? "bg-amber-200/60 text-amber-800"
                  : "bg-primary/10 text-primary"
            }`}
          >
            <Receipt className="size-4" />
          </div>
          <span className="font-semibold text-xs tracking-tight">
            Bill #{index + 1}
          </span>

          {item.amount && Number(item.amount) > 0 && (
            <Badge variant="secondary" className="text-xs font-mono font-bold text-foreground">
              {formatCurrency(item.amount)}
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

          {item.reAmounted && !isAmountDisputed && (
            <Badge
              variant="outline"
              className="text-[10px] bg-amber-50 text-amber-800 border-amber-300 gap-1"
            >
              <Check className="size-3" />
              Re-amounted (Original: {formatCurrency(item.originalAmount)})
            </Badge>
          )}

          {item.fileUrl && !isProblematic && (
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
            className="h-7 w-7 p-0 text-muted-foreground hover:text-destructive"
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
                  "{item.pmNotes || "Bill does not meet expense guidelines or proof is invalid."}"
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-rose-200/60 dark:border-rose-900/60">
              <span className="text-[11px] text-rose-700 dark:text-rose-400">
                You can accept the invalidation to discard this bill, or clarify with notes / updated proof below.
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
                  "{item.pmNotes || "Amount written on bill differs from claimed reimbursement."}"
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-amber-200/60 dark:border-amber-900/60">
              <span className="text-[11px] text-amber-800 dark:text-amber-400">
                Click below to accept the PM's verified amount, or adjust the amount manually.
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
          {/* Bill Proof Upload Box (Col 1-4) */}
          <div className="md:col-span-4 space-y-1.5">
            <Label className="text-xs font-medium flex items-center justify-between">
              <span>
                Bill Photo / Proof <span className="text-destructive">*</span>
              </span>
              {!readOnly && item.fileUrl && (
                <button
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  className="text-[11px] text-primary hover:underline"
                >
                  Change Proof
                </button>
              )}
            </Label>

            <input
              type="file"
              ref={fileInputRef}
              accept="image/*,application/pdf"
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
                <span className="text-xs font-medium">Uploading to MinIO...</span>
                <span className="text-[10px] text-muted-foreground mt-0.5">Please wait</span>
              </div>
            ) : item.fileUrl ? (
              <div className="relative group border rounded-lg overflow-hidden bg-muted/20 h-32 flex flex-col">
                <div
                  className="flex-1 w-full flex items-center justify-center cursor-pointer overflow-hidden p-1"
                  onClick={() =>
                    onPreview(item.fileUrl!, `Bill #${index + 1} - ${item.fileName || "Receipt"}`)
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
                          `Bill #${index + 1} - ${item.fileName || "Receipt"}`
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
                <span className="text-xs font-semibold text-foreground">Click to upload bill proof</span>
                <span className="text-[10px] text-muted-foreground mt-0.5">JPG, PNG, WEBP or PDF</span>
              </div>
            )}
          </div>

          {/* Bill Details Inputs (Col 5-12) */}
          <div className="md:col-span-8 space-y-3">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {/* Amount on Bill */}
              <div className="space-y-1">
                <Label className="text-xs font-medium flex items-center justify-between">
                  <span>
                    Amount on Bill (₹) <span className="text-destructive">*</span>
                  </span>
                  {item.reAmounted && (
                    <span className="text-[10px] text-amber-700 font-medium">
                      Revised from {formatCurrency(item.originalAmount)}
                    </span>
                  )}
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
                    className="pl-7 text-sm font-semibold h-9"
                  />
                </div>
              </div>

              {/* Description / Remarks Line */}
              <div className="space-y-1">
                <Label className="text-xs font-medium">Description / Item Type</Label>
                <Input
                  type="text"
                  placeholder="e.g. Train ticket, Hotel stay, Rapido ride, etc."
                  value={item.description}
                  disabled={readOnly}
                  onChange={(e) => onChange("description", e.target.value)}
                  className="text-xs h-9"
                />
              </div>
            </div>

            {/* Auditor Notes with Problematic Bill */}
            <div className="space-y-1">
              <Label className="text-xs font-medium flex items-center justify-between">
                <span>Auditor Notes / Clarification</span>
                {isProblematic && (
                  <span className="text-[10px] text-rose-600 font-medium">
                    Explain discrepancy or clarify with PM
                  </span>
                )}
              </Label>
              <Textarea
                placeholder="Leave explanation, note on problematic bill, or clarification for project manager..."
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

interface HistoryItemCardProps {
  item: BillItem;
  index: number;
  readOnly?: boolean;
  onRestore: () => void;
  onPreview: (url: string, title: string) => void;
}

const HistoryItemCard: React.FC<HistoryItemCardProps> = ({
  item,
  index,
  readOnly = false,
  onRestore,
  onPreview,
}) => {
  const formatCurrency = (val: number | string | null | undefined) => {
    const num = Number(val);
    if (!num || isNaN(num)) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(num);
  };

  return (
    <div className="border rounded-lg p-3 bg-muted/20 space-y-2 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b pb-2">
        <div className="flex items-center gap-2 flex-wrap">
          <span className="font-semibold text-foreground">History Item #{index + 1}</span>

          {item.isDiscarded ? (
            <Badge
              variant="destructive"
              className="text-[10px] bg-rose-600 text-white gap-1"
            >
              <Trash2 className="size-3" />
              Discarded (Invalidation Accepted)
            </Badge>
          ) : (
            <Badge
              variant="outline"
              className="text-[10px] bg-amber-100 text-amber-900 border-amber-300 gap-1 font-semibold"
            >
              <Check className="size-3" />
              Re-amounted: {formatCurrency(item.originalAmount)} ➔ {formatCurrency(item.amount)}
            </Badge>
          )}

          <span className="text-muted-foreground font-mono">
            {formatCurrency(item.amount || item.originalAmount)}
          </span>
        </div>

        <div className="flex items-center gap-2">
          {item.fileUrl && (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="h-6 px-2 text-xs text-primary gap-1"
              onClick={() => onPreview(item.fileUrl!, `History Bill Proof - ${item.fileName || "Proof"}`)}
            >
              <Eye className="size-3" />
              View Proof
            </Button>
          )}

          {item.isDiscarded && !readOnly && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="h-6 px-2 text-xs gap-1 border-muted-foreground/30 hover:border-primary"
              onClick={onRestore}
              title="Restore to active claims"
            >
              <RotateCcw className="size-3" />
              Restore
            </Button>
          )}
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-[11px]">
        {item.pmNotes && (
          <div className="bg-rose-50/70 dark:bg-rose-950/30 p-2 rounded border border-rose-200/50 dark:border-rose-900/50">
            <span className="font-semibold text-rose-700 dark:text-rose-400 block">
              PM Dispute Remark:
            </span>
            <p className="italic text-rose-900 dark:text-rose-200 mt-0.5">"{item.pmNotes}"</p>
          </div>
        )}

        {item.auditorNotes && (
          <div className="bg-background p-2 rounded border">
            <span className="font-semibold text-muted-foreground block">Auditor Note:</span>
            <p className="text-foreground mt-0.5">"{item.auditorNotes}"</p>
          </div>
        )}
      </div>
    </div>
  );
};
