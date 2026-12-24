package com.adjectus.auditops.audit;

import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.AuditBillingLineItem;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.BrandBillingBreakdown;
import com.adjectus.auditops.audit.dto.ClientBillingCalculationResponse.SlabBreakdownItem;
import com.adjectus.auditops.audit.dto.ClientBrandBillingRow;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.client.ClientService;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.store.Store;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class ClientBillingService {

  private static final ObjectMapper objectMapper = new ObjectMapper();
  private static final Locale IN_LOCALE = Locale.of("en", "IN");
  private static final DateTimeFormatter DATE_LABEL_FMT =
      DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

  private final AuditRepository auditRepo;
  private final BrandRepository brandRepo;
  private final ClientRepository clientRepo;
  private final ClientService clientService;
  private final EntityManager entityManager;
  private final StorageService storageService;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;

  public ClientBillingService() {
    this(null, null, null, null, null, null, null, null, null);
  }

  public ClientBillingService(
      AuditRepository auditRepo,
      BrandRepository brandRepo,
      ClientRepository clientRepo,
      ClientService clientService,
      EntityManager entityManager) {
    this(auditRepo, brandRepo, clientRepo, clientService, entityManager, null, null, null, null);
  }

  public ClientBillingService(
      AuditRepository auditRepo,
      BrandRepository brandRepo,
      ClientRepository clientRepo,
      ClientService clientService,
      EntityManager entityManager,
      StorageService storageService) {
    this(
        auditRepo,
        brandRepo,
        clientRepo,
        clientService,
        entityManager,
        storageService,
        null,
        null,
        null);
  }

  @Autowired
  public ClientBillingService(
      @Autowired(required = false) AuditRepository auditRepo,
      @Autowired(required = false) BrandRepository brandRepo,
      @Autowired(required = false) ClientRepository clientRepo,
      @Autowired(required = false) ClientService clientService,
      @Autowired(required = false) EntityManager entityManager,
      @Autowired(required = false) StorageService storageService,
      @Autowired(required = false) AssignedEmpRepository assignedEmpRepo,
      @Autowired(required = false) AssignedAgentRepository assignedAgentRepo,
      @Autowired(required = false) AssignedFreelancerRepository assignedFreelancerRepo) {
    this.auditRepo = auditRepo;
    this.brandRepo = brandRepo;
    this.clientRepo = clientRepo;
    this.clientService = clientService;
    this.entityManager = entityManager;
    this.storageService = storageService;
    this.assignedEmpRepo = assignedEmpRepo;
    this.assignedAgentRepo = assignedAgentRepo;
    this.assignedFreelancerRepo = assignedFreelancerRepo;
  }

  public record BillingCalculationResult(
      Double amount,
      String explanation,
      String commercialType,
      Integer quantityUsed,
      String quantityType,
      Double rateApplied,
      Boolean isMetro) {}

  private record ParsedSlab(
      int index,
      int minQty,
      Integer maxQty,
      String rangeLabel,
      String slabType,
      Double fixedPrice,
      Double fixedPriceMetro,
      Double fixedPriceNonMetro,
      Double perPieceMetro,
      Double perPieceNonMetro) {}

  public static Double resolveFixedPrice(Commercial comm, boolean isMetro) {
    if (comm == null) {
      return null;
    }
    Double primary = isMetro ? comm.getFixedPriceMetro() : comm.getFixedPriceNonMetro();
    if (primary != null) {
      return primary;
    }
    if (comm.getFixedPrice() != null) {
      return comm.getFixedPrice();
    }
    return isMetro ? comm.getFixedPriceNonMetro() : comm.getFixedPriceMetro();
  }

  public static Double resolvePerAuditorPrice(Commercial comm, boolean isMetro) {
    if (comm == null) {
      return null;
    }
    Double primary = isMetro ? comm.getPerAuditorPriceMetro() : comm.getPerAuditorPriceNonMetro();
    if (primary != null) {
      return primary;
    }
    if (comm.getPerAuditorPrice() != null) {
      return comm.getPerAuditorPrice();
    }
    return isMetro ? comm.getPerAuditorPriceNonMetro() : comm.getPerAuditorPriceMetro();
  }

  private static Double resolveSlabFixedPrice(ParsedSlab slab, boolean isMetro) {
    if (slab == null) {
      return null;
    }
    Double primary = isMetro ? slab.fixedPriceMetro() : slab.fixedPriceNonMetro();
    if (primary != null) {
      return primary;
    }
    if (slab.fixedPrice() != null) {
      return slab.fixedPrice();
    }
    return isMetro ? slab.fixedPriceNonMetro() : slab.fixedPriceMetro();
  }

  public static boolean isWorksheetSupportedCommercialType(String commType) {
    if (commType == null || commType.isBlank()) {
      return false;
    }
    String normalized = commType.trim().toLowerCase(Locale.ROOT);
    return "fixed".equals(normalized)
        || "per-piece".equals(normalized)
        || "perpiece".equals(normalized);
  }

  private record DetailedCalculationResult(
      BillingCalculationResult base,
      Integer matchedSlabIndex,
      String matchedSlabLabel,
      int effectiveMandays,
      Double minimumFixed,
      Double perPieceRate,
      Double fixedRate,
      String slabRange) {
    DetailedCalculationResult(
        BillingCalculationResult base,
        Integer matchedSlabIndex,
        String matchedSlabLabel,
        int effectiveMandays) {
      this(base, matchedSlabIndex, matchedSlabLabel, effectiveMandays, null, null, null, null);
    }
  }

  public BillingCalculationResult calculateBilling(Audit audit) {
    if (audit == null) {
      return new BillingCalculationResult(null, "Audit is null", null, null, null, null, null);
    }
    Commercial commercial = audit.getEffectiveCommercial();
    Boolean isMetro = audit.getIsMetro();
    Integer physicalQty = resolvePhysicalQty(audit);
    Integer sohQty = audit.getStockQty();
    Integer mandays = audit.getMandays();

    return calculateBilling(commercial, isMetro, physicalQty, sohQty, mandays);
  }

  public BillingCalculationResult calculateBilling(
      Brand brand,
      Boolean isMetro,
      Integer physicalStockQty,
      Integer stockQty,
      Integer mandays) {
    Commercial commercial = brand != null ? brand.getCurrentCommercial() : null;
    return calculateBilling(commercial, isMetro, physicalStockQty, stockQty, mandays);
  }

  public BillingCalculationResult calculateBilling(
      Commercial commercial,
      Boolean isMetro,
      Integer physicalStockQty,
      Integer stockQty,
      Integer mandays) {
    return calculateBillingDetailed(commercial, isMetro, physicalStockQty, stockQty, mandays).base();
  }

  private Integer resolvePhysicalQty(Audit audit) {
    if (audit.getPhysicalStockQty() != null) {
      return audit.getPhysicalStockQty();
    }
    if (audit.getCompleted() != null && audit.getCompleted().getPhysicalStockQty() != null) {
      return audit.getCompleted().getPhysicalStockQty();
    }
    return null;
  }

  private Double resolvePhysicalValue(Audit audit) {
    if (audit.getPhysicalStockValue() != null) {
      return audit.getPhysicalStockValue();
    }
    if (audit.getCompleted() != null && audit.getCompleted().getPhysicalStockValue() != null) {
      return audit.getCompleted().getPhysicalStockValue();
    }
    return null;
  }

  private DetailedCalculationResult calculateBillingDetailed(
      Commercial commercial,
      Boolean isMetroFlag,
      Integer physicalStockQty,
      Integer stockQty,
      Integer mandays) {
    int actualMandays = mandays != null ? Math.max(0, mandays) : 0;

    if (commercial == null
        || commercial.getCommercialType() == null
        || commercial.getCommercialType().isBlank()) {
      return new DetailedCalculationResult(
          new BillingCalculationResult(
              null,
              "No commercial terms configured for this audit.",
              null,
              null,
              null,
              null,
              null),
          null,
          null,
          actualMandays);
    }

    String commType = commercial.getCommercialType().trim().toLowerCase(Locale.ROOT);
    boolean isMetro = Boolean.TRUE.equals(isMetroFlag);

    switch (commType) {
      case "fixed" -> {
        Double fixed = resolveFixedPrice(commercial, isMetro);
        if (fixed == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Fixed price commercial is selected, but fixed price amount is not set.",
                  "fixed",
                  null,
                  null,
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }
        return new DetailedCalculationResult(
            new BillingCalculationResult(
                fixed,
                String.format(
                    Locale.ROOT,
                    "Fixed price per audit (%s): ₹%.2f",
                    isMetro ? "Metro" : "Non-Metro",
                    fixed),
                "fixed",
                null,
                null,
                fixed,
                isMetro),
            null,
            null,
            actualMandays);
      }

      case "per-piece", "perpiece", "fixed+per-piece" -> {
        if (physicalStockQty == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Physical stock quantity is missing for this per-piece audit.",
                  commType,
                  null,
                  "NONE",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }
        int effectiveQty = Math.max(0, physicalStockQty);
        Double rate = isMetro ? commercial.getPerPieceMetro() : commercial.getPerPieceNonMetro();
        if (rate == null) {
          rate =
              commercial.getPerPieceMetro() != null
                  ? commercial.getPerPieceMetro()
                  : commercial.getPerPieceNonMetro();
        }
        if (rate == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Per-piece rates are not configured for this commercial.",
                  commType,
                  effectiveQty,
                  "PHYSICAL_STOCK",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }

        Integer threshold = commercial.getStockThreshold();
        Double baseFixed = resolveFixedPrice(commercial, isMetro);

        if (threshold != null && threshold > 0 && baseFixed != null && baseFixed > 0) {
          double total;
          String explanation;
          String thresholdNote;
          if (effectiveQty <= threshold) {
            total = baseFixed;
            thresholdNote = "Within base threshold (<= " + formatInt(threshold) + " pcs)";
            explanation =
                String.format(
                    Locale.ROOT,
                    "Fixed base price ₹%.2f applied (physical count %d pcs is within threshold of %d pcs)",
                    baseFixed,
                    effectiveQty,
                    threshold);
          } else {
            int excess = effectiveQty - threshold;
            total = baseFixed + (excess * rate);
            thresholdNote =
                "Base <= "
                    + formatInt(threshold)
                    + " + "
                    + formatInt(excess)
                    + " excess pcs ("
                    + (isMetro ? "Metro" : "Non-Metro")
                    + ")";
            explanation =
                String.format(
                    Locale.ROOT,
                    "Fixed base ₹%.2f (up to %d pcs) + %d excess pcs at ₹%.2f/%s = ₹%.2f",
                    baseFixed,
                    threshold,
                    excess,
                    rate,
                    isMetro ? "metro" : "non-metro",
                    total);
          }
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  total, explanation, commType, effectiveQty, "PHYSICAL_STOCK", rate, isMetro),
              null,
              thresholdNote,
              actualMandays);
        }

        double total = effectiveQty * rate;
        String explanation =
            String.format(
                Locale.ROOT,
                "%d physical pieces × ₹%.2f per piece (%s rate) = ₹%.2f",
                effectiveQty,
                rate,
                isMetro ? "Metro" : "Non-Metro",
                total);
        return new DetailedCalculationResult(
            new BillingCalculationResult(
                total, explanation, commType, effectiveQty, "PHYSICAL_STOCK", rate, isMetro),
            null,
            null,
            actualMandays,
            null,
            rate,
            null,
            null);
      }

      case "min-fixed-per-piece" -> {
        if (physicalStockQty == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Physical stock quantity is missing for this min-fixed / per-piece audit.",
                  commType,
                  null,
                  "NONE",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }
        int effectiveQty = Math.max(0, physicalStockQty);
        Double fixedMin = resolveFixedPrice(commercial, isMetro);
        Double rate = isMetro ? commercial.getPerPieceMetro() : commercial.getPerPieceNonMetro();
        if (rate == null) {
          rate =
              commercial.getPerPieceMetro() != null
                  ? commercial.getPerPieceMetro()
                  : commercial.getPerPieceNonMetro();
        }
        if (fixedMin == null || rate == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Minimum fixed amount or per-piece rates are not configured for this commercial.",
                  commType,
                  effectiveQty,
                  "PHYSICAL_STOCK",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }

        double perPieceAmt = round2(effectiveQty * rate);
        double roundedMin = round2(fixedMin);
        boolean perPieceWins = perPieceAmt > roundedMin;
        double total = perPieceWins ? perPieceAmt : roundedMin;
        double appliedRate = perPieceWins ? rate : roundedMin;
        String basisNote =
            perPieceWins
                ? "Per-piece (" + (isMetro ? "Metro" : "Non-Metro") + ")"
                : "Minimum fixed";
        String explanation =
            perPieceWins
                ? String.format(
                    Locale.ROOT,
                    "%d pcs × ₹%.2f (%s) = ₹%.2f > Minimum ₹%.2f → ₹%.2f",
                    effectiveQty,
                    rate,
                    isMetro ? "Metro" : "Non-Metro",
                    perPieceAmt,
                    roundedMin,
                    total)
                : String.format(
                    Locale.ROOT,
                    "Minimum fixed ₹%.2f applied (%d pcs × ₹%.2f %s = ₹%.2f)",
                    roundedMin,
                    effectiveQty,
                    rate,
                    isMetro ? "Metro" : "Non-Metro",
                    perPieceAmt);

        return new DetailedCalculationResult(
            new BillingCalculationResult(
                total, explanation, commType, effectiveQty, "PHYSICAL_STOCK", appliedRate, isMetro),
            null,
            basisNote,
            actualMandays,
            roundedMin,
            rate,
            null,
            null);
      }

      case "slab" -> {
        if (physicalStockQty == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Physical stock quantity is missing for this slab pricing audit.",
                  "slab",
                  null,
                  "NONE",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }
        int effectiveQty = Math.max(0, physicalStockQty);
        String slabsJson = commercial.getCommercialSlabs();
        if (slabsJson == null || slabsJson.isBlank()) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Slab pricing commercial is selected, but quantity slabs are not configured.",
                  "slab",
                  effectiveQty,
                  "PHYSICAL_STOCK",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }

        List<ParsedSlab> parsedSlabs = parseSlabs(slabsJson);
        if (parsedSlabs.isEmpty()) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "No slabs found in commercial configuration.",
                  "slab",
                  effectiveQty,
                  "PHYSICAL_STOCK",
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }

        ParsedSlab matchedSlab = null;
        for (ParsedSlab slab : parsedSlabs) {
          int maxQty = slab.maxQty() != null ? slab.maxQty() : Integer.MAX_VALUE;
          if (effectiveQty >= slab.minQty() && effectiveQty <= maxQty) {
            matchedSlab = slab;
            break;
          }
        }
        if (matchedSlab == null) {
          matchedSlab = parsedSlabs.get(parsedSlabs.size() - 1);
        }

        String maxQStr =
            matchedSlab.maxQty() != null ? String.valueOf(matchedSlab.maxQty()) : "unbounded";
        if ("fixed".equalsIgnoreCase(matchedSlab.slabType())) {
          Double resolvedPrice = resolveSlabFixedPrice(matchedSlab, isMetro);
          double price = resolvedPrice != null ? resolvedPrice : 0.0;
          String explanation =
              String.format(
                  Locale.ROOT,
                  "Physical quantity %d pcs falls into slab (%d to %s pcs): Fixed price ₹%.2f (%s)",
                  effectiveQty,
                  matchedSlab.minQty(),
                  maxQStr,
                  price,
                  isMetro ? "Metro" : "Non-Metro");
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  price, explanation, "slab", effectiveQty, "PHYSICAL_STOCK", price, isMetro),
              matchedSlab.index(),
              matchedSlab.rangeLabel() + " (Fixed - " + (isMetro ? "Metro" : "Non-Metro") + ")",
              actualMandays,
              null,
              null,
              price,
              matchedSlab.rangeLabel());
        } else {
          Double rateObj = isMetro ? matchedSlab.perPieceMetro() : matchedSlab.perPieceNonMetro();
          double rate = rateObj != null ? rateObj : 0.0;
          if (rate == 0.0) {
            Double fallback =
                matchedSlab.perPieceMetro() != null
                    ? matchedSlab.perPieceMetro()
                    : matchedSlab.perPieceNonMetro();
            if (fallback != null) {
              rate = fallback;
            }
          }
          double total = effectiveQty * rate;
          String explanation =
              String.format(
                  Locale.ROOT,
                  "Physical quantity %d pcs falls into slab (%d to %s pcs): %d pcs × ₹%.2f per piece (%s) = ₹%.2f",
                  effectiveQty,
                  matchedSlab.minQty(),
                  maxQStr,
                  effectiveQty,
                  rate,
                  isMetro ? "Metro" : "Non-Metro",
                  total);
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  total, explanation, "slab", effectiveQty, "PHYSICAL_STOCK", rate, isMetro),
              matchedSlab.index(),
              matchedSlab.rangeLabel() + " (" + (isMetro ? "Metro" : "Non-Metro") + ")",
              actualMandays,
              null,
              rate,
              null,
              matchedSlab.rangeLabel());
        }
      }

      case "mandays" -> {
        Double pricePerAuditor = resolvePerAuditorPrice(commercial, isMetro);
        if (pricePerAuditor == null) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Mandays commercial is selected, but per-auditor price is not set.",
                  "mandays",
                  null,
                  null,
                  null,
                  isMetro),
              null,
              null,
              actualMandays);
        }
        if (actualMandays <= 0) {
          return new DetailedCalculationResult(
              new BillingCalculationResult(
                  null,
                  "Completed audit has 0 assigned auditors; mandays billing cannot be generated.",
                  "mandays",
                  0,
                  "MANDAYS",
                  pricePerAuditor,
                  isMetro),
              null,
              null,
              0);
        }
        double total = actualMandays * pricePerAuditor;
        String explanation =
            String.format(
                Locale.ROOT,
                "%d manday(s) × ₹%.2f per auditor (%s) = ₹%.2f",
                actualMandays,
                pricePerAuditor,
                isMetro ? "Metro" : "Non-Metro",
                total);
        return new DetailedCalculationResult(
            new BillingCalculationResult(
                total, explanation, "mandays", actualMandays, "MANDAYS", pricePerAuditor, isMetro),
            null,
            null,
            actualMandays,
            null,
            null,
            pricePerAuditor,
            null);
      }

      default -> {
        return new DetailedCalculationResult(
            new BillingCalculationResult(
                null,
                "Unknown or unsupported commercial type: " + commercial.getCommercialType(),
                commercial.getCommercialType(),
                null,
                null,
                null,
                isMetro),
            null,
            null,
            actualMandays);
      }
    }
  }

  private List<ParsedSlab> parseSlabs(String slabsJson) {
    if (slabsJson == null || slabsJson.isBlank()) {
      return Collections.emptyList();
    }
    try {
      JsonNode arrayNode = objectMapper.readTree(slabsJson);
      if (!arrayNode.isArray() || arrayNode.isEmpty()) {
        return Collections.emptyList();
      }
      List<ParsedSlab> list = new ArrayList<>();
      for (int i = 0; i < arrayNode.size(); i++) {
        JsonNode slabNode = arrayNode.get(i);
        int minQty = slabNode.path("minQty").asInt(0);
        boolean hasMax =
            slabNode.hasNonNull("maxQty") && !slabNode.path("maxQty").asText("").isBlank();
        Integer maxQty = hasMax ? slabNode.path("maxQty").asInt() : null;
        String rangeLabel =
            maxQty != null
                ? formatInt(minQty) + " – " + formatInt(maxQty) + " pcs"
                : formatInt(minQty) + "+ pcs";
        String slabType =
            slabNode.hasNonNull("slabType")
                ? slabNode.path("slabType").asText("fixed")
                : slabNode.path("type").asText("fixed");
        Double fixedPrice =
            slabNode.hasNonNull("fixedPrice") && !slabNode.path("fixedPrice").asText("").isBlank()
                ? slabNode.path("fixedPrice").asDouble()
                : null;
        Double fixedPriceMetro =
            slabNode.hasNonNull("fixedPriceMetro")
                    && !slabNode.path("fixedPriceMetro").asText("").isBlank()
                ? Double.valueOf(slabNode.path("fixedPriceMetro").asDouble())
                : fixedPrice;
        Double fixedPriceNonMetro =
            slabNode.hasNonNull("fixedPriceNonMetro")
                    && !slabNode.path("fixedPriceNonMetro").asText("").isBlank()
                ? Double.valueOf(slabNode.path("fixedPriceNonMetro").asDouble())
                : fixedPrice;
        Double perPieceMetro =
            slabNode.hasNonNull("perPieceMetro")
                    && !slabNode.path("perPieceMetro").asText("").isBlank()
                ? slabNode.path("perPieceMetro").asDouble()
                : null;
        Double perPieceNonMetro =
            slabNode.hasNonNull("perPieceNonMetro")
                    && !slabNode.path("perPieceNonMetro").asText("").isBlank()
                ? slabNode.path("perPieceNonMetro").asDouble()
                : null;
        list.add(
            new ParsedSlab(
                i,
                minQty,
                maxQty,
                rangeLabel,
                slabType,
                fixedPrice,
                fixedPriceMetro,
                fixedPriceNonMetro,
                perPieceMetro,
                perPieceNonMetro));
      }
      return list;
    } catch (Exception e) {
      log.warn("Failed to parse commercial slabs JSON: {}", slabsJson, e);
      return Collections.emptyList();
    }
  }

  @Transactional(readOnly = true)
  public List<ClientBrandBillingRow> getClientBrandBillingRows(
      Long clientId, LocalDate from, LocalDate to) {
    if (SecurityUtils.isCurrentUserAuditor() || SecurityUtils.isCurrentUserOyoPm()) {
      return Collections.emptyList();
    }

    boolean isPm = SecurityUtils.isCurrentUserPm();
    String pmEmail = isPm ? SecurityUtils.getCurrentUserEmail().orElse("") : null;

    if (clientId != null && isPm && !clientService.isClientManagedOrCreatedByPm(clientId, pmEmail)) {
      return Collections.emptyList();
    }

    List<Client> accessibleClients = resolveAccessibleClients(clientId, isPm, pmEmail);
    if (accessibleClients.isEmpty()) {
      return Collections.emptyList();
    }

    List<Long> clientIds =
        accessibleClients.stream().map(Client::getId).filter(Objects::nonNull).toList();
    List<Brand> accessibleBrands =
        clientIds.isEmpty() ? Collections.emptyList() : brandRepo.findByClientIdIn(clientIds);

    Map<Long, List<Brand>> brandsByClientId = new HashMap<>();
    for (Brand b : accessibleBrands) {
      if (b.getClient() != null && b.getClient().getId() != null) {
        brandsByClientId.computeIfAbsent(b.getClient().getId(), k -> new ArrayList<>()).add(b);
      }
    }

    Map<Long, Long> completedCountsByBrandId =
        queryAuditCountsByBrand(clientId, from, to, isPm, pmEmail, true);
    Map<Long, Long> pendingCountsByBrandId =
        queryAuditCountsByBrand(clientId, from, to, isPm, pmEmail, false);

    List<ClientBrandBillingRow> rows = new ArrayList<>();
    for (Client client : accessibleClients) {
      List<Brand> clientBrands = brandsByClientId.getOrDefault(client.getId(), Collections.emptyList());
      if (clientBrands.isEmpty()) {
        rows.add(
            new ClientBrandBillingRow(
                -client.getId(),
                client.getId(),
                client.getName(),
                null,
                null,
                null,
                null,
                "No brand created",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                0L,
                0L));
        continue;
      }

      for (Brand brand : clientBrands) {
        long completedCount = completedCountsByBrandId.getOrDefault(brand.getId(), 0L);
        long pendingCount = pendingCountsByBrandId.getOrDefault(brand.getId(), 0L);
        Commercial comm = brand.getCurrentCommercial();
        rows.add(
            new ClientBrandBillingRow(
                brand.getId(),
                client.getId(),
                client.getName(),
                brand.getId(),
                brand.getName(),
                comm != null ? comm.getCommercialNo() : null,
                comm != null ? comm.getCommercialType() : null,
                describeCommercial(comm),
                resolveAgreementUrl(comm != null ? comm.getCommercialAgreementUrl() : null),
                comm != null ? comm.getFixedPrice() : null,
                comm != null ? comm.getFixedPriceMetro() : null,
                comm != null ? comm.getFixedPriceNonMetro() : null,
                comm != null ? comm.getPerPieceMetro() : null,
                comm != null ? comm.getPerPieceNonMetro() : null,
                comm != null ? comm.getStockThreshold() : null,
                comm != null ? comm.getPerAuditorPrice() : null,
                comm != null ? comm.getPerAuditorPriceMetro() : null,
                comm != null ? comm.getPerAuditorPriceNonMetro() : null,
                comm != null ? comm.getCommercialCreatedAt() : null,
                completedCount,
                pendingCount));
      }
    }

    rows.sort(
        Comparator.comparing(
                (ClientBrandBillingRow r) -> r.clientName() != null ? r.clientName() : "",
                String.CASE_INSENSITIVE_ORDER)
            .thenComparing(
                r -> r.brandName() != null ? r.brandName() : "",
                String.CASE_INSENSITIVE_ORDER));

    return rows;
  }

  private String resolveAgreementUrl(String rawUrl) {
    if (rawUrl == null || rawUrl.isBlank()) {
      return null;
    }
    if (storageService != null) {
      try {
        String presigned = storageService.generatePresignedUrl(rawUrl, Duration.ofHours(24));
        if (presigned != null && !presigned.isBlank()) {
          return presigned;
        }
      } catch (Exception ignored) {
      }
    }
    return rawUrl;
  }

  private List<Client> resolveAccessibleClients(Long clientId, boolean isPm, String pmEmail) {
    if (clientId != null) {
      return clientRepo.findById(clientId).map(List::of).orElse(Collections.emptyList());
    }
    if (isPm) {
      return clientRepo
          .findClientsManagedByPm(pmEmail, null, null, Pageable.unpaged())
          .getContent();
    }
    return clientRepo.findAll();
  }

  private Map<Long, Long> queryAuditCountsByBrand(
      Long clientId, LocalDate from, LocalDate to, boolean isPm, String pmEmail, boolean completed) {
    if (entityManager == null) {
      return Collections.emptyMap();
    }
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<Tuple> cq = cb.createTupleQuery();
    Root<Audit> root = cq.from(Audit.class);

    Join<Audit, Store> storeJoin = root.join("store", JoinType.INNER);
    Join<Store, Brand> brandJoin = storeJoin.join("brand", JoinType.INNER);
    Join<Brand, Client> clientJoin = brandJoin.join("client", JoinType.INNER);
    Join<Audit, Completed> completedJoin =
        root.join("completed", completed ? JoinType.INNER : JoinType.LEFT);
    var proformaJoin = root.join("proforma", JoinType.LEFT);
    var pmJoin = proformaJoin.join("projectManager", JoinType.LEFT);

    List<Predicate> predicates = new ArrayList<>();
    predicates.add(cb.isNull(root.get("cancelled")));
    predicates.add(cb.isNull(root.get("hotel")));
    if (completed) {
      predicates.add(cb.equal(completedJoin.get("status"), "APPROVED"));
      predicates.add(cb.isNotNull(completedJoin.get("approvedAt")));
    } else {
      predicates.add(
          cb.or(
              cb.isNull(root.get("completed")),
              cb.isNull(completedJoin.get("status")),
              cb.notEqual(completedJoin.get("status"), "APPROVED"),
              cb.isNull(completedJoin.get("approvedAt"))));
    }

    if (isPm) {
      String normEmail = pmEmail != null ? pmEmail.trim().toLowerCase(Locale.ROOT) : "";
      Subquery<AssignedEmployee> aeSub = cq.subquery(AssignedEmployee.class);
      Root<AssignedEmployee> aeRoot = aeSub.from(AssignedEmployee.class);
      aeSub
          .select(aeRoot)
          .where(
              cb.equal(aeRoot.get("audit"), root),
              cb.equal(cb.lower(cb.trim(aeRoot.get("internalAuditor").get("email"))), normEmail));
      predicates.add(
          cb.or(
              cb.and(
                  cb.isNotNull(pmJoin.get("id")),
                  cb.equal(cb.lower(cb.trim(pmJoin.get("email"))), normEmail)),
              cb.exists(aeSub)));
    } else if (SecurityUtils.isCurrentUserBusinessHead()) {
      predicates.add(
          cb.or(
              cb.isNull(pmJoin.get("id")),
              cb.isNull(pmJoin.get("isOyo")),
              cb.isFalse(pmJoin.get("isOyo"))));
    }

    if (clientId != null) {
      predicates.add(cb.equal(clientJoin.get("id"), clientId));
    }
    if (from != null) {
      predicates.add(cb.greaterThanOrEqualTo(root.get("auditDate"), from));
    }
    if (to != null) {
      predicates.add(cb.lessThanOrEqualTo(root.get("auditDate"), to));
    }

    cq.multiselect(brandJoin.get("id"), cb.count(root.get("id")));
    cq.where(predicates.toArray(new Predicate[0]));
    cq.groupBy(brandJoin.get("id"));

    List<Tuple> tuples = entityManager.createQuery(cq).getResultList();
    Map<Long, Long> map = new HashMap<>();
    for (Tuple tuple : tuples) {
      Long brandId = tuple.get(0, Long.class);
      Long count = tuple.get(1, Long.class);
      if (brandId != null) {
        map.put(brandId, count != null ? count : 0L);
      }
    }
    return map;
  }

  private Map<Long, Integer> resolveAuditorCounts(List<Audit> audits) {
    Map<Long, Integer> counts = new HashMap<>();
    if (audits == null || audits.isEmpty()) {
      return counts;
    }
    if (assignedEmpRepo == null || assignedAgentRepo == null || assignedFreelancerRepo == null) {
      for (Audit a : audits) {
        counts.put(a.getId(), a.getMandays() != null ? a.getMandays() : 0);
      }
      return counts;
    }
    for (AssignedEmployee ae : assignedEmpRepo.findByAuditIn(audits)) {
      if (ae.getAudit() != null && ae.getAudit().getId() != null) {
        counts.merge(ae.getAudit().getId(), 1, Integer::sum);
      }
    }
    for (AssignedAgent aa : assignedAgentRepo.findByAuditIn(audits)) {
      if (aa.getAudit() != null && aa.getAudit().getId() != null) {
        counts.merge(aa.getAudit().getId(), 1, Integer::sum);
      }
    }
    for (AssignedFreelancer af : assignedFreelancerRepo.findByAuditIn(audits)) {
      if (af.getAudit() != null && af.getAudit().getId() != null) {
        counts.merge(af.getAudit().getId(), 1, Integer::sum);
      }
    }
    return counts;
  }

  @Transactional(readOnly = true)
  public ClientBillingCalculationResponse getClientBillingCalculationForWorksheet(
      Long clientId, LocalDate from, LocalDate to) {
    return getClientBillingCalculationForWorksheet(clientId, from, to, true);
  }

  @Transactional(readOnly = true)
  public ClientBillingCalculationResponse getClientBillingCalculationForClientWorksheet(
      Long clientId, LocalDate from, LocalDate to) {
    return getClientBillingCalculationForWorksheet(clientId, from, to, false);
  }

  private ClientBillingCalculationResponse getClientBillingCalculationForWorksheet(
      Long clientId, LocalDate from, LocalDate to, boolean financeOnly) {
    ClientBillingCalculationResponse calc = getClientBillingCalculation(clientId, from, to);

    if (financeOnly) {
      List<String> unsupportedBrands =
          calc.brands().stream()
              .filter(b -> !isWorksheetSupportedCommercialType(b.commercialType()))
              .map(
                  b ->
                      b.brandName()
                          + " ("
                          + (b.commercialType() != null ? b.commercialType() : "unconfigured")
                          + ")")
              .toList();
      if (!unsupportedBrands.isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot generate billing worksheet: unsupported commercial type for brand(s): "
                + String.join(", ", unsupportedBrands));
      }
    }
    if (calc.completedAudits() == 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot generate billing worksheet: no completed audits found for this client.");
    }
    List<String> unconfiguredBrands =
        calc.brands().stream()
            .filter(b -> !b.commercialConfigured())
            .map(BrandBillingBreakdown::brandName)
            .toList();
    if (!unconfiguredBrands.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot generate billing worksheet: commercial data is missing for brand(s): "
              + String.join(", ", unconfiguredBrands));
    }
    if (calc.missingPhysicalQtyAudits() > 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot generate billing worksheet: physical stock quantity is missing for audit(s): "
              + calc.missingPhysicalQtyAuditIds());
    }
    if (calc.zeroAuditorAudits() > 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot generate billing worksheet: 0 assigned auditors found for completed audit(s): "
              + calc.zeroAuditorAuditIds());
    }
    return calc;
  }

  @Transactional(readOnly = true)
  public ClientBillingCalculationResponse getClientBillingCalculation(
      Long clientId, LocalDate from, LocalDate to) {
    if (clientId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client ID is required");
    }
    if (SecurityUtils.isCurrentUserAuditor() || SecurityUtils.isCurrentUserOyoPm()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for client billing");
    }

    Client client =
        clientRepo
            .findById(clientId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Client with ID " + clientId + " not found"));

    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (!clientService.isClientManagedOrCreatedByPm(clientId, pmEmail)) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to view billing for this client");
      }
    }

    LocalDate effectiveFrom = from;
    LocalDate effectiveTo = to != null ? to : from;
    if (effectiveFrom != null && effectiveTo != null && effectiveTo.isBefore(effectiveFrom)) {
      LocalDate tmp = effectiveFrom;
      effectiveFrom = effectiveTo;
      effectiveTo = tmp;
    }

    Specification<Audit> spec =
        Specification.where(AuditSpecifications.scopeToCurrentUser())
            .and(AuditSpecifications.isCompleted())
            .and(AuditSpecifications.isNotCancelled())
            .and(AuditSpecifications.hasClientId(clientId));
    if (SecurityUtils.isCurrentUserBusinessHead()) {
      spec = spec.and(AuditSpecifications.isNotOyoPool());
    }
    if (effectiveFrom != null || effectiveTo != null) {
      spec =
          spec.and(
              AuditSpecifications.hasAuditDateBetween(new DateRange(effectiveFrom, effectiveTo)));
    }

    Sort auditSort = Sort.by(Sort.Order.asc("auditDate").nullsLast(), Sort.Order.asc("id"));
    List<Audit> audits = auditRepo.findAll(spec, auditSort);
    Map<Long, Integer> auditorCountsByAuditId = resolveAuditorCounts(audits);

    List<Brand> brands = new ArrayList<>(brandRepo.findByClientId(clientId));
    brands.sort(
        Comparator.comparing(
            b -> b.getName() != null ? b.getName() : "", String.CASE_INSENSITIVE_ORDER));

    Map<Long, List<Audit>> auditsByBrand = new LinkedHashMap<>();
    for (Brand brand : brands) {
      auditsByBrand.put(brand.getId(), new ArrayList<>());
    }
    for (Audit audit : audits) {
      if (audit.getStore() != null && audit.getStore().getBrand() != null) {
        Long bId = audit.getStore().getBrand().getId();
        auditsByBrand.computeIfAbsent(bId, k -> new ArrayList<>()).add(audit);
      }
    }

    List<BrandBillingBreakdown> brandBreakdowns = new ArrayList<>();
    long totalAudits = 0L;
    long totalCompleted = 0L;
    long totalOngoing = 0L;
    long totalUnconfigured = 0L;
    long totalMissingPhysQty = 0L;
    List<Long> missingPhysAuditIds = new ArrayList<>();
    long totalZeroAuditor = 0L;
    List<Long> zeroAuditorAuditIds = new ArrayList<>();
    double grandTotalAmount = 0.0;
    boolean hasAnyConfiguredAmount = false;

    for (Brand brand : brands) {
      List<Audit> brandAudits = auditsByBrand.getOrDefault(brand.getId(), Collections.emptyList());
      BrandBillingBreakdown breakdown =
          buildBrandBreakdown(
              brand, brandAudits, auditorCountsByAuditId, missingPhysAuditIds, zeroAuditorAuditIds);
      brandBreakdowns.add(breakdown);

      totalAudits += breakdown.auditCount();
      totalCompleted += breakdown.completedCount();
      totalOngoing += breakdown.ongoingCount();
      totalUnconfigured += breakdown.unconfiguredCount();
      totalMissingPhysQty += breakdown.missingPhysicalQtyCount();
      totalZeroAuditor += breakdown.zeroAuditorCount();
      if (breakdown.totalAmount() != null) {
        grandTotalAmount += breakdown.totalAmount();
        hasAnyConfiguredAmount = true;
      }
    }

    String durationLabel = formatDurationLabel(effectiveFrom, effectiveTo);

    Double totalBillableAmount;
    if (hasAnyConfiguredAmount) {
      totalBillableAmount = round2(grandTotalAmount);
    } else if (totalAudits == 0) {
      totalBillableAmount = 0.0;
    } else {
      totalBillableAmount = null;
    }

    return new ClientBillingCalculationResponse(
        client.getId(),
        client.getName(),
        client.getRegionalBizMgr(),
        client.getRbmNum(),
        effectiveFrom,
        effectiveTo,
        durationLabel,
        totalAudits,
        totalCompleted,
        totalOngoing,
        totalUnconfigured,
        totalMissingPhysQty,
        missingPhysAuditIds,
        totalZeroAuditor,
        zeroAuditorAuditIds,
        totalBillableAmount,
        brandBreakdowns);
  }

  private BrandBillingBreakdown buildBrandBreakdown(
      Brand brand,
      List<Audit> brandAudits,
      Map<Long, Integer> auditorCountsByAuditId,
      List<Long> globalMissingPhysAuditIds,
      List<Long> globalZeroAuditorAuditIds) {
    Commercial brandCurrentComm = brand.getCurrentCommercial();
    String currentCommType =
        brandCurrentComm != null
                && brandCurrentComm.getCommercialType() != null
                && !brandCurrentComm.getCommercialType().isBlank()
            ? brandCurrentComm.getCommercialType().trim().toLowerCase(Locale.ROOT)
            : null;
    boolean configured = isCommercialConfigured(brandCurrentComm);
    String commercialSummary = describeCommercial(brandCurrentComm);

    List<ParsedSlab> parsedCurrentSlabs =
        "slab".equals(currentCommType) && brandCurrentComm != null
            ? parseSlabs(brandCurrentComm.getCommercialSlabs())
            : Collections.emptyList();

    Map<Integer, long[]> slabAuditStats = new HashMap<>();
    Map<Integer, Double> slabAmountTotals = new HashMap<>();

    // Group stats per effective Commercial ID in case audits spanned a commercial renewal
    Map<Long, List<Audit>> auditsByCommercialKey = new LinkedHashMap<>();

    long auditCount = brandAudits.size();
    long completedCount = 0L;
    long ongoingCount = 0L;
    long unconfiguredCount = 0L;
    long missingPhysicalQtyCount = 0L;
    long zeroAuditorCount = 0L;
    long metroAuditCount = 0L;
    long nonMetroAuditCount = 0L;
    long metroPieces = 0L;
    long nonMetroPieces = 0L;
    long totalPieces = 0L;
    double metroAmount = 0.0;
    double nonMetroAmount = 0.0;
    long totalMandays = 0L;
    double brandTotalAmount = 0.0;
    boolean hasComputedLineAmount = false;

    List<AuditBillingLineItem> lineItems = new ArrayList<>(brandAudits.size());

    for (Audit audit : brandAudits) {
      Store store = audit.getStore();
      City city = audit.getEffectiveCity();
      Integer physQty = resolvePhysicalQty(audit);
      Double physVal = resolvePhysicalValue(audit);
      Integer sohQty = audit.getStockQty();
      int assignedAuditors = auditorCountsByAuditId.getOrDefault(audit.getId(), 0);
      Commercial auditComm = audit.getEffectiveCommercial();
      Long commKey = auditComm != null && auditComm.getId() != null ? auditComm.getId() : -1L;
      auditsByCommercialKey.computeIfAbsent(commKey, k -> new ArrayList<>()).add(audit);

      String auditCommType =
          auditComm != null && auditComm.getCommercialType() != null
              ? auditComm.getCommercialType().trim().toLowerCase(Locale.ROOT)
              : null;

      DetailedCalculationResult detailed =
          calculateBillingDetailed(
              auditComm, audit.getIsMetro(), physQty, sohQty, assignedAuditors);
      BillingCalculationResult calc = detailed.base();

      String status = audit.getStatus();
      boolean isCompleted = "completed".equalsIgnoreCase(status);
      if (isCompleted) {
        completedCount++;
      } else {
        ongoingCount++;
      }

      boolean isMetro = Boolean.TRUE.equals(audit.getIsMetro());
      if (isMetro) {
        metroAuditCount++;
      } else {
        nonMetroAuditCount++;
      }

      boolean isZeroAuditors = assignedAuditors <= 0;
      if (isZeroAuditors) {
        zeroAuditorCount++;
        globalZeroAuditorAuditIds.add(audit.getId());
      }

      boolean isMissingPhysQty = doesCommercialInvolveQuantity(auditComm) && physQty == null;
      if (isMissingPhysQty) {
        missingPhysicalQtyCount++;
        globalMissingPhysAuditIds.add(audit.getId());
      }

      if (auditComm == null || !isCommercialConfigured(auditComm)) {
        unconfiguredCount++;
      }

      int qtyUsedVal = calc.quantityUsed() != null ? calc.quantityUsed() : 0;
      if (doesCommercialInvolveQuantity(auditComm) && physQty != null) {
        totalPieces += qtyUsedVal;
        if (isMetro) {
          metroPieces += qtyUsedVal;
        } else {
          nonMetroPieces += qtyUsedVal;
        }
      }

      totalMandays += assignedAuditors;

      Double lineAmount = calc.amount();
      String lineExplanation = calc.explanation();
      if (isZeroAuditors) {
        lineAmount = null;
        if (!isMissingPhysQty && auditComm != null && isCommercialConfigured(auditComm)) {
          lineExplanation =
              "Completed audit has 0 assigned auditors; billing cannot be generated.";
        }
      }

      if (lineAmount != null) {
        brandTotalAmount += lineAmount;
        hasComputedLineAmount = true;
        if (isMetro) {
          metroAmount += lineAmount;
        } else {
          nonMetroAmount += lineAmount;
        }
      }

      if (detailed.matchedSlabIndex() != null
          && brandCurrentComm != null
          && Objects.equals(
              brandCurrentComm.getId(), auditComm != null ? auditComm.getId() : null)) {
        int sIdx = detailed.matchedSlabIndex();
        long[] stats = slabAuditStats.computeIfAbsent(sIdx, k -> new long[5]);
        stats[0]++;
        if (isMetro) {
          stats[1]++;
          stats[3] += qtyUsedVal;
        } else {
          stats[2]++;
          stats[4] += qtyUsedVal;
        }
        if (lineAmount != null) {
          slabAmountTotals.merge(sIdx, lineAmount, Double::sum);
        }
      }

      ProformaInvoice pi = audit.getProforma();
      lineItems.add(
          new AuditBillingLineItem(
              audit.getId(),
              pi != null ? pi.getNumber() : null,
              pi != null ? pi.getCreationDate() : null,
              auditComm != null ? auditComm.getCommercialNo() : null,
              auditCommType,
              store != null ? store.getCode() : null,
              store != null ? store.getName() : null,
              store != null && store.getStoreType() != null ? store.getStoreType().name() : null,
              store != null ? store.getGstin() : null,
              city != null ? city.getName() : null,
              city != null ? city.getState() : null,
              city != null ? city.getZone() : null,
              isMetro,
              audit.getAuditDate(),
              audit.getCompleted() != null
                  ? (audit.getCompleted().getApprovedAt() != null
                      ? audit.getCompleted().getApprovedAt().toLocalDate()
                      : (audit.getCompleted().getSubmittedAt() != null
                          ? audit.getCompleted().getSubmittedAt().toLocalDate()
                          : null))
                  : null,
              status,
              audit.getProjectManagerName(),
              sohQty,
              audit.getStockValue(),
              physQty,
              physVal,
              calc.quantityUsed(),
              assignedAuditors,
              calc.rateApplied(),
              detailed.minimumFixed(),
              detailed.perPieceRate(),
              detailed.fixedRate(),
              detailed.slabRange(),
              detailed.matchedSlabLabel(),
              lineAmount != null ? round2(lineAmount) : null,
              lineExplanation,
              isMissingPhysQty,
              isZeroAuditors));
    }

    boolean hasMultipleCommercials = auditsByCommercialKey.size() > 1;

    List<SlabBreakdownItem> slabBreakdowns = new ArrayList<>();
    if (!hasMultipleCommercials) {
      for (ParsedSlab slab : parsedCurrentSlabs) {
        long[] stats = slabAuditStats.getOrDefault(slab.index(), new long[5]);
        Double subTotal = slabAmountTotals.get(slab.index());
        slabBreakdowns.add(
            new SlabBreakdownItem(
                slab.minQty(),
                slab.maxQty(),
                slab.rangeLabel(),
                slab.slabType(),
                slab.fixedPrice(),
                slab.fixedPriceMetro(),
                slab.fixedPriceNonMetro(),
                slab.perPieceMetro(),
                slab.perPieceNonMetro(),
                stats[0],
                stats[1],
                stats[2],
                stats[3],
                stats[4],
                stats[3] + stats[4],
                subTotal != null ? round2(subTotal) : 0.0));
      }
    }

    List<String> formulaSteps =
        buildBrandFormulaSteps(
            brandCurrentComm,
            brandAudits,
            lineItems,
            auditsByCommercialKey,
            hasMultipleCommercials,
            slabBreakdowns,
            hasComputedLineAmount ? round2(brandTotalAmount) : null);

    Double finalBrandAmount;
    if (auditCount == 0) {
      finalBrandAmount = configured ? Double.valueOf(0.0) : null;
    } else {
      finalBrandAmount = hasComputedLineAmount ? Double.valueOf(round2(brandTotalAmount)) : null;
    }

    return new BrandBillingBreakdown(
        brand.getId(),
        brand.getName(),
        brandCurrentComm != null ? brandCurrentComm.getCommercialNo() : null,
        currentCommType,
        configured,
        commercialSummary,
        brandCurrentComm != null ? brandCurrentComm.getFixedPrice() : null,
        brandCurrentComm != null ? brandCurrentComm.getFixedPriceMetro() : null,
        brandCurrentComm != null ? brandCurrentComm.getFixedPriceNonMetro() : null,
        brandCurrentComm != null ? brandCurrentComm.getPerPieceMetro() : null,
        brandCurrentComm != null ? brandCurrentComm.getPerPieceNonMetro() : null,
        brandCurrentComm != null ? brandCurrentComm.getStockThreshold() : null,
        brandCurrentComm != null ? brandCurrentComm.getPerAuditorPrice() : null,
        brandCurrentComm != null ? brandCurrentComm.getPerAuditorPriceMetro() : null,
        brandCurrentComm != null ? brandCurrentComm.getPerAuditorPriceNonMetro() : null,
        auditCount,
        completedCount,
        ongoingCount,
        unconfiguredCount,
        missingPhysicalQtyCount,
        zeroAuditorCount,
        hasMultipleCommercials,
        metroAuditCount,
        nonMetroAuditCount,
        metroPieces,
        nonMetroPieces,
        totalPieces,
        round2(metroAmount),
        round2(nonMetroAmount),
        totalMandays,
        finalBrandAmount,
        slabBreakdowns,
        formulaSteps,
        lineItems);
  }

  private List<String> buildBrandFormulaSteps(
      Commercial brandCurrentComm,
      List<Audit> brandAudits,
      List<AuditBillingLineItem> lineItems,
      Map<Long, List<Audit>> auditsByCommercialKey,
      boolean hasMultipleCommercials,
      List<SlabBreakdownItem> slabBreakdowns,
      Double totalAmount) {
    List<String> steps = new ArrayList<>();
    if (brandAudits.isEmpty()) {
      if (!isCommercialConfigured(brandCurrentComm)) {
        steps.add("No valid commercial agreement terms are configured for this brand.");
      } else {
        steps.add("Rate card: " + describeCommercial(brandCurrentComm));
        steps.add("0 completed audits in the selected duration → ₹0.00");
      }
      return steps;
    }

    if (hasMultipleCommercials) {
      steps.add(
          "This brand has completed audits locked to multiple commercial versions (due to commercial renewal). Each audit uses the commercial active when it was imported:");
      Map<Long, AuditBillingLineItem> lineByAuditId = new HashMap<>();
      for (AuditBillingLineItem li : lineItems) {
        lineByAuditId.put(li.auditId(), li);
      }
      for (Map.Entry<Long, List<Audit>> entry : auditsByCommercialKey.entrySet()) {
        List<Audit> groupAudits = entry.getValue();
        Commercial groupComm = groupAudits.get(0).getEffectiveCommercial();
        double groupSum = 0.0;
        for (Audit ga : groupAudits) {
          AuditBillingLineItem li = lineByAuditId.get(ga.getId());
          if (li != null && li.amount() != null) {
            groupSum += li.amount();
          }
        }
        String commLabel =
            groupComm != null
                ? (groupComm.getCommercialNo() != null
                        ? "#" + groupComm.getCommercialNo() + " · "
                        : "")
                    + describeCommercial(groupComm)
                : "Not configured";
        steps.add(
            groupAudits.size()
                + " completed audit(s) under ["
                + commLabel
                + "] → "
                + formatCurrency(round2(groupSum)));
      }
      steps.add("Brand Total = " + formatCurrency(totalAmount != null ? totalAmount : 0.0));
      return steps;
    }

    // All audits share one commercial
    Commercial comm = brandAudits.get(0).getEffectiveCommercial();
    if (!isCommercialConfigured(comm)) {
      steps.add("No valid commercial agreement terms are configured for this brand.");
      steps.add(
          formatInt(brandAudits.size())
              + " completed audit(s) found, but client billing cannot be calculated until commercial pricing is set.");
      return steps;
    }

    String commType = comm.getCommercialType().trim().toLowerCase(Locale.ROOT);
    long metroAudits = 0L;
    long nonMetroAudits = 0L;
    long metroPcs = 0L;
    long nonMetroPcs = 0L;
    double metroAmt = 0.0;
    double nonMetroAmt = 0.0;
    int withinThresh = 0;
    int aboveThresh = 0;
    long excessPcs = 0L;
    long mandaysSum = 0L;
    long missingPhysCount = 0L;
    long zeroAuditorCount = 0L;

    for (AuditBillingLineItem li : lineItems) {
      if (li.missingPhysicalQty()) missingPhysCount++;
      if (li.zeroAuditors()) zeroAuditorCount++;
      if (li.mandays() != null) mandaysSum += li.mandays();
      if (li.amount() != null) {
        if (li.isMetro()) {
          metroAudits++;
          metroAmt += li.amount();
          if (li.quantityUsed() != null) metroPcs += li.quantityUsed();
        } else {
          nonMetroAudits++;
          nonMetroAmt += li.amount();
          if (li.quantityUsed() != null) nonMetroPcs += li.quantityUsed();
        }
        if (comm.getStockThreshold() != null
            && comm.getStockThreshold() > 0
            && resolveFixedPrice(comm, li.isMetro()) != null
            && resolveFixedPrice(comm, li.isMetro()) > 0
            && li.quantityUsed() != null) {
          if (li.quantityUsed() <= comm.getStockThreshold()) {
            withinThresh++;
          } else {
            aboveThresh++;
            excessPcs += (li.quantityUsed() - comm.getStockThreshold());
          }
        }
      }
    }

    switch (commType) {
      case "fixed" -> {
        Double metroRate = resolveFixedPrice(comm, true);
        Double nonMetroRate = resolveFixedPrice(comm, false);
        if (Objects.equals(metroRate, nonMetroRate)) {
          double fixed = metroRate != null ? metroRate : 0.0;
          steps.add("Rate card: Fixed flat price of " + formatCurrency(fixed) + " per audit.");
          long validAudits = brandAudits.size() - zeroAuditorCount;
          steps.add(
              formatInt(validAudits)
                  + " completed audit(s) × "
                  + formatCurrency(fixed)
                  + " = "
                  + formatCurrency(totalAmount != null ? totalAmount : validAudits * fixed));
        } else {
          steps.add(
              "Rate card: Fixed price "
                  + formatCurrency(metroRate)
                  + " (Metro), "
                  + formatCurrency(nonMetroRate)
                  + " (Non-Metro) per audit.");
          if (metroAudits > 0) {
            steps.add(
                "Metro cities ("
                    + formatInt(metroAudits)
                    + " audit(s)): "
                    + formatCurrency(metroAmt));
          }
          if (nonMetroAudits > 0) {
            steps.add(
                "Non-Metro cities ("
                    + formatInt(nonMetroAudits)
                    + " audit(s)): "
                    + formatCurrency(nonMetroAmt));
          }
          steps.add("Brand Total = " + formatCurrency(totalAmount != null ? totalAmount : 0.0));
        }
      }
      case "per-piece", "perpiece", "fixed+per-piece" -> {
        Integer threshold = comm.getStockThreshold();
        Double baseFixed = comm.getFixedPrice();
        if (threshold != null && threshold > 0 && baseFixed != null && baseFixed > 0) {
          steps.add(
              "Rate card: Base "
                  + formatCurrency(baseFixed)
                  + " up to "
                  + formatInt(threshold)
                  + " physical pcs + excess at "
                  + formatCurrency(comm.getPerPieceMetro())
                  + "/pc (Metro) or "
                  + formatCurrency(comm.getPerPieceNonMetro())
                  + "/pc (Non-Metro).");
          if (withinThresh > 0) {
            steps.add(
                formatInt(withinThresh)
                    + " audit(s) within threshold (<= "
                    + formatInt(threshold)
                    + " pcs): "
                    + formatInt(withinThresh)
                    + " × "
                    + formatCurrency(baseFixed)
                    + " = "
                    + formatCurrency(withinThresh * baseFixed));
          }
          if (aboveThresh > 0) {
            steps.add(
                formatInt(aboveThresh)
                    + " audit(s) exceeded threshold by "
                    + formatInt(excessPcs)
                    + " total excess physical pcs.");
          }
        } else {
          steps.add(
              "Rate card: "
                  + formatCurrency(comm.getPerPieceMetro())
                  + "/pc (Metro), "
                  + formatCurrency(comm.getPerPieceNonMetro())
                  + "/pc (Non-Metro) based on Physical Stock Qty.");
        }
        if (metroAudits > 0) {
          steps.add(
              "Metro cities ("
                  + formatInt(metroAudits)
                  + " audit(s), "
                  + formatInt(metroPcs)
                  + " physical pcs): "
                  + formatCurrency(metroAmt));
        }
        if (nonMetroAudits > 0) {
          steps.add(
              "Non-Metro cities ("
                  + formatInt(nonMetroAudits)
                  + " audit(s), "
                  + formatInt(nonMetroPcs)
                  + " physical pcs): "
                  + formatCurrency(nonMetroAmt));
        }
        steps.add("Brand Total = " + formatCurrency(totalAmount != null ? totalAmount : 0.0));
      }
      case "min-fixed-per-piece" -> {
        Double minMetro = resolveFixedPrice(comm, true);
        Double minNonMetro = resolveFixedPrice(comm, false);
        steps.add(
            "Rate card: Higher per audit of Minimum "
                + formatCurrency(minMetro)
                + " (Metro) / "
                + formatCurrency(minNonMetro)
                + " (Non-Metro) OR "
                + formatCurrency(comm.getPerPieceMetro())
                + "/pc (Metro) / "
                + formatCurrency(comm.getPerPieceNonMetro())
                + "/pc (Non-Metro) based on Physical Stock Qty.");
        long minFloorCount =
            lineItems.stream()
                .filter(li -> li.amount() != null && "Minimum fixed".equals(li.slabApplied()))
                .count();
        long perPieceCount =
            lineItems.stream()
                .filter(li -> li.amount() != null && !"Minimum fixed".equals(li.slabApplied()))
                .count();
        if (minFloorCount > 0 || perPieceCount > 0) {
          steps.add(
              formatInt(minFloorCount)
                  + " audit(s) billed at minimum fixed; "
                  + formatInt(perPieceCount)
                  + " audit(s) billed at per-piece rate.");
        }
        if (metroAudits > 0) {
          steps.add(
              "Metro cities ("
                  + formatInt(metroAudits)
                  + " audit(s), "
                  + formatInt(metroPcs)
                  + " physical pcs): "
                  + formatCurrency(metroAmt));
        }
        if (nonMetroAudits > 0) {
          steps.add(
              "Non-Metro cities ("
                  + formatInt(nonMetroAudits)
                  + " audit(s), "
                  + formatInt(nonMetroPcs)
                  + " physical pcs): "
                  + formatCurrency(nonMetroAmt));
        }
        steps.add("Brand Total = " + formatCurrency(totalAmount != null ? totalAmount : 0.0));
      }
      case "slab" -> {
        steps.add(
            "Rate card (Slab Pricing): Each completed audit's Physical Stock Qty is matched to a quantity slab.");
        for (SlabBreakdownItem s : slabBreakdowns) {
          if (s.auditCount() == 0) continue;
          if ("fixed".equalsIgnoreCase(s.slabType())) {
            Double fm = s.fixedPriceMetro() != null ? s.fixedPriceMetro() : s.fixedPrice();
            Double fn = s.fixedPriceNonMetro() != null ? s.fixedPriceNonMetro() : s.fixedPrice();
            steps.add(
                "Slab ["
                    + s.rangeLabel()
                    + " @ Fixed "
                    + formatCurrency(fm)
                    + " Metro / "
                    + formatCurrency(fn)
                    + " Non-Metro]: "
                    + formatInt(s.auditCount())
                    + " audit(s) ("
                    + formatInt(s.totalPieces())
                    + " physical pcs) → "
                    + formatCurrency(s.subtotalAmount()));
          } else {
            steps.add(
                "Slab ["
                    + s.rangeLabel()
                    + " @ "
                    + formatCurrency(s.perPieceMetro())
                    + " Metro / "
                    + formatCurrency(s.perPieceNonMetro())
                    + " Non-Metro]: "
                    + formatInt(s.auditCount())
                    + " audit(s) ("
                    + formatInt(s.metroPieces())
                    + " Metro pcs + "
                    + formatInt(s.nonMetroPieces())
                    + " Non-Metro pcs) → "
                    + formatCurrency(s.subtotalAmount()));
          }
        }
        steps.add("Brand Total = " + formatCurrency(totalAmount != null ? totalAmount : 0.0));
      }
      case "mandays" -> {
        Double metroRate = resolvePerAuditorPrice(comm, true);
        Double nonMetroRate = resolvePerAuditorPrice(comm, false);
        if (Objects.equals(metroRate, nonMetroRate)) {
          double perAuditor = metroRate != null ? metroRate : 0.0;
          steps.add("Rate card: " + formatCurrency(perAuditor) + " per auditor-day (manday).");
          steps.add(
              formatInt(brandAudits.size() - zeroAuditorCount)
                  + " audit(s) totaling "
                  + formatInt(mandaysSum)
                  + " manday(s) × "
                  + formatCurrency(perAuditor)
                  + " = "
                  + formatCurrency(totalAmount != null ? totalAmount : mandaysSum * perAuditor));
        } else {
          steps.add(
              "Rate card: "
                  + formatCurrency(metroRate)
                  + " (Metro) / "
                  + formatCurrency(nonMetroRate)
                  + " (Non-Metro) per auditor-day (manday).");
          if (metroAudits > 0) {
            steps.add("Metro cities (" + formatInt(metroAudits) + " audit(s)): " + formatCurrency(metroAmt));
          }
          if (nonMetroAudits > 0) {
            steps.add("Non-Metro cities (" + formatInt(nonMetroAudits) + " audit(s)): " + formatCurrency(nonMetroAmt));
          }
          steps.add("Brand Total = " + formatCurrency(totalAmount != null ? totalAmount : 0.0));
        }
      }
      default -> steps.add("Unsupported commercial type: " + commType);
    }

    if (missingPhysCount > 0) {
      steps.add(
          "Warning: "
              + formatInt(missingPhysCount)
              + " completed audit(s) are missing physical stock quantity.");
    }
    if (zeroAuditorCount > 0) {
      steps.add(
          "Warning: "
              + formatInt(zeroAuditorCount)
              + " completed audit(s) have 0 assigned auditors.");
    }
    return steps;
  }

  public static boolean doesCommercialInvolveQuantity(Commercial commercial) {
    if (commercial == null || commercial.getCommercialType() == null) {
      return false;
    }
    String ct = commercial.getCommercialType().trim().toLowerCase(Locale.ROOT);
    return "per-piece".equals(ct)
        || "perpiece".equals(ct)
        || "fixed+per-piece".equals(ct)
        || "min-fixed-per-piece".equals(ct)
        || "slab".equals(ct);
  }

  public boolean isCommercialConfigured(Commercial comm) {
    if (comm == null || comm.getCommercialType() == null || comm.getCommercialType().isBlank()) {
      return false;
    }
    String type = comm.getCommercialType().trim().toLowerCase(Locale.ROOT);
    boolean hasFixed =
        comm.getFixedPriceMetro() != null
            || comm.getFixedPriceNonMetro() != null
            || comm.getFixedPrice() != null;
    boolean hasPerAuditor =
        comm.getPerAuditorPriceMetro() != null
            || comm.getPerAuditorPriceNonMetro() != null
            || comm.getPerAuditorPrice() != null;
    return switch (type) {
      case "fixed" -> hasFixed;
      case "per-piece", "perpiece", "fixed+per-piece" ->
          comm.getPerPieceMetro() != null || comm.getPerPieceNonMetro() != null;
      case "min-fixed-per-piece" ->
          hasFixed && (comm.getPerPieceMetro() != null || comm.getPerPieceNonMetro() != null);
      case "slab" -> !parseSlabs(comm.getCommercialSlabs()).isEmpty();
      case "mandays" -> hasPerAuditor;
      default -> false;
    };
  }

  public String describeCommercial(Commercial comm) {
    if (comm == null || comm.getCommercialType() == null || comm.getCommercialType().isBlank()) {
      return "Not configured";
    }
    String type = comm.getCommercialType().trim().toLowerCase(Locale.ROOT);
    return switch (type) {
      case "fixed" -> {
        Double fm = resolveFixedPrice(comm, true);
        Double fn = resolveFixedPrice(comm, false);
        if (fm == null && fn == null) {
          yield "Fixed (price not set)";
        }
        if (Objects.equals(fm, fn)) {
          yield "Fixed: " + formatCurrency(fm) + " / audit";
        }
        yield "Fixed: " + formatCurrency(fm) + " Metro | " + formatCurrency(fn) + " Non-Metro";
      }
      case "per-piece", "perpiece", "fixed+per-piece" -> {
        Double fm = resolveFixedPrice(comm, true);
        Double fn = resolveFixedPrice(comm, false);
        if (comm.getStockThreshold() != null
            && comm.getStockThreshold() > 0
            && (fm != null && fm > 0 || fn != null && fn > 0)) {
          yield "Base "
              + (Objects.equals(fm, fn)
                  ? formatCurrency(fm)
                  : formatCurrency(fm) + " M / " + formatCurrency(fn) + " NM")
              + " (≤ "
              + formatInt(comm.getStockThreshold())
              + " pcs) + Metro: "
              + formatCurrency(comm.getPerPieceMetro())
              + " | Non-Metro: "
              + formatCurrency(comm.getPerPieceNonMetro());
        }
        yield "Metro: "
            + formatCurrency(comm.getPerPieceMetro())
            + "/pc | Non-Metro: "
            + formatCurrency(comm.getPerPieceNonMetro())
            + "/pc";
      }
      case "min-fixed-per-piece" -> {
        Double fm = resolveFixedPrice(comm, true);
        Double fn = resolveFixedPrice(comm, false);
        String minLabel =
            Objects.equals(fm, fn)
                ? formatCurrency(fm)
                : formatCurrency(fm) + " Metro / " + formatCurrency(fn) + " Non-Metro";
        yield "Min Fixed: "
            + minLabel
            + " OR Metro: "
            + formatCurrency(comm.getPerPieceMetro())
            + "/pc | Non-Metro: "
            + formatCurrency(comm.getPerPieceNonMetro())
            + "/pc";
      }
      case "slab" -> {
        List<ParsedSlab> slabs = parseSlabs(comm.getCommercialSlabs());
        if (slabs.isEmpty()) {
          yield "Slab Pricing (slabs not set)";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < slabs.size(); i++) {
          if (i > 0) sb.append("; ");
          ParsedSlab s = slabs.get(i);
          sb.append(s.rangeLabel()).append(": ");
          if ("fixed".equalsIgnoreCase(s.slabType())) {
            Double fm = resolveSlabFixedPrice(s, true);
            Double fn = resolveSlabFixedPrice(s, false);
            if (Objects.equals(fm, fn)) {
              sb.append("Fixed ").append(formatCurrency(fm));
            } else {
              sb.append("Fixed ")
                  .append(formatCurrency(fm))
                  .append(" Metro / ")
                  .append(formatCurrency(fn))
                  .append(" Non-Metro");
            }
          } else {
            sb.append(formatCurrency(s.perPieceMetro()))
                .append(" Metro / ")
                .append(formatCurrency(s.perPieceNonMetro()))
                .append(" Non-Metro");
          }
        }
        yield sb.toString();
      }
      case "mandays" -> {
        Double am = resolvePerAuditorPrice(comm, true);
        Double an = resolvePerAuditorPrice(comm, false);
        if (am == null && an == null) {
          yield "Mandays (rate not set)";
        }
        if (Objects.equals(am, an)) {
          yield "Mandays: " + formatCurrency(am) + " / auditor";
        }
        yield "Mandays: "
            + formatCurrency(am)
            + " Metro | "
            + formatCurrency(an)
            + " Non-Metro / auditor";
      }
      default -> comm.getCommercialType();
    };
  }

  public static String formatDurationLabel(LocalDate from, LocalDate to) {
    if (from == null && to == null) {
      return "All Time";
    }
    if (from != null && to != null) {
      if (from.equals(to)) {
        return from.format(DATE_LABEL_FMT);
      }
      return from.format(DATE_LABEL_FMT) + " – " + to.format(DATE_LABEL_FMT);
    }
    if (from != null) {
      return "From " + from.format(DATE_LABEL_FMT);
    }
    return "Up to " + to.format(DATE_LABEL_FMT);
  }

  private static String formatCurrency(Double amount) {
    if (amount == null) {
      return "-";
    }
    NumberFormat nf = NumberFormat.getNumberInstance(IN_LOCALE);
    nf.setMinimumFractionDigits(2);
    nf.setMaximumFractionDigits(2);
    return "₹" + nf.format(amount);
  }

  private static String formatInt(long val) {
    return NumberFormat.getIntegerInstance(IN_LOCALE).format(val);
  }

  private static double round2(double val) {
    return Math.round(val * 100.0) / 100.0;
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
    if ("per-piece".equals(ct)
        || "perpiece".equals(ct)
        || "fixed+per-piece".equals(ct)
        || "min-fixed-per-piece".equals(ct)) {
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
