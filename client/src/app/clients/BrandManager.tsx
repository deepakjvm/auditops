import { useState, useRef } from "react";
import { useDataProvider, useNotify, useGetList } from "ra-core";
import { format } from "date-fns";
import { isPdfFile } from "@/lib/imageCompression";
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
  RefreshCw,
  History,
  AlertCircle,
  Clock,
  User,
} from "lucide-react";
import { apiUrl, httpClient } from "../dataProvider";
import type { Commercial } from "../types";
import { formatCommercialTypeLabel } from "@/lib/clientBilling";

export interface CommercialSlabItem {
  minQty: number | string;
  maxQty?: number | string | null;
  slabType: "fixed" | "per-piece";
  fixedPrice?: number | string;
  fixedPriceMetro?: number | string;
  fixedPriceNonMetro?: number | string;
  perPieceMetro?: number | string;
  perPieceNonMetro?: number | string;
}

export interface BrandItem {
  id: number;
  name: string;
  clientId?: number;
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
  createdByPm?: { id: number; name?: string; email?: string };
  createdByBh?: { id: number; name?: string; email?: string };
  commercialCreatedAt?: string;
}

export interface BrandCommercialHistoryItem {
  id: number;
  commercialNo?: string;
  commercialType?: string;
  commercialAgreementUrl?: string;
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
  createdByPm?: { id: number; name?: string; email?: string };
  createdByBh?: { id: number; name?: string; email?: string };
  commercialCreatedAt?: string;
}

interface BrandManagerProps {
  clientId: number | string;
  clientName?: string;
}

interface BrandFormData {
  name: string;
  commercialNo: string;
  commercialType: "fixed" | "per-piece" | "min-fixed-per-piece" | "slab" | "mandays";
  agreementFile: File | null;
  hasExistingAgreement: boolean;
  agreementFileName: string;
  fixedPriceMetro: string;
  fixedPriceNonMetro: string;
  perPieceMetro: string;
  perPieceNonMetro: string;
  stockThreshold: string;
  perAuditorPriceMetro: string;
  perAuditorPriceNonMetro: string;
  commercialSlabs: CommercialSlabItem[];
}

const initialFormData: BrandFormData = {
  name: "",
  commercialNo: "",
  commercialType: "fixed",
  agreementFile: null,
  hasExistingAgreement: false,
  agreementFileName: "",
  fixedPriceMetro: "",
  fixedPriceNonMetro: "",
  perPieceMetro: "",
  perPieceNonMetro: "",
  stockThreshold: "",
  perAuditorPriceMetro: "",
  perAuditorPriceNonMetro: "",
  commercialSlabs: [
    {
      minQty: "0",
      maxQty: "1000",
      slabType: "fixed",
      fixedPriceMetro: "",
      fixedPriceNonMetro: "",
      perPieceMetro: "",
      perPieceNonMetro: "",
    },
  ],
};

const parseBrandSlabs = (slabsJson?: string): CommercialSlabItem[] => {
  if (slabsJson) {
    try {
      const parsed = JSON.parse(slabsJson);
      if (Array.isArray(parsed) && parsed.length > 0) {
        return parsed.map((s) => ({
          minQty: s.minQty != null ? String(s.minQty) : "0",
          maxQty: s.maxQty != null ? String(s.maxQty) : "",
          slabType: s.slabType === "per-piece" ? "per-piece" : "fixed",
          fixedPriceMetro:
            s.fixedPriceMetro != null
              ? String(s.fixedPriceMetro)
              : s.fixedPrice != null
                ? String(s.fixedPrice)
                : "",
          fixedPriceNonMetro:
            s.fixedPriceNonMetro != null
              ? String(s.fixedPriceNonMetro)
              : s.fixedPrice != null
                ? String(s.fixedPrice)
                : "",
          perPieceMetro: s.perPieceMetro != null ? String(s.perPieceMetro) : "",
          perPieceNonMetro: s.perPieceNonMetro != null ? String(s.perPieceNonMetro) : "",
        }));
      }
    } catch {
      // ignore
    }
  }
  return [
    {
      minQty: "0",
      maxQty: "1000",
      slabType: "fixed",
      fixedPriceMetro: "",
      fixedPriceNonMetro: "",
      perPieceMetro: "",
      perPieceNonMetro: "",
    },
  ];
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

  // Renew Commercial dialog state
  const [renewingBrand, setRenewingBrand] = useState<BrandItem | null>(null);

  // History dialog state
  const [historyBrand, setHistoryBrand] = useState<BrandItem | null>(null);
  const [historyList, setHistoryList] = useState<BrandCommercialHistoryItem[]>([]);
  const [isLoadingHistory, setIsLoadingHistory] = useState(false);

  const [formData, setFormData] = useState<BrandFormData>(initialFormData);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const handleOpenAdd = () => {
    setFormData(initialFormData);
    if (fileInputRef.current) fileInputRef.current.value = "";
    setIsAddOpen(true);
  };

  const handleOpenEdit = (brand: BrandItem) => {
    setEditingBrand(brand);
    if (fileInputRef.current) fileInputRef.current.value = "";
    const comm = brand.currentCommercial || brand;
    setFormData({
      name: brand.name || "",
      commercialNo: comm.commercialNo || "",
      commercialType: (comm.commercialType as BrandFormData["commercialType"]) || "fixed",
      agreementFile: null,
      hasExistingAgreement: Boolean(comm.commercialAgreementUrl),
      agreementFileName: comm.commercialAgreementUrl ? "Current Agreement on file" : "",
      fixedPriceMetro:
        comm.fixedPriceMetro != null
          ? String(comm.fixedPriceMetro)
          : comm.fixedPrice != null
            ? String(comm.fixedPrice)
            : "",
      fixedPriceNonMetro:
        comm.fixedPriceNonMetro != null
          ? String(comm.fixedPriceNonMetro)
          : comm.fixedPrice != null
            ? String(comm.fixedPrice)
            : "",
      perPieceMetro: comm.perPieceMetro != null ? String(comm.perPieceMetro) : "",
      perPieceNonMetro: comm.perPieceNonMetro != null ? String(comm.perPieceNonMetro) : "",
      stockThreshold: comm.stockThreshold != null ? String(comm.stockThreshold) : "",
      perAuditorPriceMetro:
        comm.perAuditorPriceMetro != null
          ? String(comm.perAuditorPriceMetro)
          : comm.perAuditorPrice != null
            ? String(comm.perAuditorPrice)
            : "",
      perAuditorPriceNonMetro:
        comm.perAuditorPriceNonMetro != null
          ? String(comm.perAuditorPriceNonMetro)
          : comm.perAuditorPrice != null
            ? String(comm.perAuditorPrice)
            : "",
      commercialSlabs: parseBrandSlabs(comm.commercialSlabs),
    });
  };

  const handleOpenRenew = (brand: BrandItem) => {
    setRenewingBrand(brand);
    if (fileInputRef.current) fileInputRef.current.value = "";
    const comm = brand.currentCommercial || brand;
    // For renewal, brand name stays fixed, commercial fields start clean for new terms
    setFormData({
      name: brand.name || "",
      commercialNo: "",
      commercialType: (comm.commercialType as BrandFormData["commercialType"]) || "fixed",
      agreementFile: null,
      hasExistingAgreement: false,
      agreementFileName: "",
      fixedPriceMetro: "",
      fixedPriceNonMetro: "",
      perPieceMetro: "",
      perPieceNonMetro: "",
      stockThreshold: "",
      perAuditorPriceMetro: "",
      perAuditorPriceNonMetro: "",
      commercialSlabs: parseBrandSlabs(comm.commercialSlabs),
    });
  };

  const handleAddSlab = () => {
    setFormData((prev) => {
      const lastSlab = prev.commercialSlabs[prev.commercialSlabs.length - 1];
      let nextMin = "0";
      if (lastSlab && lastSlab.maxQty !== "" && lastSlab.maxQty !== null && lastSlab.maxQty !== undefined) {
        nextMin = String(parseInt(String(lastSlab.maxQty), 10) + 1);
      }
      return {
        ...prev,
        commercialSlabs: [
          ...prev.commercialSlabs,
          {
            minQty: nextMin,
            maxQty: "",
            slabType: "fixed",
            fixedPriceMetro: "",
            fixedPriceNonMetro: "",
            perPieceMetro: "",
            perPieceNonMetro: "",
          },
        ],
      };
    });
  };

  const handleRemoveSlab = (index: number) => {
    if (formData.commercialSlabs.length <= 1) {
      notify("At least one quantity slab is required.", { type: "warning" });
      return;
    }
    setFormData((prev) => ({
      ...prev,
      commercialSlabs: prev.commercialSlabs.filter((_, i) => i !== index),
    }));
  };

  const handleUpdateSlab = (index: number, updates: Partial<CommercialSlabItem>) => {
    setFormData((prev) => ({
      ...prev,
      commercialSlabs: prev.commercialSlabs.map((s, i) => (i === index ? { ...s, ...updates } : s)),
    }));
  };

  const handleOpenHistory = async (brand: BrandItem) => {
    setHistoryBrand(brand);
    setIsLoadingHistory(true);
    setHistoryList([]);
    try {
      const response = await httpClient(`${apiUrl}/brands/${brand.id}/commercial-history`);
      setHistoryList(response.json || []);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to load commercial history";
      notify(msg, { type: "warning" });
    } finally {
      setIsLoadingHistory(false);
    }
  };

  const handleFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    if (!isPdfFile(file)) {
      notify("Only PDF documents are allowed for commercial agreements.", { type: "warning" });
      if (fileInputRef.current) fileInputRef.current.value = "";
      return;
    }

    if (file.size > 5 * 1024 * 1024) {
      notify("Agreement document must be smaller than 5 MB.", { type: "warning" });
      if (fileInputRef.current) fileInputRef.current.value = "";
      return;
    }

    setFormData((prev) => ({
      ...prev,
      agreementFile: file,
      agreementFileName: file.name,
    }));
  };

  const buildBrandFormData = (payload: Record<string, unknown>, agreementFile: File | null) => {
    const body = new FormData();
    body.append("data", JSON.stringify(payload));
    if (agreementFile) {
      body.append("agreementFile", agreementFile);
    }
    return body;
  };

  const validatePricing = (type: BrandFormData["commercialType"]) => {
    let fixedPriceMetro: number | undefined;
    let fixedPriceNonMetro: number | undefined;
    let perPieceMetro: number | undefined;
    let perPieceNonMetro: number | undefined;
    let stockThreshold: number | undefined;
    let perAuditorPriceMetro: number | undefined;
    let perAuditorPriceNonMetro: number | undefined;
    let commercialSlabs: string | undefined;

    if (type === "slab") {
      if (!formData.commercialSlabs || formData.commercialSlabs.length === 0) {
        notify("At least one quantity slab is required.", { type: "warning" });
        return null;
      }
      for (let i = 0; i < formData.commercialSlabs.length; i++) {
        const slab = formData.commercialSlabs[i];
        const num = i + 1;
        const minQ = parseInt(String(slab.minQty), 10);
        if (isNaN(minQ) || minQ < 0) {
          notify(`Slab #${num}: Min quantity must be 0 or greater.`, { type: "warning" });
          return null;
        }
        let maxQ: number | null = null;
        if (slab.maxQty !== "" && slab.maxQty !== null && slab.maxQty !== undefined) {
          maxQ = parseInt(String(slab.maxQty), 10);
          if (isNaN(maxQ) || maxQ < minQ) {
            notify(`Slab #${num}: Max quantity (${slab.maxQty}) cannot be less than Min quantity (${minQ}).`, {
              type: "warning",
            });
            return null;
          }
        }
        if (slab.slabType === "fixed") {
          const fpm = parseFloat(String(slab.fixedPriceMetro));
          if (isNaN(fpm) || fpm <= 0) {
            notify(`Slab #${num}: Fixed Metro price must be a valid number greater than 0.`, {
              type: "warning",
            });
            return null;
          }
          const fpnm = parseFloat(String(slab.fixedPriceNonMetro));
          if (isNaN(fpnm) || fpnm <= 0) {
            notify(`Slab #${num}: Fixed Non-metro price must be a valid number greater than 0.`, {
              type: "warning",
            });
            return null;
          }
        } else if (slab.slabType === "per-piece") {
          const ppm = parseFloat(String(slab.perPieceMetro));
          if (isNaN(ppm) || ppm <= 0) {
            notify(`Slab #${num}: Per-piece metro rate must be a valid number greater than 0.`, {
              type: "warning",
            });
            return null;
          }
          const ppnm = parseFloat(String(slab.perPieceNonMetro));
          if (isNaN(ppnm) || ppnm <= 0) {
            notify(`Slab #${num}: Per-piece non-metro rate must be a valid number greater than 0.`, {
              type: "warning",
            });
            return null;
          }
        } else {
          notify(`Slab #${num}: Please choose a rate type (Fixed or Per-Piece).`, { type: "warning" });
          return null;
        }
      }

      // Check for non-intersecting ranges
      for (let i = 0; i < formData.commercialSlabs.length; i++) {
        const s1 = formData.commercialSlabs[i];
        const min1 = parseInt(String(s1.minQty), 10);
        const max1 =
          s1.maxQty !== "" && s1.maxQty !== null && s1.maxQty !== undefined
            ? parseInt(String(s1.maxQty), 10)
            : null;

        for (let j = i + 1; j < formData.commercialSlabs.length; j++) {
          const s2 = formData.commercialSlabs[j];
          const min2 = parseInt(String(s2.minQty), 10);
          const max2 =
            s2.maxQty !== "" && s2.maxQty !== null && s2.maxQty !== undefined
              ? parseInt(String(s2.maxQty), 10)
              : null;

          let overlaps = false;
          if (max1 === null && max2 === null) {
            overlaps = true;
          } else if (max1 === null && max2 !== null) {
            overlaps = max2 >= min1;
          } else if (max2 === null && max1 !== null) {
            overlaps = max1 >= min2;
          } else if (max1 !== null && max2 !== null) {
            overlaps = min1 <= max2 && min2 <= max1;
          }

          if (overlaps) {
            const r1 = `${min1} - ${max1 !== null ? max1 : "unbounded"}`;
            const r2 = `${min2} - ${max2 !== null ? max2 : "unbounded"}`;
            notify(
              `Slab ranges must not intersect: Slab #${i + 1} (${r1}) overlaps with Slab #${j + 1} (${r2}).`,
              { type: "warning" }
            );
            return null;
          }
        }
      }

      const formatted = formData.commercialSlabs.map((s) => ({
        minQty: parseInt(String(s.minQty), 10),
        maxQty:
          s.maxQty !== "" && s.maxQty !== null && s.maxQty !== undefined
            ? parseInt(String(s.maxQty), 10)
            : null,
        slabType: s.slabType,
        fixedPriceMetro: s.slabType === "fixed" ? parseFloat(String(s.fixedPriceMetro)) : null,
        fixedPriceNonMetro:
          s.slabType === "fixed" ? parseFloat(String(s.fixedPriceNonMetro)) : null,
        perPieceMetro: s.slabType === "per-piece" ? parseFloat(String(s.perPieceMetro)) : null,
        perPieceNonMetro: s.slabType === "per-piece" ? parseFloat(String(s.perPieceNonMetro)) : null,
      }));
      commercialSlabs = JSON.stringify(formatted);
    }

    if (type === "mandays") {
      const papm = parseFloat(formData.perAuditorPriceMetro);
      if (isNaN(papm) || papm <= 0) {
        notify("Per-auditor Metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      perAuditorPriceMetro = papm;

      const papnm = parseFloat(formData.perAuditorPriceNonMetro);
      if (isNaN(papnm) || papnm <= 0) {
        notify("Per-auditor Non-metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      perAuditorPriceNonMetro = papnm;
    }

    if (type === "fixed") {
      const fpm = parseFloat(formData.fixedPriceMetro);
      if (isNaN(fpm) || fpm <= 0) {
        notify("Fixed Price Metro must be a valid number greater than 0.", { type: "warning" });
        return null;
      }
      fixedPriceMetro = fpm;

      const fpnm = parseFloat(formData.fixedPriceNonMetro);
      if (isNaN(fpnm) || fpnm <= 0) {
        notify("Fixed Price Non-metro must be a valid number greater than 0.", { type: "warning" });
        return null;
      }
      fixedPriceNonMetro = fpnm;
    }

    if (type === "per-piece") {
      const ppm = parseFloat(formData.perPieceMetro);
      if (isNaN(ppm) || ppm <= 0) {
        notify("Per-piece Metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      perPieceMetro = ppm;

      const ppnm = parseFloat(formData.perPieceNonMetro);
      if (isNaN(ppnm) || ppnm <= 0) {
        notify("Per-piece Non-metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      perPieceNonMetro = ppnm;
    }

    if (type === "min-fixed-per-piece") {
      const fpm = parseFloat(formData.fixedPriceMetro);
      if (isNaN(fpm) || fpm <= 0) {
        notify("Minimum Fixed Metro Price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      fixedPriceMetro = fpm;

      const fpnm = parseFloat(formData.fixedPriceNonMetro);
      if (isNaN(fpnm) || fpnm <= 0) {
        notify("Minimum Fixed Non-metro Price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      fixedPriceNonMetro = fpnm;

      const ppm = parseFloat(formData.perPieceMetro);
      if (isNaN(ppm) || ppm <= 0) {
        notify("Per-piece Metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      perPieceMetro = ppm;

      const ppnm = parseFloat(formData.perPieceNonMetro);
      if (isNaN(ppnm) || ppnm <= 0) {
        notify("Per-piece Non-metro price must be a valid number greater than 0.", {
          type: "warning",
        });
        return null;
      }
      perPieceNonMetro = ppnm;
    }

    return {
      fixedPriceMetro,
      fixedPriceNonMetro,
      perPieceMetro,
      perPieceNonMetro,
      stockThreshold,
      perAuditorPriceMetro,
      perAuditorPriceNonMetro,
      commercialSlabs,
    };
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    const trimmedName = formData.name.trim();
    if (!trimmedName) {
      notify("Brand Name is required.", { type: "warning" });
      return;
    }

    if (!formData.agreementFile && !formData.hasExistingAgreement) {
      notify("Commercial document is mandatory. Please select the document.", {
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
    const pricing = validatePricing(type);
    if (!pricing) return;

    setIsSubmitting(true);
    try {
      const payload = {
        name: trimmedName,
        clientId: numericClientId,
        commercialNo: trimmedCommercialNo,
        commercialType: type,
        fixedPriceMetro: pricing.fixedPriceMetro,
        fixedPriceNonMetro: pricing.fixedPriceNonMetro,
        perPieceMetro: pricing.perPieceMetro,
        perPieceNonMetro: pricing.perPieceNonMetro,
        stockThreshold: pricing.stockThreshold,
        perAuditorPriceMetro: pricing.perAuditorPriceMetro,
        perAuditorPriceNonMetro: pricing.perAuditorPriceNonMetro,
        commercialSlabs: pricing.commercialSlabs,
      };

      const body = buildBrandFormData(payload, formData.agreementFile);

      if (editingBrand) {
        await httpClient(`${apiUrl}/brands/${editingBrand.id}`, {
          method: "PUT",
          body,
        });
        notify(`Brand "${trimmedName}" updated successfully`, { type: "info" });
        setEditingBrand(null);
      } else {
        await httpClient(`${apiUrl}/brands`, {
          method: "POST",
          body,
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

  const handleRenewSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!renewingBrand) return;

    if (!formData.agreementFile) {
      notify("New commercial document is mandatory. Please select the document.", {
        type: "warning",
      });
      return;
    }

    const trimmedCommercialNo = formData.commercialNo.trim();
    if (!trimmedCommercialNo) {
      notify("New Commercial No. is mandatory.", { type: "warning" });
      return;
    }

    const type = formData.commercialType;
    const pricing = validatePricing(type);
    if (!pricing) return;

    setIsSubmitting(true);
    try {
      const payload = {
        commercialNo: trimmedCommercialNo,
        commercialType: type,
        fixedPriceMetro: pricing.fixedPriceMetro,
        fixedPriceNonMetro: pricing.fixedPriceNonMetro,
        perPieceMetro: pricing.perPieceMetro,
        perPieceNonMetro: pricing.perPieceNonMetro,
        stockThreshold: pricing.stockThreshold,
        perAuditorPriceMetro: pricing.perAuditorPriceMetro,
        perAuditorPriceNonMetro: pricing.perAuditorPriceNonMetro,
        commercialSlabs: pricing.commercialSlabs,
      };

      await httpClient(`${apiUrl}/brands/${renewingBrand.id}/renew-commercial`, {
        method: "POST",
        body: buildBrandFormData(payload, formData.agreementFile),
      });

      notify(
        `Commercial renewed for "${renewingBrand.name}". Previous commercial data has been safely archived.`,
        { type: "info" }
      );
      setRenewingBrand(null);
      refetch();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to renew commercial";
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

  const formatCommercialPricing = (target: BrandItem | BrandCommercialHistoryItem) => {
    const brand = ("currentCommercial" in target && target.currentCommercial) ? target.currentCommercial : target;
    const type = brand.commercialType?.toLowerCase();
    const fm = brand.fixedPriceMetro ?? brand.fixedPrice;
    const fn = brand.fixedPriceNonMetro ?? brand.fixedPrice;
    const am = brand.perAuditorPriceMetro ?? brand.perAuditorPrice;
    const an = brand.perAuditorPriceNonMetro ?? brand.perAuditorPrice;
    if (type === "fixed") {
      if (fm == null && fn == null) return "Fixed Price";
      if (fm === fn) return `Fixed Price: ₹${Number(fm).toLocaleString("en-IN")}`;
      return `Fixed: ₹${fm != null ? Number(fm).toLocaleString("en-IN") : "-"} Metro | ₹${fn != null ? Number(fn).toLocaleString("en-IN") : "-"} Non-metro`;
    }
    if (type === "slab") {
      if (brand.commercialSlabs) {
        try {
          const slabs: CommercialSlabItem[] = JSON.parse(brand.commercialSlabs);
          if (Array.isArray(slabs) && slabs.length > 0) {
            return slabs
              .map((s) => {
                const minQ = s.minQty != null ? Number(s.minQty).toLocaleString("en-IN") : "0";
                const maxQ =
                  s.maxQty !== null && s.maxQty !== undefined && s.maxQty !== ""
                    ? Number(s.maxQty).toLocaleString("en-IN")
                    : null;
                const rangeStr = maxQ ? `${minQ}-${maxQ} pcs` : `> ${minQ} pcs`;
                const sfm = s.fixedPriceMetro ?? s.fixedPrice;
                const sfn = s.fixedPriceNonMetro ?? s.fixedPrice;
                const rateStr =
                  s.slabType === "per-piece"
                    ? `₹${s.perPieceMetro ?? "-"} Metro / ₹${s.perPieceNonMetro ?? "-"} Non-metro`
                    : sfm === sfn
                      ? `Fixed ₹${sfm != null ? Number(sfm).toLocaleString("en-IN") : "-"}`
                      : `Fixed ₹${sfm != null ? Number(sfm).toLocaleString("en-IN") : "-"} Metro / ₹${sfn != null ? Number(sfn).toLocaleString("en-IN") : "-"} Non-metro`;
                return `${rangeStr} (${rateStr})`;
              })
              .join("; ");
          }
        } catch {
          // ignore
        }
      }
      return "Slab Pricing";
    }
    if (type === "per-piece") {
      return `Metro: ₹${brand.perPieceMetro ?? "-"} | Non-metro: ₹${brand.perPieceNonMetro ?? "-"}`;
    }
    if (type === "fixed+per-piece") {
      const fixedStr =
        fm != null || fn != null
          ? fm === fn
            ? `Fixed: ₹${Number(fm).toLocaleString("en-IN")}`
            : `Fixed: ₹${fm != null ? Number(fm).toLocaleString("en-IN") : "-"} M / ₹${fn != null ? Number(fn).toLocaleString("en-IN") : "-"} NM`
          : "Fixed";
      const threshStr = brand.stockThreshold != null ? ` (≤ ${brand.stockThreshold.toLocaleString("en-IN")} pcs)` : "";
      return `${fixedStr}${threshStr} + Metro: ₹${brand.perPieceMetro ?? "-"} / Non-metro: ₹${brand.perPieceNonMetro ?? "-"}`;
    }
    if (type === "min-fixed-per-piece") {
      const minStr =
        fm != null || fn != null
          ? fm === fn
            ? `Min Fixed: ₹${Number(fm).toLocaleString("en-IN")}`
            : `Min Fixed: ₹${fm != null ? Number(fm).toLocaleString("en-IN") : "-"} Metro / ₹${fn != null ? Number(fn).toLocaleString("en-IN") : "-"} Non-metro`
          : "Min Fixed";
      return `${minStr} OR Metro: ₹${brand.perPieceMetro ?? "-"} / Non-metro: ₹${brand.perPieceNonMetro ?? "-"}`;
    }
    if (type === "mandays") {
      if (am == null && an == null) return "Mandays";
      if (am === an) return `Mandays: ₹${Number(am).toLocaleString("en-IN")}/auditor`;
      return `Mandays: ₹${am != null ? Number(am).toLocaleString("en-IN") : "-"} Metro | ₹${an != null ? Number(an).toLocaleString("en-IN") : "-"} Non-metro / auditor`;
    }
    return brand.commercialType || "N/A";
  };

  const renderMinFixedPerPieceFields = (idPrefix: string) => (
    <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
      <p className="text-xs font-medium text-foreground">
        Enter guaranteed minimum amounts and per-piece rates for Metro and Non-metro audits. During billing, the higher of the minimum amount or piece-count total is charged per audit.
      </p>
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div className="space-y-1.5">
          <Label htmlFor={`${idPrefix}-min-fixed-metro`} className="text-xs font-semibold">
            Min Fixed Metro (₹) <span className="text-destructive">*</span>
          </Label>
          <Input
            id={`${idPrefix}-min-fixed-metro`}
            type="number"
            step="0.01"
            min="0.01"
            placeholder="e.g. 5000"
            value={formData.fixedPriceMetro}
            onChange={(e) => setFormData({ ...formData, fixedPriceMetro: e.target.value })}
            required
          />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor={`${idPrefix}-min-fixed-non-metro`} className="text-xs font-semibold">
            Min Fixed Non-metro (₹) <span className="text-destructive">*</span>
          </Label>
          <Input
            id={`${idPrefix}-min-fixed-non-metro`}
            type="number"
            step="0.01"
            min="0.01"
            placeholder="e.g. 6000"
            value={formData.fixedPriceNonMetro}
            onChange={(e) => setFormData({ ...formData, fixedPriceNonMetro: e.target.value })}
            required
          />
        </div>
      </div>
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div className="space-y-1.5">
          <Label htmlFor={`${idPrefix}-min-per-piece-metro`} className="text-xs font-semibold">
            Per-piece Metro (₹) <span className="text-destructive">*</span>
          </Label>
          <Input
            id={`${idPrefix}-min-per-piece-metro`}
            type="number"
            step="0.01"
            min="0.01"
            placeholder="e.g. 0.80"
            value={formData.perPieceMetro}
            onChange={(e) => setFormData({ ...formData, perPieceMetro: e.target.value })}
            required
          />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor={`${idPrefix}-min-per-piece-non-metro`} className="text-xs font-semibold">
            Per-piece Non-metro (₹) <span className="text-destructive">*</span>
          </Label>
          <Input
            id={`${idPrefix}-min-per-piece-non-metro`}
            type="number"
            step="0.01"
            min="0.01"
            placeholder="e.g. 1.10"
            value={formData.perPieceNonMetro}
            onChange={(e) => setFormData({ ...formData, perPieceNonMetro: e.target.value })}
            required
          />
        </div>
      </div>
    </div>
  );

  const renderSlabBuilder = (idPrefix: string) => (
    <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
      <div className="flex items-center justify-between">
        <div>
          <p className="text-xs font-semibold text-foreground">
            Quantity Slabs (Physical Stock SOH)
          </p>
          <p className="text-[11px] text-muted-foreground">
            Audit price depends on the physical stock slab (e.g. fixed or per-piece).
          </p>
        </div>
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={handleAddSlab}
          className="h-7 text-xs px-2 gap-1 border-primary/40 text-primary hover:bg-primary/10"
        >
          <Plus className="w-3.5 h-3.5" />
          Add Slab
        </Button>
      </div>

      <div className="space-y-3">
        {formData.commercialSlabs.map((slab, idx) => (
          <div
            key={idx}
            className="p-3 rounded-md border bg-card/60 dark:bg-card/40 space-y-2.5 relative"
          >
            <div className="flex items-center justify-between border-b pb-1.5">
              <span className="text-xs font-semibold text-foreground flex items-center gap-1.5">
                <Badge variant="secondary" className="text-[10px] h-5 px-1.5">
                  Slab #{idx + 1}
                </Badge>
                <span className="text-muted-foreground text-[11px]">
                  {slab.maxQty !== "" && slab.maxQty !== null && slab.maxQty !== undefined
                    ? `${slab.minQty || 0} to ${slab.maxQty} pieces`
                    : `Above ${slab.minQty || 0} pieces`}
                </span>
              </span>
              {formData.commercialSlabs.length > 1 && (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="h-6 w-6 text-destructive hover:text-destructive/80"
                  onClick={() => handleRemoveSlab(idx)}
                  title="Remove slab"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </Button>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              <div className="space-y-1">
                <Label htmlFor={`${idPrefix}-slab-min-${idx}`} className="text-[11px] font-semibold">
                  Min Qty <span className="text-destructive">*</span>
                </Label>
                <Input
                  id={`${idPrefix}-slab-min-${idx}`}
                  type="number"
                  min="0"
                  placeholder="e.g. 0"
                  value={slab.minQty}
                  onChange={(e) => handleUpdateSlab(idx, { minQty: e.target.value })}
                  required
                  className="h-8 text-xs"
                />
              </div>

              <div className="space-y-1">
                <Label htmlFor={`${idPrefix}-slab-max-${idx}`} className="text-[11px] font-semibold">
                  Max Qty
                </Label>
                <Input
                  id={`${idPrefix}-slab-max-${idx}`}
                  type="number"
                  min="0"
                  placeholder="Blank for above"
                  value={slab.maxQty ?? ""}
                  onChange={(e) => handleUpdateSlab(idx, { maxQty: e.target.value })}
                  className="h-8 text-xs"
                />
                <p className="text-[10px] text-muted-foreground">Blank = unbounded (above min)</p>
              </div>

              <div className="space-y-1">
                <Label htmlFor={`${idPrefix}-slab-type-${idx}`} className="text-[11px] font-semibold">
                  Rate Type <span className="text-destructive">*</span>
                </Label>
                <select
                  id={`${idPrefix}-slab-type-${idx}`}
                  className="flex h-8 w-full rounded-md border border-input bg-transparent px-2.5 py-1 text-xs shadow-sm transition-colors focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
                  value={slab.slabType}
                  onChange={(e) =>
                    handleUpdateSlab(idx, {
                      slabType: e.target.value as CommercialSlabItem["slabType"],
                    })
                  }
                >
                  <option value="fixed">Fixed Price (₹)</option>
                  <option value="per-piece">Per-Piece Rate (₹)</option>
                </select>
              </div>
            </div>

            {/* Pricing fields for this slab */}
            {slab.slabType === "fixed" ? (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-1">
                <div className="space-y-1">
                  <Label htmlFor={`${idPrefix}-slab-fixed-metro-${idx}`} className="text-[11px] font-semibold">
                    Fixed Metro Price (₹) <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id={`${idPrefix}-slab-fixed-metro-${idx}`}
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="e.g. 5000"
                    value={slab.fixedPriceMetro ?? ""}
                    onChange={(e) => handleUpdateSlab(idx, { fixedPriceMetro: e.target.value })}
                    required
                    className="h-8 text-xs"
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor={`${idPrefix}-slab-fixed-non-metro-${idx}`} className="text-[11px] font-semibold">
                    Fixed Non-Metro Price (₹) <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id={`${idPrefix}-slab-fixed-non-metro-${idx}`}
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="e.g. 6000"
                    value={slab.fixedPriceNonMetro ?? ""}
                    onChange={(e) => handleUpdateSlab(idx, { fixedPriceNonMetro: e.target.value })}
                    required
                    className="h-8 text-xs"
                  />
                </div>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-1">
                <div className="space-y-1">
                  <Label htmlFor={`${idPrefix}-slab-metro-${idx}`} className="text-[11px] font-semibold">
                    Metro Rate (₹ / piece) <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id={`${idPrefix}-slab-metro-${idx}`}
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="e.g. 80"
                    value={slab.perPieceMetro ?? ""}
                    onChange={(e) => handleUpdateSlab(idx, { perPieceMetro: e.target.value })}
                    required
                    className="h-8 text-xs"
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor={`${idPrefix}-slab-non-metro-${idx}`} className="text-[11px] font-semibold">
                    Non-Metro Rate (₹ / piece) <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id={`${idPrefix}-slab-non-metro-${idx}`}
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="e.g. 100"
                    value={slab.perPieceNonMetro ?? ""}
                    onChange={(e) => handleUpdateSlab(idx, { perPieceNonMetro: e.target.value })}
                    required
                    className="h-8 text-xs"
                  />
                </div>
              </div>
            )}
          </div>
        ))}
      </div>
    </div>
  );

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
                <TableHead className="w-44 text-right">Actions</TableHead>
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
                brands.map((brand) => {
                  const comm = brand.currentCommercial || brand;
                  return (
                    <TableRow key={brand.id}>
                      <TableCell className="text-muted-foreground font-mono text-xs">
                        #{brand.id}
                      </TableCell>
                      <TableCell className="font-semibold">{brand.name}</TableCell>
                      <TableCell className="font-mono text-xs">
                        {comm.commercialNo || <span className="text-muted-foreground italic">None</span>}
                      </TableCell>
                      <TableCell>
                        {comm.commercialType ? (
                          <Badge variant="outline" className="text-xs font-normal">
                            {formatCommercialTypeLabel(comm.commercialType)}
                          </Badge>
                        ) : (
                          <span className="text-muted-foreground text-xs italic">N/A</span>
                        )}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground font-medium">
                        {formatCommercialPricing(brand)}
                      </TableCell>
                      <TableCell>
                        {comm.commercialAgreementUrl ? (
                          <a
                            href={comm.commercialAgreementUrl}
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
                          size="sm"
                          variant="outline"
                          className="h-8 px-2 text-xs gap-1 border-primary/40 text-primary hover:bg-primary/10"
                          onClick={() => handleOpenRenew(brand)}
                          title="Renew Commercial Agreement"
                        >
                          <RefreshCw className="w-3.5 h-3.5" />
                          <span>Renew</span>
                        </Button>
                        <Button
                          size="icon"
                          variant="ghost"
                          className="h-8 w-8 text-muted-foreground hover:text-foreground"
                          onClick={() => handleOpenHistory(brand)}
                          title="View Commercial History"
                        >
                          <History className="w-3.5 h-3.5" />
                        </Button>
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
                );
              })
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
                  Upload commercial document (PDF only, up to 5 MB).
                </p>

                <div className="flex items-center gap-3 mt-2">
                  <input
                    ref={fileInputRef}
                    id="commercial-agreement"
                    type="file"
                    accept=".pdf,application/pdf"
                    onChange={handleFileSelect}
                    className="hidden"
                  />
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={isSubmitting}
                    onClick={() => fileInputRef.current?.click()}
                    className="h-8 text-xs"
                  >
                    <Upload className="w-3.5 h-3.5 mr-1.5" />
                    {formData.agreementFile || formData.hasExistingAgreement ? "Replace Document" : "Select Agreement"}
                  </Button>
                  {(formData.agreementFile || formData.hasExistingAgreement) && (
                    <span className="text-xs text-emerald-600 flex items-center gap-1 font-medium truncate max-w-[260px]">
                      <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
                      {formData.agreementFileName || "Document attached"}
                    </span>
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
                    className="flex h-9 w-full rounded-md border border-input bg-transparent px-3 py-1 text-xs shadow-sm transition-colors focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
                    value={formData.commercialType}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        commercialType: e.target.value as BrandFormData["commercialType"],
                      })
                    }
                    required
                  >
                    <option value="fixed">Fixed</option>
                    <option value="per-piece">Per-piece</option>
                    <option value="min-fixed-per-piece">Min Fixed / Per-piece</option>
                    <option value="slab">Slab</option>
                    <option value="mandays">Mandays</option>
                  </select>
                </div>
              </div>

              {/* Dynamic Pricing Fields Based on Commercial Type */}
              {formData.commercialType === "fixed" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    Enter flat fixed price per audit for Metro and Non-metro locations.
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="fixed-price-metro" className="text-xs font-semibold">
                        Fixed Price Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="fixed-price-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 15000"
                        value={formData.fixedPriceMetro}
                        onChange={(e) => setFormData({ ...formData, fixedPriceMetro: e.target.value })}
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="fixed-price-non-metro" className="text-xs font-semibold">
                        Fixed Price Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="fixed-price-non-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 18000"
                        value={formData.fixedPriceNonMetro}
                        onChange={(e) =>
                          setFormData({ ...formData, fixedPriceNonMetro: e.target.value })
                        }
                        required
                      />
                    </div>
                  </div>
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

              {formData.commercialType === "min-fixed-per-piece" &&
                renderMinFixedPerPieceFields("create")}

              {formData.commercialType === "slab" && renderSlabBuilder("create")}

              {formData.commercialType === "mandays" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    Billing rate charged per auditor per day for Metro and Non-metro audits.
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="per-auditor-price-metro" className="text-xs font-semibold">
                        Per-auditor Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="per-auditor-price-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 1500"
                        value={formData.perAuditorPriceMetro}
                        onChange={(e) =>
                          setFormData({ ...formData, perAuditorPriceMetro: e.target.value })
                        }
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="per-auditor-price-non-metro" className="text-xs font-semibold">
                        Per-auditor Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="per-auditor-price-non-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 1800"
                        value={formData.perAuditorPriceNonMetro}
                        onChange={(e) =>
                          setFormData({ ...formData, perAuditorPriceNonMetro: e.target.value })
                        }
                        required
                      />
                    </div>
                  </div>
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
                <Button type="submit" size="sm" disabled={isSubmitting}>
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

        {/* Renew Commercial Dialog */}
        <Dialog
          open={!!renewingBrand}
          onOpenChange={(open) => {
            if (!open) {
              setRenewingBrand(null);
            }
          }}
        >
          <DialogContent className="sm:max-w-xl max-h-[90vh] overflow-y-auto">
            <DialogHeader>
              <DialogTitle className="text-lg font-semibold flex items-center gap-2">
                <RefreshCw className="w-5 h-5 text-primary" />
                Renew Commercial: {renewingBrand?.name}
              </DialogTitle>
              <DialogDescription className="text-xs text-muted-foreground">
                Set up updated commercial terms and upload a new agreement document for this brand.
              </DialogDescription>
            </DialogHeader>

            {/* Informational Alert confirming current commercial data is saved */}
            <div className="p-3 rounded-lg border border-blue-500/30 bg-blue-500/10 text-xs text-blue-900 dark:text-blue-200 flex items-start gap-2.5">
              <AlertCircle className="w-4 h-4 text-blue-600 dark:text-blue-400 shrink-0 mt-0.5" />
              <div className="space-y-1">
                <p className="font-semibold">All current commercial data will be saved</p>
                <p className="text-[11px] leading-relaxed text-blue-800 dark:text-blue-300">
                  When you renew, the current commercial document (No.{" "}
                  <span className="font-mono font-medium">{renewingBrand?.commercialNo || "N/A"}</span>),
                  commercial type ({renewingBrand?.commercialType || "N/A"}), and pricing terms will be safely
                  archived into the Commercial History before the new terms take effect.
                </p>
              </div>
            </div>

            <form onSubmit={handleRenewSubmit} className="space-y-4 pt-1">
              {/* Commercial Document Upload */}
              <div className="space-y-1.5 p-3 rounded-lg border border-dashed border-border bg-muted/20">
                <Label htmlFor="renew-commercial-agreement" className="text-xs font-semibold block">
                  New Commercial Document <span className="text-destructive">*</span>
                </Label>
                <p className="text-[11px] text-muted-foreground">
                  Upload the newly signed commercial document (PDF only, up to 5 MB).
                </p>

                <div className="flex items-center gap-3 mt-2">
                  <input
                    ref={fileInputRef}
                    id="renew-commercial-agreement"
                    type="file"
                    accept=".pdf,application/pdf"
                    onChange={handleFileSelect}
                    className="hidden"
                  />
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={isSubmitting}
                    onClick={() => fileInputRef.current?.click()}
                    className="h-8 text-xs"
                  >
                    <Upload className="w-3.5 h-3.5 mr-1.5" />
                    {formData.agreementFile ? "Replace Document" : "Select New Agreement"}
                  </Button>
                  {formData.agreementFile && (
                    <span className="text-xs text-emerald-600 flex items-center gap-1 font-medium truncate max-w-[260px]">
                      <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
                      {formData.agreementFileName || "Document attached"}
                    </span>
                  )}
                </div>
              </div>

              {/* Commercial No. & Commercial Type */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div className="space-y-1.5">
                  <Label htmlFor="renew-commercial-no" className="text-xs font-semibold">
                    New Commercial No. <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="renew-commercial-no"
                    placeholder="e.g. COMM-2027-001"
                    value={formData.commercialNo}
                    onChange={(e) => setFormData({ ...formData, commercialNo: e.target.value })}
                    required
                  />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="renew-commercial-type" className="text-xs font-semibold">
                    Commercial Type <span className="text-destructive">*</span>
                  </Label>
                  <select
                    id="renew-commercial-type"
                    className="flex h-9 w-full rounded-md border border-input bg-transparent px-3 py-1 text-xs shadow-sm transition-colors focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
                    value={formData.commercialType}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        commercialType: e.target.value as BrandFormData["commercialType"],
                      })
                    }
                    required
                  >
                    <option value="fixed">Fixed</option>
                    <option value="per-piece">Per-piece</option>
                    <option value="min-fixed-per-piece">Min Fixed / Per-piece</option>
                    <option value="slab">Slab</option>
                    <option value="mandays">Mandays</option>
                  </select>
                </div>
              </div>

              {/* Dynamic Pricing Fields */}
              {formData.commercialType === "fixed" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    Enter new flat fixed price per audit for Metro and Non-metro locations.
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="renew-fixed-price-metro" className="text-xs font-semibold">
                        Fixed Price Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="renew-fixed-price-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 15000"
                        value={formData.fixedPriceMetro}
                        onChange={(e) => setFormData({ ...formData, fixedPriceMetro: e.target.value })}
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="renew-fixed-price-non-metro" className="text-xs font-semibold">
                        Fixed Price Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="renew-fixed-price-non-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 18000"
                        value={formData.fixedPriceNonMetro}
                        onChange={(e) =>
                          setFormData({ ...formData, fixedPriceNonMetro: e.target.value })
                        }
                        required
                      />
                    </div>
                  </div>
                </div>
              )}

              {formData.commercialType === "per-piece" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    Enter price per stock item counted by auditors. Metro and non-metro rates will be applied based on audit city.
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="renew-per-piece-metro" className="text-xs font-semibold">
                        Per-piece Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="renew-per-piece-metro"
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
                      <Label htmlFor="renew-per-piece-non-metro" className="text-xs font-semibold">
                        Per-piece Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="renew-per-piece-non-metro"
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

              {formData.commercialType === "slab" && renderSlabBuilder("renew")}

              {formData.commercialType === "min-fixed-per-piece" &&
                renderMinFixedPerPieceFields("renew")}

              {formData.commercialType === "mandays" && (
                <div className="p-3 bg-secondary/30 rounded-lg space-y-3 border">
                  <p className="text-xs font-medium text-foreground">
                    New billing rate charged per auditor per day for Metro and Non-metro audits.
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1.5">
                      <Label htmlFor="renew-per-auditor-price-metro" className="text-xs font-semibold">
                        Per-auditor Metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="renew-per-auditor-price-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 1500"
                        value={formData.perAuditorPriceMetro}
                        onChange={(e) =>
                          setFormData({ ...formData, perAuditorPriceMetro: e.target.value })
                        }
                        required
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="renew-per-auditor-price-non-metro" className="text-xs font-semibold">
                        Per-auditor Non-metro (₹) <span className="text-destructive">*</span>
                      </Label>
                      <Input
                        id="renew-per-auditor-price-non-metro"
                        type="number"
                        step="0.01"
                        min="0.01"
                        placeholder="e.g. 1800"
                        value={formData.perAuditorPriceNonMetro}
                        onChange={(e) =>
                          setFormData({ ...formData, perAuditorPriceNonMetro: e.target.value })
                        }
                        required
                      />
                    </div>
                  </div>
                </div>
              )}

              <DialogFooter className="pt-3 border-t">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setRenewingBrand(null)}
                  disabled={isSubmitting}
                >
                  Cancel
                </Button>
                <Button type="submit" size="sm" disabled={isSubmitting}>
                  {isSubmitting ? (
                    <>
                      <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                      Renewing...
                    </>
                  ) : (
                    "Save & Renew Commercial"
                  )}
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>

        {/* Commercial History Dialog */}
        <Dialog
          open={!!historyBrand}
          onOpenChange={(open) => {
            if (!open) {
              setHistoryBrand(null);
            }
          }}
        >
          <DialogContent className="sm:max-w-2xl max-h-[85vh] overflow-y-auto">
            <DialogHeader>
              <DialogTitle className="text-lg font-semibold flex items-center gap-2">
                <History className="w-5 h-5 text-primary" />
                Previous Commercial History: {historyBrand?.name}
              </DialogTitle>
              <DialogDescription className="text-xs text-muted-foreground">
                All previously archived commercial terms and documents for this brand.
              </DialogDescription>
            </DialogHeader>

            <div className="py-2">
              {isLoadingHistory ? (
                <div className="py-12 text-center text-xs text-muted-foreground flex flex-col items-center gap-2">
                  <Loader2 className="w-5 h-5 animate-spin text-primary" />
                  <span>Loading commercial history...</span>
                </div>
              ) : historyList.length === 0 ? (
                <div className="py-10 text-center text-xs text-muted-foreground">
                  <History className="w-8 h-8 text-muted-foreground/40 mx-auto mb-2" />
                  <p className="font-medium text-foreground">No previous commercial data found</p>
                  <p className="mt-0.5">
                    When you renew commercial terms for this brand, previous versions will appear here.
                  </p>
                </div>
              ) : (
                <div className="space-y-3">
                  {historyList.map((item) => (
                    <Card key={item.id} className="border bg-card">
                      <CardHeader className="py-2.5 px-4 bg-muted/20 border-b flex flex-row items-center justify-between">
                        <div className="flex items-center gap-2 text-xs font-semibold text-foreground">
                          <span className="font-mono">#{item.id}</span>
                          <span className="text-muted-foreground">•</span>
                          <span>Commercial No:</span>
                          <span className="font-mono text-primary font-bold">
                            {item.commercialNo || "N/A"}
                          </span>
                        </div>
                        <div className="flex items-center gap-3 text-[11px] text-muted-foreground">
                          <span className="flex items-center gap-1">
                            <User className="w-3.5 h-3.5 text-primary" />
                            <span>
                              Created by:{" "}
                              <strong className="text-foreground font-semibold">
                                {item.createdByPm?.name ||
                                  item.createdByPm?.email ||
                                  item.createdByBh?.name ||
                                  item.createdByBh?.email ||
                                  "PM"}
                              </strong>
                            </span>
                          </span>
                          <span className="flex items-center gap-1">
                            <Clock className="w-3 h-3" />
                            {item.commercialCreatedAt
                              ? format(new Date(item.commercialCreatedAt), "dd MMM yyyy")
                              : "-"}
                          </span>
                        </div>
                      </CardHeader>
                      <CardContent className="p-3 text-xs space-y-2">
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                          <div>
                            <span className="text-muted-foreground block text-[11px]">Commercial Type</span>
                            <Badge variant="outline" className="text-[11px] mt-0.5">
                              {formatCommercialTypeLabel(item.commercialType || "N/A")}
                            </Badge>
                          </div>
                          <div>
                            <span className="text-muted-foreground block text-[11px]">Pricing Terms</span>
                            <span className="font-medium text-foreground text-xs mt-0.5 block">
                              {formatCommercialPricing(item)}
                            </span>
                          </div>
                        </div>

                        {item.commercialAgreementUrl && (
                          <div className="pt-2 border-t mt-2 flex items-center justify-between">
                            <span className="text-muted-foreground text-[11px]">Archived Document</span>
                            <a
                              href={item.commercialAgreementUrl}
                              target="_blank"
                              rel="noreferrer"
                              className="inline-flex items-center gap-1.5 text-xs text-primary hover:underline font-medium"
                            >
                              <FileText className="w-3.5 h-3.5" />
                              <span>View Agreement</span>
                              <ExternalLink className="w-3 h-3 text-muted-foreground" />
                            </a>
                          </div>
                        )}
                      </CardContent>
                    </Card>
                  ))}
                </div>
              )}
            </div>

            <DialogFooter className="pt-2 border-t">
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setHistoryBrand(null)}
              >
                Close
              </Button>
            </DialogFooter>
          </DialogContent>
        </Dialog>
      </CardContent>
    </Card>
  );
};

export default BrandManager;
