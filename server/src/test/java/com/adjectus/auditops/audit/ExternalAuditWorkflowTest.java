package com.adjectus.auditops.audit;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class ExternalAuditWorkflowTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AuditSelfieRepository auditSelfieRepository;
  @Autowired private AuditQcMediaRepository auditQcMediaRepository;
  @Autowired private CompletedRepository completedRepository;
  @Autowired private com.adjectus.auditops.store.StoreRepository storeRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  @Test
  void testExternalAuditorFullWorkflowAndPMReset() throws Exception {
    // 1. Create an audit
    Audit audit = new Audit();
    audit.setScheduledDate(LocalDate.now());
    audit.setTimeFrom(LocalTime.of(9, 0));
    audit.setTimeTo(LocalTime.of(18, 0));
    var stores = storeRepository.findAll();
    if (!stores.isEmpty()) {
      audit.setStore(stores.get(0));
    }
    audit = auditRepository.saveAndFlush(audit);

    String token = audit.getExternalAccessToken();
    assertNotNull(token);
    assertThat(token).isNotEmpty();

    // 2. Unauthenticated GET /api/public/audits/{token} should succeed
    mockMvc
        .perform(get("/api/public/audits/" + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(audit.getId()))
        .andExpect(jsonPath("$.checkInCount").value(0))
        .andExpect(jsonPath("$.checkOutCount").value(0))
        .andExpect(jsonPath("$.qcMediaCount").value(0));

    // 3. Unauthenticated selfie upload (check-in)
    MockMultipartFile checkInFile =
        new MockMultipartFile(
            "file", "checkin.jpg", MediaType.IMAGE_JPEG_VALUE, "dummy checkin photo".getBytes());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/selfies")
                .file(checkInFile)
                .param("type", "checkin"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.type").value("checkin"));

    // 4. Unauthenticated selfie upload (check-out)
    MockMultipartFile checkOutFile =
        new MockMultipartFile(
            "file", "checkout.jpg", MediaType.IMAGE_JPEG_VALUE, "dummy checkout photo".getBytes());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/selfies")
                .file(checkOutFile)
                .param("type", "checkout"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.type").value("checkout"));

    // 5. Verification of explicit constraint: NO delete selfie endpoint exists for externals
    mockMvc
        .perform(delete("/api/public/audits/" + token + "/selfies/1"))
        .andExpect(status().is4xxClientError()); // Method Not Allowed (405) or Not Found (404)

    // 6. Unauthenticated QC media upload (image)
    MockMultipartFile qcImage =
        new MockMultipartFile(
            "file", "qc.jpg", MediaType.IMAGE_JPEG_VALUE, "dummy qc image".getBytes());

    String qcImageResult =
        mockMvc
            .perform(
                multipart("/api/public/audits/" + token + "/qc-media")
                    .file(qcImage)
                    .param("mediaType", "IMAGE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mediaType").value("IMAGE"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    Map<String, Object> qcMap = objectMapper.readValue(qcImageResult, Map.class);
    Long qcMediaId = Long.valueOf(qcMap.get("id").toString());

    // 7. QC media can be deleted by external
    mockMvc
        .perform(delete("/api/public/audits/" + token + "/qc-media/" + qcMediaId))
        .andExpect(status().isNoContent());

    assertEquals(0, auditQcMediaRepository.countByAuditId(audit.getId()));

    // Re-upload a QC image so the report can be submitted
    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/qc-media")
                .file(qcImage)
                .param("mediaType", "IMAGE"))
        .andExpect(status().isOk());

    // 8. Submit report via external link
    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "signOffCopy", "signoff.pdf", MediaType.APPLICATION_PDF_VALUE, "dummy signoff".getBytes());
    MockMultipartFile varianceFile =
        new MockMultipartFile(
            "varianceReport", "var.xlsx", MediaType.APPLICATION_OCTET_STREAM_VALUE, "dummy xlsx".getBytes());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/complete")
                .file(signOffFile)
                .file(varianceFile)
                .param("notes", "Submitted by external freelancer"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.status").value("IN_REVIEW"));

    // Check that audit status is now in_review
    Audit inReviewAudit = auditRepository.findById(audit.getId()).orElseThrow();
    assertEquals("in_review", inReviewAudit.getStatus());
    assertNotNull(inReviewAudit.getCompleted());

    // 9. PM reset activity: POST /api/audits/{id}/reset-activity
    String resetResponse =
        mockMvc
            .perform(
                post("/api/audits/" + audit.getId() + "/reset-activity")
                    .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("pm@adjectus.com").roles("PROJECT_MANAGER")))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Verify selfies and QC media deleted
    assertEquals(0, auditSelfieRepository.countByAuditId(audit.getId()));
    assertEquals(0, auditQcMediaRepository.countByAuditId(audit.getId()));

    // Verify completed record deleted
    Audit resetAudit = auditRepository.findById(audit.getId()).orElseThrow();
    assertNull(resetAudit.getCompleted());

    // Verify token was regenerated
    String newToken = resetAudit.getExternalAccessToken();
    assertNotNull(newToken);
    assertNotEquals(token, newToken);

    // Verify OLD token is now INVALID (returns 404)
    mockMvc
        .perform(get("/api/public/audits/" + token))
        .andExpect(status().isNotFound());

    // Verify NEW token works
    mockMvc
        .perform(get("/api/public/audits/" + newToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(audit.getId()))
        .andExpect(jsonPath("$.checkInCount").value(0));
  }

  @Test
  void testExternalAuditReadOnlyWhenCompletedAndInReview() throws Exception {
    Audit audit = new Audit();
    audit.setScheduledDate(LocalDate.now());
    var stores = storeRepository.findAll();
    if (!stores.isEmpty()) {
      audit.setStore(stores.get(0));
    }
    audit = auditRepository.saveAndFlush(audit);
    String token = audit.getExternalAccessToken();

    // 1. Initially in progress, editable
    mockMvc
        .perform(get("/api/public/audits/" + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isCompleted").value(false))
        .andExpect(jsonPath("$.isReadOnly").value(false));

    // Upload check-in & check-out selfies and a QC media
    MockMultipartFile checkInFile =
        new MockMultipartFile(
            "file", "checkin.jpg", MediaType.IMAGE_JPEG_VALUE, "dummy checkin photo".getBytes());
    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/selfies")
                .file(checkInFile)
                .param("type", "checkin"))
        .andExpect(status().isOk());

    MockMultipartFile checkOutFile =
        new MockMultipartFile(
            "file", "checkout.jpg", MediaType.IMAGE_JPEG_VALUE, "dummy checkout photo".getBytes());
    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/selfies")
                .file(checkOutFile)
                .param("type", "checkout"))
        .andExpect(status().isOk());

    MockMultipartFile qcImage =
        new MockMultipartFile(
            "file", "qc.jpg", MediaType.IMAGE_JPEG_VALUE, "dummy qc image".getBytes());
    String qcResult =
        mockMvc
            .perform(
                multipart("/api/public/audits/" + token + "/qc-media")
                    .file(qcImage)
                    .param("mediaType", "IMAGE"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long qcMediaId = Long.valueOf(objectMapper.readValue(qcResult, Map.class).get("id").toString());

    // Submit audit report -> status becomes IN_REVIEW
    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "signOffCopy", "signoff.pdf", MediaType.APPLICATION_PDF_VALUE, "dummy signoff".getBytes());
    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/complete")
                .file(signOffFile))
        .andExpect(status().isOk());

    // 2. In-Review audit details should return 200 OK with isReadOnly=true
    mockMvc
        .perform(get("/api/public/audits/" + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isCompleted").value(false))
        .andExpect(jsonPath("$.isReadOnly").value(true));

    // Sign off copy should be downloadable
    mockMvc
        .perform(get("/api/public/audits/" + token + "/sign-off-copy"))
        .andExpect(status().isOk());

    // In-Review audit rejects mutations from external auditor
    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/selfies")
                .file(checkInFile)
                .param("type", "checkin"))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/qc-media")
                .file(qcImage)
                .param("mediaType", "IMAGE"))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(delete("/api/public/audits/" + token + "/qc-media/" + qcMediaId))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/complete")
                .file(signOffFile))
        .andExpect(status().isBadRequest());

    // 3. Mark completed & approved by PM
    Audit submittedAudit = auditRepository.findById(audit.getId()).orElseThrow();
    Completed completed = submittedAudit.getCompleted();
    completed.setStatus("APPROVED");
    completed.setApprovedAt(java.time.LocalDateTime.now());
    completedRepository.saveAndFlush(completed);

    // GET /api/public/audits/{token} should return 200 OK with isCompleted=true, isReadOnly=true
    mockMvc
        .perform(get("/api/public/audits/" + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isCompleted").value(true))
        .andExpect(jsonPath("$.isReadOnly").value(true));

    // Media & document downloads should still work
    mockMvc
        .perform(get("/api/public/audits/" + token + "/sign-off-copy"))
        .andExpect(status().isOk());

    // Completed audit rejects all upload and delete attempts
    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/selfies")
                .file(checkInFile)
                .param("type", "checkin"))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/qc-media")
                .file(qcImage)
                .param("mediaType", "IMAGE"))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(delete("/api/public/audits/" + token + "/qc-media/" + qcMediaId))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            multipart("/api/public/audits/" + token + "/complete")
                .file(signOffFile))
        .andExpect(status().isBadRequest());
  }
}
