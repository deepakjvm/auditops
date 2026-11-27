package com.adjectus.auditops.retention;

import com.adjectus.auditops.audit.AuditQcMedia;
import com.adjectus.auditops.audit.AuditQcMediaRepository;
import com.adjectus.auditops.audit.AuditSelfie;
import com.adjectus.auditops.audit.AuditSelfieRepository;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.audit.CompletedRepository;
import com.adjectus.auditops.oyo.audit.OyoAuditSelfie;
import com.adjectus.auditops.oyo.audit.OyoAuditSelfieRepository;
import com.adjectus.auditops.storage.StorageService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionPolicyService {
  private static final Logger log = LoggerFactory.getLogger(RetentionPolicyService.class);

  private final AuditQcMediaRepository auditQcMediaRepo;
  private final AuditSelfieRepository auditSelfieRepo;
  private final OyoAuditSelfieRepository oyoAuditSelfieRepo;
  private final CompletedRepository completedRepo;
  private final StorageService storageService;

  public RetentionPolicyService(
      AuditQcMediaRepository auditQcMediaRepo,
      AuditSelfieRepository auditSelfieRepo,
      OyoAuditSelfieRepository oyoAuditSelfieRepo,
      CompletedRepository completedRepo,
      StorageService storageService) {
    this.auditQcMediaRepo = auditQcMediaRepo;
    this.auditSelfieRepo = auditSelfieRepo;
    this.oyoAuditSelfieRepo = oyoAuditSelfieRepo;
    this.completedRepo = completedRepo;
    this.storageService = storageService;
  }

  /**
   * Calculates the cutoff date for QC videos.
   * Videos older than the last quarter (neither in the current nor the last quarter)
   * are eligible for retention purge.
   * For example, in Q4 2026 (Nov 2026):
   * Current quarter = Q4 (starts 2026-10-01)
   * Last quarter = Q3 (starts 2026-07-01)
   * Cutoff = 2026-07-01 00:00:00. Anything before Q3 is purged.
   */
  public LocalDateTime calculateQcVideoCutoff(LocalDate referenceDate) {
    LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
    int currentQuarter = ((ref.getMonthValue() - 1) / 3) + 1;
    int currentQuarterStartMonth = (currentQuarter - 1) * 3 + 1;
    LocalDate startOfCurrentQuarter = LocalDate.of(ref.getYear(), currentQuarterStartMonth, 1);
    LocalDate startOfLastQuarter = startOfCurrentQuarter.minusMonths(3);
    return startOfLastQuarter.atStartOfDay();
  }

  /**
   * Calculates the cutoff date for other audit activity documents.
   * Documents that do not belong to the current or last year are eligible for purge.
   * For example, in 2026:
   * Current year = 2026
   * Last year = 2025
   * Cutoff = 2025-01-01 00:00:00. Anything before 2025 is purged.
   */
  public LocalDateTime calculateAuditActivityDocumentsCutoff(LocalDate referenceDate) {
    LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
    return LocalDate.of(ref.getYear() - 1, 1, 1).atStartOfDay();
  }

  /**
   * Purges QC videos older than the last quarter from storage (S3) while retaining metadata.
   */
  @Transactional
  public int purgeOldQcVideos(LocalDate referenceDate) {
    LocalDateTime cutoff = calculateQcVideoCutoff(referenceDate);
    log.info("Running QC video retention purge with cutoff: {}", cutoff);

    List<AuditQcMedia> oldVideos =
        auditQcMediaRepo.findByMediaTypeAndStoragePurgedFalseAndCreatedAtBefore("VIDEO", cutoff);

    int count = 0;
    for (AuditQcMedia video : oldVideos) {
      if (video.getMediaUrl() != null && storageService != null) {
        try {
          storageService.delete(video.getMediaUrl());
        } catch (Exception e) {
          log.warn("Failed to delete QC video from storage: {}", video.getMediaUrl(), e);
        }
      }
      video.setStoragePurged(true);
      video.setPurgedAt(LocalDateTime.now());
      auditQcMediaRepo.save(video);
      count++;
    }

    log.info("QC video retention purge completed. Purged {} videos.", count);
    return count;
  }

  /**
   * Purges other audit activity documents (selfies, QC images, sign-offs, variance reports)
   * that do not belong to the current or last year.
   */
  @Transactional
  public Map<String, Integer> purgeOldAuditActivityDocuments(LocalDate referenceDate) {
    LocalDateTime cutoff = calculateAuditActivityDocumentsCutoff(referenceDate);
    log.info("Running audit activity documents retention purge with cutoff: {}", cutoff);

    int qcImagesCount = 0;
    int retailSelfiesCount = 0;
    int oyoSelfiesCount = 0;
    int completedDocsCount = 0;

    // 1. QC Images older than the last year
    List<AuditQcMedia> oldImages =
        auditQcMediaRepo.findByMediaTypeAndStoragePurgedFalseAndCreatedAtBefore("IMAGE", cutoff);
    for (AuditQcMedia img : oldImages) {
      if (img.getMediaUrl() != null && storageService != null) {
        try {
          storageService.delete(img.getMediaUrl());
        } catch (Exception e) {
          log.warn("Failed to delete QC image from storage: {}", img.getMediaUrl(), e);
        }
      }
      img.setStoragePurged(true);
      img.setPurgedAt(LocalDateTime.now());
      auditQcMediaRepo.save(img);
      qcImagesCount++;
    }

    // 2. Retail Selfies older than the last year
    List<AuditSelfie> oldSelfies =
        auditSelfieRepo.findByStoragePurgedFalseAndCreatedAtBefore(cutoff);
    for (AuditSelfie selfie : oldSelfies) {
      if (selfie.getSelfieUrl() != null && storageService != null) {
        try {
          storageService.delete(selfie.getSelfieUrl());
        } catch (Exception e) {
          log.warn("Failed to delete selfie from storage: {}", selfie.getSelfieUrl(), e);
        }
      }
      selfie.setStoragePurged(true);
      selfie.setPurgedAt(LocalDateTime.now());
      auditSelfieRepo.save(selfie);
      retailSelfiesCount++;
    }

    // 3. Oyo Selfies older than the last year
    List<OyoAuditSelfie> oldOyoSelfies =
        oyoAuditSelfieRepo.findByStoragePurgedFalseAndCapturedAtBefore(cutoff);
    for (OyoAuditSelfie oyoSelfie : oldOyoSelfies) {
      if (oyoSelfie.getSelfieUrl() != null && storageService != null) {
        try {
          storageService.delete(oyoSelfie.getSelfieUrl());
        } catch (Exception e) {
          log.warn("Failed to delete Oyo selfie from storage: {}", oyoSelfie.getSelfieUrl(), e);
        }
      }
      oyoSelfie.setStoragePurged(true);
      oyoSelfie.setPurgedAt(LocalDateTime.now());
      oyoAuditSelfieRepo.save(oyoSelfie);
      oyoSelfiesCount++;
    }

    // 4. Completed audit variance reports and sign-off copies
    List<Completed> oldCompleted =
        completedRepo.findOldCompletedForRetention(cutoff.toLocalDate(), cutoff);
    for (Completed completed : oldCompleted) {
      if (storageService != null) {
        if (completed.getVarianceReportUrl() != null) {
          try {
            storageService.delete(completed.getVarianceReportUrl());
          } catch (Exception e) {
            log.warn("Failed to delete variance report: {}", completed.getVarianceReportUrl(), e);
          }
        }
        if (completed.getSignOffCopyUrl() != null) {
          try {
            storageService.delete(completed.getSignOffCopyUrl());
          } catch (Exception e) {
            log.warn("Failed to delete sign-off copy: {}", completed.getSignOffCopyUrl(), e);
          }
        }
      }
      completed.setStoragePurged(true);
      completed.setPurgedAt(LocalDateTime.now());
      completedRepo.save(completed);
      completedDocsCount++;
    }

    Map<String, Integer> result = new HashMap<>();
    result.put("qcImages", qcImagesCount);
    result.put("retailSelfies", retailSelfiesCount);
    result.put("oyoSelfies", oyoSelfiesCount);
    result.put("completedDocs", completedDocsCount);
    result.put("total", qcImagesCount + retailSelfiesCount + oyoSelfiesCount + completedDocsCount);

    log.info(
        "Audit activity documents retention purge completed: {} total documents purged (images: {}, selfies: {}, oyo: {}, completed: {})",
        result.get("total"),
        qcImagesCount,
        retailSelfiesCount,
        oyoSelfiesCount,
        completedDocsCount);

    return result;
  }

  /**
   * Daily scheduled retention purge at 2:00 AM IST.
   */
  @Scheduled(cron = "0 0 2 * * *")
  public void runScheduledRetentionPurge() {
    log.info("Starting daily scheduled retention purge job...");
    try {
      int videosPurged = purgeOldQcVideos(LocalDate.now());
      Map<String, Integer> docsPurged = purgeOldAuditActivityDocuments(LocalDate.now());
      log.info(
          "Daily scheduled retention purge finished successfully: {} QC videos purged, {} activity documents purged",
          videosPurged,
          docsPurged.get("total"));
    } catch (Exception e) {
      log.error("Error occurred during scheduled retention purge", e);
    }
  }
}
