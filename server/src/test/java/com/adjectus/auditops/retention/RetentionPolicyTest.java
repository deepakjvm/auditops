package com.adjectus.auditops.retention;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditQcMedia;
import com.adjectus.auditops.audit.AuditQcMediaRepository;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditSelfie;
import com.adjectus.auditops.audit.AuditSelfieRepository;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.audit.CompletedRepository;
import com.adjectus.auditops.oyo.audit.OyoAudit;
import com.adjectus.auditops.oyo.audit.OyoAuditRepository;
import com.adjectus.auditops.oyo.audit.OyoAuditSelfie;
import com.adjectus.auditops.oyo.audit.OyoAuditSelfieRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class RetentionPolicyTest {

  @Autowired private RetentionPolicyService retentionService;
  @Autowired private AuditQcMediaRepository qcMediaRepo;
  @Autowired private AuditSelfieRepository selfieRepo;
  @Autowired private OyoAuditSelfieRepository oyoSelfieRepo;
  @Autowired private CompletedRepository completedRepo;
  @Autowired private AuditRepository auditRepo;
  @Autowired private OyoAuditRepository oyoAuditRepo;

  @Test
  void testQuarterlyCutoffCalculation() {
    // Q4: Nov 27, 2026 -> Start of last quarter is Q3 (2026-07-01 00:00:00)
    LocalDateTime cutoffQ4 = retentionService.calculateQcVideoCutoff(LocalDate.of(2026, 11, 27));
    assertEquals(LocalDateTime.of(2026, 7, 1, 0, 0, 0), cutoffQ4);

    // Q1: Feb 15, 2027 -> Start of last quarter is Q4 of previous year (2026-10-01 00:00:00)
    LocalDateTime cutoffQ1 = retentionService.calculateQcVideoCutoff(LocalDate.of(2027, 2, 15));
    assertEquals(LocalDateTime.of(2026, 10, 1, 0, 0, 0), cutoffQ1);

    // Q2: May 10, 2026 -> Start of last quarter is Q1 (2026-01-01 00:00:00)
    LocalDateTime cutoffQ2 = retentionService.calculateQcVideoCutoff(LocalDate.of(2026, 5, 10));
    assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0, 0), cutoffQ2);

    // Q3: Aug 20, 2026 -> Start of last quarter is Q2 (2026-04-01 00:00:00)
    LocalDateTime cutoffQ3 = retentionService.calculateQcVideoCutoff(LocalDate.of(2026, 8, 20));
    assertEquals(LocalDateTime.of(2026, 4, 1, 0, 0, 0), cutoffQ3);
  }

  @Test
  void testYearlyCutoffCalculation() {
    // Any date in 2026 -> Start of last year is 2025-01-01 00:00:00
    LocalDateTime cutoff2026 =
        retentionService.calculateAuditActivityDocumentsCutoff(LocalDate.of(2026, 11, 27));
    assertEquals(LocalDateTime.of(2025, 1, 1, 0, 0, 0), cutoff2026);

    // Any date in 2027 -> Start of last year is 2026-01-01 00:00:00
    LocalDateTime cutoff2027 =
        retentionService.calculateAuditActivityDocumentsCutoff(LocalDate.of(2027, 3, 10));
    assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0, 0), cutoff2027);
  }

  @Test
  void testPurgeOldQcVideosOnlyOlderThanLastQuarter() {
    Audit audit = auditRepo.findAll().get(0);

    // 1. Video from Q1 2026 (older than last quarter Q3 2026) -> SHOULD be purged
    AuditQcMedia oldVideo =
        new AuditQcMedia(
            audit,
            "VIDEO",
            "qc-videos/old-video.mp4",
            "old.mp4",
            5000000L,
            45.0,
            "EMPLOYEE",
            1L,
            "Auditor A",
            "auditor.a@test.com");
    oldVideo.setCreatedAt(LocalDateTime.of(2026, 3, 15, 10, 0, 0));
    oldVideo = qcMediaRepo.save(oldVideo);

    // 2. Video from Q3 2026 (last quarter) -> SHOULD NOT be purged
    AuditQcMedia lastQuarterVideo =
        new AuditQcMedia(
            audit,
            "VIDEO",
            "qc-videos/last-q-video.mp4",
            "last_q.mp4",
            6000000L,
            50.0,
            "EMPLOYEE",
            1L,
            "Auditor B",
            "auditor.b@test.com");
    lastQuarterVideo.setCreatedAt(LocalDateTime.of(2026, 8, 20, 10, 0, 0));
    lastQuarterVideo = qcMediaRepo.save(lastQuarterVideo);

    // 3. Video from Q4 2026 (current quarter) -> SHOULD NOT be purged
    AuditQcMedia currentQuarterVideo =
        new AuditQcMedia(
            audit,
            "VIDEO",
            "qc-videos/current-q-video.mp4",
            "current_q.mp4",
            4000000L,
            30.0,
            "EMPLOYEE",
            1L,
            "Auditor C",
            "auditor.c@test.com");
    currentQuarterVideo.setCreatedAt(LocalDateTime.of(2026, 11, 10, 10, 0, 0));
    currentQuarterVideo = qcMediaRepo.save(currentQuarterVideo);

    // Run purge as of Nov 27, 2026 (Q4)
    int purgedCount = retentionService.purgeOldQcVideos(LocalDate.of(2026, 11, 27));
    assertTrue(purgedCount >= 1);

    // Verify Q1 video was purged
    AuditQcMedia reloadedOld = qcMediaRepo.findById(oldVideo.getId()).orElseThrow();
    assertTrue(reloadedOld.getStoragePurged());
    assertNotNull(reloadedOld.getPurgedAt());
    // Metadata preserved
    assertEquals("old.mp4", reloadedOld.getOriginalFilename());
    assertEquals(45.0, reloadedOld.getDurationSeconds());
    assertEquals("Auditor A", reloadedOld.getUploaderName());

    // Verify Q3 and Q4 videos remain unpurged
    AuditQcMedia reloadedLastQ = qcMediaRepo.findById(lastQuarterVideo.getId()).orElseThrow();
    assertFalse(reloadedLastQ.getStoragePurged());
    assertNull(reloadedLastQ.getPurgedAt());

    AuditQcMedia reloadedCurrentQ = qcMediaRepo.findById(currentQuarterVideo.getId()).orElseThrow();
    assertFalse(reloadedCurrentQ.getStoragePurged());
    assertNull(reloadedCurrentQ.getPurgedAt());
  }

  @Test
  void testPurgeAuditActivityDocumentsOlderThanLastYear() {
    Audit audit = auditRepo.findAll().get(0);

    // 1. Selfie from 2024 (older than last year 2025) -> SHOULD be purged
    AuditSelfie oldSelfie =
        new AuditSelfie(
            audit,
            "CHECKIN",
            "selfies/2024-selfie.jpg",
            "EMPLOYEE",
            1L,
            "Old Auditor",
            "old@test.com");
    oldSelfie.setCreatedAt(LocalDateTime.of(2024, 11, 10, 9, 0, 0));
    oldSelfie = selfieRepo.save(oldSelfie);

    // 2. Selfie from 2025 (last year) -> SHOULD NOT be purged
    AuditSelfie lastYearSelfie =
        new AuditSelfie(
            audit,
            "CHECKIN",
            "selfies/2025-selfie.jpg",
            "EMPLOYEE",
            1L,
            "Last Year Auditor",
            "lastyear@test.com");
    lastYearSelfie.setCreatedAt(LocalDateTime.of(2025, 6, 15, 9, 0, 0));
    lastYearSelfie = selfieRepo.save(lastYearSelfie);

    // 3. Selfie from 2026 (current year) -> SHOULD NOT be purged
    AuditSelfie currentYearSelfie =
        new AuditSelfie(
            audit,
            "CHECKIN",
            "selfies/2026-selfie.jpg",
            "EMPLOYEE",
            1L,
            "Current Year Auditor",
            "current@test.com");
    currentYearSelfie.setCreatedAt(LocalDateTime.of(2026, 11, 20, 9, 0, 0));
    currentYearSelfie = selfieRepo.save(currentYearSelfie);

    // Run purge as of 2026
    Map<String, Integer> result =
        retentionService.purgeOldAuditActivityDocuments(LocalDate.of(2026, 11, 27));
    assertTrue(result.get("retailSelfies") >= 1);

    // Verify 2024 selfie is purged but metadata is preserved
    AuditSelfie reloadedOldSelfie = selfieRepo.findById(oldSelfie.getId()).orElseThrow();
    assertTrue(reloadedOldSelfie.getStoragePurged());
    assertNotNull(reloadedOldSelfie.getPurgedAt());
    assertEquals("Old Auditor", reloadedOldSelfie.getUploaderName());

    // Verify 2025 and 2026 selfies are preserved
    AuditSelfie reloaded2025 = selfieRepo.findById(lastYearSelfie.getId()).orElseThrow();
    assertFalse(reloaded2025.getStoragePurged());

    AuditSelfie reloaded2026 = selfieRepo.findById(currentYearSelfie.getId()).orElseThrow();
    assertFalse(reloaded2026.getStoragePurged());
  }
}
