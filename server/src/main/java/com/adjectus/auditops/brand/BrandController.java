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
import org.springframework.transaction.annotation.Transactional;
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
  private final CommercialRepository commercialRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final BusinessHeadRepository businessHeadRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @Autowired
  public BrandController(
      BrandService brandService,
      ClientService clientService,
      @Autowired(required = false) StorageService storageService,
      CommercialRepository commercialRepo,
      ProjectMgrRepository projectMgrRepo,
      BusinessHeadRepository businessHeadRepo) {
    this.svc = brandService;
    this.clientSvc = clientService;
    this.storageService = storageService;
    this.commercialRepo = commercialRepo;
    this.projectMgrRepo = projectMgrRepo;
    this.businessHeadRepo = businessHeadRepo;
  }

  public BrandController(
      BrandService brandService,
      ClientService clientService,
      CommercialRepository commercialRepo,
      ProjectMgrRepository projectMgrRepo,
      BusinessHeadRepository businessHeadRepo) {
    this(brandService, clientService, null, commercialRepo, projectMgrRepo, businessHeadRepo);
  }

  private void populateCreator(Commercial commercial) {
    String userEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
    if (userEmail == null || userEmail.isBlank()) {
      return;
    }
    if (projectMgrRepo != null) {
      projectMgrRepo.findByEmailIgnoreCase(userEmail).ifPresent(commercial::setCreatedByPm);
    }
    if (commercial.getCreatedByPm() == null && businessHeadRepo != null) {
      businessHeadRepo.findByEmailIgnoreCase(userEmail).ifPresent(commercial::setCreatedByBh);
    }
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
        Commercial comm = b.getCurrentCommercial();
        if (comm != null && comm.getCommercialAgreementUrl() != null && !comm.getCommercialAgreementUrl().isBlank()) {
          try {
            String presigned = storageService.generatePresignedUrl(comm.getCommercialAgreementUrl(), Duration.ofHours(24));
            if (presigned != null && !presigned.isBlank()) {
              comm.setCommercialAgreementUrl(presigned);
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
    Commercial comm = brand.getCurrentCommercial();
    if (comm != null && comm.getCommercialAgreementUrl() != null && !comm.getCommercialAgreementUrl().isBlank() && storageService != null) {
      try {
        String presigned = storageService.generatePresignedUrl(comm.getCommercialAgreementUrl(), Duration.ofHours(24));
        if (presigned != null && !presigned.isBlank()) {
          comm.setCommercialAgreementUrl(presigned);
        }
      } catch (Exception ignored) {
      }
    }
    return ResponseEntity.ok(brand);
  }

  private BrandRequest parseBrandRequestJson(String dataJson) {
    if (dataJson == null || dataJson.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand data is required");
    }
    try {
      return mapper.readValue(dataJson, BrandRequest.class);
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid brand request payload");
    }
  }

  private String resolveUploadedAgreementUrl(MultipartFile agreementFile, String fallbackUrl)
      throws IOException {
    if (agreementFile != null && !agreementFile.isEmpty()) {
      if (storageService == null) {
        throw new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR, "StorageService not available");
      }
      return storageService.upload(agreementFile, "brand-agreements");
    }
    if (fallbackUrl == null || fallbackUrl.isBlank()) {
      return null;
    }
    return storageService != null ? storageService.stripPresignedQuery(fallbackUrl) : fallbackUrl;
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

  private void validateBrandRequest(BrandRequest req, boolean hasUploadedFile) {
    if (req.name() == null || req.name().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand name is required");
    }
    if (req.clientId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client ID is required");
    }

    if (SecurityUtils.isCurrentUserPm()
        || hasUploadedFile
        || req.commercialAgreementUrl() != null
        || req.commercialNo() != null
        || req.commercialType() != null) {
      if (!hasUploadedFile
          && (req.commercialAgreementUrl() == null || req.commercialAgreementUrl().isBlank())) {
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

  private Double resolveFixedMetro(BrandRequest req) {
    return req.fixedPriceMetro() != null ? req.fixedPriceMetro() : req.fixedPrice();
  }

  private Double resolveFixedNonMetro(BrandRequest req) {
    return req.fixedPriceNonMetro() != null ? req.fixedPriceNonMetro() : req.fixedPrice();
  }

  private Double resolveAuditorMetro(BrandRequest req) {
    return req.perAuditorPriceMetro() != null ? req.perAuditorPriceMetro() : req.perAuditorPrice();
  }

  private Double resolveAuditorNonMetro(BrandRequest req) {
    return req.perAuditorPriceNonMetro() != null
        ? req.perAuditorPriceNonMetro()
        : req.perAuditorPrice();
  }

  private void validateCommercialTypeFields(BrandRequest req) {
    String type = req.commercialType().trim().toLowerCase();
    switch (type) {
      case "fixed" -> {
        Double metro = resolveFixedMetro(req);
        Double nonMetro = resolveFixedNonMetro(req);
        if (metro == null || metro <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Fixed metro price must be greater than 0");
        }
        if (nonMetro == null || nonMetro <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Fixed non-metro price must be greater than 0");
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
              Double slabMetro =
                  slab.fixedPriceMetro() != null ? slab.fixedPriceMetro() : slab.fixedPrice();
              Double slabNonMetro =
                  slab.fixedPriceNonMetro() != null ? slab.fixedPriceNonMetro() : slab.fixedPrice();
              if (slabMetro == null || slabMetro <= 0) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": fixed metro price must be greater than 0");
              }
              if (slabNonMetro == null || slabNonMetro <= 0) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Slab #" + slabNum + ": fixed non-metro price must be greater than 0");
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
      case "min-fixed-per-piece" -> {
        Double metro = resolveFixedMetro(req);
        Double nonMetro = resolveFixedNonMetro(req);
        if (metro == null || metro <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Minimum fixed metro price must be greater than 0");
        }
        if (nonMetro == null || nonMetro <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Minimum fixed non-metro price must be greater than 0");
        }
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
        Double metro = resolveAuditorMetro(req);
        Double nonMetro = resolveAuditorNonMetro(req);
        if (metro == null || metro <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Per-auditor metro price must be greater than 0");
        }
        if (nonMetro == null || nonMetro <= 0) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Per-auditor non-metro price must be greater than 0");
        }
      }
      default -> throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Invalid commercial type '"
              + req.commercialType()
              + "'. Allowed options: fixed, per-piece, min-fixed-per-piece, slab, mandays");
    }
  }

  @PostMapping(value = "/api/brands", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Brand> create(@RequestBody BrandRequest req)
      throws URISyntaxException, IOException {
    return createBrandInternal(req, null);
  }

  @PostMapping(value = "/api/brands", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Brand> createMultipart(
      @RequestPart("data") String dataJson,
      @RequestPart(value = "agreementFile", required = false) MultipartFile agreementFile)
      throws URISyntaxException, IOException {
    return createBrandInternal(parseBrandRequestJson(dataJson), agreementFile);
  }

  private ResponseEntity<Brand> createBrandInternal(
      BrandRequest req, MultipartFile agreementFile) throws URISyntaxException, IOException {
    boolean hasUploadedFile = agreementFile != null && !agreementFile.isEmpty();
    validateBrandRequest(req, hasUploadedFile);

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

    if (client != null) {
      String trimmedBrandName = req.name().trim();
      if (SecurityUtils.isCurrentUserPm()) {
        String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
        if (svc.existsBrandWithNameForPm(trimmedBrandName, pmEmail, null)) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "You already have a brand named '"
                  + trimmedBrandName
                  + "'. Brand names must be unique across all clients you manage.");
        }
      } else {
        if (svc.existsByNameAndClient(trimmedBrandName, client.getId(), null)) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Brand '" + trimmedBrandName + "' already exists under this client.");
        }
        for (com.adjectus.auditops.auth.ProjectManager pm :
            clientSvc.findManagingPmsForClient(client.getId())) {
          if (pm.getEmail() != null
              && svc.existsBrandWithNameForPm(trimmedBrandName, pm.getEmail(), null)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Project manager '"
                    + (pm.getName() != null ? pm.getName() : pm.getEmail())
                    + "' already has a brand named '"
                    + trimmedBrandName
                    + "'. Brand names must be unique per project manager.");
          }
        }
      }
    }

    Brand brand = new Brand();
    brand.setName(req.name().trim());
    brand.setClient(client);

    boolean hasCommercial =
        hasUploadedFile
            || req.commercialNo() != null
            || req.commercialType() != null
            || req.commercialAgreementUrl() != null;
    if (hasCommercial) {
      String agreementUrl = resolveUploadedAgreementUrl(agreementFile, req.commercialAgreementUrl());
      Commercial comm = Commercial.builder()
          .brand(brand)
          .commercialAgreementUrl(agreementUrl)
          .commercialNo(req.commercialNo() != null ? req.commercialNo().trim() : null)
          .commercialType(req.commercialType() != null ? req.commercialType().trim().toLowerCase() : null)
          .fixedPrice(req.fixedPrice() != null ? req.fixedPrice() : resolveFixedMetro(req))
          .fixedPriceMetro(resolveFixedMetro(req))
          .fixedPriceNonMetro(resolveFixedNonMetro(req))
          .perPieceMetro(req.perPieceMetro())
          .perPieceNonMetro(req.perPieceNonMetro())
          .stockThreshold(req.stockThreshold())
          .perAuditorPrice(
              req.perAuditorPrice() != null ? req.perAuditorPrice() : resolveAuditorMetro(req))
          .perAuditorPriceMetro(resolveAuditorMetro(req))
          .perAuditorPriceNonMetro(resolveAuditorNonMetro(req))
          .commercialSlabs(extractCommercialSlabs(req.commercialSlabs()))
          .commercialCreatedAt(java.time.LocalDateTime.now())
          .build();
      populateCreator(comm);
      brand.setCurrentCommercial(comm);
    }

    Brand created = svc.create(brand);
    return ResponseEntity.created(new URI("/api/brands/" + created.getId())).body(created);
  }

  @PutMapping(value = "/api/brands/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Brand> update(@PathVariable long id, @RequestBody BrandRequest req)
      throws IOException {
    return updateBrandInternal(id, req, null);
  }

  @PutMapping(value = "/api/brands/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Brand> updateMultipart(
      @PathVariable long id,
      @RequestPart("data") String dataJson,
      @RequestPart(value = "agreementFile", required = false) MultipartFile agreementFile)
      throws IOException {
    return updateBrandInternal(id, parseBrandRequestJson(dataJson), agreementFile);
  }

  private ResponseEntity<Brand> updateBrandInternal(
      long id, BrandRequest req, MultipartFile agreementFile) throws IOException {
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

    Client targetClient = brand.getClient();
    if (req.clientId() != null) {
      Optional<Client> clientOpt = clientSvc.getOne(req.clientId());
      if (clientOpt.isEmpty()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client not found");
      }
      targetClient = clientOpt.get();
      if (SecurityUtils.isCurrentUserPm()) {
        String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
        if (!clientSvc.isClientManagedOrCreatedByPm(targetClient.getId(), pmEmail)) {
          throw new ResponseStatusException(
              HttpStatus.FORBIDDEN, "You are not authorized to move this brand to that client");
        }
      }
    }

    String targetName = brand.getName();
    if (req.name() != null) {
      if (req.name().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand name cannot be blank");
      }
      targetName = req.name().trim();
    }

    if (targetClient != null && targetName != null) {
      if (SecurityUtils.isCurrentUserPm()) {
        String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
        if (svc.existsBrandWithNameForPm(targetName, pmEmail, brand.getId())) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "You already have a brand named '"
                  + targetName
                  + "'. Brand names must be unique across all clients you manage.");
        }
      } else {
        if (svc.existsByNameAndClient(targetName, targetClient.getId(), brand.getId())) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Brand '" + targetName + "' already exists under this client.");
        }
        for (com.adjectus.auditops.auth.ProjectManager pm :
            clientSvc.findManagingPmsForClient(targetClient.getId())) {
          if (pm.getEmail() != null
              && svc.existsBrandWithNameForPm(targetName, pm.getEmail(), brand.getId())) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Project manager '"
                    + (pm.getName() != null ? pm.getName() : pm.getEmail())
                    + "' already has a brand named '"
                    + targetName
                    + "'. Brand names must be unique per project manager.");
          }
        }
      }
    }

    brand.setName(targetName);
    if (req.clientId() != null) {
      brand.setClient(targetClient);
    }

    boolean hasUploadedFile = agreementFile != null && !agreementFile.isEmpty();
    Commercial comm = brand.getCurrentCommercial();
    boolean hasCommercialFields =
        hasUploadedFile
            || req.commercialAgreementUrl() != null
            || req.commercialNo() != null
            || req.commercialType() != null
            || req.fixedPrice() != null
            || req.fixedPriceMetro() != null
            || req.fixedPriceNonMetro() != null
            || req.perPieceMetro() != null
            || req.perPieceNonMetro() != null
            || req.stockThreshold() != null
            || req.perAuditorPrice() != null
            || req.perAuditorPriceMetro() != null
            || req.perAuditorPriceNonMetro() != null
            || req.commercialSlabs() != null;

    if (hasCommercialFields) {
      if (comm == null) {
        comm = new Commercial();
        comm.setBrand(brand);
        populateCreator(comm);
        comm.setCommercialCreatedAt(java.time.LocalDateTime.now());
        brand.setCurrentCommercial(comm);
      }
      if (hasUploadedFile || req.commercialAgreementUrl() != null) {
        String oldAgreementUrl = comm.getCommercialAgreementUrl();
        String newAgreementUrl =
            resolveUploadedAgreementUrl(agreementFile, req.commercialAgreementUrl());
        boolean sameObject =
            storageService != null && storageService.isSameObject(oldAgreementUrl, newAgreementUrl);
        if (!sameObject) {
          if (storageService != null
              && oldAgreementUrl != null
              && !oldAgreementUrl.isBlank()
              && (comm.getId() == null
                  || commercialRepo.countByCommercialAgreementUrlAndIdNot(
                          oldAgreementUrl, comm.getId())
                      == 0)) {
            storageService.deleteAfterCommit(oldAgreementUrl);
          }
          comm.setCommercialAgreementUrl(newAgreementUrl);
        } else if (oldAgreementUrl != null && oldAgreementUrl.contains("X-Amz-") && newAgreementUrl != null) {
          comm.setCommercialAgreementUrl(newAgreementUrl);
        }
      }
      if (req.commercialNo() != null) {
        comm.setCommercialNo(req.commercialNo().trim());
      }
      if (req.commercialType() != null) {
        validateCommercialTypeFields(req);
        comm.setCommercialType(req.commercialType().trim().toLowerCase());
      }
      if (req.fixedPrice() != null) {
        comm.setFixedPrice(req.fixedPrice());
      }
      if (resolveFixedMetro(req) != null) {
        comm.setFixedPriceMetro(resolveFixedMetro(req));
      }
      if (resolveFixedNonMetro(req) != null) {
        comm.setFixedPriceNonMetro(resolveFixedNonMetro(req));
      }
      if (req.perPieceMetro() != null) {
        comm.setPerPieceMetro(req.perPieceMetro());
      }
      if (req.perPieceNonMetro() != null) {
        comm.setPerPieceNonMetro(req.perPieceNonMetro());
      }
      if (req.stockThreshold() != null) {
        comm.setStockThreshold(req.stockThreshold());
      }
      if (req.perAuditorPrice() != null) {
        comm.setPerAuditorPrice(req.perAuditorPrice());
      }
      if (resolveAuditorMetro(req) != null) {
        comm.setPerAuditorPriceMetro(resolveAuditorMetro(req));
      }
      if (resolveAuditorNonMetro(req) != null) {
        comm.setPerAuditorPriceNonMetro(resolveAuditorNonMetro(req));
      }
      if (req.commercialSlabs() != null) {
        comm.setCommercialSlabs(extractCommercialSlabs(req.commercialSlabs()));
      }
    }

    Brand updated = svc.update(brand);
    return ResponseEntity.ok().body(updated);
  }

  @DeleteMapping("/api/brands/{id}")
  @Transactional(rollbackFor = Exception.class)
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
    java.util.Set<String> agreementUrlsToDelete = new java.util.LinkedHashSet<>();
    if (storageService != null) {
      for (Commercial c : commercialRepo.findByBrandId(id, Sort.unsorted())) {
        String url = c.getCommercialAgreementUrl();
        if (url != null
            && !url.isBlank()
            && commercialRepo.countByCommercialAgreementUrlAndBrandIdNot(url, id) == 0) {
          agreementUrlsToDelete.add(url);
        }
      }
    }
    svc.delete(brand);
    if (storageService != null) {
      for (String url : agreementUrlsToDelete) {
        storageService.deleteAfterCommit(url);
      }
    }
    return ResponseEntity.ok().body(brand);
  }

  @GetMapping("/api/brands/{id}/commercial-history")
  public ResponseEntity<List<Commercial>> getCommercialHistory(@PathVariable long id) {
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

    Long currentCommId = brand.getCurrentCommercial() != null ? brand.getCurrentCommercial().getId() : -1L;
    List<Commercial> historyList =
        commercialRepo.findByBrandIdAndIdNot(id, currentCommId, Sort.by(Sort.Direction.DESC, "id"));

    if (storageService != null) {
      for (Commercial h : historyList) {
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

  @PostMapping(value = "/api/brands/{id}/renew-commercial", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Brand> renewCommercial(
      @PathVariable long id, @RequestBody BrandRequest req) throws IOException {
    return renewCommercialInternal(id, req, null);
  }

  @PostMapping(value = "/api/brands/{id}/renew-commercial", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Brand> renewCommercialMultipart(
      @PathVariable long id,
      @RequestPart("data") String dataJson,
      @RequestPart(value = "agreementFile", required = false) MultipartFile agreementFile)
      throws IOException {
    return renewCommercialInternal(id, parseBrandRequestJson(dataJson), agreementFile);
  }

  private ResponseEntity<Brand> renewCommercialInternal(
      long id, BrandRequest req, MultipartFile agreementFile) throws IOException {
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

    boolean hasUploadedFile = agreementFile != null && !agreementFile.isEmpty();
    // 1. Validate new commercial data
    if (!hasUploadedFile
        && (req.commercialAgreementUrl() == null || req.commercialAgreementUrl().isBlank())) {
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

    String agreementUrl = resolveUploadedAgreementUrl(agreementFile, req.commercialAgreementUrl());

    // 2. Create and set new active commercial
    Commercial newCommercial = Commercial.builder()
        .brand(brand)
        .commercialAgreementUrl(agreementUrl)
        .commercialNo(req.commercialNo().trim())
        .commercialType(req.commercialType().trim().toLowerCase())
        .fixedPrice(req.fixedPrice() != null ? req.fixedPrice() : resolveFixedMetro(req))
        .fixedPriceMetro(resolveFixedMetro(req))
        .fixedPriceNonMetro(resolveFixedNonMetro(req))
        .perPieceMetro(req.perPieceMetro())
        .perPieceNonMetro(req.perPieceNonMetro())
        .stockThreshold(req.stockThreshold())
        .perAuditorPrice(
            req.perAuditorPrice() != null ? req.perAuditorPrice() : resolveAuditorMetro(req))
        .perAuditorPriceMetro(resolveAuditorMetro(req))
        .perAuditorPriceNonMetro(resolveAuditorNonMetro(req))
        .commercialSlabs(extractCommercialSlabs(req.commercialSlabs()))
        .commercialCreatedAt(java.time.LocalDateTime.now())
        .build();
    populateCreator(newCommercial);

    commercialRepo.save(newCommercial);
    brand.setCurrentCommercial(newCommercial);

    Brand updated = svc.update(brand);
    return ResponseEntity.ok(updated);
  }
}
