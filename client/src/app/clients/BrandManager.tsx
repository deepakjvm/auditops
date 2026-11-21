import { useState, useRef } from "react";
import { useDataProvider, useNotify, useGetList } from "ra-core";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import {
  Plus,
  Trash2,
  Edit2,
  Tag,
  FileText,
  Upload,
  CheckCircle2,
  ExternalLink,
  Loader2,
} from "lucide-react";
import { apiUrl, httpClient } from "../dataProvider";

export interface BrandItem {
  id: number;
  name: string;
  clientId?: number;
  commercialAgreementUrl?: string;
  commercialNo?: string;
  commercialType?: "fixed" | "per-piece" | "fixed+per-piece" | "mandays" | string;
  fixedPrice?: number;
  perPieceMetro?: number;
  perPieceNonMetro?: number;
  stockThreshold?: number;
}

interface BrandManagerProps {
  clientId: number | string;
  clientName?: string;
}

interface BrandFormData {
  name: string;
  commercialNo: string;
  commercialType: "fixed" | "per-piece" | "fixed+per-piece" | "mandays";
  commercialAgreementUrl: string;
  agreementFileName: string;
  fixedPrice: string;
  perPieceMetro: string;
  perPieceNonMetro: string;
  stockThreshold: string;
}

const initialFormData: BrandFormData = {
  name: "",
  commercialNo: "",
  commercialType: "fixed",
  commercialAgreementUrl: "",
  agreementFileName: "",
  fixedPrice: "",
  perPieceMetro: "",
  perPieceNonMetro: "",
  stockThreshold: "",
};

export const BrandManager = ({ clientId, clientName }: BrandManagerProps) => {
  const dataProvider = useDataProvider();
  const notify = useNotify();

  const numericClientId = Number(clientId);

  const { data: brands, isPending, refetch } = useGetList<BrandItem>("brands", {
    filter: { clientId: numericClientId },
    pagination: { page: 1, perPage: 100 },
    sort: { field: "name", order: "ASC" },
  });

  const [isAddOpen, setIsAddOpen] = useState(false);
  const [editingBrand, setEditingBrand] = useState<BrandItem | null>(null);

  const [formData, setFormData] = useState<BrandFormData>(initialFormData);
  const [isUploading, setIsUploading] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const handleOpenAdd = () => {
    setFormData(initialFormData);
    setIsAddOpen(true);
  };

  const handleOpenEdit = (brand: BrandItem) => {
    setEditingBrand(brand);
    setFormData({
      name: brand.name || "",
      commercialNo: brand.commercialNo || "",
      commercialType: (brand.commercialType as BrandFormData["commercialType"]) || "fixed",
      commercialAgreementUrl: brand.commercialAgreementUrl || "",
      agreementFileName: brand.commercialAgreementUrl ? "Current Agreement on file" : "",
      fixedPrice: brand.fixedPrice != null ? String(brand.fixedPrice) : "",
      perPieceMetro: brand.perPieceMetro != null ? String(brand.perPieceMetro) : "",
      perPieceNonMetro: brand.perPieceNonMetro != null ? String(brand.perPieceNonMetro) : "",
      stockThreshold: brand.stockThreshold != null ? String(brand.stockThreshold) : "",
    });
  };

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    if (file.size > 5 * 1024 * 1024) {
      notify("Agreement document must be smaller than 5 MB.", { type: "warning" });
      if (fileInputRef.current) fileInputRef.current.value = "";
      return;
    }

    setIsUploading(true);
    try {
      const uploadData = new FormData();
      uploadData.append("file", file);

      const response = await httpClient(`${apiUrl}/brands/upload`, {
        method: "POST",
        body: uploadData,
      });

      const { url, presignedUrl, fileName } = response.json;
      setFormData((prev) => ({
        ...prev,
        commercialAgreementUrl: presignedUrl || url,
        agreementFileName: fileName || file.name,
      }));
      notify("Commercial document uploaded successfully", { type: "info" });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to upload document";
      notify(msg, { type: "warning" });
    } finally {
      setIsUploading(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    const trimmedName = formData.name.trim();
    if (!trimmedName) {
      notify("Brand Name is required.", { type: "warning" });
      return;
    }

    if (!formData.commercialAgreementUrl) {
      notify("Commercial document is mandatory. Please upload the document.", {
        type: "warning",
      });
      return;
    }

    const trimmedCommercialNo = formData.commercialNo.trim();
    if (!trimmedCommercialNo) {
      notify("Commercial No. is mandatory.", { type: "warning" });
      return;
    }

    const type = formData.commercialType;
    let fixedPrice: number | null = null;
    let perPieceMetro: number | null = null;
    let perPieceNonMetro: number | null = null;
    let stockThreshold: number | null = null;

    if (type === "fixed" || type === "fixed+per-piece") {
      const fp = parseFloat(formData.fixedPrice);
      if (isNaN(fp) || fp <= 0) {
        notify("Fixed Price must be a valid number greater than 0.", { type: "warning" });
        return;
      }
      fixedPrice = fp;
    }

    if (type === "fixed+per-piece") {
      const st = parseInt(formData.stockThreshold, 10);
      if (isNaN(st) || st <= 0) {
        notify("Stock Threshold must be a positive integer.", { type: "warning" });
        return;
      }
      stockThreshold = st;
    }

    if (type === "per-piece" || type === "fixed+per-piece") {
      const ppm = parseFloat(formData.perPieceMetro);
      if (isNaN(ppm) || ppm <= 0) {
        notify("Per-piece Metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return;
      }
      perPieceMetro = ppm;

      const ppnm = parseFloat(formData.perPieceNonMetro);
      if (isNaN(ppnm) || ppnm <= 0) {
        notify("Per-piece Non-metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return;
      }
      perPieceNonMetro = ppnm;
    }

    setIsSubmitting(true);
    try {
      const payload = {
        name: trimmedName,
        clientId: numericClientId,
        commercialAgreementUrl: formData.commercialAgreementUrl,
        commercialNo: trimmedCommercialNo,
        commercialType: type,
        fixedPrice,
        perPieceMetro,
        perPieceNonMetro,
        stockThreshold,
      };

      if (editingBrand) {
        await dataProvider.update("brands", {
          id: editingBrand.id,
          data: payload,
          previousData: editingBrand,
        });
        notify(`Brand "${trimmedName}" updated successfully`, { type: "info" });
        setEditingBrand(null);
      } else {
        await dataProvider.create("brands", {
          data: payload,
        });
        notify(`Brand "${trimmedName}" created successfully`, { type: "info" });
        setIsAddOpen(false);
      }
      refetch();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to save brand";
      notify(msg, { type: "warning" });
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDeleteBrand = async (brand: BrandItem) => {
    if (!window.confirm(`Are you sure you want to delete brand "${brand.name}"?`)) {
      return;
    }

    try {
      await dataProvider.delete("brands", {
        id: brand.id,
        previousData: brand,
      });
      notify("Brand deleted", { type: "info" });
      refetch();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to delete brand";
      notify(msg, { type: "warning" });
    }
  };

  const formatCommercialPricing = (brand: BrandItem) => {
    const type = brand.commercialType?.toLowerCase();
    if (type === "fixed") {
      return brand.fixedPrice != null
        ? `Fixed Price: ₹${brand.fixedPrice.toLocaleString("en-IN")}`
        : "Fixed Price";
    }
    if (type === "per-piece") {
      return `Metro: ₹${brand.perPieceMetro ?? "-"} | Non-metro: ₹${brand.perPieceNonMetro ?? "-"}`;
    }
    if (type === "fixed+per-piece") {
      const fixedStr = brand.fixedPrice != null ? `Fixed: ₹${brand.fixedPrice.toLocaleString("en-IN")}` : "Fixed";
      const threshStr = brand.stockThreshold != null ? ` (≤ ${brand.stockThreshold.toLocaleString("en-IN")} pcs)` : "";
      return `${fixedStr}${threshStr} + Metro: ₹${brand.perPieceMetro ?? "-"} / Non-metro: ₹${brand.perPieceNonMetro ?? "-"}`;
    }
    if (type === "mandays") {
      return "Mandays";
    }
    return brand.commercialType || "N/A";
  };

  return (
    <Card className="w-full">
      <CardHeader className="flex flex-row items-center justify-between pb-3">
        <div>
          <div className="flex items-center gap-2">
            <Tag className="w-5 h-5 text-primary" />
            <CardTitle className="text-lg">
              Brands {clientName ? `for ${clientName}` : ""}
            </CardTitle>
          </div>
          <CardDescription className="mt-1">
            Manage brands, commercial documents, and commercial pricing structures for this client.
          </CardDescription>
        </div>
        <Button onClick={handleOpenAdd} size="sm">
          <Plus className="w-4 h-4 mr-1" />
          Add Brand
        </Button>
      </CardHeader>
      <CardContent className="flex flex-col gap-6">
        {/* Brands Table */}
        <div className="border rounded-md overflow-hidden">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead className="w-16">ID</TableHead>
                <TableHead>Brand Name</TableHead>
                <TableHead>Commercial No.</TableHead>
                <TableHead>Commercial Type</TableHead>
                <TableHead>Commercial Pricing</TableHead>
                <TableHead>Commercial Document</TableHead>
                <TableHead className="w-28 text-right">Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {isPending ? (
                <TableRow>
                  <TableCell colSpan={7} className="text-center py-4 text-muted-foreground">
                    Loading brands...
                  </TableCell>
                </TableRow>
              ) : !brands || brands.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={7} className="text-center py-6 text-muted-foreground text-sm">
                    No brands found for this client. Click "Add Brand" above to register a brand.
                  </TableCell>
                </TableRow>
              ) : (
                brands.map((brand) => (
                  <TableRow key={brand.id}>
                    <TableCell className="text-muted-foreground font-mono text-xs">
                      #{brand.id}
                    </TableCell>
                    <TableCell className="font-semibold">{brand.name}</TableCell>
                    <TableCell className="font-mono text-xs">
                      {brand.commercialNo || <span className="text-muted-foreground italic">None</span>}
                    </TableCell>
                    <TableCell>
                      {brand.commercialType ? (
                        <Badge variant="outline" className="text-xs font-normal capitalize">
                          {brand.commercialType}
                        </Badge>
                      ) : (
                        <span className="text-muted-foreground text-xs italic">N/A</span>
                      )}
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground font-medium">
                      {formatCommercialPricing(brand)}
                    </TableCell>
                    <TableCell>
                      {brand.commercialAgreementUrl ? (
                        <a
                          href={brand.commercialAgreementUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1.5 text-xs text-primary hover:underline font-medium"
                        >
                          <FileText className="w-3.5 h-3.5" />
                          <span>View Agreement</span>
                          <ExternalLink className="w-3 h-3 text-muted-foreground" />
                        </a>
                      ) : (
                        <span className="text-muted-foreground text-xs italic">No document</span>
                      )}
                    </TableCell>
                    <TableCell className="text-right">
                      <div className="flex items-center justify-end gap-1">
                        <Button
                          size="icon"
                          variant="ghost"
                          className="h-8 w-8 text-muted-foreground hover:text-foreground"
                          onClick={() => handleOpenEdit(brand)}
                          title="Edit Brand"
                        >
                          <Edit2 className="w-3.5 h-3.5" />
                        </Button>
                        <Button
                          size="icon"
                          variant="ghost"
                          className="h-8 w-8 text-destructive hover:text-destructive/90"
                          onClick={() => handleDeleteBrand(brand)}
                          title="Delete Brand"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </Button>
                      </div>
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </div>

        {/* Add / Edit Brand Dialog */}
        <Dialog
          open={isAddOpen || !!editingBrand}
          onOpenChange={(open) => {
            if (!open) {
              setIsAddOpen(false);
              setEditingBrand(null);
            }
          }}
        >
          <DialogContent className="sm:max-w-xl max-h-[90vh] overflow-y-auto">
            <DialogHeader>
              <DialogTitle className="text-lg font-semibold flex items-center gap-2">
                <Tag className="w-5 h-5 text-primary" />
                {editingBrand ? `Edit Brand: ${editingBrand.name}` : "Create Brand with Commercial Document"}
              </DialogTitle>
              <DialogDescription className="text-xs text-muted-foreground">
                Enter the brand information, mandatory commercial document, and commercial terms.
              </DialogDescription>
            </DialogHeader>

            <form onSubmit={handleSubmit} className="space-y-4 pt-2">
              {/* Brand Name */}
              <div className="space-y-1.5">
                <Label htmlFor="brand-name" className="text-xs font-semibold">
                  Brand Name <span className="text-destructive">*</span>
                </Label>
                <Input
                  id="brand-name"
                  placeholder="e.g. Puma, Nike, Raymond..."
                  value={formData.name}
                  onChange={(e) => setFormData({ ...formData, name: e.target.value })}
                  required
                />
              </div>

              {/* Commercial Document Upload */}
              <div className="space-y-1.5 p-3 rounded-lg border border-dashed border-border bg-muted/20">
                <Label htmlFor="commercial-agreement" className="text-xs font-semibold block">
                  Commercial Document <span className="text-destructive">*</span>
                </Label>
                <p className="text-[11px] text-muted-foreground">
                  Upload commercial document (PDF, JPG, PNG up to 5 MB).
                </p>

                <div className="flex items-center gap-3 mt-2">
                  <input
                    ref={fileInputRef}
                    id="commercial-agreement"
                    type="file"
                    accept=".pdf,image/*"
                    onChange={handleFileUpload}
                    className="hidden"
                  />
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={isUploading}
                    onClick={() => fileInputRef.current?.click()}
                    className="h-8 text-xs"
                  >
                    {isUploading ? (
                      <>
                        <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                        Uploading...
                      </>
                    ) : (
                      <>
                        <Upload className="w-3.5 h-3.5 mr-1.5" />
                        {formData.commercialAgreementUrl ? "Replace Document" : "Upload Agreement"}
                      </>
                    )}
                  </Button>

                  {formData.commercialAgreementUrl && (
                    <div className="flex items-center gap-1.5 text-xs text-emerald-600 dark:text-emerald-400 font-medium">
                      <CheckCircle2 className="w-4 h-4 shrink-0" />
                      <span className="truncate max-w-[240px]">{formData.agreementFileName || "Agreement uploaded"}</span>
                    </div>
                  )}
                </div>
              </div>

              {/* Commercial Initial Fields: Commercial No. and Commercial Type */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div className="space-y-1.5">
                  <Label htmlFor="commercial-no" className="text-xs font-semibold">
                    Commercial No. <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="commercial-no"
                    placeholder="e.g. COMM-2026-001"
                    value={formData.commercialNo}
                    onChange={(e) => setFormData({ ...formData, commercialNo: e.target.value })}
                    required
                  />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="commercial-type" className="text-xs font-semibold">
                    Commercial Type <span className="text-destructive">*</span>
                  </Label>
                  <select
                    id="commercial-type"
                    value={formData.commercialType}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        commercialType: e.target.value as BrandFormData["commercialType"],
                      })
                    }
                    className="flex h-9 w-full rounded-md border border-input bg-transparent px-3 py-1 text-sm shadow-sm transition-colors focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
                    required
                  >
                    <option value="fixed">Fixed</option>
                    <option value="per-piece">Per-piece</option>
                    <option value="fixed+per-piece">Fixed + per-piece</option>
                    <option value="mandays">Mandays</option>
                  </select>
                </div>
              </div>

              {/* Dynamic Pricing Fields Based on Commercial Type */}
              {formData.commercialType === "fixed" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-1.5 border">
                  <Label htmlFor="fixed-price" className="text-xs font-semibold">
                    Fixed Price (₹) <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="fixed-price"
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="e.g. 15000"
                    value={formData.fixedPrice}
                    onChange={(e) => setFormData({ ...formData, fixedPrice: e.target.value })}
                    required
                  />
                  <p className="text-[11px] text-muted-foreground">
                    A flat fixed price amount charged per audit for this brand.
                  </p>
                </div>
              )}

              {formData.commercialType === "per-piece" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    Enter price per stock item counted by auditors. Metro and non-metro rates will be applied based on audit city.
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="per-piece-metro" className="text-xs font-semibold">
                        Per-piece Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="per-piece-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 2.50"
                        value={formData.perPieceMetro}
                        onChange={(e) => setFormData({ ...formData, perPieceMetro: e.target.value })}
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="per-piece-non-metro" className="text-xs font-semibold">
                        Per-piece Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="per-piece-non-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 2.00"
                        value={formData.perPieceNonMetro}
                        onChange={(e) => setFormData({ ...formData, perPieceNonMetro: e.target.value })}
                        required
                      />
                    </div>
                  </div>
                </div>
              )}

              {formData.commercialType === "fixed+per-piece" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    Up to the stock threshold, the fixed price applies. On surpassing it: Fixed price + (extra stock × per-piece rate).
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="fixed-price-hybrid" className="text-xs font-semibold">
                        Fixed Price (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="fixed-price-hybrid"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 10000"
                        value={formData.fixedPrice}
                        onChange={(e) => setFormData({ ...formData, fixedPrice: e.target.value })}
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="stock-threshold" className="text-xs font-semibold">
                        Stock Threshold (pieces) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="stock-threshold"
                        type="number"
                        step="1"
                        min="1"
                        placeholder="e.g. 5000"
                        value={formData.stockThreshold}
                        onChange={(e) => setFormData({ ...formData, stockThreshold: e.target.value })}
                        required
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
                    <div className="space-y-1.5">
                      <Label htmlFor="per-piece-metro-hybrid" className="text-xs font-semibold">
                        Per-piece Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="per-piece-metro-hybrid"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 2.00"
                        value={formData.perPieceMetro}
                        onChange={(e) => setFormData({ ...formData, perPieceMetro: e.target.value })}
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="per-piece-non-metro-hybrid" className="text-xs font-semibold">
                        Per-piece Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="per-piece-non-metro-hybrid"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 1.50"
                        value={formData.perPieceNonMetro}
                        onChange={(e) => setFormData({ ...formData, perPieceNonMetro: e.target.value })}
                        required
                      />
                    </div>
                  </div>
                </div>
              )}

              {formData.commercialType === "mandays" && (
                <div className="p-3 bg-muted/40 rounded-lg text-xs text-muted-foreground border">
                  Standard mandays billing will apply for audits of this brand based on assigned auditor mandays. No additional pricing fields required.
                </div>
              )}

              <DialogFooter className="pt-3 border-t">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setIsAddOpen(false);
                    setEditingBrand(null);
                  }}
                  disabled={isSubmitting}
                >
                  Cancel
                </Button>
                <Button type="submit" size="sm" disabled={isSubmitting || isUploading}>
                  {isSubmitting ? (
                    <>
                      <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                      Saving...
                    </>
                  ) : editingBrand ? (
                    "Save Changes"
                  ) : (
                    "Create Brand"
                  )}
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>
      </CardContent>
    </Card>
  );
};
