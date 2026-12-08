package com.adjectus.auditops.client;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.client.dto.ClientRequest;
import com.adjectus.auditops.client.dto.ClientResponse;
import com.adjectus.auditops.common.util.RaQueryParser;
import com.adjectus.auditops.security.SecurityUtils;

@RestController
public class ClientController {
  private final ClientService svc;
  private final BrandRepository brandRepo;
  private final AuditRepository auditRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final BusinessHeadRepository businessHeadRepo;
  private static final ObjectMapper mapper = new ObjectMapper();

  @org.springframework.beans.factory.annotation.Autowired
  public ClientController(
      ClientService clientService,
      BrandRepository brandRepository,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          AuditRepository auditRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          ProjectMgrRepository projectMgrRepo,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          BusinessHeadRepository businessHeadRepo) {
    this.svc = clientService;
    this.brandRepo = brandRepository;
    this.auditRepo = auditRepo;
    this.projectMgrRepo = projectMgrRepo;
    this.businessHeadRepo = businessHeadRepo;
  }

  public ClientController(ClientService clientService, BrandRepository brandRepository) {
    this(clientService, brandRepository, null, null, null);
  }

  @GetMapping("/api/clients")
  public ResponseEntity<List<ClientResponse>> getAll(
      @RequestParam(required = false) String range,
      @RequestParam(required = false) String sort,
      @RequestParam(required = false) String filter,
      @RequestParam(required = false) Boolean managedByMe)
      throws Exception {

    String q = null;
    Boolean activeFilter = null;
    boolean isManagedByMe = Boolean.TRUE.equals(managedByMe);

    if (filter != null && !filter.isBlank() && !filter.equals("{}")) {
      JsonNode root = mapper.readTree(filter);
      if (root.has("id")) {
        List<Long> ids = mapper.convertValue(root.get("id"), new TypeReference<List<Long>>() {});
        return ResponseEntity.ok().body(svc.toResponses(svc.getMany(ids)));
      }
      if (root.has("active") && !root.get("active").isNull()) {
        activeFilter = root.get("active").asBoolean();
      }
      if (root.has("q")) {
        q = root.get("q").asText(null);
      } else if (root.has("name")) {
        q = root.get("name").asText(null);
      }
      if (root.has("managedByMe") && root.get("managedByMe").asBoolean()) {
        isManagedByMe = true;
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

    Page<Client> page;
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      page = svc.getClientsManagedByPm(pmEmail, q, activeFilter, pageable);
    } else {
      page = svc.getAllWithFilter(q, activeFilter, null, pageable);
    }

    List<ClientResponse> responses = svc.toResponses(page.getContent());

    HttpHeaders headers = new HttpHeaders();
    long start = rangeValues[0];
    long end = page.getNumberOfElements() > 0 ? (start + page.getNumberOfElements() - 1) : start;
    headers.add("Content-Range", "clients " + start + "-" + end + "/" + page.getTotalElements());

    return ResponseEntity.ok().headers(headers).body(responses);
  }

  @GetMapping("/api/clients/{id}")
  public ResponseEntity<ClientResponse> getOne(@PathVariable long id) {
    Optional<Client> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Client client = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (!svc.isClientManagedOrCreatedByPm(id, pmEmail)) {
        return ResponseEntity.notFound().build();
      }
    }
    return ResponseEntity.ok().body(svc.toResponse(client));
  }

  @PostMapping("/api/clients")
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<ClientResponse> create(@RequestBody ClientRequest reqBody)
      throws URISyntaxException {
    if (SecurityUtils.isCurrentUserOyoPm()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Oyo Project Managers cannot create clients");
    }
    if (reqBody.name() == null || reqBody.name().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client name is required");
    }
    if (reqBody.regionalBizMgr() == null || reqBody.regionalBizMgr().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Regional Business Manager is required");
    }
    if (reqBody.rbmNum() == null || reqBody.rbmNum().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RBM Phone Number is required");
    }
    String cleaned = reqBody.rbmNum().replaceAll("[^0-9]", "");
    String digits = cleaned.length() == 12 && cleaned.startsWith("91") ? cleaned.substring(2) : cleaned;
    if (digits.length() != 10) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RBM phone number must be 10 digits");
    }

    Client client = new Client();
    client.setName(reqBody.name().trim());
    client.setRegionalBizMgr(reqBody.regionalBizMgr().trim());
    client.setRbmNum(reqBody.rbmNum().trim());
    client.setActive(reqBody.active() != null ? reqBody.active() : true);

    String userEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
    if (userEmail != null) {
      if (projectMgrRepo != null) {
        projectMgrRepo.findByEmailIgnoreCase(userEmail).ifPresent(client::setCreatedByPm);
      }
      if (client.getCreatedByPm() == null && businessHeadRepo != null) {
        businessHeadRepo.findByEmailIgnoreCase(userEmail).ifPresent(client::setCreatedByBh);
      }
    }

    List<String> brandNames = reqBody.extractBrandNames();
    Set<String> seenBrandNames = new HashSet<>();
    for (String brandName : brandNames) {
      if (brandName.isBlank()) continue;
      String normalizedBrand = brandName.trim().toLowerCase(java.util.Locale.ROOT);
      if (!seenBrandNames.add(normalizedBrand)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Duplicate brand name '" + brandName.trim() + "' in request.");
      }
      if (SecurityUtils.isCurrentUserPm()
          && userEmail != null
          && brandRepo.existsBrandWithNameForPm(brandName.trim(), userEmail, null)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "You already have a brand named '"
                + brandName.trim()
                + "'. Brand names must be unique across all clients you manage.");
      }
    }

    Client createdClient = svc.create(client);

    for (String brandName : brandNames) {
      if (!brandName.isBlank()) {
        Brand brand = new Brand();
        brand.setName(brandName);
        brand.setClient(createdClient);
        brandRepo.save(brand);
      }
    }

    return ResponseEntity.created(new URI("/api/clients/" + createdClient.getId()))
        .body(svc.toResponse(createdClient));
  }

  @PutMapping("/api/clients/{id}")
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<ClientResponse> update(@PathVariable long id, @RequestBody ClientRequest reqBody) {
    Optional<Client> optional = svc.getOne(id);

    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }

    Client client = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (!svc.isClientManagedOrCreatedByPm(id, pmEmail)) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to update this client");
      }
    }

    if (reqBody.name() != null) {
      if (reqBody.name().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client name cannot be blank");
      }
      client.setName(reqBody.name().trim());
    }
    if (reqBody.regionalBizMgr() != null) {
      if (reqBody.regionalBizMgr().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Regional Business Manager cannot be blank");
      }
      client.setRegionalBizMgr(reqBody.regionalBizMgr().trim());
    }
    if (reqBody.rbmNum() != null) {
      if (reqBody.rbmNum().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RBM Phone Number cannot be blank");
      }
      String cleaned = reqBody.rbmNum().replaceAll("[^0-9]", "");
      String digits = cleaned.length() == 12 && cleaned.startsWith("91") ? cleaned.substring(2) : cleaned;
      if (digits.length() != 10) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RBM phone number must be 10 digits");
      }
      client.setRbmNum(reqBody.rbmNum().trim());
    }
    if (reqBody.active() != null && !reqBody.active()) {
      if (svc.hasOngoingAudits(id)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Cannot mark client inactive because they have audits that are not completed.");
      }
      client.setActive(false);
    } else if (reqBody.active() != null) {
      client.setActive(reqBody.active());
    }

    if (reqBody.brands() != null) {
      List<String> newBrandNames = reqBody.extractBrandNames();
      List<Brand> existingBrands = brandRepo.findByClientId(id);
      String pmEmail =
          SecurityUtils.isCurrentUserPm() ? SecurityUtils.getCurrentUserEmail().orElse("") : null;
      for (String bName : newBrandNames) {
        if (bName.isBlank()) continue;
        boolean exists =
            existingBrands.stream().anyMatch(b -> b.getName().equalsIgnoreCase(bName));
        if (!exists) {
          if (pmEmail != null && brandRepo.existsBrandWithNameForPm(bName.trim(), pmEmail, null)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "You already have a brand named '"
                    + bName.trim()
                    + "'. Brand names must be unique across all clients you manage.");
          }
          if (pmEmail == null) {
            for (com.adjectus.auditops.auth.ProjectManager pm :
                svc.findManagingPmsForClient(id)) {
              if (pm.getEmail() != null
                  && brandRepo.existsBrandWithNameForPm(bName.trim(), pm.getEmail(), null)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Project manager '"
                        + (pm.getName() != null ? pm.getName() : pm.getEmail())
                        + "' already has a brand named '"
                        + bName.trim()
                        + "'. Brand names must be unique per project manager.");
              }
            }
          }
          Brand newBrand = new Brand();
          newBrand.setName(bName);
          newBrand.setClient(client);
          brandRepo.save(newBrand);
        }
      }
    }

    Client updatedClient = svc.update(client);
    return ResponseEntity.ok().body(svc.toResponse(updatedClient));
  }

  @DeleteMapping("/api/clients/{id}")
  public ResponseEntity<ClientResponse> delete(@PathVariable long id) {
    Optional<Client> optional = svc.getOne(id);
    if (optional.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    Client client = optional.get();
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      if (!svc.isClientManagedOrCreatedByPm(id, pmEmail)) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to delete this client");
      }
    }
    ClientResponse response = svc.toResponse(client);
    svc.delete(client);
    return ResponseEntity.ok().body(response);
  }
}
