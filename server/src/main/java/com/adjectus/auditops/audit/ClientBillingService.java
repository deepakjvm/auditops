package com.adjectus.auditops.audit;

import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.store.Store;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class ClientBillingService {

  private static final ObjectMapper objectMapper = new ObjectMapper();

  public record BillingCalculationResult(
      Double amount,
      String explanation,
      String commercialType,
      Integer quantityUsed,
      String quantityType,
      Double rateApplied,
      Boolean isMetro) {}

  public BillingCalculationResult calculateBilling(Audit audit) {
    if (audit == null) {
      return new BillingCalculationResult(null, "Audit is null", null, null, null, null, null);
    }
    Store store = audit.getStore();
    Brand brand = store != null ? store.getBrand() : null;
    City city = store != null ? store.getCity() : null;
    Integer physicalQty = audit.getPhysicalStockQty();
    Integer sohQty = audit.getStockQty();
    Integer mandays = audit.getMandays();

    return calculateBilling(brand, city, physicalQty, sohQty, mandays);
  }

  public BillingCalculationResult calculateBilling(
      Brand brand,
      City city,
      Integer physicalStockQty,
      Integer stockQty,
      Integer mandays) {
    Commercial commercial = brand != null ? brand.getCurrentCommercial() : null;
    return calculateBilling(commercial, city, physicalStockQty, stockQty, mandays);
  }

  public BillingCalculationResult calculateBilling(
      Commercial commercial,
      City city,
      Integer physicalStockQty,
      Integer stockQty,
      Integer mandays) {
    if (commercial == null || commercial.getCommercialType() == null || commercial.getCommercialType().isBlank()) {
      return new BillingCalculationResult(
          null,
          "No commercial terms configured for this brand.",
          null,
          null,
          null,
          null,
          null);
    }

    String commType = commercial.getCommercialType().trim().toLowerCase(Locale.ROOT);
    boolean isMetro = city != null && Boolean.TRUE.equals(city.getIsMetro());

    Integer qty = physicalStockQty != null ? physicalStockQty : stockQty;
    String qtyType = physicalStockQty != null ? "PHYSICAL_STOCK" : (stockQty != null ? "SOH" : "NONE");
    int effectiveQty = qty != null ? Math.max(0, qty) : 0;

    switch (commType) {
      case "fixed": {
        Double fixed = commercial.getFixedPrice();
        if (fixed == null) {
          return new BillingCalculationResult(
              null, "Fixed price commercial is selected, but fixed price amount is not set.", "fixed", null, null, null, isMetro);
        }
        return new BillingCalculationResult(
            fixed,
            String.format(Locale.ROOT, "Fixed price per audit: ₹%.2f", fixed),
            "fixed",
            null,
            null,
            fixed,
            isMetro);
      }

      case "per-piece":
      case "perpiece": {
        Double rate = isMetro ? commercial.getPerPieceMetro() : commercial.getPerPieceNonMetro();
        if (rate == null) {
          rate = commercial.getPerPieceMetro() != null ? commercial.getPerPieceMetro() : commercial.getPerPieceNonMetro();
        }
        if (rate == null) {
          return new BillingCalculationResult(
              null, "Per-piece rates are not configured for this brand.", "per-piece", effectiveQty, qtyType, null, isMetro);
        }

        Integer threshold = commercial.getStockThreshold();
        Double baseFixed = commercial.getFixedPrice();

        if (threshold != null && threshold > 0 && baseFixed != null && baseFixed > 0) {
          double total;
          String explanation;
          if (effectiveQty <= threshold) {
            total = baseFixed;
            explanation = String.format(
                Locale.ROOT,
                "Fixed base price ₹%.2f applied (count %d pcs is within threshold of %d pcs)",
                baseFixed, effectiveQty, threshold);
          } else {
            int excess = effectiveQty - threshold;
            total = baseFixed + (excess * rate);
            explanation = String.format(
                Locale.ROOT,
                "Fixed base ₹%.2f (up to %d pcs) + %d excess pcs at ₹%.2f/%s = ₹%.2f",
                baseFixed, threshold, excess, rate, isMetro ? "metro" : "non-metro", total);
          }
          return new BillingCalculationResult(total, explanation, "per-piece", effectiveQty, qtyType, rate, isMetro);
        }

        double total = effectiveQty * rate;
        String explanation = String.format(
            Locale.ROOT,
            "%d pieces (%s) × ₹%.2f per piece (%s rate) = ₹%.2f",
            effectiveQty, qtyType, rate, isMetro ? "Metro" : "Non-Metro", total);
        return new BillingCalculationResult(total, explanation, "per-piece", effectiveQty, qtyType, rate, isMetro);
      }

      case "slab": {
        String slabsJson = commercial.getCommercialSlabs();
        if (slabsJson == null || slabsJson.isBlank()) {
          return new BillingCalculationResult(
              null, "Slab pricing commercial is selected, but quantity slabs are not configured.", "slab", effectiveQty, qtyType, null, isMetro);
        }

        try {
          JsonNode arrayNode = objectMapper.readTree(slabsJson);
          if (!arrayNode.isArray() || arrayNode.isEmpty()) {
            return new BillingCalculationResult(
                null, "No slabs found in commercial configuration.", "slab", effectiveQty, qtyType, null, isMetro);
          }

          JsonNode matchedSlab = null;
          for (JsonNode slabNode : arrayNode) {
            int minQty = slabNode.path("minQty").asInt(0);
            boolean hasMax = slabNode.hasNonNull("maxQty") && !slabNode.path("maxQty").asText("").isBlank();
            int maxQty = hasMax ? slabNode.path("maxQty").asInt(Integer.MAX_VALUE) : Integer.MAX_VALUE;

            if (effectiveQty >= minQty && effectiveQty <= maxQty) {
              matchedSlab = slabNode;
              break;
            }
          }

          if (matchedSlab == null) {
            // Fallback to the last slab if above all, or first slab
            matchedSlab = arrayNode.get(arrayNode.size() - 1);
          }

          String slabType = matchedSlab.hasNonNull("slabType")
              ? matchedSlab.path("slabType").asText("fixed")
              : matchedSlab.path("type").asText("fixed");
          int minQ = matchedSlab.path("minQty").asInt(0);
          String maxQStr = matchedSlab.hasNonNull("maxQty") && !matchedSlab.path("maxQty").asText("").isBlank()
              ? matchedSlab.path("maxQty").asText()
              : "unbounded";

          if ("fixed".equalsIgnoreCase(slabType)) {
            double price = matchedSlab.path("fixedPrice").asDouble(0.0);
            String explanation = String.format(
                Locale.ROOT,
                "Quantity %d pcs falls into slab (%d to %s pcs): Fixed price ₹%.2f",
                effectiveQty, minQ, maxQStr, price);
            return new BillingCalculationResult(price, explanation, "slab", effectiveQty, qtyType, price, isMetro);
          } else {
            double rate = isMetro
                ? matchedSlab.path("perPieceMetro").asDouble(0.0)
                : matchedSlab.path("perPieceNonMetro").asDouble(0.0);
            if (rate == 0.0) {
              rate = matchedSlab.path("perPieceMetro").asDouble(matchedSlab.path("perPieceNonMetro").asDouble(0.0));
            }
            double total = effectiveQty * rate;
            String explanation = String.format(
                Locale.ROOT,
                "Quantity %d pcs falls into slab (%d to %s pcs): %d pcs × ₹%.2f per piece (%s) = ₹%.2f",
                effectiveQty, minQ, maxQStr, effectiveQty, rate, isMetro ? "Metro" : "Non-Metro", total);
            return new BillingCalculationResult(total, explanation, "slab", effectiveQty, qtyType, rate, isMetro);
          }
        } catch (Exception e) {
          log.warn("Failed to parse commercial slabs JSON: {}", slabsJson, e);
          return new BillingCalculationResult(
              null, "Failed to parse commercial slabs configuration.", "slab", effectiveQty, qtyType, null, isMetro);
        }
      }

      case "mandays": {
        Double pricePerAuditor = commercial.getPerAuditorPrice();
        if (pricePerAuditor == null) {
          return new BillingCalculationResult(
              null, "Mandays commercial is selected, but per-auditor price is not set.", "mandays", null, null, null, isMetro);
        }
        int effectiveMandays = mandays != null && mandays > 0 ? mandays : 1;
        double total = effectiveMandays * pricePerAuditor;
        String explanation = String.format(
            Locale.ROOT,
            "%d manday(s) × ₹%.2f per auditor = ₹%.2f",
            effectiveMandays, pricePerAuditor, total);
        return new BillingCalculationResult(
            total, explanation, "mandays", effectiveMandays, "MANDAYS", pricePerAuditor, isMetro);
      }

      default: {
        return new BillingCalculationResult(
            null,
            "Unknown or unsupported commercial type: " + commercial.getCommercialType(),
            commercial.getCommercialType(),
            null,
            null,
            null,
            isMetro);
      }
    }
  }

  public static boolean isBrandPerPieceOrSlabWithPerPiece(Brand brand) {
    if (brand == null) return false;
    return isCommercialPerPieceOrSlabWithPerPiece(brand.getCurrentCommercial());
  }

  public static boolean isCommercialPerPieceOrSlabWithPerPiece(Commercial commercial) {
    if (commercial == null || commercial.getCommercialType() == null) {
      return false;
    }
    String ct = commercial.getCommercialType().trim().toLowerCase(Locale.ROOT);
    if ("per-piece".equals(ct) || "perpiece".equals(ct) || "fixed+per-piece".equals(ct)) {
      return true;
    }
    if ("slab".equals(ct)) {
      String slabs = commercial.getCommercialSlabs();
      if (slabs != null && (slabs.contains("\"per-piece\"") || slabs.contains("'per-piece'"))) {
        return true;
      }
    }
    return false;
  }
}
