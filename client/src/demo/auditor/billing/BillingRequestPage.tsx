import React, { useState, useEffect, useRef } from "react";
import { useParams, useNavigate, Link } from "react-router";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { format } from "date-fns";
import {
  ArrowLeft,
  Building,
  Calendar,
  CheckCircle2,
  Clock,
  ExternalLink,
  Eye,
  FileText,
  IndianRupee,
  Info,
  Loader2,
  Mail,
  MapPin,
  Plus,
  Receipt,
  Trash2,
  Upload,
  UserCheck,
  AlertCircle,
  FileCheck,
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
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";

interface BillItem {
  id?: number;
  amount: number | string;
  description: string;
  fileUrl?: string;
  fileName?: string;
  isUploading?: boolean;
}

export const BillingRequestPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [notes, setNotes] = useState<string>("");
  const [items, setItems] = useState<BillItem[]>([]);
  const [formInitialized, setFormInitialized] = useState<boolean>(false);
  const [previewImageUrl, setPreviewImageUrl] = useState<{ url: string; title: string } | null>(null);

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
        setItems(
          existingBilling.items.map((item: any) => ({
            id: item.id,
            amount: item.amount ?? "",
            description: item.description ?? "",
            fileUrl: item.fileUrl ?? "",
            fileName: item.fileName ?? "",
            isUploading: false,
          }))
        );
      } else {
        // Start with one clean empty bill row
        setItems([
          {
            amount: "",
            description: "",
            fileUrl: "",
            fileName: "",
            isUploading: false,
          },
        ]);
      }
      setFormInitialized(true);
    }
  }, [existingBilling, formInitialized]);

  // Upload file directly to MinIO
  const handleUploadFile = async (index: number, file: File) => {
    // Set item uploading state
    setItems((prev) => {
      const copy = [...prev];
      copy[index] = { ...copy[index], isUploading: true };
      return copy;
    });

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
      setItems((prev) => {
        const copy = [...prev];
        copy[index] = {
          ...copy[index],
          fileUrl: resData.url,
          fileName: resData.fileName || file.name,
          isUploading: false,
        };
        return copy;
      });

      toast.success(`Bill proof "${file.name}" uploaded successfully to MinIO.`);
    } catch (err: any) {
      setItems((prev) => {
        const copy = [...prev];
        copy[index] = { ...copy[index], isUploading: false };
        return copy;
      });
      toast.error(err.message || "Failed to upload file to MinIO.");
    }
  };

  const handleAddBill = () => {
    setItems((prev) => [
      ...prev,
      {
        amount: "",
        description: "",
        fileUrl: "",
        fileName: "",
        isUploading: false,
      },
    ]);
  };

  const handleRemoveBill = (index: number) => {
    setItems((prev) => prev.filter((_, i) => i !== index));
  };

  const handleItemChange = (index: number, field: keyof BillItem, value: any) => {
    setItems((prev) => {
      const copy = [...prev];
      copy[index] = { ...copy[index], [field]: value };
      return copy;
    });
  };

  // Mutation to submit the billing request
  const submitMutation = useMutation({
    mutationFn: async () => {
      // Validate
      if (items.length === 0) {
        throw new Error("Please add at least one bill to submit.");
      }

      for (let i = 0; i < items.length; i++) {
        const item = items[i];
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

      const payload = {
        notes,
        items: items.map((item) => ({
          category: "EXPENSE",
          expenseType: "EXPENSE",
          amount: Math.round(Number(item.amount)),
          description: item.description ? item.description.trim() : null,
          fileUrl: item.fileUrl,
          fileName: item.fileName || "receipt",
        })),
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
      toast.success("Billing request submitted successfully to Project Manager for approval!");
      queryClient.invalidateQueries({ queryKey: ["auditorBillingRequest", id] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudit", id] });
      queryClient.invalidateQueries({ queryKey: ["auditor", "billing"] });
      queryClient.invalidateQueries({ queryKey: ["auditorAudits"] });
    },
    onError: (err: any) => {
      toast.error(err.message || "Failed to submit billing request.");
    },
  });

  const totalAmount = items.reduce((sum, item) => sum + (Number(item.amount) || 0), 0);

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
  const isRejected = currentStatus === "REJECTED";

  if (auditQuery.isLoading || billingQuery.isLoading) {
    return (
      <div className="flex h-96 items-center justify-center space-x-2">
        <Loader2 className="size-6 animate-spin text-primary" />
        <span className="text-muted-foreground text-sm">Loading billing request details...</span>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-5xl mx-auto space-y-6 pb-0">
      {/* Breadcrumb Navigation */}
      <div>
        <Breadcrumb>
          <Breadcrumb.Item>
            <Link to="/">Dashboard</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            <Link to="/auditor/billing">Billing</Link>
          </Breadcrumb.Item>
          <Breadcrumb.Item>
            Audit #{id} - {audit?.store?.name || "Store"}
          </Breadcrumb.Item>
        </Breadcrumb>

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mt-3">
          <div className="flex items-center gap-3">
            <Button
              variant="outline"
              size="sm"
              className="gap-1.5"
              onClick={() => navigate("/auditor/billing")}
            >
              <ArrowLeft className="size-4" />
              <span>Back to Billing</span>
            </Button>
            <div>
              <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
                <Receipt className="size-6 text-primary" />
                Billing Request
              </h1>
              <p className="text-xs text-muted-foreground">
                Upload bills for travel and accommodation expenses for Audit #{id}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            {isApproved && (
              <Badge className="bg-emerald-600 text-white font-medium px-3 py-1 text-xs gap-1.5">
                <CheckCircle2 className="size-3.5" />
                Approved & Reimbursed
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

      {/* Rejection / Status Notice Banner */}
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
              You can make corrections and re-submit if needed.
            </p>
          </div>
        </div>
      )}

      {isApproved && (
        <div className="bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded-lg p-4 text-emerald-900 dark:text-emerald-200 flex items-start gap-3">
          <CheckCircle2 className="size-5 text-emerald-600 mt-0.5 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">Claim Approved for Reimbursement</p>
            <p className="text-xs text-emerald-700 dark:text-emerald-300 mt-0.5">
              Verified and approved for <span className="font-bold">{formatCurrency(existingBilling?.totalAmount)}</span> by the Project Manager.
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
              <p className="text-muted-foreground">Code: {audit?.store?.code || "—"}</p>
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
              <p className="text-muted-foreground">
                Verified: <span className="font-semibold text-foreground">{(audit?.completed?.stockQty ?? 0).toLocaleString("en-IN")} units</span>
              </p>
            </div>

            <div className="space-y-1 bg-muted/40 p-2.5 rounded-md border">
              <span className="text-muted-foreground block flex items-center gap-1 font-medium">
                <UserCheck className="size-3 text-primary" />
                Approving Project Manager
              </span>
              <p className="font-semibold text-foreground">
                {audit?.projectManager?.name || existingBilling?.projectManagerName || "Adjectus Operations"}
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
              Total Reimbursement Amount
            </span>
            <div className="text-2xl sm:text-3xl font-extrabold text-foreground tracking-tight">
              {formatCurrency(totalAmount)}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <span className="text-xs text-muted-foreground font-medium bg-background px-3 py-1.5 rounded-md border">
            {items.length} bill{items.length !== 1 ? "s" : ""} attached
          </span>
          <Button
            type="button"
            onClick={handleAddBill}
            variant="outline"
            size="sm"
            className="gap-1.5 border-dashed"
          >
            <Plus className="size-4" />
            <span>Add Bill</span>
          </Button>
        </div>
      </div>

      {/* Bill List Form */}
      <div className="space-y-4">
        <div className="flex items-center justify-between border-b pb-2">
          <div>
            <h2 className="text-lg font-bold tracking-tight flex items-center gap-2">
              <Receipt className="size-5 text-primary" />
              Upload Bills & Receipts
            </h2>
            <p className="text-xs text-muted-foreground">
              Upload proof photos of your travel and accommodation bills and enter the amount written on each bill.
            </p>
          </div>
        </div>

        {items.length === 0 ? (
          <div className="p-10 border-2 border-dashed rounded-xl text-center space-y-3 bg-muted/20">
            <Receipt className="size-10 mx-auto text-muted-foreground/50" />
            <div className="space-y-1">
              <p className="font-semibold text-base">No bills added yet</p>
              <p className="text-xs text-muted-foreground max-w-md mx-auto">
                Add each bill for train, bus, rapido, taxi, hotel, or stay. Upload the receipt photo and enter the amount.
              </p>
            </div>
            <Button
              type="button"
              onClick={handleAddBill}
              className="gap-1.5 mt-2"
            >
              <Plus className="size-4" />
              Add First Bill
            </Button>
          </div>
        ) : (
          <div className="space-y-4">
            {items.map((item, idx) => (
              <BillItemCard
                key={idx}
                index={idx}
                item={item}
                canDelete={items.length > 1}
                onChange={(field, value) => handleItemChange(idx, field, value)}
                onUploadFile={(file) => handleUploadFile(idx, file)}
                onRemove={() => handleRemoveBill(idx)}
                onPreview={(url, title) => setPreviewImageUrl({ url, title })}
              />
            ))}

            <div className="flex justify-center pt-2">
              <Button
                type="button"
                variant="outline"
                onClick={handleAddBill}
                className="gap-2 border-dashed w-full sm:w-auto px-8"
              >
                <Plus className="size-4" />
                Add Another Bill
              </Button>
            </div>
          </div>
        )}
      </div>

      {/* General Notes for Project Manager */}
      <Card className="border">
        <CardHeader className="pb-3">
          <CardTitle className="text-sm font-semibold flex items-center gap-2">
            <FileText className="size-4 text-primary" />
            Notes for Project Manager (Optional)
          </CardTitle>
          <CardDescription className="text-xs">
            Any comments or special notes regarding your travel or stay for this audit
          </CardDescription>
        </CardHeader>
        <CardContent>
          <Textarea
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Add any additional remarks or details for the project manager..."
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
          <div className="text-xs text-muted-foreground flex items-center gap-2">
            <span>Total Claim:</span>
            <span className="text-lg font-bold text-foreground">
              {formatCurrency(totalAmount)}
            </span>
            <span>({items.length} bill{items.length !== 1 ? "s" : ""})</span>
          </div>

          <div className="flex items-center gap-2 w-full sm:w-auto">
            <Button
              type="button"
              variant="outline"
              onClick={() => navigate("/auditor/billing")}
              className="flex-1 sm:flex-initial"
            >
              Cancel
            </Button>

            <Button
              type="button"
              disabled={submitMutation.isPending || items.some((i) => i.isUploading)}
              onClick={() => submitMutation.mutate()}
              className="flex-1 sm:flex-initial gap-2 px-6 bg-primary hover:bg-primary/90 text-primary-foreground font-semibold shadow-xs"
            >
              {submitMutation.isPending ? (
                <>
                  <Loader2 className="size-4 animate-spin" />
                  <span>Submitting Claim...</span>
                </>
              ) : (
                <>
                  <Receipt className="size-4" />
                  <span>
                    {isPending ? "Update Billing Request" : "Submit Billing for Approval"}
                  </span>
                </>
              )}
            </Button>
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
    </div>
  );
};

interface BillItemCardProps {
  index: number;
  item: BillItem;
  canDelete: boolean;
  onChange: (field: keyof BillItem, value: any) => void;
  onUploadFile: (file: File) => void;
  onRemove: () => void;
  onPreview: (url: string, title: string) => void;
}

const BillItemCard: React.FC<BillItemCardProps> = ({
  index,
  item,
  canDelete,
  onChange,
  onUploadFile,
  onRemove,
  onPreview,
}) => {
  const fileInputRef = useRef<HTMLInputElement>(null);

  const formatCurrency = (val: number | string | undefined) => {
    const num = Number(val);
    if (!num || isNaN(num)) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(num);
  };

  const isPdf = item.fileUrl?.toLowerCase().endsWith(".pdf") || item.fileName?.toLowerCase().endsWith(".pdf");

  return (
    <Card className="border shadow-xs hover:border-primary/40 transition-colors">
      <div className="bg-muted/30 px-4 py-2.5 border-b flex items-center justify-between">
        <div className="flex items-center gap-2">
          <div className="p-1 rounded bg-primary/10 text-primary">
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
          {item.fileUrl && (
            <Badge variant="outline" className="text-[10px] bg-emerald-50 text-emerald-700 border-emerald-300 gap-1">
              <CheckCircle2 className="size-3" />
              Proof Uploaded (MinIO)
            </Badge>
          )}
        </div>

        {canDelete && (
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
        <div className="grid grid-cols-1 md:grid-cols-12 gap-4 items-start">
          {/* Bill Proof Upload Box (Col 1-4) */}
          <div className="md:col-span-4 space-y-1.5">
            <Label className="text-xs font-medium flex items-center justify-between">
              <span>Bill Photo / Proof <span className="text-destructive">*</span></span>
              {item.fileUrl && (
                <button
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  className="text-[11px] text-primary hover:underline"
                >
                  Change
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
                  onClick={() => onPreview(item.fileUrl!, `Bill #${index + 1} - ${item.fileName || "Receipt"}`)}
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
                  <span className="truncate max-w-[150px] font-mono text-muted-foreground" title={item.fileName}>
                    {item.fileName || "receipt"}
                  </span>
                  <div className="flex items-center gap-1 shrink-0">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      className="h-6 w-6 p-0"
                      title="View Proof"
                      onClick={() => onPreview(item.fileUrl!, `Bill #${index + 1} - ${item.fileName || "Receipt"}`)}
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
            ) : (
              <div
                onClick={() => fileInputRef.current?.click()}
                className="h-32 border-2 border-dashed border-muted-foreground/30 hover:border-primary/60 rounded-lg flex flex-col items-center justify-center p-3 text-center cursor-pointer transition-colors bg-muted/10 hover:bg-primary/5"
              >
                <Upload className="size-6 text-muted-foreground/70 mb-1" />
                <span className="text-xs font-semibold text-foreground">Click to upload bill photo</span>
                <span className="text-[10px] text-muted-foreground mt-0.5">JPG, PNG, WEBP or PDF</span>
              </div>
            )}
          </div>

          {/* Bill Details Inputs (Col 5-12) */}
          <div className="md:col-span-8 space-y-3">
            {/* Amount on Bill */}
            <div className="space-y-1">
              <Label className="text-xs font-medium">
                Amount on Bill (₹) <span className="text-destructive">*</span>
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
                  onChange={(e) => onChange("amount", e.target.value)}
                  className="pl-7 text-sm font-semibold h-9 max-w-xs"
                />
              </div>
            </div>

            {/* Description / Remarks Line */}
            <div className="space-y-1">
              <Label className="text-xs font-medium">
                Description / Remarks
              </Label>
              <Input
                type="text"
                placeholder="e.g. Train ticket to Mumbai, OYO hotel stay, Rapido ride to store, etc."
                value={item.description}
                onChange={(e) => onChange("description", e.target.value)}
                className="text-xs h-9"
              />
              <span className="text-[11px] text-muted-foreground">
                Briefly describe what this bill was for (e.g. transport mode, hotel, or other travel cost).
              </span>
            </div>
          </div>
        </div>
      </CardContent>
    </Card>
  );
};
