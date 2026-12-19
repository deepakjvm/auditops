import { Brand, Store, AuditDetailResponse } from "@/app/types";

export interface CommercialSlabItem {
  minQty: number | string;
  maxQty?: number | string | null;
  slabType: "fixed" | "per-piece";
  fixedPrice?: number | string | null;
  fixedPriceMetro?: number | string | null;
  fixedPriceNonMetro?: number | string | null;
  perPieceMetro?: number | string | null;
  perPieceNonMetro?: number | string | null;
}

function resolveFixedPrice(
  comm: {
    fixedPrice?: number | null;
    fixedPriceMetro?: number | null;
    fixedPriceNonMetro?: number | null;
  },
  isMetro: boolean,
): number | null {
  const primary = isMetro ? comm.fixedPriceMetro : comm.fixedPriceNonMetro;
  if (primary != null) return Number(primary);
  if (comm.fixedPrice != null) return Number(comm.fixedPrice);
  const fallback = isMetro ? comm.fixedPriceNonMetro : comm.fixedPriceMetro;
  return fallback != null ? Number(fallback) : null;
}

function resolvePerAuditorPrice(
  comm: {
    perAuditorPrice?: number | null;
    perAuditorPriceMetro?: number | null;
    perAuditorPriceNonMetro?: number | null;
  },
  isMetro: boolean,
): number | null {
  const primary = isMetro ? comm.perAuditorPriceMetro : comm.perAuditorPriceNonMetro;
  if (primary != null) return Number(primary);
  if (comm.perAuditorPrice != null) return Number(comm.perAuditorPrice);
  const fallback = isMetro ? comm.perAuditorPriceNonMetro : comm.perAuditorPriceMetro;
  return fallback != null ? Number(fallback) : null;
}

function resolveSlabFixedPrice(slab: CommercialSlabItem, isMetro: boolean): number {
  const primary = isMetro ? slab.fixedPriceMetro : slab.fixedPriceNonMetro;
  if (primary != null && primary !== "") return Number(primary) || 0;
  if (slab.fixedPrice != null && slab.fixedPrice !== "") return Number(slab.fixedPrice) || 0;
  const fallback = isMetro ? slab.fixedPriceNonMetro : slab.fixedPriceMetro;
  return fallback != null && fallback !== "" ? Number(fallback) || 0 : 0;
}

export interface ClientBillingCalculation {
  commercialType: string;
  isConfigured: boolean;
  amount: number | null;
  baseQuantity: number | null;
  quantityType: "physical" | "soh" | "none";
  rate: number | null;
  isMetro: boolean;
  slabApplied?: {
    minQty: number;
    maxQty?: number | null;
    slabType: "fixed" | "per-piece";
    fixedPrice?: number | null;
    rate?: number | null;
  } | null;
  mandays?: number | null;
  formulaDescription: string;
  explanation: string;
}

export function formatCommercialTypeLabel(type?: string | null): string {
  if (!type) return "Not Configured";
  switch (type.toLowerCase()) {
    case "fixed":
      return "Fixed";
    case "per-piece":
    case "perpiece":
      return "Per-Piece";
    case "fixed+per-piece":
      return "Fixed + Per-Piece";
    case "min-fixed-per-piece":
      return "Min Fixed / Per-Piece";
    case "slab":
      return "Slab";
    case "mandays":
      return "Mandays";
    default:
      return type;
  }
}

export function requiresPhysicalStock(
  commercialType?: string | null,
  _commercialSlabs?: string | null,
): boolean {
  const commType = commercialType?.trim().toLowerCase() || "";
  return (
    commType === "per-piece" ||
    commType === "perpiece" ||
    commType === "fixed+per-piece" ||
    commType === "min-fixed-per-piece" ||
    commType === "slab"
  );
}

export function calculateClientBilling(
  brand?: Brand | null,
  _store?: Store | null,
  audit?: Partial<AuditDetailResponse> | null,
): ClientBillingCalculation {
  const isMetro = Boolean(audit?.isMetro);
  const comm = audit?.auditCommercial || brand?.currentCommercial || brand;

  if (!comm || !comm.commercialType || !comm.commercialType.trim()) {
    return {
      commercialType: "N/A",
      isConfigured: false,
      amount: null,
      baseQuantity: null,
      quantityType: "none",
      rate: null,
      isMetro,
      formulaDescription: "No commercial terms configured for this brand.",
      explanation:
        "Please configure commercial terms for this brand under the client management page to see client billing amount.",
    };
  }

  const commType = comm.commercialType.trim().toLowerCase();
  const physicalQty =
    audit?.physicalStockQty != null
      ? Number(audit.physicalStockQty)
      : audit?.completed?.physicalStockQty != null
        ? Number(audit.completed.physicalStockQty)
        : null;

  const hasPhysical = physicalQty != null;
  const baseQuantity = hasPhysical ? physicalQty : null;
  const quantityType: "physical" | "soh" | "none" = hasPhysical
    ? "physical"
    : "none";

  switch (commType) {
    case "fixed": {
      const fixed = resolveFixedPrice(comm, isMetro);
      if (fixed == null) {
        return {
          commercialType: "fixed",
          isConfigured: false,
          amount: null,
          baseQuantity: null,
          quantityType: "none",
          rate: null,
          isMetro,
          formulaDescription: "Fixed price not set",
          explanation:
            "Fixed price commercial is set for this brand, but the price amount is missing.",
        };
      }
      return {
        commercialType: "fixed",
        isConfigured: true,
        amount: fixed,
        baseQuantity: null,
        quantityType: "none",
        rate: fixed,
        isMetro,
        formulaDescription: `Fixed price (${isMetro ? "Metro" : "Non-Metro"}): ₹${fixed.toLocaleString("en-IN")}`,
        explanation: `Fixed fee billed to the client based on ${isMetro ? "Metro" : "Non-Metro"} classification.`,
      };
    }

    case "per-piece":
    case "perpiece":
    case "fixed+per-piece": {
      if (baseQuantity == null) {
        return {
          commercialType: commType,
          isConfigured: true,
          amount: null,
          baseQuantity: null,
          quantityType: "none",
          rate: null,
          isMetro,
          formulaDescription: "Physical stock quantity missing",
          explanation:
            "Physical stock quantity is required for quantity-based commercial billing.",
        };
      }
      const rate = isMetro
        ? comm.perPieceMetro != null
          ? Number(comm.perPieceMetro)
          : null
        : comm.perPieceNonMetro != null
          ? Number(comm.perPieceNonMetro)
          : null;

      if (rate == null) {
        return {
          commercialType: commType,
          isConfigured: false,
          amount: null,
          baseQuantity,
          quantityType,
          rate: null,
          isMetro,
          formulaDescription: "Per-piece rates not configured",
          explanation: `Per-piece pricing is set, but ${isMetro ? "Metro" : "Non-Metro"} rate is not configured.`,
        };
      }

      const threshold =
        comm.stockThreshold != null ? Number(comm.stockThreshold) : null;
      const baseFixed = resolveFixedPrice(comm, isMetro);

      if (
        threshold != null &&
        threshold > 0 &&
        baseFixed != null &&
        baseFixed > 0
      ) {
        if (baseQuantity <= threshold) {
          return {
            commercialType: commType,
            isConfigured: true,
            amount: baseFixed,
            baseQuantity,
            quantityType,
            rate,
            isMetro,
            formulaDescription: `Base price ₹${baseFixed.toLocaleString("en-IN")} (Qty ≤ ${threshold.toLocaleString("en-IN")} pcs)`,
            explanation: `Counted ${baseQuantity.toLocaleString("en-IN")} pieces (Physical Stock) falls within base threshold of ${threshold.toLocaleString("en-IN")} pcs.`,
          };
        } else {
          const excess = baseQuantity - threshold;
          const excessAmount = excess * rate;
          const total = baseFixed + excessAmount;
          return {
            commercialType: commType,
            isConfigured: true,
            amount: total,
            baseQuantity,
            quantityType,
            rate,
            isMetro,
            formulaDescription: `Base ₹${baseFixed.toLocaleString("en-IN")} + (${excess.toLocaleString("en-IN")} excess pcs × ₹${rate}) = ₹${total.toLocaleString("en-IN")}`,
            explanation: `Fixed base of ₹${baseFixed.toLocaleString("en-IN")} covers first ${threshold.toLocaleString("en-IN")} pcs; additional ${excess.toLocaleString("en-IN")} pieces billed at ${isMetro ? "Metro" : "Non-Metro"} rate of ₹${rate}/piece.`,
          };
        }
      }

      const total = baseQuantity * rate;
      return {
        commercialType: commType,
        isConfigured: true,
        amount: total,
        baseQuantity,
        quantityType,
        rate,
        isMetro,
        formulaDescription: `${baseQuantity.toLocaleString("en-IN")} pcs × ₹${rate} / piece (${isMetro ? "Metro" : "Non-Metro"})`,
        explanation: `Calculated from Physical Stock Count (${baseQuantity.toLocaleString("en-IN")} pieces) at ${isMetro ? "Metro" : "Non-Metro"} rate of ₹${rate} per piece.`,
      };
    }

    case "min-fixed-per-piece": {
      if (baseQuantity == null) {
        return {
          commercialType: commType,
          isConfigured: true,
          amount: null,
          baseQuantity: null,
          quantityType: "none",
          rate: null,
          isMetro,
          formulaDescription: "Physical stock quantity missing",
          explanation:
            "Physical stock quantity is required for min-fixed / per-piece commercial billing.",
        };
      }
      const fixedMin = resolveFixedPrice(comm, isMetro);
      const rate = isMetro
        ? comm.perPieceMetro != null
          ? Number(comm.perPieceMetro)
          : null
        : comm.perPieceNonMetro != null
          ? Number(comm.perPieceNonMetro)
          : null;

      if (fixedMin == null || rate == null) {
        return {
          commercialType: commType,
          isConfigured: false,
          amount: null,
          baseQuantity,
          quantityType,
          rate: null,
          isMetro,
          formulaDescription: "Minimum fixed or per-piece rates not configured",
          explanation: `Min fixed / per-piece pricing requires both minimum fixed amount and ${isMetro ? "Metro" : "Non-Metro"} per-piece rate.`,
        };
      }

      const perPieceTotal = Math.round(baseQuantity * rate * 100) / 100;
      const roundedMin = Math.round(fixedMin * 100) / 100;
      const perPieceWins = perPieceTotal > roundedMin;
      const total = perPieceWins ? perPieceTotal : roundedMin;
      const appliedRate = perPieceWins ? rate : roundedMin;

      return {
        commercialType: commType,
        isConfigured: true,
        amount: total,
        baseQuantity,
        quantityType,
        rate: appliedRate,
        isMetro,
        formulaDescription: perPieceWins
          ? `${baseQuantity.toLocaleString("en-IN")} pcs × ₹${rate} (${isMetro ? "Metro" : "Non-Metro"}) = ₹${perPieceTotal.toLocaleString("en-IN")} > Min ₹${roundedMin.toLocaleString("en-IN")}`
          : `Minimum ₹${roundedMin.toLocaleString("en-IN")} applied (${baseQuantity.toLocaleString("en-IN")} pcs × ₹${rate} = ₹${perPieceTotal.toLocaleString("en-IN")})`,
        explanation: perPieceWins
          ? `Per-piece amount (₹${perPieceTotal.toLocaleString("en-IN")} at ${isMetro ? "Metro" : "Non-Metro"} rate ₹${rate}/pc) exceeds minimum fixed amount of ₹${roundedMin.toLocaleString("en-IN")}.`
          : `Minimum fixed amount of ₹${roundedMin.toLocaleString("en-IN")} exceeds per-piece total (₹${perPieceTotal.toLocaleString("en-IN")} for ${baseQuantity.toLocaleString("en-IN")} pcs at ₹${rate}/pc).`,
      };
    }

    case "slab": {
      if (baseQuantity == null) {
        return {
          commercialType: "slab",
          isConfigured: true,
          amount: null,
          baseQuantity: null,
          quantityType: "none",
          rate: null,
          isMetro,
          formulaDescription: "Physical stock quantity missing",
          explanation:
            "Physical stock quantity is required for slab-based commercial billing.",
        };
      }
      if (!comm.commercialSlabs) {
        return {
          commercialType: "slab",
          isConfigured: false,
          amount: null,
          baseQuantity,
          quantityType,
          rate: null,
          isMetro,
          formulaDescription: "Quantity slabs not configured",
          explanation:
            "Slab commercial pricing is selected, but no quantity slabs have been created for this brand.",
        };
      }

      try {
        const slabs: CommercialSlabItem[] = JSON.parse(comm.commercialSlabs);
        if (!Array.isArray(slabs) || slabs.length === 0) {
          throw new Error("Empty slabs");
        }

        const matched =
          slabs.find((s) => {
            const min = Number(s.minQty) || 0;
            const max =
              s.maxQty != null && s.maxQty !== "" ? Number(s.maxQty) : Infinity;
            return baseQuantity >= min && baseQuantity <= max;
          }) || slabs[slabs.length - 1];

        const minQ = Number(matched.minQty) || 0;
        const maxQStr =
          matched.maxQty != null && matched.maxQty !== ""
            ? `${matched.maxQty} pcs`
            : "above";

        if (matched.slabType === "fixed") {
          const price = resolveSlabFixedPrice(matched, isMetro);
          return {
            commercialType: "slab",
            isConfigured: true,
            amount: price,
            baseQuantity,
            quantityType,
            rate: price,
            isMetro,
            slabApplied: {
              minQty: minQ,
              maxQty:
                matched.maxQty != null && matched.maxQty !== ""
                  ? Number(matched.maxQty)
                  : null,
              slabType: "fixed",
              fixedPrice: price,
            },
            formulaDescription: `Slab [${minQ} to ${maxQStr}]: Flat ₹${price.toLocaleString("en-IN")} (${isMetro ? "Metro" : "Non-Metro"})`,
            explanation: `Quantity (${baseQuantity.toLocaleString("en-IN")} pcs from Physical Stock) falls in slab ${minQ} to ${maxQStr} with fixed ${isMetro ? "Metro" : "Non-Metro"} price.`,
          };
        } else {
          const rate = isMetro
            ? Number(matched.perPieceMetro) || 0
            : Number(matched.perPieceNonMetro) || 0;
          const total = baseQuantity * rate;
          return {
            commercialType: "slab",
            isConfigured: true,
            amount: total,
            baseQuantity,
            quantityType,
            rate,
            isMetro,
            slabApplied: {
              minQty: minQ,
              maxQty:
                matched.maxQty != null && matched.maxQty !== ""
                  ? Number(matched.maxQty)
                  : null,
              slabType: "per-piece",
              rate,
            },
            formulaDescription: `Slab [${minQ} to ${maxQStr}]: ${baseQuantity.toLocaleString("en-IN")} pcs × ₹${rate} (${isMetro ? "Metro" : "Non-Metro"})`,
            explanation: `Quantity (${baseQuantity.toLocaleString("en-IN")} pcs from Physical Stock) falls in slab ${minQ} to ${maxQStr} with per-piece ${isMetro ? "Metro" : "Non-Metro"} rate of ₹${rate}/piece.`,
          };
        }
      } catch {
        return {
          commercialType: "slab",
          isConfigured: false,
          amount: null,
          baseQuantity,
          quantityType,
          rate: null,
          isMetro,
          formulaDescription: "Invalid slab configuration",
          explanation:
            "Unable to parse commercial quantity slabs for this brand.",
        };
      }
    }

    case "mandays": {
      const pricePerAuditor = resolvePerAuditorPrice(comm, isMetro);
      if (pricePerAuditor == null) {
        return {
          commercialType: "mandays",
          isConfigured: false,
          amount: null,
          baseQuantity: null,
          quantityType: "none",
          rate: null,
          isMetro,
          formulaDescription: "Per-auditor price not configured",
          explanation:
            "Mandays commercial model is set, but per-auditor price is missing.",
        };
      }

      const teamCount =
        (audit?.assignedEmps?.length || 0) +
        ((audit?.assignedAgents || audit?.assignedVars)?.length || 0) +
        (audit?.assignedFreelancers?.length || 0);
      const effectiveMandays =
        audit?.mandays && audit.mandays > 0 ? audit.mandays : teamCount;
      if (effectiveMandays <= 0) {
        return {
          commercialType: "mandays",
          isConfigured: true,
          amount: null,
          baseQuantity: 0,
          quantityType: "none",
          rate: pricePerAuditor,
          isMetro,
          mandays: 0,
          formulaDescription: "0 auditors assigned",
          explanation:
            "Audit has 0 assigned auditors; mandays billing cannot be generated.",
        };
      }
      const total = effectiveMandays * pricePerAuditor;

      return {
        commercialType: "mandays",
        isConfigured: true,
        amount: total,
        baseQuantity: effectiveMandays,
        quantityType: "none",
        rate: pricePerAuditor,
        isMetro,
        mandays: effectiveMandays,
        formulaDescription: `${effectiveMandays} manday(s) × ₹${pricePerAuditor.toLocaleString("en-IN")} / auditor (${isMetro ? "Metro" : "Non-Metro"})`,
        explanation: `Calculated as ${effectiveMandays} manday(s) at agreed ${isMetro ? "Metro" : "Non-Metro"} rate of ₹${pricePerAuditor.toLocaleString("en-IN")} per auditor.`,
      };
    }

    default:
      return {
        commercialType: comm.commercialType,
        isConfigured: false,
        amount: null,
        baseQuantity: null,
        quantityType: "none",
        rate: null,
        isMetro,
        formulaDescription: `Commercial model: ${comm.commercialType}`,
        explanation:
          "Commercial terms are not recognized for automated client billing.",
      };
  }
}
