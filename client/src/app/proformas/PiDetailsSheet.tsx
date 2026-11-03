import React from "react";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { format, parseISO } from "date-fns";
import {
  FileSpreadsheet,
  Building2,
  Calendar,
  ExternalLink,
  FileText,
  DollarSign,
  Layers,
  Tag,
} from "lucide-react";

import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetDescription,
  SheetFooter,
} from "@/components/ui/sheet";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Separator } from "@/components/ui/separator";
import { Skeleton } from "@/components/ui/skeleton";
import { apiUrl, httpClient } from "../dataProvider";
import type { ProformaItem } from "../proformas2/ProformaList2";

interface PiDetailsSheetProps {
  proforma?: ProformaItem | null;
  proformaId?: number | string | null;
  open: boolean;
  onClose: () => void;
}

const formatCurrency = (val: number | null | undefined) => {
  if (val == null) return "-";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(val);
};

const formatDate = (val: string | null | undefined) => {
  if (!val) return "-";
  try {
    return format(parseISO(val), "dd MMMM yyyy");
  } catch {
    return String(val);
  }
};

export const PiDetailsSheet: React.FC<PiDetailsSheetProps> = ({
  proforma,
  proformaId: proformaIdProp,
  open,
  onClose,
}) => {
  const navigate = useNavigate();
  const proformaId = proforma?.id ?? (proformaIdProp ? Number(proformaIdProp) : null);

  const { data: fullDetails, isPending } = useQuery({
    queryKey: ["proforma-details", proformaId],
    queryFn: async () => {
      if (!proformaId) return null;
      const res = await httpClient(`${apiUrl}/proformas/${proformaId}`);
      return res.json;
    },
    enabled: !!proformaId && open,
  });

  if (!open || (!proforma && !proformaId)) return null;

  const piNumber = fullDetails?.number || proforma?.proformaNum || "-";
  const amount = fullDetails?.amount ?? proforma?.proformaAmt;
  const gst = proforma?.proformaGst ?? (fullDetails?.gst || 0);
  const totalAmount = (amount || 0) + (gst || 0);
  const creationDate = fullDetails?.creationDate || proforma?.creationDate;
  const clientName = fullDetails?.client?.name || fullDetails?.clientName || proforma?.clientName || "-";
  const auditsCnt = fullDetails?.audits?.length ?? fullDetails?.auditsCnt ?? proforma?.auditsCnt ?? 0;
  const brands: string[] = fullDetails?.brands || proforma?.brands || [];
  const auditTypes: string[] = fullDetails?.auditTypes || proforma?.auditTypes || [];

  const resolveDocHref = (rawUrl?: string, endpoint?: string) => {
    if (!rawUrl || typeof rawUrl !== "string" || !rawUrl.trim()) return undefined;
    const trimmed = rawUrl.trim();
    if (
      trimmed.startsWith("http") &&
      (trimmed.includes("X-Amz-Signature") || trimmed.includes("X-Amz-Credential"))
    ) {
      return trimmed;
    }
    if (endpoint) {
      const token = localStorage.getItem("token");
      const tokenQuery = token ? `?token=${encodeURIComponent(token)}` : "";
      return `${apiUrl}${endpoint}${tokenQuery}`;
    }
    return trimmed;
  };

  const invoiceDocUrl = resolveDocHref(
    fullDetails?.invoiceDocumentUrl || (proforma as any)?.invoiceDocumentUrl,
    proformaId ? `/proformas/${proformaId}/invoice-document` : undefined
  );
  const poDocUrl = resolveDocHref(
    fullDetails?.purchaseOrderDocumentUrl || (proforma as any)?.purchaseOrderDocumentUrl,
    proformaId ? `/proformas/${proformaId}/purchase-order-document` : undefined
  );

  const handleViewAudits = () => {
    if (proformaId) {
      navigate(`/audits?proformaId=${proformaId}`);
    }
  };

  return (
    <Sheet open={open} onOpenChange={(val) => !val && onClose()}>
      <SheetContent
        side="right"
        className="w-full sm:max-w-md md:max-w-lg p-0 flex flex-col gap-0 border-l shadow-2xl bg-background"
      >
        {/* Header */}
        <SheetHeader className="p-5 pb-4 border-b bg-muted/20">
          <div className="flex items-start justify-between gap-3">
            <div className="space-y-1">
              <div className="flex items-center gap-2 flex-wrap">
                <Badge
                  variant="outline"
                  className="bg-primary/10 text-primary border-primary/30 font-mono text-xs font-semibold px-2 py-0.5"
                >
                  PI #{piNumber}
                </Badge>
                {creationDate && (
                  <span className="text-xs text-muted-foreground flex items-center gap-1">
                    <Calendar className="size-3" />
                    {formatDate(creationDate)}
                  </span>
                )}
              </div>
              <SheetTitle className="text-xl font-bold tracking-tight text-foreground">
                Proforma Invoice Details
              </SheetTitle>
              <SheetDescription className="text-xs text-muted-foreground">
                Order and invoice summary for this proforma
              </SheetDescription>
            </div>
          </div>
        </SheetHeader>

        {/* Content Body */}
        <div className="flex-1 overflow-y-auto p-5 space-y-5">
          {/* Client & Overview Section */}
          <div className="rounded-lg border bg-card p-4 space-y-3">
            <h4 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
              <Building2 className="size-3.5 text-primary" />
              Client Information
            </h4>
            <div className="flex items-center justify-between">
              <div>
                <span className="font-semibold text-foreground text-sm">
                  {clientName}
                </span>
              </div>

              <Badge variant="secondary" className="text-xs font-medium">
                {auditsCnt} Audits
              </Badge>
            </div>
          </div>

          {/* Financial Breakdown Section */}
          <div className="rounded-lg border bg-card p-4 space-y-3">
            <h4 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
              <DollarSign className="size-3.5 text-primary" />
              Financial Breakdown
            </h4>
            <div className="space-y-2 text-sm">
              <div className="flex items-center justify-between">
                <span className="text-muted-foreground text-xs">Base Amount</span>
                <span className="font-medium">{formatCurrency(amount)}</span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-muted-foreground text-xs">GST</span>
                <span className="font-medium">{formatCurrency(gst)}</span>
              </div>
              <Separator />
              <div className="flex items-center justify-between pt-1">
                <span className="font-semibold text-xs text-foreground">Total Amount</span>
                <span className="font-bold text-base text-primary">
                  {formatCurrency(totalAmount)}
                </span>
              </div>
            </div>
          </div>

          {/* Brands & Audit Types Section */}
          <div className="rounded-lg border bg-card p-4 space-y-3">
            <h4 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
              <Layers className="size-3.5 text-primary" />
              Audit Scope & Types
            </h4>

            {/* Brands */}
            <div className="space-y-1.5">
              <span className="text-xs text-muted-foreground">Brands</span>
              <div className="flex flex-wrap gap-1.5">
                {brands && brands.length > 0 ? (
                  brands.map((b, i) => (
                    <Badge key={i} variant="outline" className="text-xs font-normal">
                      <Tag className="size-2.5 mr-1 text-muted-foreground" />
                      {b}
                    </Badge>
                  ))
                ) : (
                  <span className="text-xs text-muted-foreground">-</span>
                )}
              </div>
            </div>

            {/* Audit Types */}
            <div className="space-y-1.5 pt-1">
              <span className="text-xs text-muted-foreground">Audit Types</span>
              <div className="flex flex-wrap gap-1.5">
                {auditTypes && auditTypes.length > 0 ? (
                  auditTypes.map((t, i) => (
                    <Badge key={i} variant="secondary" className="text-xs font-normal">
                      {t}
                    </Badge>
                  ))
                ) : (
                  <span className="text-xs text-muted-foreground">-</span>
                )}
              </div>
            </div>
          </div>

          {/* Documents Section */}
          <div className="rounded-lg border bg-card p-4 space-y-3">
            <h4 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
              <FileText className="size-3.5 text-primary" />
              Attached Documents
            </h4>

            {isPending ? (
              <div className="space-y-2">
                <Skeleton className="h-9 w-full" />
                <Skeleton className="h-9 w-full" />
              </div>
            ) : (
              <div className="space-y-2">
                {/* PI Document */}
                <div className="flex items-center justify-between p-2.5 rounded-md border bg-muted/10 text-xs">
                  <div className="flex items-center gap-2 truncate">
                    <FileSpreadsheet className="size-4 text-primary shrink-0" />
                    <span className="font-medium truncate">Proforma Invoice Document</span>
                  </div>
                  {invoiceDocUrl ? (
                    <a
                      href={invoiceDocUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="inline-flex items-center gap-1 text-primary hover:underline font-semibold shrink-0"
                    >
                      <span>View</span>
                      <ExternalLink className="size-3" />
                    </a>
                  ) : (
                    <span className="text-muted-foreground text-[11px]">Not uploaded</span>
                  )}
                </div>

                {/* Purchase Order Document */}
                <div className="flex items-center justify-between p-2.5 rounded-md border bg-muted/10 text-xs">
                  <div className="flex items-center gap-2 truncate">
                    <FileText className="size-4 text-primary shrink-0" />
                    <span className="font-medium truncate">Purchase Order Document</span>
                  </div>
                  {poDocUrl ? (
                    <a
                      href={poDocUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="inline-flex items-center gap-1 text-primary hover:underline font-semibold shrink-0"
                    >
                      <span>View</span>
                      <ExternalLink className="size-3" />
                    </a>
                  ) : (
                    <span className="text-muted-foreground text-[11px]">Not uploaded</span>
                  )}
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Footer Actions */}
        <SheetFooter className="p-4 border-t bg-muted/10 flex flex-row items-center justify-between gap-2 sm:space-x-0">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onClose}
            className="h-9 text-xs"
          >
            Close
          </Button>
          <Button
            type="button"
            size="sm"
            onClick={handleViewAudits}
            className="h-9 text-xs gap-1.5"
          >
            <ExternalLink className="size-3.5" />
            View {auditsCnt} Audits
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  );
};
