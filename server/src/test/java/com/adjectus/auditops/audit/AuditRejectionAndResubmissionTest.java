package com.adjectus.auditops.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class AuditRejectionAndResubmissionTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;
  @Autowired private AuditSelfieRepository auditSelfieRepository;
  @Autowired private AuditQcMediaRepository auditQcMediaRepository;
  @Autowired private com.adjectus.auditops.internalauditor.InternalAuditorRepository employeeRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    Map<String, String> request = Map.of("email", "deepak.pm@adjectus.com", "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  private String getAuditorToken() throws Exception {
    Map<String, String> request = Map.of("email", "deepak.emp@adjectus.com", "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  void testPmRejectAuditAndAuditorResubmissionFlow() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // 1. Find an in-review audit assigned to PM deepak.pm@adjectus.com and auditor deepak.emp@adjectus.com
    var auditor = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    List<Audit> inReviewAudits =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getCompleted() != null
                        && "IN_REVIEW".equalsIgnoreCase(a.getCompleted().getStatus())
                        && a.getProforma() != null
                        && a.getProforma().getProjectManager() != null
                        && "deepak.pm@adjectus.com"
                            .equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
            .toList();

    assertThat(inReviewAudits).isNotEmpty();
    Audit audit = inReviewAudits.get(0);
    Long auditId = audit.getId();

    // Ensure audit is eligible for completion regardless of test runner time of day or timezone
    audit.setTimeFrom(null);
    audit.setScheduledDate(LocalDate.now());
    audit = auditRepository.save(audit);

    // Ensure auditor is assigned so they can resubmit
    boolean isAssigned = assignedEmpRepository.findByAuditIn(List.of(audit)).stream()
        .anyMatch(ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(auditor.getId()));
    if (!isAssigned) {
      AssignedEmployee ae = new AssignedEmployee();
      ae.setAudit(audit);
      ae.setEmployee(auditor);
      assignedEmpRepository.save(ae);
    }

    // 2. PM rejects the audit without a note -> Should fail with 400 Bad Request
    mockMvc
        .perform(
            post("/api/audits/in-review/" + auditId + "/reject")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("rejectionReason", ""))))
        .andExpect(status().isBadRequest());

    // 3. PM rejects the in-review audit with a valid note
    String rejectionNote = "Store manager sign-off stamp is missing. Please get the physical stamp and re-upload.";
    mockMvc
        .perform(
            post("/api/audits/in-review/" + auditId + "/reject")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("rejectionReason", rejectionNote))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(auditId))
        .andExpect(jsonPath("$.completed.status").value("REJECTED"))
        .andExpect(jsonPath("$.completed.rejectionReason").value(rejectionNote))
        .andExpect(jsonPath("$.completed.rejectedByName").isNotEmpty());

    // 4. Verify in DB
    Audit rejectedAudit = auditRepository.findById(auditId).orElseThrow();
    assertNotNull(rejectedAudit.getCompleted());
    assertEquals("REJECTED", rejectedAudit.getCompleted().getStatus());
    assertEquals(rejectionNote, rejectedAudit.getCompleted().getRejectionReason());
    assertNotNull(rejectedAudit.getCompleted().getRejectedAt());
    assertEquals("deepak.pm@adjectus.com", rejectedAudit.getCompleted().getRejectedByEmail());

    // 5. Auditor views the audit details -> Can see the rejection note
    mockMvc
        .perform(
            get("/api/audits/" + auditId)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("REJECTED"))
        .andExpect(jsonPath("$.completed.rejectionReason").value(rejectionNote));

    // 6. Auditor fixes what they sent and resubmits
    // Ensure prerequisites (check-in, check-out, QC media, scheduledDate) are satisfied
    rejectedAudit.setScheduledDate(LocalDate.now());
    auditRepository.save(rejectedAudit);

    AuditSelfie checkIn = new AuditSelfie();
    checkIn.setAudit(rejectedAudit);
    checkIn.setUploaderType("EMPLOYEE");
    checkIn.setUploaderId(auditor.getId());
    checkIn.setUploaderEmail(auditor.getEmail());
    checkIn.setType("CHECKIN");
    checkIn.setSelfieUrl("https://example.com/checkin.jpg");
    auditSelfieRepository.save(checkIn);

    AuditSelfie checkOut = new AuditSelfie();
    checkOut.setAudit(rejectedAudit);
    checkOut.setUploaderType("EMPLOYEE");
    checkOut.setUploaderId(auditor.getId());
    checkOut.setUploaderEmail(auditor.getEmail());
    checkOut.setType("CHECKOUT");
    checkOut.setSelfieUrl("https://example.com/checkout.jpg");
    auditSelfieRepository.save(checkOut);

    AuditQcMedia qcMedia = new AuditQcMedia();
    qcMedia.setAudit(rejectedAudit);
    qcMedia.setUploaderType("EMPLOYEE");
    qcMedia.setUploaderId(auditor.getId());
    qcMedia.setUploaderEmail(auditor.getEmail());
    qcMedia.setMediaType("IMAGE");
    qcMedia.setMediaUrl("https://example.com/qc.jpg");
    auditQcMediaRepository.save(qcMedia);

    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "signOffCopy",
            "signed_stamped_copy.pdf",
            "application/pdf",
            "dummy stamped content".getBytes());

    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + auditId + "/complete")
                .file(signOffFile)
                .param("notes", "Attached the newly stamped store manager sign-off copy.")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("IN_REVIEW"))
        .andExpect(jsonPath("$.completed.rejectionReason").doesNotExist());

    // 7. Verify status is IN_REVIEW in DB and rejectionReason is cleared
    Audit resubmittedAudit = auditRepository.findById(auditId).orElseThrow();
    assertEquals("IN_REVIEW", resubmittedAudit.getCompleted().getStatus());
    assertNull(resubmittedAudit.getCompleted().getRejectionReason());
    assertNull(resubmittedAudit.getCompleted().getRejectedAt());

    // 8. PM now approves the audit
    mockMvc
        .perform(
            post("/api/audits/in-review/" + auditId + "/approve")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("APPROVED"))
        .andExpect(jsonPath("$.completed.approvedByName").isNotEmpty());

    Audit approvedAudit = auditRepository.findById(auditId).orElseThrow();
    assertEquals("APPROVED", approvedAudit.getCompleted().getStatus());
    assertNotNull(approvedAudit.getCompleted().getApprovedAt());
  }
}
