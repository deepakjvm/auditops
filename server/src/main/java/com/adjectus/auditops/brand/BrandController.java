package com.adjectus.auditops.brand;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.dto.BrandRequest;
import com.adjectus.auditops.brand.dto.CommercialSlab;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientService;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.storage.StorageService;

@RestController
public class BrandController {
  private final BrandService svc;
  private final ClientService clientSvc;
  private final StorageService storageService;
  private final BrandCommercialHistoryRepository commercialHistoryRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final BusinessHeadRepository businessHeadRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @Autowired
  public BrandController(
      BrandService brandService,
      ClientService clientService,
      @Autowired(required = false) StorageService storageService,
      BrandCommercialHistoryRepository commercialHistoryRepo,
      ProjectMgrRepository projectMgrRepo,
      BusinessHeadRepository businessHeadRepo) {
    this.svc = brandService;
    this.clientSvc = clientService;
    this.storageService = storageService;
    this.commercialHistoryRepo = commercialHistoryRepo;
    this.projectMgrRepo = projectMgrRepo;
    this.businessHeadRepo = businessHeadRepo;
  }

  public BrandController(
      BrandService brandService,
      ClientService clientService,
      BrandCommercialHistoryRepository commercialHistoryRepo,
      ProjectMgrRepository projectMgrRepo,
      BusinessHeadRepository businessHeadRepo) {
    this(brandService, clientService, null, commercialHistoryRepo, projectMgrRepo, businessHeadRepo);
  }

  private String resolveUserDisplayName(String email) {
    if (email == null || email.isBlank()) {
      return null;
    }
    var pmOpt = projectMgrRepo.findByEmail(email);
    if (pmOpt.isPresent()) {
      return pmOpt.get().getName();
    }
    var bhOpt = businessHeadRepo.findByEmailIgnoreCase(email);
    if (bhOpt.isPresent()) {
      return bhOpt.get().getName();
    }
    return email;
  }

  @GetMapping("/api/brands")
  public ResponseEntity<List<Brand>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    Long clientId = null;
    String q = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
      }
      if (root.has("clientId")) {
        clientId = root.get("clientId").asLong();
      } else if (root.has("client_id")) {
        clientId = root.get("client_id").asLong();
      }
      if (root.has("q")) {
        q = root.get("q").asText(null);
      } else if (root.has("name")) {
        q = root.get("name").asText(null);
      }
    }

    if (clientId != null && SecurityUtils.isCurrentUserPm()) {
      Optional<Client> clientOpt = clientSvc.getOne(clientId);
      if (clientOpt.isEmpty()) {
        return ResponseEntity.notFound().build();
      }
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (!clientSvc.isClientManagedOrCreatedByPm(clientId, pmEmail)) {
        return ResponseEntity.ok().headers(new HttpHeaders()).body(List.of());
      }
    }

    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by("name").ascending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Brand> page = svc.getAllWithFilters(clientId, q, pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "brands " + start + "-" + end + "/" + page.getTotalElements());

    List<Brand> list = page.getContent();
    if (storageService != null) {
      for (Brand b : list) {
        if (b.getCommercialAgreementUrl() != null && !b.getCommercialAgreementUrl().isBlank()) {
          try {
            String presigned = storageService.generatePresignedUrl(b.getCommercialAgreementUrl(), Duration.ofHours(24));
            if (presigned != null && !presigned.isBlank()) {
              b.setCommercialAgreementUrl(presigned);
            }
          } catch (Exception ignored) {
          }
        }
      }
    }

    return ResponseEntity.ok().headers(headers).body(list);
  }

  @GetMapping("/api/brands/{id}")
  public ResponseEntity<Brand> getOne(@PathVariable long id) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Brand brand = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (brand.getClient() != null
          && !clientSvc.isClientManagedOrCreatedByPm(brand.getClient().getId(), pmEmail)) {
        return ResponseEntity.notFound().build();
      }
    }
    if (brand.getCommercialAgreementUrl() != null && !brand.getCommercialAgreementUrl().isBlank() && storageService != null) {
      try {
        String presigned = storageService.generatePresignedUrl(brand.getCommercialAgreementUrl(), Duration.ofHours(24));
        if (presigned != null && !presigned.isBlank()) {
          brand.setCommercialAgreementUrl(presigned);
        }
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(brand);
  }

  @PostMapping(value = "/api/brands/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<Map<String, String>> uploadBrandDocument(
      @RequestPart("file") MultipartFile file) throws IOException {
    if (file == null || file.isEmpty()) {
      return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
    }
    if (storageService == null) {
      return ResponseEntity.internalServerError().body(Map.of("error", "StorageService not available"));
    }
    String url = storageService.upload(file, "brand-agreements");
    String presigned = null;
    try {
      presigned = storageService.generatePresignedUrl(url, Duration.ofHours(24));
    } catch (Exception ignored) {
    }
    return ResponseEntity.ok(
        Map.of(
            "url", url,
            "presignedUrl", presigned != null ? presigned : url,
            "fileName",
            file.getOriginalFilename() != null ? file.getOriginalFilename() : "commercial-agreement"));
  }

  private String extractCommercialSlabs(JsonNode node) {
    if (node == null || node.isNull()) {
      return null;
    }
    if (node.isTextual()) {
      return node.asText();
    }
    return node.toString();
  }

  private void validateBrandRequest(BrandRequest req) {
    if (req.name() == null || req.name().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand name is required");
    }
    if (req.clientId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client ID is required");
    }

    if (SecurityUtils.isCurrentUserPm()
        || req.commercialAgreementUrl() != null
        || req.commercialNo() != null
        || req.commercialType() != null) {
      if (req.commercialAgreementUrl() == null || req.commercialAgreementUrl().isBlank()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Commercial agreement document is required");
      }
      if (req.commercialNo() == null || req.commercialNo().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Commercial number is required");
      }
      if (req.commercialType() == null || req.commercialType().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Commercial type is required");
      }
      validateCommercialTypeFields(req);
    }
  }

  private void validateCommercialTypeFields(BrandRequest req) {
    String type = req.commercialType().trim().toLowerCase();
    switch (type) {
      case "fixed" -> {
        if (req.fixedPrice() == null || req.fixedPrice() <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Fixed price must be greater than 0");
        }
      }
      case "slab" -> {
        String slabsJson = extractCommercialSlabs(req.commercialSlabs());
        if (slabsJson == null || slabsJson.isBlank()) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "At least one commercial slab is required for slab pricing");
        }
        try {
          List<CommercialSlab> slabs =
              mapper.readValue(slabsJson, new TypeReference<List<CommercialSlab>>() {});
          if (slabs == null || slabs.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "At least one commercial slab is required for slab pricing");
          }
          for (int i = 0; i < slabs.size(); i++) {
            CommercialSlab slab = slabs.get(i);
            int slabNum = i + 1;
            if (slab.minQty() == null || slab.minQty() < 0) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": min quantity must be 0 or greater");
            }
            if (slab.maxQty() != null && slab.maxQty() < slab.minQty()) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "Slab #" + slabNum + ": max quantity (" + slab.maxQty() + ") cannot be less than min quantity (" + slab.minQty() + ")");
            }
            if (slab.slabType() == null || slab.slabType().isBlank()) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": pricing type ('fixed' or 'per-piece') is required");
            }
            String slabType = slab.slabType().trim().toLowerCase();
            if ("fixed".equals(slabType)) {
              if (slab.fixedPrice() == null || slab.fixedPrice() <= 0) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": fixed price must be greater than 0");
              }
            } else if ("per-piece".equals(slabType)) {
              if (slab.perPieceMetro() == null || slab.perPieceMetro() <= 0) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": per-piece metro rate must be greater than 0");
              }
              if (slab.perPieceNonMetro() == null || slab.perPieceNonMetro() <= 0) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": per-piece non-metro rate must be greater than 0");
              }
            } else {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "Slab #" + slabNum + ": invalid slab type '" + slab.slabType() + "'. Allowed: fixed, per-piece");
            }
          }

          // Validate that quantity ranges do not intersect
          for (int i = 0; i < slabs.size(); i++) {
            CommercialSlab s1 = slabs.get(i);
            for (int j = i + 1; j < slabs.size(); j++) {
              CommercialSlab s2 = slabs.get(j);
              boolean s1Unbounded = (s1.maxQty() == null);
              boolean s2Unbounded = (s2.maxQty() == null);
              boolean overlaps;
              if (s1Unbounded && s2Unbounded) {
                overlaps = true;
              } else if (s1Unbounded) {
                overlaps = (s2.maxQty() >= s1.minQty());
              } else if (s2Unbounded) {
                overlaps = (s1.maxQty() >= s2.minQty());
              } else {
                overlaps = (s1.minQty() <= s2.maxQty() && s2.minQty() <= s1.maxQty());
              }
              if (overlaps) {
                String r1 = s1.minQty() + " - " + (s1.maxQty() != null ? s1.maxQty() : "unbounded");
                String r2 = s2.minQty() + " - " + (s2.maxQty() != null ? s2.maxQty() : "unbounded");
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Slab ranges must not intersect: Slab #" + (i + 1) + " (" + r1 + ") overlaps with Slab #" + (j + 1) + " (" + r2 + ")");
              }
            }
          }
        } catch (ResponseStatusException rse) {
          throw rse;
        } catch (Exception e) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Invalid commercial slabs format: " + e.getMessage());
        }
      }
      case "per-piece" -> {
        if (req.perPieceMetro() == null || req.perPieceMetro() <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Per-piece metro price must be greater than 0");
        }
        if (req.perPieceNonMetro() == null || req.perPieceNonMetro() <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Per-piece non-metro price must be greater than 0");
        }
      }
      case "mandays" -> {
        if (req.perAuditorPrice() == null || req.perAuditorPrice() <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Per-auditor price must be greater than 0");
        }
      }
      default -> throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Invalid commercial type '"
              + req.commercialType()
              + "'. Allowed options: fixed, per-piece, slab, mandays");
    }
  }

  @PostMapping("/api/brands")
  public ResponseEntity<Brand> create(@RequestBody BrandRequest req) throws URISyntaxException {
    validateBrandRequest(req);

    Client client = null;
    if (req.clientId() != null) {
      Optional<Client> clientOpt = clientSvc.getOne(req.clientId());
      if (clientOpt.isEmpty()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client not found");
      }
      client = clientOpt.get();
      if (SecurityUtils.isCurrentUserPm()) {
        String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
        if (!clientSvc.isClientManagedOrCreatedByPm(client.getId(), pmEmail)) {
          throw new ResponseStatusException(
              HttpStatus.FORBIDDEN, "You are not authorized to add brands for this client");
        }
      }
    }

    Brand brand = new Brand();
    brand.setName(req.name().trim());
    brand.setClient(client);
    brand.setCommercialAgreementUrl(req.commercialAgreementUrl());
    brand.setCommercialNo(req.commercialNo() != null ? req.commercialNo().trim() : null);
    brand.setCommercialType(
        req.commercialType() != null ? req.commercialType().trim().toLowerCase() : null);
    brand.setFixedPrice(req.fixedPrice());
    brand.setPerPieceMetro(req.perPieceMetro());
    brand.setPerPieceNonMetro(req.perPieceNonMetro());
    brand.setStockThreshold(req.stockThreshold());
    brand.setPerAuditorPrice(req.perAuditorPrice());
    brand.setCommercialSlabs(extractCommercialSlabs(req.commercialSlabs()));

    String currentUserEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
    brand.setCommercialCreatedByEmail(currentUserEmail);
    brand.setCommercialCreatedByName(resolveUserDisplayName(currentUserEmail));
    brand.setCommercialCreatedAt(java.time.LocalDateTime.now());

    Brand created = svc.create(brand);
    return ResponseEntity.created(new URI("/api/brands/" + created.getId())).body(created);
  }

  @PutMapping("/api/brands/{id}")
  public ResponseEntity<Brand> update(@PathVariable long id, @RequestBody BrandRequest req) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Brand brand = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (brand.getClient() != null
          && !clientSvc.isClientManagedOrCreatedByPm(brand.getClient().getId(), pmEmail)) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to update this brand");
      }
    }

    if (req.name() != null) {
      if (req.name().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand name cannot be blank");
      }
      brand.setName(req.name().trim());
    }
    if (req.clientId() != null) {
      Optional<Client> clientOpt = clientSvc.getOne(req.clientId());
      clientOpt.ifPresent(brand::setClient);
    }
    if (req.commercialAgreementUrl() != null) {
      brand.setCommercialAgreementUrl(req.commercialAgreementUrl());
    }
    if (req.commercialNo() != null) {
      brand.setCommercialNo(req.commercialNo().trim());
    }
    if (req.commercialType() != null) {
      validateCommercialTypeFields(req);
      brand.setCommercialType(req.commercialType().trim().toLowerCase());
    }
    if (req.fixedPrice() != null) {
      brand.setFixedPrice(req.fixedPrice());
    }
    if (req.perPieceMetro() != null) {
      brand.setPerPieceMetro(req.perPieceMetro());
    }
    if (req.perPieceNonMetro() != null) {
      brand.setPerPieceNonMetro(req.perPieceNonMetro());
    }
    if (req.stockThreshold() != null) {
      brand.setStockThreshold(req.stockThreshold());
    }
    if (req.perAuditorPrice() != null) {
      brand.setPerAuditorPrice(req.perAuditorPrice());
    }
    if (req.commercialSlabs() != null) {
      brand.setCommercialSlabs(extractCommercialSlabs(req.commercialSlabs()));
    }
    if (req.commercialType() != null || req.commercialNo() != null || req.commercialAgreementUrl() != null) {
      if (brand.getCommercialCreatedAt() == null) {
        String currentUserEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
        brand.setCommercialCreatedByEmail(currentUserEmail);
        brand.setCommercialCreatedByName(resolveUserDisplayName(currentUserEmail));
        brand.setCommercialCreatedAt(java.time.LocalDateTime.now());
      }
    }

    Brand updated = svc.update(brand);
    return ResponseEntity.ok().body(updated);
  }

  @DeleteMapping("/api/brands/{id}")
  public ResponseEntity<Brand> delete(@PathVariable long id) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Brand brand = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (brand.getClient() != null
          && !clientSvc.isClientManagedOrCreatedByPm(brand.getClient().getId(), pmEmail)) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to delete this brand");
      }
    }
    svc.delete(brand);
    return ResponseEntity.ok().body(brand);
  }

  @GetMapping("/api/brands/{id}/commercial-history")
  public ResponseEntity<List<BrandCommercialHistory>> getCommercialHistory(@PathVariable long id) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Brand brand = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (brand.getClient() != null
          && !clientSvc.isClientManagedOrCreatedByPm(brand.getClient().getId(), pmEmail)) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to view commercial history for this brand");
      }
    }

    List<BrandCommercialHistory> historyList =
        commercialHistoryRepo.findByBrandId(id, Sort.by(Sort.Direction.DESC, "archivedAt"));

    if (storageService != null) {
      for (BrandCommercialHistory h : historyList) {
        if (h.getCommercialAgreementUrl() != null && !h.getCommercialAgreementUrl().isBlank()) {
          try {
            String presigned =
                storageService.generatePresignedUrl(h.getCommercialAgreementUrl(), Duration.ofHours(24));
            if (presigned != null && !presigned.isBlank()) {
              h.setCommercialAgreementUrl(presigned);
            }
          } catch (Exception ignored) {
          }
        }
      }
    }

    return ResponseEntity.ok(historyList);
  }

  @PostMapping("/api/brands/{id}/renew-commercial")
  public ResponseEntity<Brand> renewCommercial(
      @PathVariable long id, @RequestBody BrandRequest req) {
    Optional<Brand> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Brand brand = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (brand.getClient() != null
          && !clientSvc.isClientManagedOrCreatedByPm(brand.getClient().getId(), pmEmail)) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You are not authorized to renew commercial terms for this brand");
      }
    }

    // 1. Archive previous commercial data if present
    if (brand.getCommercialAgreementUrl() != null
        || brand.getCommercialNo() != null
        || brand.getCommercialType() != null) {
      BrandCommercialHistory history = new BrandCommercialHistory();
      history.setBrand(brand);
      history.setCommercialAgreementUrl(brand.getCommercialAgreementUrl());
      history.setCommercialNo(brand.getCommercialNo());
      history.setCommercialType(brand.getCommercialType());
      history.setFixedPrice(brand.getFixedPrice());
      history.setPerPieceMetro(brand.getPerPieceMetro());
      history.setPerPieceNonMetro(brand.getPerPieceNonMetro());
      history.setStockThreshold(brand.getStockThreshold());
      history.setPerAuditorPrice(brand.getPerAuditorPrice());
      history.setCommercialSlabs(brand.getCommercialSlabs());

      // Preserve creator metadata of the commercial being archived
      history.setCommercialCreatedByName(brand.getCommercialCreatedByName());
      history.setCommercialCreatedByEmail(brand.getCommercialCreatedByEmail());
      history.setCommercialCreatedAt(brand.getCommercialCreatedAt());

      history.setArchivedAt(java.time.LocalDateTime.now());
      String actingEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      history.setArchivedByName(resolveUserDisplayName(actingEmail));
      history.setArchivedByEmail(actingEmail);
      commercialHistoryRepo.save(history);
    }

    // 2. Validate new commercial data
    if (req.commercialAgreementUrl() == null || req.commercialAgreementUrl().isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Commercial agreement document is required");
    }
    if (req.commercialNo() == null || req.commercialNo().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Commercial number is required");
    }
    if (req.commercialType() == null || req.commercialType().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Commercial type is required");
    }
    validateCommercialTypeFields(req);

    // 3. Update brand with new commercial values
    brand.setCommercialAgreementUrl(req.commercialAgreementUrl());
    brand.setCommercialNo(req.commercialNo().trim());
    brand.setCommercialType(req.commercialType().trim().toLowerCase());
    brand.setFixedPrice(req.fixedPrice());
    brand.setPerPieceMetro(req.perPieceMetro());
    brand.setPerPieceNonMetro(req.perPieceNonMetro());
    brand.setStockThreshold(req.stockThreshold());
    brand.setPerAuditorPrice(req.perAuditorPrice());
    brand.setCommercialSlabs(extractCommercialSlabs(req.commercialSlabs()));

    String actingEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
    brand.setCommercialCreatedByEmail(actingEmail);
    brand.setCommercialCreatedByName(resolveUserDisplayName(actingEmail));
    brand.setCommercialCreatedAt(java.time.LocalDateTime.now());

    Brand updated = svc.update(brand);
    return ResponseEntity.ok(updated);
  }
}
