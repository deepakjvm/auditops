package com.adjectus.auditops.vendor;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.AgGridFilterSupport;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.vendor.dto.VendorRequest;
import com.adjectus.auditops.vendor.dto.VendorResponse;
import com.adjectus.auditops.vendor.dto.VendorWorkload;

@RestController
public class VendorController {
  private final VendorService svc;
  private final VariableRepository variableRepo;
  private final com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo;
  private final com.adjectus.auditops.auth.BusinessHeadRepository businessHeadRepo;
  private final com.adjectus.auditops.audit.AssignedAgentRepository assignedAgentRepo;
  private final com.adjectus.auditops.audit.AuditRepository auditRepo;
  private final StorageService storageService;
  private static final ObjectMapper mapper = new ObjectMapper();

  @org.springframework.beans.factory.annotation.Autowired
  public VendorController(
      VendorService vendorService,
      VariableRepository variableRepository,
      com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo,
      com.adjectus.auditops.auth.BusinessHeadRepository businessHeadRepo,
      com.adjectus.auditops.audit.AssignedAgentRepository assignedAgentRepo,
      com.adjectus.auditops.audit.AuditRepository auditRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          StorageService storageService) {
    this.svc = vendorService;
    this.variableRepo = variableRepository;
    this.projectMgrRepo = projectMgrRepo;
    this.businessHeadRepo = businessHeadRepo;
    this.assignedAgentRepo = assignedAgentRepo;
    this.auditRepo = auditRepo;
    this.storageService = storageService;
  }

  public VendorController(
      VendorService vendorService,
      VariableRepository variableRepository,
      com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo,
      StorageService storageService) {
    this(vendorService, variableRepository, projectMgrRepo, null, null, null, storageService);
  }

  public VendorController(VendorService vendorService, VariableRepository variableRepository) {
    this(vendorService, variableRepository, null, null, null, null, null);
  }

  private void populateCreator(Vendor vendor) {
    if (vendor.getCreatedAt() == null) {
      vendor.setCreatedAt(java.time.LocalDateTime.now());
    }
    if (vendor.getHasCompletedAudits() == null) {
      vendor.setHasCompletedAudits(false);
    }
    if (vendor.getIsOyo() == null || !vendor.getIsOyo()) {
      vendor.setIsOyo(com.adjectus.auditops.security.SecurityUtils.isCurrentUserOyoPm());
    }
    com.adjectus.auditops.security.SecurityUtils.getCurrentUserEmail()
        .ifPresent(
            email -> {
              vendor.setCreatedByEmail(email);
              if (projectMgrRepo != null) {
                projectMgrRepo
                    .findByEmailIgnoreCase(email)
                    .ifPresent(pm -> vendor.setCreatedByName(pm.getName()));
              }
              if (vendor.getCreatedByName() == null && businessHeadRepo != null) {
                businessHeadRepo
                    .findByEmailIgnoreCase(email)
                    .ifPresent(bh -> vendor.setCreatedByName(bh.getName()));
              }
              if (vendor.getCreatedByName() == null) {
                vendor.setCreatedByName(email);
              }
            });
  }

  private void populateVendorExtras(List<Vendor> list) {
    if (list == null || list.isEmpty()) return;

    java.util.Set<Long> completedIds = new java.util.HashSet<>();
    if (assignedAgentRepo != null) {
      completedIds.addAll(assignedAgentRepo.findVendorIdsWithCompletedAudits());
    }

    java.util.Map<Long, java.time.LocalDate> lastUsedMap = new java.util.HashMap<>();
    if (auditRepo != null) {
      mergeLastUsed(lastUsedMap, auditRepo.findLastUsedDateByAssignedAgentVendor());
    }

    for (Vendor v : list) {
      v.setHasCompletedAudits(completedIds.contains(v.getId()));
      v.setLastUsedForAuditingDate(lastUsedMap.get(v.getId()));
    }
  }

  private void mergeLastUsed(
      java.util.Map<Long, java.time.LocalDate> map, List<Object[]> rows) {
    if (rows == null) return;
    for (Object[] row : rows) {
      if (row != null && row.length >= 2 && row[0] instanceof Long id && row[1] != null) {
        java.time.LocalDate date = null;
        if (row[1] instanceof java.time.LocalDate ld) {
          date = ld;
        } else if (row[1] instanceof java.sql.Date sd) {
          date = sd.toLocalDate();
        }
        if (date != null) {
          map.merge(id, date, (d1, d2) -> d1.isAfter(d2) ? d1 : d2);
        }
      }
    }
  }

  private String resolveTargetPmEmail(String filter, Long pmId) {
    if (!com.adjectus.auditops.security.SecurityUtils.isCurrentUserBusinessHead()) {
      return null;
    }
    Long targetPmId = pmId;
    if (targetPmId == null && filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        tools.jackson.databind.JsonNode node = mapper.readTree(filter);
        if (node.has("pmId") && !node.get("pmId").isNull()) {
          targetPmId = node.get("pmId").asLong();
        }
      } catch (Exception ignored) {
      }
    }
    if (targetPmId != null && projectMgrRepo != null) {
      return projectMgrRepo
          .findById(targetPmId)
          .map(com.adjectus.auditops.auth.ProjectManager::getEmail)
          .orElse(null);
    }
    return null;
  }


  @GetMapping("/api/vendors")
  public ResponseEntity<List<VendorResponse>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;
    Boolean activeFilter = null;
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        List<Vendor> list = svc.getMany(ids);
        if (Boolean.TRUE.equals(oyoFilter)) {
          list = list.stream().filter(v -> Boolean.TRUE.equals(v.getIsOyo())).toList();
        } else if (Boolean.FALSE.equals(oyoFilter)) {
          list = list.stream().filter(v -> !Boolean.TRUE.equals(v.getIsOyo())).toList();
        }
        populateVendorExtras(list);
        return ResponseEntity.ok().body(svc.toResponses(list));
      }
      if (root.has("active") && !root.get("active").isNull()) {
        activeFilter = root.get("active").asBoolean();
      }
      if (root.has("q")) {
        q = root.get("q").asText(null);
      } else if (root.has("name")) {
        q = root.get("name").asText(null);
      }
    }

    long[] rangeValues =
        (range != null && !range.isBlank()) ? RaQueryParser.parseRange(range) : new long[] {0, 24};

    Sort sorting =
        (sort != null && !sort.isBlank())
            ? RaQueryParser.parseSort(sort)
            : Sort.by("id").ascending();

    long offset = rangeValues[0];
    int limit = (int) (rangeValues[1] - rangeValues[0] + 1);
    if (limit <= 0) {
      limit = 25;
    }

    Pageable pageable = PageRequest.of((int) (offset / limit), limit, sorting);

    Page<Vendor> page =
        (q != null && !q.isBlank())
            ? svc.getAllWithFilter(q, activeFilter, oyoFilter, pageable)
            : svc.getAll(activeFilter, oyoFilter, pageable);
    populateVendorExtras(page.getContent());

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "vendors " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(svc.toResponses(page.getContent()));
  }

  @GetMapping("/api/vendors/{id}")
  public ResponseEntity<VendorResponse> getOne(@PathVariable long id) {
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    return svc.getOne(id)
        .filter(
            vendor -> {
              if (Boolean.TRUE.equals(oyoFilter)) {
                return Boolean.TRUE.equals(vendor.getIsOyo());
              } else if (Boolean.FALSE.equals(oyoFilter)) {
                return !Boolean.TRUE.equals(vendor.getIsOyo());
              }
              return true;
            })
        .map(
            vendor -> {
              boolean hasCompleted =
                  (auditRepo != null && auditRepo.hasCompletedAuditsForVendor(id))
                      || (assignedAgentRepo != null
                          && assignedAgentRepo.hasCompletedAuditsByVendorAgents(id));
              vendor.setHasCompletedAudits(hasCompleted);
              if (auditRepo != null) {
                vendor.setLastUsedForAuditingDate(auditRepo.findLastUsedDateForVendor(id));
              }
              return ResponseEntity.ok(svc.toResponse(vendor));
            })
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping(value = "/api/vendors", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<VendorResponse> create(@RequestBody VendorRequest reqBody)
      throws URISyntaxException {
    Vendor vendor = new Vendor();
    vendor.setName(reqBody.name());
    vendor.setPhoneNum(reqBody.phoneNum());
    vendor.setAgreementUrl(reqBody.agreementUrl());
    vendor.setCommercialUrl(reqBody.commercialUrl());
    vendor.setActive(reqBody.active() != null ? reqBody.active() : true);
    if (reqBody.dayFee() != null) {
      vendor.setDayFee(reqBody.dayFee());
    }
    if (reqBody.nightFee() != null) {
      vendor.setNightFee(reqBody.nightFee());
    }
    if (reqBody.fee() != null) {
      vendor.setFee(reqBody.fee());
    }
    populateCreator(vendor);
    Vendor createdVendor = svc.create(vendor);

    List<VendorRequest.VariableItem> varItems = reqBody.extractVariables();
    for (VendorRequest.VariableItem vItem : varItems) {
      if (!vItem.name().isBlank()) {
        Variable variable = new Variable(null, vItem.name(), vItem.phoneNum(), createdVendor);
        variableRepo.save(variable);
        createdVendor.getVariables().add(variable);
      }
    }

    boolean selfAlreadyInVariables =
        createdVendor.getVariables().stream()
            .anyMatch(
                v -> v.getName() != null && v.getName().trim().equalsIgnoreCase(createdVendor.getName().trim()));
    if (!selfAlreadyInVariables) {
      Variable selfVar =
          new Variable(null, createdVendor.getName(), createdVendor.getPhoneNum(), createdVendor);
      selfVar.setLocation("Vendor");
      variableRepo.save(selfVar);
      createdVendor.getVariables().add(selfVar);
    }

    return ResponseEntity.created(new URI("/api/vendors/" + createdVendor.getId()))
        .body(svc.toResponse(createdVendor));
  }

  @PostMapping(value = "/api/vendors", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<VendorResponse> createMultipart(
      @RequestParam("name") String name,
      @RequestParam(value = "phoneNum", required = false) String phoneNum,
      @RequestParam(value = "agreementUrl", required = false) String agreementUrl,
      @RequestParam(value = "commercialUrl", required = false) String commercialUrl,
      @RequestParam(value = "active", required = false) Boolean active,
      @RequestParam(value = "dayFee", required = false) Integer dayFee,
      @RequestParam(value = "nightFee", required = false) Integer nightFee,
      @RequestParam(value = "fee", required = false) Integer fee,
      @RequestPart(value = "agreement", required = false) MultipartFile agreementFile,
      @RequestPart(value = "agreementFile", required = false) MultipartFile agreementFileAlias,
      @RequestPart(value = "commercial", required = false) MultipartFile commercialFile,
      @RequestPart(value = "commercialFile", required = false) MultipartFile commercialFileAlias,
      @RequestParam(value = "variables", required = false) String variablesJson)
      throws Exception {
    MultipartFile effAgreement =
        agreementFile != null && !agreementFile.isEmpty() ? agreementFile : agreementFileAlias;
    MultipartFile effCommercial =
        commercialFile != null && !commercialFile.isEmpty() ? commercialFile : commercialFileAlias;

    String finalAgreementUrl = agreementUrl;
    if (effAgreement != null && !effAgreement.isEmpty() && storageService != null) {
      finalAgreementUrl = storageService.upload(effAgreement, "vendor-documents");
    }

    String finalCommercialUrl = commercialUrl;
    if (effCommercial != null && !effCommercial.isEmpty() && storageService != null) {
      finalCommercialUrl = storageService.upload(effCommercial, "vendor-documents");
    }

    Vendor vendor = new Vendor();
    vendor.setName(name);
    vendor.setPhoneNum(phoneNum);
    vendor.setAgreementUrl(finalAgreementUrl);
    vendor.setCommercialUrl(finalCommercialUrl);
    vendor.setActive(active != null ? active : true);
    if (dayFee != null) {
      vendor.setDayFee(dayFee);
    }
    if (nightFee != null) {
      vendor.setNightFee(nightFee);
    }
    if (fee != null) {
      vendor.setFee(fee);
    }
    populateCreator(vendor);
    Vendor createdVendor = svc.create(vendor);

    if (variablesJson != null && !variablesJson.isBlank()) {
      VendorRequest dummyReq =
          new VendorRequest(
              name, phoneNum, finalAgreementUrl, finalCommercialUrl, variablesJson);
      for (VendorRequest.VariableItem vItem : dummyReq.extractVariables()) {
        if (!vItem.name().isBlank()) {
          Variable variable = new Variable(null, vItem.name(), vItem.phoneNum(), createdVendor);
          variableRepo.save(variable);
          createdVendor.getVariables().add(variable);
        }
      }
    }

    boolean selfAlreadyInVariables =
        createdVendor.getVariables().stream()
            .anyMatch(
                v -> v.getName() != null && v.getName().trim().equalsIgnoreCase(createdVendor.getName().trim()));
    if (!selfAlreadyInVariables) {
      Variable selfVar =
          new Variable(null, createdVendor.getName(), createdVendor.getPhoneNum(), createdVendor);
      selfVar.setLocation("Vendor");
      variableRepo.save(selfVar);
      createdVendor.getVariables().add(selfVar);
    }

    return ResponseEntity.created(new URI("/api/vendors/" + createdVendor.getId()))
        .body(svc.toResponse(createdVendor));
  }

  @PutMapping(value = "/api/vendors/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<VendorResponse> update(@PathVariable long id, @RequestBody VendorRequest reqBody) {
    Optional<Vendor> optional = svc.getOne(id);

    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (Boolean.TRUE.equals(oyoFilter) && !Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    if (Boolean.FALSE.equals(oyoFilter) && Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }

    Vendor vendor = optional.get();
    if (reqBody.name() != null) {
      vendor.setName(reqBody.name());
    }
    if (reqBody.phoneNum() != null) {
      vendor.setPhoneNum(reqBody.phoneNum());
    }
    if (reqBody.agreementUrl() != null) {
      if (storageService != null) {
        storageService.deleteIfReplaced(vendor.getAgreementUrl(), reqBody.agreementUrl());
      }
      vendor.setAgreementUrl(reqBody.agreementUrl());
    }
    if (reqBody.commercialUrl() != null) {
      if (storageService != null) {
        storageService.deleteIfReplaced(vendor.getCommercialUrl(), reqBody.commercialUrl());
      }
      vendor.setCommercialUrl(reqBody.commercialUrl());
    }
    if (reqBody.active() != null && !reqBody.active()) {
      if (svc.hasOngoingAudits(id)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot mark vendor inactive because they are assigned to ongoing audits.");
      }
      vendor.setActive(false);
    } else if (reqBody.active() != null) {
      vendor.setActive(reqBody.active());
    }

    if (reqBody.dayFee() != null) {
      vendor.setDayFee(reqBody.dayFee());
    }
    if (reqBody.nightFee() != null) {
      vendor.setNightFee(reqBody.nightFee());
    }
    if (reqBody.fee() != null) {
      vendor.setFee(reqBody.fee());
    }

    if (reqBody.variables() != null) {
      List<VendorRequest.VariableItem> varItems = reqBody.extractVariables();
      for (VendorRequest.VariableItem vItem : varItems) {
        boolean exists =
            vendor.getVariables().stream()
                .anyMatch(v -> v.getName().equalsIgnoreCase(vItem.name()));
        if (!exists && !vItem.name().isBlank()) {
          Variable newVar = new Variable(null, vItem.name(), vItem.phoneNum(), vendor);
          variableRepo.save(newVar);
          vendor.getVariables().add(newVar);
        }
      }
    }

    Vendor updatedVendor = svc.update(vendor);
    return ResponseEntity.ok().body(svc.toResponse(updatedVendor));
  }

  @PutMapping(value = "/api/vendors/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<VendorResponse> updateMultipart(
      @PathVariable long id,
      @RequestParam(value = "name", required = false) String name,
      @RequestParam(value = "phoneNum", required = false) String phoneNum,
      @RequestParam(value = "agreementUrl", required = false) String agreementUrl,
      @RequestParam(value = "commercialUrl", required = false) String commercialUrl,
      @RequestParam(value = "active", required = false) Boolean active,
      @RequestParam(value = "dayFee", required = false) Integer dayFee,
      @RequestParam(value = "nightFee", required = false) Integer nightFee,
      @RequestParam(value = "fee", required = false) Integer fee,
      @RequestPart(value = "agreement", required = false) MultipartFile agreementFile,
      @RequestPart(value = "agreementFile", required = false) MultipartFile agreementFileAlias,
      @RequestPart(value = "commercial", required = false) MultipartFile commercialFile,
      @RequestPart(value = "commercialFile", required = false) MultipartFile commercialFileAlias,
      @RequestParam(value = "variables", required = false) String variablesJson)
      throws Exception {

    Optional<Vendor> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (Boolean.TRUE.equals(oyoFilter) && !Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    if (Boolean.FALSE.equals(oyoFilter) && Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }

    Vendor vendor = optional.get();
    if (name != null && !name.isBlank()) {
      vendor.setName(name);
    }
    if (phoneNum != null) {
      vendor.setPhoneNum(phoneNum);
    }
    if (active != null && !active) {
      if (svc.hasOngoingAudits(id)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot mark vendor inactive because they are assigned to ongoing audits.");
      }
      vendor.setActive(false);
    } else if (active != null) {
      vendor.setActive(active);
    }

    MultipartFile effAgreement =
        agreementFile != null && !agreementFile.isEmpty() ? agreementFile : agreementFileAlias;
    MultipartFile effCommercial =
        commercialFile != null && !commercialFile.isEmpty() ? commercialFile : commercialFileAlias;

    if (effAgreement != null && !effAgreement.isEmpty() && storageService != null) {
      String newAgreementUrl = storageService.upload(effAgreement, "vendor-documents");
      storageService.deleteIfReplaced(vendor.getAgreementUrl(), newAgreementUrl);
      vendor.setAgreementUrl(newAgreementUrl);
    } else if (agreementUrl != null) {
      if (storageService != null) {
        storageService.deleteIfReplaced(vendor.getAgreementUrl(), agreementUrl);
      }
      vendor.setAgreementUrl(agreementUrl);
    }

    if (effCommercial != null && !effCommercial.isEmpty() && storageService != null) {
      String newCommercialUrl = storageService.upload(effCommercial, "vendor-documents");
      storageService.deleteIfReplaced(vendor.getCommercialUrl(), newCommercialUrl);
      vendor.setCommercialUrl(newCommercialUrl);
    } else if (commercialUrl != null) {
      if (storageService != null) {
        storageService.deleteIfReplaced(vendor.getCommercialUrl(), commercialUrl);
      }
      vendor.setCommercialUrl(commercialUrl);
    }

    if (dayFee != null) {
      vendor.setDayFee(dayFee);
    }
    if (nightFee != null) {
      vendor.setNightFee(nightFee);
    }
    if (fee != null) {
      vendor.setFee(fee);
    }

    if (variablesJson != null && !variablesJson.isBlank()) {
      VendorRequest dummyReq =
          new VendorRequest(
              vendor.getName(),
              vendor.getPhoneNum(),
              vendor.getAgreementUrl(),
              vendor.getCommercialUrl(),
              variablesJson);
      for (VendorRequest.VariableItem vItem : dummyReq.extractVariables()) {
        boolean exists =
            vendor.getVariables().stream()
                .anyMatch(v -> v.getName().equalsIgnoreCase(vItem.name()));
        if (!exists && !vItem.name().isBlank()) {
          Variable newVar = new Variable(null, vItem.name(), vItem.phoneNum(), vendor);
          variableRepo.save(newVar);
          vendor.getVariables().add(newVar);
        }
      }
    }

    Vendor updatedVendor = svc.update(vendor);
    return ResponseEntity.ok().body(svc.toResponse(updatedVendor));
  }

  @DeleteMapping("/api/vendors/{id}")
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<VendorResponse> delete(@PathVariable long id) {
    Optional<Vendor> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (Boolean.TRUE.equals(oyoFilter) && !Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    if (Boolean.FALSE.equals(oyoFilter) && Boolean.TRUE.equals(optional.get().getIsOyo())) {
      return ResponseEntity.notFound().build();
    }
    boolean hasCompletedAudits =
        (auditRepo != null && auditRepo.hasCompletedAuditsForVendor(id))
            || (assignedAgentRepo != null
                && assignedAgentRepo.hasCompletedAuditsByVendorAgents(id));
    if (hasCompletedAudits) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.BAD_REQUEST,
          "Cannot delete vendor whose agents have completed audits");
    }
    String agreementUrl = optional.get().getAgreementUrl();
    String commercialUrl = optional.get().getCommercialUrl();
    svc.delete(optional.get());
    if (storageService != null) {
      storageService.deleteAfterCommit(agreementUrl);
      storageService.deleteAfterCommit(commercialUrl);
    }
    return ResponseEntity.ok().body(svc.toResponse(optional.get()));
  }

  private DateRange parseDateRangeFilter(String filter) {
    if (filter == null || filter.isBlank() || filter.equals("{}")) {
      return null;
    }
    try {
      JsonNode node = mapper.readTree(filter);
      if (node.has("dateRange")) {
        return mapper.treeToValue(node.get("dateRange"), DateRange.class);
      }
      if (node.has("scheduledDateRange")) {
        return mapper.treeToValue(node.get("scheduledDateRange"), DateRange.class);
      }
      if (node.has("createdDateRange")) {
        return mapper.treeToValue(node.get("createdDateRange"), DateRange.class);
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  @GetMapping("/api/vendors/workload")
  public ResponseEntity<List<VendorWorkload>> getVendorWorkload(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Long pmId)
      throws Exception {
    Sort sorting = null;
    if (sort != null && !sort.isBlank() && !sort.equals("[]") && !sort.equals("{}")) {
      try {
        sorting = RaQueryParser.parseSort(sort);
      } catch (Exception ignored) {
      }
    }
    DateRange dateRange = parseDateRangeFilter(filter);
    String targetPmEmail = resolveTargetPmEmail(filter, pmId);
    List<VendorWorkload> list = svc.getVendorWorkload(sorting, dateRange, targetPmEmail);

    Boolean effectiveOyo = null;
    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      try {
        JsonNode node = mapper.readTree(filter);
        if (node.has("isOyo") && !node.get("isOyo").isNull()) {
          effectiveOyo = node.get("isOyo").asBoolean();
        }
      } catch (Exception ignored) {
      }
    }
    Boolean oyoFilter = com.adjectus.auditops.security.SecurityUtils.getOyoPmFilter();
    if (effectiveOyo == null && oyoFilter != null) {
      effectiveOyo = oyoFilter;
    }
    if (effectiveOyo != null) {
      final Boolean finalOyo = effectiveOyo;
      list = list.stream().filter(v -> {
        Optional<Vendor> opt = svc.getOne(v.id());
        return opt.isPresent() && (finalOyo ? Boolean.TRUE.equals(opt.get().getIsOyo()) : !Boolean.TRUE.equals(opt.get().getIsOyo()));
      }).toList();
    }
    Map<String, JsonNode> gridFilters = AgGridFilterSupport.parseGridFilters(mapper, filter);
    if (!gridFilters.isEmpty()) {
      list =
          AgGridFilterSupport.filterList(
              list,
              gridFilters,
              colId ->
                  switch (colId) {
                    case "name" -> VendorWorkload::name;
                    case "variables" -> VendorWorkload::variables;
                    case "pending", "assigned" -> VendorWorkload::assigned;
                    case "completed" -> VendorWorkload::completed;
                    case "total" -> VendorWorkload::total;
                    default -> null;
                  });
    }
    int total = list.size();
    int from = 0;
    int to = total > 0 ? total - 1 : 0;
    if (range != null && !range.isBlank()) {
      try {
        long[] rangeValues = RaQueryParser.parseRange(range);
        from = (int) Math.min(rangeValues[0], total);
        to = (int) Math.min(rangeValues[1], total > 0 ? total - 1 : 0);
        if (from <= to && from < total) {
          list = list.subList(from, to + 1);
        }
      } catch (Exception ignored) {
      }
    }
    HttpHeaders headers = new HttpHeaders();
    headers.add("Content-Range", "variableWorkloads " + from + "-" + to + "/" + total);

    return ResponseEntity.ok().headers(headers).body(list);
  }
}
