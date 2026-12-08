import React, { useState, useEffect } from "react";
import { useParams, useNavigate, Link } from "react-router";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { format } from "date-fns";
import { toast } from "sonner";
import {
  ArrowLeft,
  Building,
  CheckCircle2,
  Clock,
  ExternalLink,
  Eye,
  FileCheck,
  FileText,
  History,
  IndianRupee,
  Loader2,
  MapPin,
  Receipt,
  Trash2,
  User,
  AlertCircle,
  AlertTriangle,
  Check,
  CheckCheck,
  FileClock,
  MessageSquareCheck,
  Send,
} from "lucide-react";

import { Breadcrumb } from "@/components/admin";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Accordion,
  AccordionContent,
  AccordionItem,
  AccordionTrigger,
} from "@/components/ui/accordion";
import { apiUrl, httpClient } from "../dataProvider";
import { AuditDetailResponse, BillingItem, BillingRequest } from "../types";

interface ItemReviewState {
  pmStatus: "APPROVED" | "INVALID" | "AMOUNT_DISPUTED" | null;
  pmAmount: string | number;
  pmNotes: string;
}

export const PmBillingReviewPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [previewImageUrl, setPreviewImageUrl] = useState<{ url: string; title: string } | null>(
    null
  );
  const [overallRemarks, setOverallRemarks] = useState<string>("");
  const [itemReviews, setItemReviews] = useState<Record<number, ItemReviewState>>({});
  const [initialized, setInitialized] = useState<boolean>(false);

  // 1. Fetch Audit details
  const auditQuery = useQuery<AuditDetailResponse>({
    queryKey: ["pmAuditDetails", id],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/audits/${id}`);
      return json;
    },
    enabled: !!id,
  });

  // 2. Fetch Billing Request
  const billingQuery = useQuery<BillingRequest>({
    queryKey: ["pmBillingRequest", id],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/audits/billing/${id}/request`);
      return json;
    },
    enabled: !!id,
  });

  const audit = auditQuery.data;
  const billing = billingQuery.data;

  // Initialize review state from existing item statuses
  useEffect(() => {
    if (billing && !initialized) {
      if (billing.rejectionReason) {
        setOverallRemarks(billing.rejectionReason);
      }
      if (billing.items && billing.items.length > 0) {
        const initialReviews: Record<number, ItemReviewState> = {};
        billing.items.forEach((item: BillingItem) => {
          initialReviews[item.id] = {
            pmStatus: billing.status === "APPROVED" ? "APPROVED" : ((item.pmStatus as ItemReviewState["pmStatus"]) || null),
            pmAmount: item.pmAmount !== null && item.pmAmount !== undefined ? item.pmAmount : item.amount,
            pmNotes: item.pmNotes || "",
          };
        });
        setItemReviews(initialReviews);
      }
      setInitialized(true);
    }
  }, [billing, initialized]);

  // Mutation to Approve Billing
  const approveMutation = useMutation({
    mutationFn: async () => {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const response = await fetch(`${apiUrl}/audits/billing/${id}/approve`, {
        method: "POST",
        headers,
        body: JSON.stringify({ notes: overallRemarks || "Approved by Project Manager" }),
      });

      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to approve billing request");
      }
      return response.json();
    },
    onSuccess: () => {
      toast.success("Billing claim approved successfully! Audit moved to Completed Billing.");
      queryClient.invalidateQueries({ queryKey: ["pmBillingRequest", id] });
      queryClient.invalidateQueries({ queryKey: ["pmAuditDetails", id] });
      queryClient.invalidateQueries({ queryKey: ["pm", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["billing"] });
      navigate("/billing?tab=approved");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to approve billing request.");
    },
  });

  // Mutation to Dispute Billing
  const disputeMutation = useMutation({
    mutationFn: async () => {
      if (!overallRemarks.trim()) {
        throw new Error("Please provide overall dispute remarks explaining the reasons for rejection or adjustment.");
      }

      const itemsPayload = Object.entries(itemReviews).map(([itemId, review]) => ({
        id: Number(itemId),
        pmStatus: review.pmStatus,
        pmAmount: review.pmStatus === "AMOUNT_DISPUTED" ? Math.round(Number(review.pmAmount)) : null,
        pmNotes: review.pmNotes ? review.pmNotes.trim() : null,
      }));

      const payload = {
        remarks: overallRemarks.trim(),
        items: itemsPayload,
      };

      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const response = await fetch(`${apiUrl}/audits/billing/${id}/dispute`, {
        method: "POST",
        headers,
        body: JSON.stringify(payload),
      });

      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || "Failed to raise dispute");
      }
      return response.json();
    },
    onSuccess: () => {
      toast.success("Dispute raised. The auditor has been notified with your remarks to revise the bills.");
      queryClient.invalidateQueries({ queryKey: ["pmBillingRequest", id] });
      queryClient.invalidateQueries({ queryKey: ["pmAuditDetails", id] });
      queryClient.invalidateQueries({ queryKey: ["pm", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["billing"] });
      navigate("/billing?tab=disputed");
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to raise dispute.");
    },
  });

  const formatCurrency = (val: number | string | null | undefined) => {
    const num = Number(val);
    if (!num || isNaN(num)) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(num);
  };

  const currentStatus = billing?.status || "NOT_SUBMITTED";
  const disputeStatus = billing?.disputeStatus;

  const isApproved = currentStatus === "APPROVED";
  const isPending = currentStatus === "PENDING_APPROVAL";
  const isDisputed = currentStatus === "DISPUTED";
  const isNotSubmitted = currentStatus === "NOT_SUBMITTED";

  const isDisputedSent = isDisputed && (disputeStatus === "SENT_TO_AUDITOR" || !disputeStatus);
  const isDisputedResponded = isDisputed && disputeStatus === "RESPONDED_BY_AUDITOR";

  // Compute total approved / verified amount based on current reviews
  const activeItems = billing?.items?.filter((i: BillingItem) => !i.isDiscarded) || [];
  const historyItems = billing?.items?.filter((i: BillingItem) => i.isDiscarded || i.reAmounted) || [];

  const allBillsMarkedValid =
    activeItems.length > 0 &&
    activeItems.every((item: BillingItem) => itemReviews[item.id]?.pmStatus === "APPROVED");

  const validCount = activeItems.filter(
    (item: BillingItem) => itemReviews[item.id]?.pmStatus === "APPROVED"
  ).length;

  const handleMarkAllValid = () => {
    setItemReviews((prev) => {
      const updated = { ...prev };
      activeItems.forEach((item: BillingItem) => {
        updated[item.id] = {
          ...updated[item.id],
          pmStatus: "APPROVED",
          pmAmount: item.amount,
        };
      });
      return updated;
    });
    toast.success("All active bills marked as valid.");
  };

  const verifiedTotal = activeItems.reduce((sum: number, item: BillingItem) => {
    const review = itemReviews[item.id];
    if (!review) return sum + (item.amount || 0);
    if (review.pmStatus === "INVALID") return sum;
    if (review.pmStatus === "AMOUNT_DISPUTED") return sum + (Number(review.pmAmount) || 0);
    return sum + (item.amount || 0);
  }, 0);

  const hasAnyDisputeSelected = Object.values(itemReviews).some(
    (r) => r.pmStatus === "INVALID" || r.pmStatus === "AMOUNT_DISPUTED"
  );

  const handleItemStatusChange = (
    itemId: number,
    newStatus: "APPROVED" | "INVALID" | "AMOUNT_DISPUTED",
    defaultAmount: number
  ) => {
    setItemReviews((prev) => ({
      ...prev,
      [itemId]: {
        ...prev[itemId],
        pmStatus: newStatus,
        pmAmount: prev[itemId]?.pmAmount || defaultAmount,
      },
    }));
  };

  const handleItemAmountChange = (itemId: number, amount: string) => {
    setItemReviews((prev) => ({
      ...prev,
      [itemId]: {
        ...prev[itemId],
        pmAmount: amount,
      },
    }));
  };

  const handleItemNotesChange = (itemId: number, notes: string) => {
    setItemReviews((prev) => ({
      ...prev,
      [itemId]: {
        ...prev[itemId],
        pmNotes: notes,
      },
    }));
  };

  if (auditQuery.isLoading || billingQuery.isLoading) {
    return (
      <div className="flex h-96 items-center justify-center space-x-2">
        <Loader2 className="size-6 animate-spin text-primary" />
        <span className="text-muted-foreground text-sm">Loading audit billing claim details...</span>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-5xl mx-auto space-y-6 pb-24">
      {/* Breadcrumb Navigation */}
      <div>
        <Breadcrumb>
          <Breadcrumb.Item>
            <Link to="/">Home</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Link to="/billing">Billing</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Breadcrumb.PageItem>
              Audit #{id} - {audit?.store?.name || billing?.storeName || "Store"}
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
                navigate(isApproved ? "/billing?tab=approved" : isDisputed ? "/billing?tab=disputed" : "/billing")
              }
            >
              <ArrowLeft className="size-4" />
              <span>{isApproved ? "Back to Completed Billing" : "Back to Auditor Billing"}</span>
            </Button>
            <div>
              <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
                <Receipt className="size-6 text-primary" />
                Review Auditor Billing Claim
              </h1>
              <p className="text-xs text-muted-foreground">
                Inspect receipts, verify amounts, resolve disputes, and approve claims for Audit #{id}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            {isApproved && (
              <Badge className="bg-emerald-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <CheckCircle2 className="size-3.5" />
                Approved & Settled
              </Badge>
            )}
            {isPending && (
              <Badge className="bg-blue-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <Clock className="size-3.5" />
                Pending PM Approval
              </Badge>
            )}
            {isDisputedSent && (
              <Badge className="bg-amber-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <Clock className="size-3.5" />
                Sent to auditor for review
              </Badge>
            )}
            {isDisputedResponded && (
              <Badge className="bg-blue-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <MessageSquareCheck className="size-3.5" />
                Responded by auditor
              </Badge>
            )}
            {isNotSubmitted && (
              <Badge
                variant="outline"
                className="bg-amber-50 text-amber-800 border-amber-300 font-medium px-3 py-1 text-xs gap-1.5"
              >
                <FileClock className="size-3.5 text-amber-600" />
                Not Received Yet
              </Badge>
            )}
          </div>
        </div>
      </div>

      {/* Disputed - Sent to Auditor Callout Banner */}
      {isDisputedSent && (
        <div className="bg-amber-50 dark:bg-amber-950/40 border-2 border-amber-300 dark:border-amber-900 rounded-xl p-4 text-amber-950 dark:text-amber-100 flex items-start gap-3.5 shadow-sm">
          <Clock className="size-6 text-amber-600 shrink-0 mt-0.5" />
          <div className="text-xs space-y-2 flex-1">
            <div>
              <p className="font-bold text-sm text-amber-900 dark:text-amber-100">
                Dispute Sent to Auditor for Review
              </p>
              <p className="text-amber-700 dark:text-amber-300 mt-0.5">
                This claim has been sent back to the auditor with dispute instructions. Action buttons are disabled until the auditor reviews and responds with revised bills.
              </p>
            </div>

            {billing?.rejectionReason && (
              <div className="bg-white/80 dark:bg-black/40 p-2.5 rounded-lg border border-amber-200 dark:border-amber-900 text-amber-800 dark:text-amber-200">
                <span className="font-semibold block text-[11px] uppercase tracking-wider text-amber-600">
                  Dispute Remarks Sent to Auditor:
                </span>
                <p className="italic text-xs mt-0.5 font-medium">"{billing.rejectionReason}"</p>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Disputed - Responded by Auditor Callout Banner */}
      {isDisputedResponded && (
        <div className="bg-blue-50 dark:bg-blue-950/40 border-2 border-blue-300 dark:border-blue-900 rounded-xl p-4 text-blue-950 dark:text-blue-100 flex items-start gap-3.5 shadow-sm">
          <MessageSquareCheck className="size-6 text-blue-600 shrink-0 mt-0.5" />
          <div className="text-xs space-y-2 flex-1">
            <div>
              <p className="font-bold text-sm text-blue-900 dark:text-blue-100">
                Auditor Has Responded to Dispute
              </p>
              <p className="text-blue-700 dark:text-blue-300 mt-0.5">
                The auditor has submitted updated bills and responses. To approve this billing claim, all latest bills must be marked valid. You can also resend the dispute if further revision is required.
              </p>
            </div>

            {billing?.rejectionReason && (
              <div className="bg-white/80 dark:bg-black/40 p-2.5 rounded-lg border border-blue-200 dark:border-blue-900 text-blue-800 dark:text-blue-200">
                <span className="font-semibold block text-[11px] uppercase tracking-wider text-blue-600">
                  Previous Dispute Remarks:
                </span>
                <p className="italic text-xs mt-0.5 font-medium">"{billing.rejectionReason}"</p>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Not Submitted Yet Callout Banner */}
      {isNotSubmitted && (
        <div className="bg-amber-50 dark:bg-amber-950/40 border border-amber-200 dark:border-amber-900 rounded-lg p-4 text-amber-900 dark:text-amber-200 flex items-start gap-3">
          <FileClock className="size-5 text-amber-600 mt-0.5 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">Reimbursement Bills Not Received</p>
            <p className="text-xs text-amber-700 dark:text-amber-300 mt-0.5">
              The audit has been marked complete on site, but the assigned auditor has not yet submitted their billing receipts. Action buttons will be enabled once bills are submitted.
            </p>
          </div>
        </div>
      )}

      {/* Approved Status Callout Banner */}
      {isApproved && (
        <div className="bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded-lg p-4 text-emerald-900 dark:text-emerald-200 flex items-start gap-3">
          <CheckCircle2 className="size-5 text-emerald-600 mt-0.5 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">Reimbursement Approved & Finalized</p>
            <p className="text-xs text-emerald-700 dark:text-emerald-300 mt-0.5">
              Verified and approved for <span className="font-bold">{formatCurrency(billing?.totalAmount)}</span> by the Project Manager on{" "}
              {billing?.approvedAt ? format(new Date(billing.approvedAt), "dd MMM yyyy, hh:mm a") : "earlier"}.
            </p>
          </div>
        </div>
      )}

      {/* Audit & Auditor Context Overview */}
      <Card className="border bg-card/60">
        <CardHeader className="pb-3">
          <CardTitle className="text-sm font-semibold flex items-center justify-between">
            <span className="flex items-center gap-2">
              <Building className="size-4 text-primary" />
              Audit Execution Details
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
              <p className="font-semibold text-sm text-foreground">
                {audit?.hotel?.oyoName || audit?.hotel?.name || audit?.store?.name || billing?.storeName || "—"}
              </p>
              <p className="text-muted-foreground">Party Code: {audit?.hotel?.code || audit?.store?.code || billing?.storeCode || "—"}</p>
              <p className="text-primary font-medium">
                {audit?.hotel ? "Oyo" : (audit?.store?.brand?.client?.name || billing?.clientName)} (
                {audit?.hotel ? "Oyo" : (audit?.store?.brand?.name || billing?.brandName)})
              </p>
            </div>

            <div className="space-y-1">
              <span className="text-muted-foreground block">Location</span>
              <p className="font-medium flex items-center gap-1 text-foreground">
                <MapPin className="size-3 text-muted-foreground" />
                {audit?.hotel?.address?.city?.name || audit?.store?.city?.name || billing?.cityName},{" "}
                {audit?.hotel?.address?.city?.state || audit?.store?.city?.state || ""}
              </p>
              <p className="text-muted-foreground">Zone: {audit?.hotel?.address?.city?.zone || audit?.store?.city?.zone || "—"}</p>
            </div>

            <div className="space-y-1">
              <span className="text-muted-foreground block">Execution & Verification</span>
              <p className="font-medium text-foreground">
                Completed Date:{" "}
                {(audit?.completed?.approvedAt || audit?.completed?.submittedAt)?.split("T")[0] ||
                  audit?.scheduledDate ||
                  "—"}
              </p>
            </div>

            <div className="space-y-1 bg-muted/40 p-2.5 rounded-md border">
              <span className="text-muted-foreground block flex items-center gap-1 font-medium">
                <User className="size-3 text-primary" />
                Conducting Auditor
              </span>
              <p className="font-semibold text-foreground">
                {billing?.auditorName ||
                  audit?.assignedEmps?.[0]?.employee?.name ||
                  (audit?.assignedAgents || audit?.assignedVars)?.[0]?.variable?.name ||
                  audit?.vendor?.name ||
                  "Assigned Auditor"}
              </p>
              <p className="text-muted-foreground">
                Submitted:{" "}
                {billing?.submittedAt
                  ? format(new Date(billing.submittedAt), "dd MMM yyyy, hh:mm a")
                  : "Not submitted"}
              </p>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Claim Summary & Breakdown Callout */}
      <div className="bg-primary/5 border-2 border-primary/20 rounded-xl p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-lg bg-primary/10 text-primary">
            <IndianRupee className="size-6" />
          </div>
          <div>
            <span className="text-xs font-medium text-muted-foreground block uppercase tracking-wider">
              {isApproved ? "Approved Reimbursement Amount" : "Auditor Claimed Total Amount"}
            </span>
            <div className="text-2xl sm:text-3xl font-extrabold text-foreground tracking-tight">
              {formatCurrency(isApproved ? billing?.totalAmount : verifiedTotal)}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3 flex-wrap text-xs">
          <div className="bg-background px-3 py-1.5 rounded-md border">
            <span className="text-muted-foreground block text-[10px] uppercase">Travel</span>
            <span className="font-bold text-foreground">{formatCurrency(billing?.travelAmount || 0)}</span>
          </div>
          <div className="bg-background px-3 py-1.5 rounded-md border">
            <span className="text-muted-foreground block text-[10px] uppercase">Stay / Hotel</span>
            <span className="font-bold text-foreground">{formatCurrency(billing?.accommodationAmount || 0)}</span>
          </div>
          <div className="bg-background px-3 py-1.5 rounded-md border">
            <span className="text-muted-foreground block text-[10px] uppercase">Other / Conveyance</span>
            <span className="font-bold text-foreground">{formatCurrency(billing?.otherAmount || 0)}</span>
          </div>
          <span className="text-xs text-muted-foreground font-medium bg-background px-3 py-1.5 rounded-md border">
            {activeItems.length} active bill{activeItems.length !== 1 ? "s" : ""}
          </span>
        </div>
      </div>

      {/* Auditor General Notes */}
      {billing?.notes && (
        <Card className="border">
          <CardHeader className="pb-2">
            <CardTitle className="text-sm font-semibold flex items-center gap-2">
              <FileText className="size-4 text-primary" />
              Auditor Remarks & Notes
            </CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-xs italic text-foreground bg-muted/30 p-2.5 rounded border">
              "{billing.notes}"
            </p>
          </CardContent>
        </Card>
      )}

      {/* Individual Bills & Proofs Verification Section */}
      <div className="space-y-4">
        <div className="border-b pb-2 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold tracking-tight flex items-center gap-2">
              <Receipt className="size-5 text-primary" />
              Submitted Bills & Receipts ({activeItems.length})
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              {isDisputedSent
                ? "Dispute sent to auditor for revision. Controls disabled until auditor responds."
                : isDisputedResponded
                  ? "Auditor responded with revised bills. Mark all latest bills as valid to enable approval."
                  : "Every bill must be reviewed and marked as valid before the claim can be approved."}
            </p>
          </div>

          {!isApproved && !isDisputedSent && !isNotSubmitted && activeItems.length > 0 && (
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={handleMarkAllValid}
                className="h-8 text-xs gap-1.5 text-emerald-700 border-emerald-300 hover:bg-emerald-50 dark:hover:bg-emerald-950 font-medium"
              >
                <CheckCheck className="size-3.5 text-emerald-600" />
                <span>Mark All Bills as Valid</span>
              </Button>
            </div>
          )}
        </div>

        {activeItems.length === 0 ? (
          <div className="p-10 border-2 border-dashed rounded-xl text-center space-y-2 bg-muted/20">
            <Receipt className="size-10 mx-auto text-muted-foreground/40" />
            <p className="font-semibold text-sm">
              {isApproved
                ? "No reimbursement expenses claimed for this audit"
                : "No billing receipts submitted for this audit"}
            </p>
            <p className="text-xs text-muted-foreground">
              {isApproved
                ? "The assigned auditor opted not to claim any travel or accommodation expenses. Billing was finalized with ₹0."
                : isNotSubmitted
                  ? "The assigned auditor has not submitted reimbursement bills yet."
                  : "All submitted bills were previously discarded or moved to history."}
            </p>
          </div>
        ) : (
          <div className="space-y-4">
            {activeItems.map((item: BillingItem, idx: number) => {
              const review = itemReviews[item.id] || {
                pmStatus: isApproved ? "APPROVED" : (item.pmStatus || null),
                pmAmount: item.pmAmount !== null && item.pmAmount !== undefined ? item.pmAmount : item.amount,
                pmNotes: item.pmNotes || "",
              };
              const isPdf =
                item.fileUrl?.toLowerCase().endsWith(".pdf") ||
                item.fileName?.toLowerCase().endsWith(".pdf");

              return (
                <Card
                  key={item.id ?? idx}
                  className={`border shadow-xs transition-colors ${
                    review.pmStatus === "INVALID"
                      ? "border-rose-300 dark:border-rose-900 bg-rose-50/15"
                      : review.pmStatus === "AMOUNT_DISPUTED"
                        ? "border-amber-300 dark:border-amber-900 bg-amber-50/15"
                        : "border-border hover:border-primary/40"
                  }`}
                >
                  {/* Bill Card Header */}
                  <div
                    className={`px-4 py-2.5 border-b flex flex-wrap items-center justify-between gap-2 ${
                      review.pmStatus === "INVALID"
                        ? "bg-rose-100/50 dark:bg-rose-950/40"
                        : review.pmStatus === "AMOUNT_DISPUTED"
                          ? "bg-amber-100/50 dark:bg-amber-950/40"
                          : "bg-muted/30"
                    }`}
                  >
                    <div className="flex items-center gap-2 flex-wrap">
                      <div className="p-1 rounded bg-primary/10 text-primary">
                        <Receipt className="size-4" />
                      </div>
                      <span className="font-semibold text-xs tracking-tight">Bill #{idx + 1}</span>
                      <Badge variant="outline" className="text-[10px] uppercase font-mono">
                        {item.category || "EXPENSE"}
                      </Badge>
                      <Badge variant="secondary" className="text-xs font-mono font-bold">
                        Claimed: {formatCurrency(item.amount)}
                      </Badge>

                      {!review.pmStatus && !isApproved && (
                        <Badge
                          variant="outline"
                          className="text-[10px] bg-slate-100 dark:bg-slate-900 text-slate-700 dark:text-slate-300 border-slate-300 gap-1 font-medium"
                        >
                          <Clock className="size-3 text-slate-500" />
                          Unreviewed
                        </Badge>
                      )}

                      {review.pmStatus === "INVALID" && (
                        <Badge variant="destructive" className="text-[10px] bg-rose-600 text-white gap-1">
                          <AlertCircle className="size-3" />
                          Flagged Invalid
                        </Badge>
                      )}

                      {review.pmStatus === "AMOUNT_DISPUTED" && (
                        <Badge
                          variant="outline"
                          className="text-[10px] bg-amber-100 text-amber-900 border-amber-300 gap-1 font-semibold"
                        >
                          <AlertTriangle className="size-3 text-amber-600" />
                          Amount Discrepancy (Verified: {formatCurrency(review.pmAmount)})
                        </Badge>
                      )}

                      {review.pmStatus === "APPROVED" && (
                        <Badge
                          variant="outline"
                          className="text-[10px] bg-emerald-50 text-emerald-700 border-emerald-300 gap-1 font-medium"
                        >
                          <CheckCircle2 className="size-3 text-emerald-600" />
                          Marked Valid ({formatCurrency(item.amount)})
                        </Badge>
                      )}
                    </div>
                  </div>

                  <CardContent className="p-4 space-y-4">
                    <div className="grid grid-cols-1 md:grid-cols-12 gap-4 items-start">
                      {/* Receipt Proof Thumbnail / Lightbox Opener (Col 1-4) */}
                      <div className="md:col-span-4 space-y-1.5">
                        <Label className="text-xs font-medium">Receipt / Bill Proof</Label>
                        {item.fileUrl ? (
                          <div className="relative group border rounded-lg overflow-hidden bg-muted/20 h-36 flex flex-col">
                            <div
                              className="flex-1 w-full flex items-center justify-center cursor-pointer overflow-hidden p-1"
                              onClick={() =>
                                setPreviewImageUrl({
                                  url: item.fileUrl!,
                                  title: `Bill #${idx + 1} - ${item.fileName || "Receipt"}`,
                                })
                              }
                            >
                              {isPdf ? (
                                <div className="flex flex-col items-center justify-center text-muted-foreground p-2">
                                  <FileCheck className="size-8 text-primary mb-1" />
                                  <span className="text-[11px] font-medium line-clamp-1 max-w-[180px]">
                                    {item.fileName || "PDF Receipt Document"}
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
                              <span className="truncate max-w-[150px] font-mono text-muted-foreground">
                                {item.fileName || "receipt"}
                              </span>
                              <div className="flex items-center gap-1 shrink-0">
                                <Button
                                  type="button"
                                  variant="ghost"
                                  size="sm"
                                  className="h-6 w-6 p-0"
                                  title="View Proof in Lightbox"
                                  onClick={() =>
                                    setPreviewImageUrl({
                                      url: item.fileUrl!,
                                      title: `Bill #${idx + 1} - ${item.fileName || "Receipt"}`,
                                    })
                                  }
                                >
                                  <Eye className="size-3.5" />
                                </Button>
                                <a
                                  href={item.fileUrl}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="p-1 text-muted-foreground hover:text-primary"
                                  title="Open Original in New Tab"
                                >
                                  <ExternalLink className="size-3" />
                                </a>
                              </div>
                            </div>
                          </div>
                        ) : (
                          <div className="h-36 border-2 border-dashed rounded-lg flex flex-col items-center justify-center p-3 text-center bg-muted/10 text-muted-foreground">
                            <Receipt className="size-6 text-muted-foreground/40 mb-1" />
                            <span className="text-xs font-medium">No Proof Attached</span>
                          </div>
                        )}
                      </div>

                      {/* Details & PM Verification Controls (Col 5-12) */}
                      <div className="md:col-span-8 space-y-3">
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                          <div>
                            <span className="text-muted-foreground block text-[11px]">Description</span>
                            <span className="font-semibold text-foreground text-xs">
                              {item.description || "—"}
                            </span>
                          </div>
                          <div>
                            <span className="text-muted-foreground block text-[11px]">Claimed Amount</span>
                            <span className="font-bold text-sm text-foreground">
                              {formatCurrency(item.amount)}
                            </span>
                          </div>
                        </div>

                        {item.auditorNotes && (
                          <div className="bg-muted/30 p-2 rounded text-xs border">
                            <span className="text-muted-foreground block text-[10px] uppercase font-semibold">
                              Auditor Note
                            </span>
                            <p className="text-foreground mt-0.5 italic">"{item.auditorNotes}"</p>
                          </div>
                        )}

                        {/* PM Verification Controls */}
                        {!isApproved && !isDisputedSent && !isNotSubmitted ? (
                          <div className="pt-2 border-t space-y-3">
                            <div>
                              <Label className="text-xs font-semibold text-foreground block mb-1.5">
                                PM Verification Decision:
                              </Label>
                              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                                <Button
                                  type="button"
                                  size="sm"
                                  variant={review.pmStatus === "APPROVED" ? "default" : "outline"}
                                  className={`h-8 text-xs gap-1.5 justify-start ${
                                    review.pmStatus === "APPROVED"
                                      ? "bg-emerald-600 hover:bg-emerald-700 text-white"
                                      : "hover:bg-emerald-50 text-emerald-800"
                                  }`}
                                  onClick={() => handleItemStatusChange(item.id, "APPROVED", item.amount)}
                                >
                                  <Check className="size-3.5" />
                                  <span>Mark Valid</span>
                                </Button>

                                <Button
                                  type="button"
                                  size="sm"
                                  variant={review.pmStatus === "AMOUNT_DISPUTED" ? "default" : "outline"}
                                  className={`h-8 text-xs gap-1.5 justify-start ${
                                    review.pmStatus === "AMOUNT_DISPUTED"
                                      ? "bg-amber-600 hover:bg-amber-700 text-white"
                                      : "hover:bg-amber-50 text-amber-800"
                                  }`}
                                  onClick={() => handleItemStatusChange(item.id, "AMOUNT_DISPUTED", item.amount)}
                                >
                                  <AlertTriangle className="size-3.5" />
                                  <span>Adjust Amount</span>
                                </Button>

                                <Button
                                  type="button"
                                  size="sm"
                                  variant={review.pmStatus === "INVALID" ? "destructive" : "outline"}
                                  className={`h-8 text-xs gap-1.5 justify-start ${
                                    review.pmStatus === "INVALID"
                                      ? "bg-rose-600 hover:bg-rose-700 text-white"
                                      : "hover:bg-rose-50 text-rose-800"
                                  }`}
                                  onClick={() => handleItemStatusChange(item.id, "INVALID", item.amount)}
                                >
                                  <Trash2 className="size-3.5" />
                                  <span>Flag Invalid</span>
                                </Button>
                              </div>
                            </div>

                            {review.pmStatus === "AMOUNT_DISPUTED" && (
                              <div className="bg-amber-50/80 dark:bg-amber-950/40 p-2.5 rounded-lg border border-amber-300 space-y-1.5">
                                <Label className="text-xs font-semibold text-amber-900 dark:text-amber-100 flex items-center justify-between">
                                  <span>PM Verified / Allowed Amount (₹)</span>
                                  <span className="text-[10px] text-muted-foreground">
                                    Original Claimed: {formatCurrency(item.amount)}
                                  </span>
                                </Label>
                                <div className="relative">
                                  <span className="absolute left-2.5 top-2 text-xs text-muted-foreground font-semibold">
                                    ₹
                                  </span>
                                  <Input
                                    type="number"
                                    min="0"
                                    step="1"
                                    value={review.pmAmount}
                                    onChange={(e) => handleItemAmountChange(item.id, e.target.value)}
                                    placeholder="Enter verified amount"
                                    className="pl-7 text-xs font-semibold h-8 bg-white dark:bg-black"
                                  />
                                </div>
                              </div>
                            )}

                            <div>
                              <Label className="text-[11px] font-medium text-muted-foreground block mb-1">
                                PM Note on this Bill (Optional, or explain discrepancy):
                              </Label>
                              <Input
                                type="text"
                                value={review.pmNotes}
                                onChange={(e) => handleItemNotesChange(item.id, e.target.value)}
                                placeholder="e.g. Receipt unreadable, or capped at hotel policy rate"
                                className="text-xs h-8"
                              />
                            </div>
                          </div>
                        ) : (
                          <div className="pt-2 border-t space-y-1.5">
                            {isDisputedSent && (
                              <div className="text-xs text-muted-foreground italic flex items-center gap-1.5">
                                <Clock className="size-3.5 text-amber-600 shrink-0" />
                                <span>Dispute sent to auditor for revision. Controls disabled until auditor responds.</span>
                              </div>
                            )}
                            {review.pmNotes && (
                              <div className="bg-muted/40 p-2 rounded text-xs border">
                                <span className="text-muted-foreground block text-[10px] uppercase font-semibold">
                                  PM Verification Remarks
                                </span>
                                <p className="text-foreground mt-0.5 italic">"{review.pmNotes}"</p>
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                    </div>
                  </CardContent>
                </Card>
              );
            })}
          </div>
        )}
      </div>

      {/* Collapsed Dispute & Adjustment History Section */}
      {historyItems.length > 0 && (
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
                      Dispute & Revision History ({historyItems.length} item{historyItems.length !== 1 ? "s" : ""})
                    </span>
                    <span className="text-[11px] text-muted-foreground block font-normal">
                      Bills previously discarded or re-amounted during past dispute rounds
                    </span>
                  </div>
                </div>
              </AccordionTrigger>
              <AccordionContent className="px-4 pb-4 pt-1 space-y-3">
                {historyItems.map((hItem: BillingItem, hIdx: number) => (
                  <div key={hItem.id ?? hIdx} className="border rounded-lg p-3 bg-muted/20 space-y-2 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2 border-b pb-2">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span className="font-semibold text-foreground">History Item #{hIdx + 1}</span>
                        {hItem.isDiscarded ? (
                          <Badge variant="destructive" className="text-[10px] bg-rose-600 text-white gap-1">
                            <Trash2 className="size-3" />
                            Discarded by Auditor
                          </Badge>
                        ) : (
                          <Badge variant="outline" className="text-[10px] bg-amber-100 text-amber-900 border-amber-300 gap-1 font-semibold">
                            <Check className="size-3" />
                            Re-amounted: {formatCurrency(hItem.originalAmount)} ➔ {formatCurrency(hItem.amount)}
                          </Badge>
                        )}
                        <span className="text-muted-foreground font-mono">{formatCurrency(hItem.amount)}</span>
                      </div>
                      {hItem.fileUrl && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          className="h-6 px-2 text-xs text-primary gap-1"
                          onClick={() => setPreviewImageUrl({ url: hItem.fileUrl!, title: `History Bill Proof - ${hItem.fileName || "Proof"}` })}
                        >
                          <Eye className="size-3" />
                          View Proof
                        </Button>
                      )}
                    </div>
                    {hItem.pmNotes && (
                      <p className="text-[11px] text-rose-800 dark:text-rose-300 italic">
                        PM Remark: "{hItem.pmNotes}"
                      </p>
                    )}
                  </div>
                ))}
              </AccordionContent>
            </AccordionItem>
          </Accordion>
        </Card>
      )}

      {/* Overall Remarks / Dispute Reason (When Not Approved) */}
      {!isApproved && !isDisputedSent && !isNotSubmitted && (
        <Card className="border">
          <CardHeader className="pb-3">
            <CardTitle className="text-sm font-semibold flex items-center gap-2">
              <FileText className="size-4 text-primary" />
              Overall Project Manager Remarks / Instructions for Auditor
            </CardTitle>
            <CardDescription className="text-xs">
              Provide general instructions, policy notes, or reasons if disputing this claim.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <Textarea
              value={overallRemarks}
              onChange={(e) => setOverallRemarks(e.target.value)}
              placeholder="e.g. Travel tickets verified and approved. Food expenses are non-reimbursable per policy."
              rows={3}
              className="text-xs"
            />
          </CardContent>
        </Card>
      )}

      {/* Bottom Sticky Action Bar */}
      <div className="fixed bottom-0 right-0 left-0 md:left-[var(--sidebar-width,16rem)] peer-data-[state=collapsed]:md:left-[calc(var(--sidebar-width-icon,3rem)+1rem)] z-20 bg-background/95 backdrop-blur-md border-t p-3 sm:p-4 shadow-lg transition-[left] duration-200 ease-linear">
        <div className="max-w-5xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
          <div className="text-xs text-muted-foreground flex items-center gap-2 flex-wrap">
            <span>Verified Total:</span>
            <span className="text-lg font-bold text-foreground">
              {formatCurrency(isApproved ? billing?.totalAmount : verifiedTotal)}
            </span>
            <span>({activeItems.length} bill{activeItems.length !== 1 ? "s" : ""})</span>
            {isApproved && (
              <Badge className="bg-emerald-600 text-white font-medium px-2.5 py-0.5 text-xs gap-1">
                <CheckCircle2 className="size-3" />
                Approved & Settled
              </Badge>
            )}
            {hasAnyDisputeSelected && !isApproved && (
              <Badge variant="outline" className="bg-amber-50 text-amber-800 border-amber-300 text-[10px] font-semibold gap-1">
                <AlertTriangle className="size-3 text-amber-600" />
                Discrepancies Flagged
              </Badge>
            )}
          </div>

          <div className="flex items-center gap-2 w-full sm:w-auto">
            <Button
              type="button"
              variant="outline"
              onClick={() =>
                navigate(isApproved ? "/billing?tab=approved" : isDisputed ? "/billing?tab=disputed" : "/billing")
              }
              className="flex-1 sm:flex-initial gap-1.5"
            >
              <ArrowLeft className="size-4" />
              <span>{isApproved ? "Back to Completed Billing" : "Back to Auditor Billing"}</span>
            </Button>

            {isDisputedSent ? (
              <Badge
                variant="outline"
                className="bg-amber-100 dark:bg-amber-950/60 text-amber-900 dark:text-amber-200 border-amber-300 py-1.5 px-3 text-xs gap-1.5 font-medium"
              >
                <Clock className="size-3.5 text-amber-700 dark:text-amber-400" />
                <span>Dispute Sent — Waiting for Auditor Response</span>
              </Badge>
            ) : !isApproved && !isNotSubmitted ? (
              <>
                <div className="flex items-center gap-2 mr-2">
                  {!allBillsMarkedValid ? (
                    <span className="text-[11px] text-amber-700 dark:text-amber-400 font-medium">
                      {validCount} of {activeItems.length} bills valid (mark all valid to approve)
                    </span>
                  ) : (
                    <span className="text-[11px] text-emerald-700 dark:text-emerald-400 font-semibold flex items-center gap-1">
                      <CheckCircle2 className="size-3.5 text-emerald-600" />
                      All {activeItems.length} bills verified & valid
                    </span>
                  )}
                </div>

                <Button
                  type="button"
                  disabled={disputeMutation.isPending || approveMutation.isPending}
                  onClick={() => disputeMutation.mutate()}
                  variant="outline"
                  className="flex-1 sm:flex-initial gap-1.5 text-rose-700 border-rose-300 hover:bg-rose-50 dark:hover:bg-rose-950 font-semibold"
                >
                  {disputeMutation.isPending ? (
                    <>
                      <Loader2 className="size-4 animate-spin" />
                      <span>{isDisputedResponded ? "Resending Dispute..." : "Raising Dispute..."}</span>
                    </>
                  ) : isDisputedResponded ? (
                    <>
                      <Send className="size-4 text-rose-600" />
                      <span>Resend Dispute to Auditor</span>
                    </>
                  ) : (
                    <>
                      <AlertCircle className="size-4 text-rose-600" />
                      <span>Flag Dispute</span>
                    </>
                  )}
                </Button>

                <Button
                  type="button"
                  disabled={!allBillsMarkedValid || approveMutation.isPending || disputeMutation.isPending}
                  onClick={() => approveMutation.mutate()}
                  className={`flex-1 sm:flex-initial gap-1.5 font-semibold shadow-xs ${
                    allBillsMarkedValid
                      ? "bg-emerald-600 hover:bg-emerald-700 text-white cursor-pointer"
                      : "bg-muted text-muted-foreground border border-border cursor-not-allowed opacity-60"
                  }`}
                  title={
                    !allBillsMarkedValid
                      ? "All active bills must be selected as valid by PM before approving"
                      : "Approve all verified claims"
                  }
                >
                  {approveMutation.isPending ? (
                    <>
                      <Loader2 className="size-4 animate-spin" />
                      <span>Approving Claim...</span>
                    </>
                  ) : (
                    <>
                      <CheckCircle2 className="size-4" />
                      <span>Approve Billing Claim</span>
                    </>
                  )}
                </Button>
              </>
            ) : null}
          </div>
        </div>
      </div>

      {/* Bill Proof Lightbox Modal */}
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
    </div>
  );
};
