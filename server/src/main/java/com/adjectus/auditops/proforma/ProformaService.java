package com.adjectus.auditops.proforma;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditService;
import com.adjectus.auditops.audit.AuditSpecifications;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.proforma.dto.*;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.store.StoreService;
import com.adjectus.auditops.store.StoreType;

@Slf4j
@Service
public class ProformaService {
  private final ProformaRepository repo;
  private final AuditRepository auditRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final StorageService storageService;
  private final AuditService auditService;
  private final ProjectMgrRepository projectMgrRepo;

  public ProformaService(
      ProformaRepository proformaRepository,
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      StorageService storageService,
      AuditService auditService,
      ProjectMgrRepository projectMgrRepository) {
    this.repo = proformaRepository;
    this.auditRepo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.storageService = storageService;
    this.auditService = auditService;
    this.projectMgrRepo = projectMgrRepository;
  }

  public Page<ProformaClientLi> getProformaLis(String clientQry, Pageable pageable) {
    return auditRepo.getProformaLis(
        clientQry != null ? clientQry : "",
        auditService.getCurrentPmEmailOrNull(),
        pageable);
  }

  public ProformaSummaryResponse getAggregates(String clientQry) {
    String q = clientQry != null ? clientQry.trim() : "";
    String pmEmail = auditService.getCurrentPmEmailOrNull();
    long clientsCount = auditRepo.countProformaClients(q, pmEmail);
    long proformasCount = auditRepo.countProformas(q, pmEmail);
    long auditsCount = auditRepo.countProformaAudits(q, pmEmail);
    long totalAmount = auditRepo.sumProformaAmount(q, pmEmail);
    return new ProformaSummaryResponse(clientsCount, proformasCount, auditsCount, totalAmount);
  }

  public boolean isCurrentUserOyoPm() {
    return SecurityUtils.isCurrentUserOyoPm();
  }

  public Optional<ProjectManager> findOyoPm() {
    return projectMgrRepo.findAll().stream()
        .filter(pm -> Boolean.TRUE.equals(pm.getIsOyo()))
        .findFirst();
  }

  public boolean isOyoProforma(ProformaInvoice pi) {
    if (pi == null) {
      return false;
    }
    if (pi.getProjectManager() != null && Boolean.TRUE.equals(pi.getProjectManager().getIsOyo())) {
      return true;
    }
    List<Client> clients = auditRepo.findClientsByProforma(pi);
    if (!clients.isEmpty()) {
      return clients.stream()
          .anyMatch(c -> c.getName() != null && c.getName().trim().equalsIgnoreCase("OYO"));
    }
    return false;
  }

  public static String normalizeInvoiceNumber(String raw) {
    if (raw == null) {
      return null;
    }
    return raw.toUpperCase().replaceAll("[^A-Z0-9]", "");
  }


  public ResponseEntity<?> getInvoiceDocument(Long id) {
    Optional<ProformaInvoice> optPi = repo.findById(id);
    if (optPi.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    ProformaInvoice pi = optPi.get();
    String rawUrl = pi.getInvoiceDocumentUrl();
    if (rawUrl == null || rawUrl.isBlank()) {
      return ResponseEntity.notFound().build();
    }
    String presigned = storageService.generatePresignedUrl(rawUrl, Duration.ofHours(2));
    if (presigned != null && !presigned.isBlank()) {
      return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(presigned)).build();
    }
    byte[] data;
    try {
      data = storageService.download(rawUrl);
    } catch (Exception e) {
      log.warn("Failed to download invoice document for proforma {}: {}", id, e.getMessage());
      return ResponseEntity.notFound().build();
    }
    String contentType = determineDocumentContentType(rawUrl, data);
    String filename = extractFilename(rawUrl, "proforma-invoice-document");
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
        .contentType(MediaType.parseMediaType(contentType))
        .body(data);
  }

  public ResponseEntity<?> getPurchaseOrderDocument(Long id) {
    Optional<ProformaInvoice> optPi = repo.findById(id);
    if (optPi.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    ProformaInvoice pi = optPi.get();
    String rawUrl = pi.getPurchaseOrderDocumentUrl();
    if (rawUrl == null || rawUrl.isBlank()) {
      return ResponseEntity.notFound().build();
    }
    String presigned = storageService.generatePresignedUrl(rawUrl, Duration.ofHours(2));
    if (presigned != null && !presigned.isBlank()) {
      return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(presigned)).build();
    }
    byte[] data;
    try {
      data = storageService.download(rawUrl);
    } catch (Exception e) {
      log.warn("Failed to download purchase order document for proforma {}: {}", id, e.getMessage());
      return ResponseEntity.notFound().build();
    }
    String contentType = determineDocumentContentType(rawUrl, data);
    String filename = extractFilename(rawUrl, "purchase-order-document");
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
        .contentType(MediaType.parseMediaType(contentType))
        .body(data);
  }

  private String determineDocumentContentType(String url, byte[] data) {
    if (url != null) {
      String lower = url.toLowerCase(Locale.ROOT);
      if (lower.endsWith(".xlsx")) {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      }
      if (lower.endsWith(".xls")) {
        return "application/vnd.ms-excel";
      }
      if (lower.endsWith(".pdf")) {
        return "application/pdf";
      }
      if (lower.endsWith(".png")) {
        return "image/png";
      }
      if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
        return "image/jpeg";
      }
      if (lower.endsWith(".webp")) {
        return "image/webp";
      }
    }
    if (data != null && data.length >= 4) {
      if ((data[0] & 0xFF) == 0x50 && data[1] == 0x4B) {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      }
      if ((data[0] & 0xFF) == 0x25 && data[1] == 0x50 && data[2] == 0x44 && data[3] == 0x46) {
        return "application/pdf";
      }
      if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
        return "image/jpeg";
      }
      if ((data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
        return "image/png";
      }
    }
    return "application/octet-stream";
  }

  private String extractFilename(String url, String fallbackBase) {
    if (url != null && !url.isBlank()) {
      int slashIdx = url.lastIndexOf('/');
      if (slashIdx != -1 && slashIdx < url.length() - 1) {
        String name = url.substring(slashIdx + 1);
        int qIdx = name.indexOf('?');
        if (qIdx != -1) {
          name = name.substring(0, qIdx);
        }
        if (!name.isBlank()) {
          return name;
        }
      }
    }
    return fallbackBase;
  }



  public List<ProformaInvoice> getProformasForFilter(String query) {
    Specification<ProformaInvoice> spec = ProformaSpecifications.scopeToCurrentUser();
    if (query != null && !query.isBlank()) {
      spec = spec.and(ProformaSpecifications.hasNumberLike(query));
    }
    return repo.findAll(spec);
  }

  public Page<ProformaShow> getProformasForClient(
      Long clientId, ProformaFilters filters, Pageable pageable) {
    Specification<ProformaInvoice> spec =
        ProformaSpecifications.scopeToCurrentUser()
            .and(ProformaSpecifications.hasClientId(clientId))
            .and(ProformaSpecifications.hasNumberLike(filters != null ? filters.q() : null))
            .and(
                ProformaSpecifications.hasPiAmtBetween(
                    filters != null ? filters.piAmtRange() : null))
            .and(ProformaSpecifications.hasBrandId(filters != null ? filters.brandId() : null))
            .and(
                ProformaSpecifications.hasStoreType(filters != null ? filters.storeType() : null))
            .and(ProformaSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                ProformaSpecifications.hasCreationDateBetween(
                    filters != null ? filters.creationRange() : null))
            .and(
                ProformaSpecifications.hasQuickFilter(
                    filters != null ? filters.quickFilter() : null))
            .and(
                ProformaSpecifications.withGridFilters(
                    filters != null ? filters.gridFilters() : null));
    Sort.Order primaryOrder = pageable.getSort().stream().findFirst().orElse(Sort.Order.desc("id"));
    spec =
        spec.and(
            ProformaSpecifications.withSort(
                primaryOrder.getProperty(), primaryOrder.getDirection().name()));
    Pageable unsortedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    Page<ProformaInvoice> proformasPage = repo.findAll(spec, unsortedPageable);
    List<ProformaInvoice> proformas = proformasPage.getContent();
    List<Audit> audits = auditRepo.findByProformaIn(proformas);
    Map<Long, List<Audit>> auditsByProformas =
        audits.stream().collect(Collectors.groupingBy(aud -> aud.getProforma().getId()));
    return new PageImpl<>(
        proformas.stream()
            .map(
                pro -> {
                  List<Audit> proAudits = auditsByProformas.getOrDefault(pro.getId(), List.of());
                  Audit firstWithClient =
                      proAudits.stream()
                          .filter(
                              aud ->
                                  aud.getStore() != null
                                      && aud.getStore().getBrand() != null
                                      && aud.getStore().getBrand().getClient() != null)
                          .findFirst()
                          .orElse(null);
                  Client client =
                      firstWithClient != null
                          ? firstWithClient.getStore().getBrand().getClient()
                          : null;
                  boolean hasHotelAudit =
                      proAudits.stream().anyMatch(aud -> aud.getHotel() != null);
                  String clientName =
                      client != null ? client.getName() : (hasHotelAudit ? "Oyo" : null);
                  Long proClientId = client != null ? client.getId() : null;
                  long auditsCnt = proAudits.size();
                  long completedAuditsCnt =
                      proAudits.stream()
                          .filter(aud -> "completed".equalsIgnoreCase(aud.getStatus()))
                          .count();
                  boolean allAuditsCompleted = auditsCnt > 0 && completedAuditsCnt == auditsCnt;
                  return new ProformaShow(
                      pro.getId(),
                      pro.getNumber(),
                      pro.getAmount(),
                      proAudits.stream()
                          .map(
                              aud ->
                                  aud.getStore() != null && aud.getStore().getBrand() != null
                                      ? aud.getStore().getBrand().getName()
                                      : (aud.getHotel() != null ? "Oyo" : null))
                          .filter(Objects::nonNull)
                          .distinct()
                          .sorted()
                          .toList(),
                      proAudits.stream()
                          .map(aud -> aud.getStore() != null ? aud.getStore().getStoreType() : null)
                          .filter(Objects::nonNull)
                          .map(StoreService::formatStoreType)
                          .distinct()
                          .sorted()
                          .toList(),
                      pro.getGst(),
                      pro.getCreationDate(),
                      clientName,
                      proClientId,
                      auditsCnt,
                      completedAuditsCnt,
                      allAuditsCompleted);
                })
            .toList(),
        proformasPage.getPageable(),
        proformasPage.getTotalElements());
  }

  public Page<ProformaShow> getAllProformas(ProformaFilters filters, Pageable pageable) {
    Long clientId = filters != null ? filters.clientId() : null;
    return getProformasForClient(clientId, filters, pageable);
  }

  public Page<PiAuditResponse> getProformaAudits(
      Long id, PiAuditFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.hasProformaId(id)
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveScheduledRange() : null))
            .and(AuditSpecifications.hasStatus(filters != null ? filters.status() : null));

    Page<Audit> auditsPage = auditRepo.findAll(spec, pageable);
    List<Audit> audits = auditsPage.getContent();
    if (audits.isEmpty()) {
      return new PageImpl<>(List.of(), auditsPage.getPageable(), auditsPage.getTotalElements());
    }

    return new PageImpl<>(
        audits.stream()
            .map(
                audit ->
                    new PiAuditResponse(
                        audit.getId(),
                        audit.getStore(),
                        audit.getStockQty(),
                        audit.getScheduledDate(),
                        audit.getStatus(),
                        audit.getHotel()))
            .toList(),
        auditsPage.getPageable(),
        auditsPage.getTotalElements());
  }

  public PiShow getPi(Long id) {
    PiShow pi = repo.findProjectedById(id);
    if (pi == null) {
      return null;
    }
    String invoiceUrl = pi.getInvoiceDocumentUrl();
    String poUrl = pi.getPurchaseOrderDocumentUrl();
    if (storageService != null) {
      if (invoiceUrl != null && !invoiceUrl.isBlank()) {
        String presigned = storageService.generatePresignedUrl(invoiceUrl, Duration.ofHours(24));
        if (presigned != null) {
          invoiceUrl = presigned;
        }
      }
      if (poUrl != null && !poUrl.isBlank()) {
        String presigned = storageService.generatePresignedUrl(poUrl, Duration.ofHours(24));
        if (presigned != null) {
          poUrl = presigned;
        }
      }
    }
    return new com.adjectus.auditops.proforma.dto.PiDetailsDto(
        pi.getId(),
        pi.getNumber(),
        pi.getAmount(),
        pi.getCreationDate(),
        invoiceUrl,
        poUrl);
  }

  @Transactional(rollbackFor = Exception.class)
  public ProformaInvoice cancelProforma(Long proformaId, String reason) {
    ProformaInvoice pi =
        repo.findById(proformaId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Proforma invoice with ID " + proformaId + " not found"));

    List<Audit> audits = auditRepo.findByProforma(pi);
    boolean hasCompleted = audits.stream().anyMatch(a -> a.getCompleted() != null);
    if (hasCompleted) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot cancel proforma invoice containing completed audits");
    }

    String cancelReason =
        reason != null && !reason.isBlank()
            ? reason.trim()
            : "Cancelled proforma invoice #" + (pi.getNumber() != null ? pi.getNumber() : pi.getId());

    for (Audit audit : audits) {
      if (audit.getCancelled() == null) {
        auditService.cancelAudit(audit.getId(), cancelReason);
      }
    }

    return pi;
  }

  @Transactional(rollbackFor = Exception.class)
  public List<ProformaInvoice> cancelProformasBulk(List<Long> proformaIds, String reason) {
    if (proformaIds == null || proformaIds.isEmpty()) {
      return List.of();
    }
    List<ProformaInvoice> result = new ArrayList<>();
    for (Long id : proformaIds) {
      result.add(cancelProforma(id, reason));
    }
    return result;
  }
}
