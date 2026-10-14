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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.common.dto.DateRange;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.vendor.dto.VendorRequest;
import com.adjectus.auditops.vendor.dto.VendorWorkload;

@RestController
public class VendorController {
  private final VendorService svc;
  private final VariableRepository variableRepo;
  private final com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo;
  private final StorageService storageService;
  private static final ObjectMapper mapper = new ObjectMapper();

  @org.springframework.beans.factory.annotation.Autowired
  public VendorController(
      VendorService vendorService,
      VariableRepository variableRepository,
      com.adjectus.auditops.auth.ProjectMgrRepository projectMgrRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          StorageService storageService) {
    this.svc = vendorService;
    this.variableRepo = variableRepository;
    this.projectMgrRepo = projectMgrRepo;
    this.storageService = storageService;
  }

  public VendorController(VendorService vendorService, VariableRepository variableRepository) {
    this(vendorService, variableRepository, null, null);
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
  public ResponseEntity<List<Vendor>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter)
      throws Exception {

    String q = null;

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.getMany(ids));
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
        (q != null && !q.isBlank()) ? svc.getAllWithFilter(q, pageable) : svc.getAll(pageable);

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "vendors " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(page.getContent());
  }

  @GetMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> getOne(@PathVariable long id) {
    return svc.getOne(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping(value = "/api/vendors", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Vendor> create(@RequestBody VendorRequest reqBody)
      throws URISyntaxException {
    Vendor vendor = new Vendor();
    vendor.setName(reqBody.name());
    vendor.setPhoneNum(reqBody.phoneNum());
    vendor.setAgreementUrl(reqBody.agreementUrl());
    vendor.setCommercialUrl(reqBody.commercialUrl());
    Vendor createdVendor = svc.create(vendor);

    List<VendorRequest.VariableItem> varItems = reqBody.extractVariables();
    for (VendorRequest.VariableItem vItem : varItems) {
      if (!vItem.name().isBlank()) {
        Variable variable = new Variable(null, vItem.name(), vItem.phoneNum(), createdVendor);
        variableRepo.save(variable);
        createdVendor.getVariables().add(variable);
      }
    }

    return ResponseEntity.created(new URI("/api/vendors/" + createdVendor.getId()))
        .body(createdVendor);
  }

  @PostMapping(value = "/api/vendors", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Vendor> createMultipart(
      @RequestParam("name") String name,
      @RequestParam(value = "phoneNum", required = false) String phoneNum,
      @RequestParam(value = "agreementUrl", required = false) String agreementUrl,
      @RequestParam(value = "commercialUrl", required = false) String commercialUrl,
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

    return ResponseEntity.created(new URI("/api/vendors/" + createdVendor.getId()))
        .body(createdVendor);
  }

  @PutMapping(value = "/api/vendors/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Vendor> update(@PathVariable long id, @RequestBody VendorRequest reqBody) {
    Optional<Vendor> optional = svc.getOne(id);

    if (optional.isEmpty()) {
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
      vendor.setAgreementUrl(reqBody.agreementUrl());
    }
    if (reqBody.commercialUrl() != null) {
      vendor.setCommercialUrl(reqBody.commercialUrl());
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
    return ResponseEntity.ok().body(updatedVendor);
  }

  @PutMapping(value = "/api/vendors/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Vendor> updateMultipart(
      @PathVariable long id,
      @RequestParam(value = "name", required = false) String name,
      @RequestParam(value = "phoneNum", required = false) String phoneNum,
      @RequestParam(value = "agreementUrl", required = false) String agreementUrl,
      @RequestParam(value = "commercialUrl", required = false) String commercialUrl,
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

    Vendor vendor = optional.get();
    if (name != null && !name.isBlank()) {
      vendor.setName(name);
    }
    if (phoneNum != null) {
      vendor.setPhoneNum(phoneNum);
    }

    MultipartFile effAgreement =
        agreementFile != null && !agreementFile.isEmpty() ? agreementFile : agreementFileAlias;
    MultipartFile effCommercial =
        commercialFile != null && !commercialFile.isEmpty() ? commercialFile : commercialFileAlias;

    if (effAgreement != null && !effAgreement.isEmpty() && storageService != null) {
      vendor.setAgreementUrl(storageService.upload(effAgreement, "vendor-documents"));
    } else if (agreementUrl != null) {
      vendor.setAgreementUrl(agreementUrl);
    }

    if (effCommercial != null && !effCommercial.isEmpty() && storageService != null) {
      vendor.setCommercialUrl(storageService.upload(effCommercial, "vendor-documents"));
    } else if (commercialUrl != null) {
      vendor.setCommercialUrl(commercialUrl);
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
    return ResponseEntity.ok().body(updatedVendor);
  }

  @PostMapping(value = "/api/vendors/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<Map<String, String>> uploadVendorDocument(
      @RequestPart("file") MultipartFile file) throws IOException {
    if (file == null || file.isEmpty()) {
      return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
    }
    if (storageService == null) {
      return ResponseEntity.internalServerError().body(Map.of("error", "StorageService not available"));
    }
    String url = storageService.upload(file, "vendor-documents");
    return ResponseEntity.ok(
        Map.of(
            "url", url,
            "fileName",
            file.getOriginalFilename() != null ? file.getOriginalFilename() : "document"));
  }

  @DeleteMapping("/api/vendors/{id}")
  public ResponseEntity<Vendor> delete(@PathVariable long id) {
    Optional<Vendor> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    svc.delete(optional.get());
    return ResponseEntity.ok().body(optional.get());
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
