package com.adjectus.auditops.audit;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.storage.StorageService;

@Slf4j
@RestController
@RequestMapping("/api/public/audits")
@RequiredArgsConstructor
public class ExternalAuditController {

  private final AuditRepository auditRepository;
  private final AuditSelfieRepository auditSelfieRepository;
  private final AuditQcMediaRepository auditQcMediaRepository;
  private final CompletedRepository completedRepository;
  private final StorageService storageService;

  private Audit getAuditByToken(String token) {
    if (token == null || token.isBlank()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit access token is required");
    }
    return auditRepository
        .findByExternalAccessToken(token.trim())
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Invalid or expired audit access link"));
  }

  private boolean isAuditCompleted(Audit audit) {
    if (audit == null || audit.getCompleted() == null) {
      return false;
    }
    Completed c = audit.getCompleted();
    if ("REJECTED".equalsIgnoreCase(c.getStatus()) || "DRAFT".equalsIgnoreCase(c.getStatus())) {
      return false;
    }
    return "APPROVED".equalsIgnoreCase(c.getStatus())
        && c.getApprovedAt() != null;
  }

  private boolean isAuditReadOnly(Audit audit) {
    if (audit == null || audit.getCompleted() == null) {
      return false;
    }
    Completed c = audit.getCompleted();
    if ("REJECTED".equalsIgnoreCase(c.getStatus()) || "DRAFT".equalsIgnoreCase(c.getStatus())) {
      return false;
    }
    return isAuditCompleted(audit)
        || "IN_REVIEW".equalsIgnoreCase(c.getStatus())
        || "in_review".equalsIgnoreCase(audit.getStatus());
  }

  @GetMapping("/{token}")
  @Transactional(readOnly = true)
  public ResponseEntity<Map<String, Object>> getExternalAuditDetails(@PathVariable String token) {
    Audit audit = getAuditByToken(token);

    Map<String, Object> resp = new HashMap<>();
    resp.put("id", audit.getId());
    resp.put("token", token);
    resp.put("status", audit.getStatus());
    resp.put("isCompleted", isAuditCompleted(audit));
    resp.put("isReadOnly", isAuditReadOnly(audit));
    resp.put("scheduledDate", audit.getScheduledDate());
    resp.put("timeFrom", audit.getTimeFrom());
    resp.put("timeTo", audit.getTimeTo());
    resp.put("stockQty", audit.getStockQty());
    resp.put("stockValue", audit.getStockValue());
    resp.put("physicalStockQty", audit.getPhysicalStockQty());
    resp.put("physicalStockValue", audit.getPhysicalStockValue());

    // Store details
    if (audit.getStore() != null) {
      Map<String, Object> storeData = new HashMap<>();
      storeData.put("id", audit.getStore().getId());
      storeData.put("code", audit.getStore().getCode());
      storeData.put("name", audit.getStore().getName());
      storeData.put("address", audit.getStore().getAddress());
      if (audit.getStore().getCity() != null) {
        storeData.put("cityName", audit.getStore().getCity().getName());
        storeData.put("state", audit.getStore().getCity().getState());
      }
      if (audit.getStore().getBrand() != null) {
        storeData.put("brandName", audit.getStore().getBrand().getName());
        Commercial comm = audit.getStore().getBrand().getCurrentCommercial();
        storeData.put("commercialType", comm != null ? comm.getCommercialType() : null);
        storeData.put("commercialSlabs", comm != null ? comm.getCommercialSlabs() : null);
        if (audit.getStore().getBrand().getClient() != null) {
          storeData.put("clientName", audit.getStore().getBrand().getClient().getName());
        }
      }
      resp.put("store", storeData);
    }

    // Hotel details (Oyo)
    if (audit.getHotel() != null) {
      var h = audit.getHotel();
      var addr = h.getAddress();
      Map<String, Object> hotelData = new HashMap<>();
      hotelData.put("id", h.getId());
      hotelData.put("code", h.getCode());
      hotelData.put("oyoName", h.getOyoName());
      hotelData.put("name", h.getName());
      hotelData.put("operator", h.getOperator());
      hotelData.put("roomCnt", h.getRoomCnt());
      hotelData.put("phone", h.getPhone());
      if (addr != null) {
        hotelData.put("address", addr.getFullAddress());
        hotelData.put("cluster", addr.getCluster());
        hotelData.put("hub", addr.getHub());
        hotelData.put("landmark", addr.getLandmark());
        hotelData.put("pin", addr.getPin());
        hotelData.put("mapLink", addr.getMapLink());
        if (addr.getCity() != null) {
          hotelData.put("cityName", addr.getCity().getName());
          hotelData.put("state", addr.getCity().getState());
        }
      }
      hotelData.put("clientName", "Oyo");
      hotelData.put("brandName", "Oyo");
      resp.put("hotel", hotelData);
    }

    // Selfies
    List<AuditSelfie> selfies = auditSelfieRepository.findByAuditIdOrderByCreatedAtAsc(audit.getId());
    List<Map<String, Object>> selfieList =
        selfies.stream()
            .map(
                s -> {
                  Map<String, Object> sm = new HashMap<>();
                  sm.put("id", s.getId());
                  sm.put("type", s.getType() != null ? s.getType().toLowerCase() : "checkin");
                  String displayUrl = null;
                  if (storageService != null && s.getSelfieUrl() != null) {
                    displayUrl = storageService.getPresignedUrl(s.getSelfieUrl());
                  }
                  if (displayUrl == null) {
                    displayUrl = "/api/public/audits/" + token + "/selfies/" + s.getId() + "/file";
                  }
                  sm.put("selfieUrl", displayUrl);
                  sm.put("createdAt", s.getCreatedAt());
                  sm.put("uploaderName", s.getUploaderName());
                  sm.put("uploaderType", s.getUploaderType());
                  return sm;
                })
            .toList();
    resp.put("selfies", selfieList);

    long checkInCount = selfies.stream().filter(s -> "CHECKIN".equalsIgnoreCase(s.getType())).count();
    long checkOutCount = selfies.stream().filter(s -> "CHECKOUT".equalsIgnoreCase(s.getType())).count();
    resp.put("checkInCount", checkInCount);
    resp.put("checkOutCount", checkOutCount);

    // QC Media
    List<AuditQcMedia> qcMediaList =
        auditQcMediaRepository.findByAuditIdOrderByCreatedAtAsc(audit.getId());
    List<Map<String, Object>> mediaList =
        qcMediaList.stream()
            .map(
                m -> {
                  Map<String, Object> mm = new HashMap<>();
                  mm.put("id", m.getId());
                  mm.put("mediaType", m.getMediaType());
                  boolean isPurged = Boolean.TRUE.equals(m.getStoragePurged());
                  mm.put("storagePurged", isPurged);
                  mm.put("purgedAt", m.getPurgedAt());
                  String displayUrl = null;
                  if (!isPurged) {
                    if (storageService != null && m.getMediaUrl() != null) {
                      displayUrl = storageService.getPresignedUrl(m.getMediaUrl());
                    }
                    if (displayUrl == null) {
                      displayUrl = "/api/public/audits/" + token + "/qc-media/" + m.getId() + "/file";
                    }
                  }
                  mm.put("displayUrl", displayUrl);
                  mm.put("originalFilename", m.getOriginalFilename());
                  mm.put("fileSizeBytes", m.getFileSizeBytes());
                  mm.put("durationSeconds", m.getDurationSeconds());
                  mm.put("createdAt", m.getCreatedAt());
                  return mm;
                })
            .toList();
    resp.put("qcMedia", mediaList);
    resp.put("qcMediaCount", qcMediaList.size());

    // Completed info
    if (audit.getCompleted() != null) {
      Completed c = audit.getCompleted();
      Map<String, Object> comp = new HashMap<>();
      comp.put("status", c.getStatus());
      comp.put("notes", c.getNotes());
      comp.put("submittedAt", c.getSubmittedAt());
      comp.put("rejectionReason", c.getRejectionReason());
      comp.put("rejectedAt", c.getRejectedAt());

      String signOffUrl = null;
      if (storageService != null && c.getSignOffCopyUrl() != null) {
        signOffUrl = storageService.getPresignedUrl(c.getSignOffCopyUrl());
      }
      if (signOffUrl == null && c.getSignOffCopyUrl() != null) {
        signOffUrl = "/api/public/audits/" + token + "/sign-off-copy";
      }
      comp.put("signOffCopyUrl", signOffUrl);

      String varUrl = null;
      if (storageService != null && c.getVarianceReportUrl() != null) {
        varUrl = storageService.getPresignedUrl(c.getVarianceReportUrl());
      }
      if (varUrl == null && c.getVarianceReportUrl() != null) {
        varUrl = "/api/public/audits/" + token + "/variance-report";
      }
      comp.put("varianceReportUrl", varUrl);
      resp.put("completed", comp);
    } else {
      resp.put("completed", null);
    }

    return ResponseEntity.ok(resp);
  }

  @PostMapping(value = "/{token}/selfies", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional
  public ResponseEntity<Map<String, Object>> uploadSelfie(
      @PathVariable String token,
      @RequestParam("file") MultipartFile file,
      @RequestParam("type") String type)
      throws IOException {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
    }

    String cleanType = type != null ? type.trim().toLowerCase() : "";
    String normalizedType;
    if ("reached".equals(cleanType) || "checkin".equals(cleanType) || "check-in".equals(cleanType)) {
      normalizedType = "CHECKIN";
    } else if ("leaving".equals(cleanType) || "checkout".equals(cleanType) || "check-out".equals(cleanType)) {
      normalizedType = "CHECKOUT";
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid selfie type. Must be 'check-in' or 'check-out'");
    }

    Audit audit = getAuditByToken(token);
    if (isAuditReadOnly(audit)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          isAuditCompleted(audit)
              ? "This audit has been marked completed and is read-only"
              : "This audit has already been submitted for review and is read-only");
    }

    long existingCount = auditSelfieRepository.countByAuditIdAndType(audit.getId(), normalizedType);
    if (existingCount >= 5) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Maximum 5 "
              + ("CHECKIN".equals(normalizedType) ? "check-in" : "check-out")
              + " photos allowed for this audit");
    }

    String selfieUrl = storageService.upload(file, "selfies");

    String shortToken = token.length() > 8 ? token.substring(0, 8) : token;
    AuditSelfie selfie =
        new AuditSelfie(
            audit,
            normalizedType,
            selfieUrl,
            "EXTERNAL",
            0L,
            "External Auditor",
            "external@" + shortToken);
    selfie = auditSelfieRepository.save(selfie);

    String displayUrl = null;
    if (storageService != null) {
      displayUrl = storageService.getPresignedUrl(selfieUrl);
    }
    if (displayUrl == null) {
      displayUrl = "/api/public/audits/" + token + "/selfies/" + selfie.getId() + "/file";
    }

    Map<String, Object> resp = new HashMap<>();
    resp.put("id", selfie.getId());
    resp.put("type", normalizedType.toLowerCase());
    resp.put("selfieUrl", displayUrl);
    resp.put("createdAt", selfie.getCreatedAt());

    return ResponseEntity.ok(resp);
  }

  @PostMapping(value = "/{token}/qc-media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional
  public ResponseEntity<Map<String, Object>> uploadQcMedia(
      @PathVariable String token,
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "mediaType", required = false) String mediaType,
      @RequestParam(value = "durationSeconds", required = false) Double durationSeconds)
      throws IOException {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
    }

    Audit audit = getAuditByToken(token);
    if (isAuditReadOnly(audit)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          isAuditCompleted(audit)
              ? "This audit has been marked completed and is read-only"
              : "This audit has already been submitted for review and is read-only");
    }

    String contentType = file.getContentType();
    String normalizedType =
        (mediaType != null && !mediaType.isBlank())
            ? mediaType.trim().toUpperCase()
            : (contentType != null && contentType.startsWith("video/") ? "VIDEO" : "IMAGE");

    if ("VIDEO".equalsIgnoreCase(normalizedType)) {
      long existingVideoCount =
          auditQcMediaRepository.countByAuditIdAndMediaTypeAndStoragePurgedFalse(audit.getId(), "VIDEO");
      if (existingVideoCount >= 3) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Maximum 3 QC videos are allowed per audit. Please delete an existing video to upload a new one.");
      }
      if (durationSeconds != null && durationSeconds > 60.5) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Video duration exceeds the 1-minute (60 seconds) limit (duration: "
                + Math.round(durationSeconds)
                + "s)");
      }
    } else {
      long existingImageCount =
          auditQcMediaRepository.countByAuditIdAndMediaType(audit.getId(), "IMAGE");
      if (existingImageCount >= 20) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Maximum 20 QC images allowed per audit");
      }
    }

    String mediaUrl = storageService.upload(file, "qc-media");
    String shortToken = token.length() > 8 ? token.substring(0, 8) : token;

    AuditQcMedia media =
        new AuditQcMedia(
            audit,
            normalizedType,
            mediaUrl,
            file.getOriginalFilename(),
            file.getSize(),
            durationSeconds,
            "EXTERNAL",
            0L,
            "External Auditor",
            "external@" + shortToken);
    media = auditQcMediaRepository.save(media);

    String displayUrl = null;
    if (storageService != null) {
      displayUrl = storageService.getPresignedUrl(mediaUrl);
    }
    if (displayUrl == null) {
      displayUrl = "/api/public/audits/" + token + "/qc-media/" + media.getId() + "/file";
    }

    Map<String, Object> resp = new HashMap<>();
    resp.put("id", media.getId());
    resp.put("mediaType", media.getMediaType());
    resp.put("displayUrl", displayUrl);
    resp.put("originalFilename", media.getOriginalFilename());
    resp.put("fileSizeBytes", media.getFileSizeBytes());
    resp.put("durationSeconds", media.getDurationSeconds());
    resp.put("createdAt", media.getCreatedAt());

    return ResponseEntity.ok(resp);
  }

  @DeleteMapping("/{token}/qc-media/{mediaId}")
  @Transactional
  public ResponseEntity<Void> deleteQcMedia(
      @PathVariable String token, @PathVariable Long mediaId) {
    Audit audit = getAuditByToken(token);
    if (isAuditReadOnly(audit)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          isAuditCompleted(audit)
              ? "This audit has been marked completed and is read-only"
              : "This audit has already been submitted for review and is read-only");
    }

    AuditQcMedia media =
        auditQcMediaRepository
            .findById(mediaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media not found"));

    if (media.getAudit() == null || !media.getAudit().getId().equals(audit.getId())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Media does not belong to this audit");
    }

    auditQcMediaRepository.delete(media);
    if (storageService != null && media.getMediaUrl() != null) {
      try {
        storageService.delete(media.getMediaUrl());
      } catch (Exception e) {
        log.warn("Could not delete QC media file from storage: {}", e.getMessage());
      }
    }

    return ResponseEntity.noContent().build();
  }

  @PostMapping(value = "/{token}/complete", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Map<String, Object>> completeAudit(
      @PathVariable String token,
      @RequestParam(value = "signOffCopy", required = false) MultipartFile signOffCopy,
      @RequestParam(value = "varianceReport", required = false) MultipartFile varianceReport,
      @RequestParam(value = "physicalStockQty", required = false) Integer physicalStockQty,
      @RequestParam(value = "physicalStockValue", required = false) Double physicalStockValue,
      @RequestParam(value = "notes", required = false) String notes)
      throws IOException {
    Audit audit = getAuditByToken(token);
    if (isAuditReadOnly(audit)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          isAuditCompleted(audit)
              ? "This audit has been marked completed and is read-only"
              : "This audit has already been submitted for review and is read-only");
    }

    if (audit.getCompleted() != null) {
      Completed existingCompleted = audit.getCompleted();
      if ("APPROVED".equalsIgnoreCase(existingCompleted.getStatus())
          && existingCompleted.getApprovedAt() != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Audit has already been completed and approved");
      }
      if ("IN_REVIEW".equalsIgnoreCase(existingCompleted.getStatus())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Audit has already been submitted and is currently in review");
      }
    }

    // Validation: Check-in selfie, check-out selfie, and at least 1 QC media are required
    long checkInCount = auditSelfieRepository.countByAuditIdAndType(audit.getId(), "CHECKIN");
    if (checkInCount < 1) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Please upload at least one check-in selfie before submitting the report");
    }

    long checkOutCount = auditSelfieRepository.countByAuditIdAndType(audit.getId(), "CHECKOUT");
    if (checkOutCount < 1) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Please upload at least one check-out selfie before submitting the report");
    }

    long qcMediaCount = auditQcMediaRepository.countByAuditId(audit.getId());
    if (qcMediaCount < 1) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Please upload at least one QC photo or video before submitting the report");
    }

    // Validation: Sign-off copy is mandatory (either newly uploaded or already on record)
    boolean hasSignOffCopy =
        (signOffCopy != null && !signOffCopy.isEmpty())
            || (audit.getCompleted() != null && audit.getCompleted().getSignOffCopyUrl() != null && !audit.getCompleted().getSignOffCopyUrl().isBlank());
    if (!hasSignOffCopy) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Sign-off copy document is required to submit audit report");
    }

    // Validation: Variance report is mandatory (either newly uploaded or already on record)
    boolean hasVarianceReport =
        (varianceReport != null && !varianceReport.isEmpty())
            || (audit.getCompleted() != null && audit.getCompleted().getVarianceReportUrl() != null && !audit.getCompleted().getVarianceReportUrl().isBlank());
    if (!hasVarianceReport) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Variance report document is required to submit audit report");
    }

    com.adjectus.auditops.brand.Brand brand = audit.getStore() != null ? audit.getStore().getBrand() : null;
    boolean isPerPieceOrSlab = ClientBillingService.isBrandPerPieceOrSlabWithPerPiece(brand);
    Integer pQty = physicalStockQty != null ? physicalStockQty : audit.getPhysicalStockQty();
    Double pVal = physicalStockValue != null ? physicalStockValue : audit.getPhysicalStockValue();

    if (isPerPieceOrSlab) {
      if (pQty == null || pQty < 0) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Physical stock quantity is mandatory for per-piece and slab with per-piece audits");
      }
      if (pVal == null || pVal < 0) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Physical stock value is mandatory for per-piece and slab with per-piece audits");
      }
    }

    Completed completed = audit.getCompleted() != null ? audit.getCompleted() : new Completed();
    completed.setDate(audit.getScheduledDate());
    if (notes != null && !notes.isBlank()) {
      completed.setNotes(notes.trim());
    }

    if (pQty != null) {
      completed.setPhysicalStockQty(pQty);
      audit.setPhysicalStockQty(pQty);
    }
    if (pVal != null) {
      completed.setPhysicalStockValue(pVal);
      audit.setPhysicalStockValue(pVal);
    }

    // Sign off copy
    if (signOffCopy != null && !signOffCopy.isEmpty()) {
      String oldSignOffUrl = completed.getSignOffCopyUrl();
      String signOffUrl = storageService.upload(signOffCopy, "sign-off-copies");
      completed.setSignOffCopyUrl(signOffUrl);
      completed.setSignOffCopyUploadedAt(LocalDateTime.now());
      completed.setSignOffCopyUploadedByAuditor(true);
      storageService.deleteIfReplaced(oldSignOffUrl, signOffUrl);
    }

    // Variance report (optional)
    if (varianceReport != null && !varianceReport.isEmpty()) {
      String oldVarUrl = completed.getVarianceReportUrl();
      String varUrl = storageService.upload(varianceReport, "variance-reports");
      completed.setVarianceReportUrl(varUrl);
      completed.setVarianceReportUploadedAt(LocalDateTime.now());
      completed.setVarianceReportUploadedByAuditor(true);
      storageService.deleteIfReplaced(oldVarUrl, varUrl);
    }

    completed.setStatus("IN_REVIEW");
    completed.setSubmittedAt(LocalDateTime.now());
    completed.setApprovedAt(null);
    completed.setApprovedBy(null);
    completed.setApprovedByEmail(null);
    completed.setApprovedByName(null);
    completed.setApprovedById(null);
    completed.setRejectionReason(null);
    completed.setRejectedAt(null);
    completed.setRejectedById(null);
    completed.setRejectedByEmail(null);
    completed.setRejectedByName(null);
    completed.setRejectedBy(null);

    completed = completedRepository.save(completed);
    audit.setCompleted(completed);
    auditRepository.save(audit);

    Map<String, Object> resp = new HashMap<>();
    resp.put("success", true);
    resp.put("status", "IN_REVIEW");
    resp.put("message", "Field activity submitted for review successfully");
    return ResponseEntity.ok(resp);
  }

  @GetMapping("/{token}/selfies/{selfieId}/file")
  public ResponseEntity<byte[]> getSelfieFile(
      @PathVariable String token, @PathVariable Long selfieId) {
    Audit audit = getAuditByToken(token);
    AuditSelfie selfie =
        auditSelfieRepository
            .findById(selfieId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selfie not found"));
    if (selfie.getAudit() == null || !selfie.getAudit().getId().equals(audit.getId())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Selfie does not belong to this audit");
    }
    byte[] data = storageService.download(selfie.getSelfieUrl());
    return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(data);
  }

  @GetMapping("/{token}/qc-media/{mediaId}/file")
  public ResponseEntity<byte[]> getQcMediaFile(
      @PathVariable String token, @PathVariable Long mediaId) {
    Audit audit = getAuditByToken(token);
    AuditQcMedia media =
        auditQcMediaRepository
            .findById(mediaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media not found"));
    if (media.getAudit() == null || !media.getAudit().getId().equals(audit.getId())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Media does not belong to this audit");
    }
    byte[] data = storageService.download(media.getMediaUrl());
    MediaType contentType = MediaType.IMAGE_JPEG;
    if ("VIDEO".equalsIgnoreCase(media.getMediaType())) {
      contentType = MediaType.valueOf("video/mp4");
    }
    return ResponseEntity.ok().contentType(contentType).body(data);
  }

  @GetMapping("/{token}/sign-off-copy")
  public ResponseEntity<byte[]> getSignOffCopy(@PathVariable String token) {
    Audit audit = getAuditByToken(token);
    if (audit.getCompleted() == null || audit.getCompleted().getSignOffCopyUrl() == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sign off copy not found");
    }
    byte[] data = storageService.download(audit.getCompleted().getSignOffCopyUrl());
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"sign-off-copy.pdf\"")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .body(data);
  }

  @GetMapping("/{token}/variance-report")
  public ResponseEntity<byte[]> getVarianceReport(@PathVariable String token) {
    Audit audit = getAuditByToken(token);
    if (audit.getCompleted() == null || audit.getCompleted().getVarianceReportUrl() == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Variance report not found");
    }
    byte[] data = storageService.download(audit.getCompleted().getVarianceReportUrl());
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"variance-report.xlsx\"")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .body(data);
  }

  @RequestMapping(value = "/{token}/physical-stock", method = {RequestMethod.POST, RequestMethod.PUT})
  @Transactional
  public ResponseEntity<Map<String, Object>> updatePhysicalStock(
      @PathVariable String token, @RequestBody Map<String, Object> payload) {
    Audit audit = getAuditByToken(token);
    if (isAuditReadOnly(audit)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "This audit is completed or in review and is read-only");
    }

    Integer qty = payload.get("physicalStockQty") != null ? ((Number) payload.get("physicalStockQty")).intValue() : null;
    Double val = payload.get("physicalStockValue") != null ? ((Number) payload.get("physicalStockValue")).doubleValue() : null;

    audit.setPhysicalStockQty(qty);
    audit.setPhysicalStockValue(val);

    if (audit.getCompleted() != null) {
      audit.getCompleted().setPhysicalStockQty(qty);
      audit.getCompleted().setPhysicalStockValue(val);
      completedRepository.save(audit.getCompleted());
    }
    auditRepository.save(audit);

    return getExternalAuditDetails(token);
  }
}
