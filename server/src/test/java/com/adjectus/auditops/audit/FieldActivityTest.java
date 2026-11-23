package com.adjectus.auditops.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class FieldActivityTest {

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
  void testIndividualDocumentUploadsAndPmDirectApprovalAndRejectRules() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    var auditor = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    // Find an audit belonging to deepak.pm
    Audit audit = auditRepository.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail())
            && a.getCancelled() == null)
        .findFirst()
        .orElseThrow();

    // Reset audit completed and selfies to test from clean slate
    auditSelfieRepository.deleteAll(auditSelfieRepository.findByAuditOrderByCreatedAtAsc(audit));
    auditQcMediaRepository.deleteAll(auditQcMediaRepository.findByAuditOrderByCreatedAtAsc(audit));
    audit.setCompleted(null);
    audit.setScheduledDate(LocalDate.now());
    audit = auditRepository.save(audit);
    Long auditId = audit.getId();

    // Ensure auditor is assigned
    boolean isAssigned = assignedEmpRepository.findByAuditIn(List.of(audit)).stream()
        .anyMatch(ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(auditor.getId()));
    if (!isAssigned) {
      AssignedEmployee ae = new AssignedEmployee();
      ae.setAudit(audit);
      ae.setEmployee(auditor);
      assignedEmpRepository.save(ae);
    }

    // 1. Initially, no auditor uploaded anything -> PM cannot reject (400 Bad Request)
    mockMvc
        .perform(
            post("/api/audits/" + auditId + "/reject")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("rejectionReason", "Bad work"))))
        .andExpect(status().isBadRequest());

    // 2. Check audit details: canRejectFieldActivity is false
    mockMvc
        .perform(
            get("/api/audits/" + auditId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canRejectFieldActivity").value(false));

    // 3. PM uploads Variance Report individually -> It stays saved
    MockMultipartFile varianceFile =
        new MockMultipartFile(
            "file", "variance.xlsx", "application/vnd.ms-excel", "pm variance content".getBytes());
    mockMvc
        .perform(
            multipart("/api/audits/" + auditId + "/variance-report")
                .file(varianceFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.varianceReportUrl").isNotEmpty());

    Audit auditAfterPmVar = auditRepository.findById(auditId).orElseThrow();
    assertNotNull(auditAfterPmVar.getCompleted());
    assertNotNull(auditAfterPmVar.getCompleted().getVarianceReportUrl());
    assertFalse(Boolean.TRUE.equals(auditAfterPmVar.getCompleted().getVarianceReportUploadedByAuditor()));

    // Because only PM uploaded the document, canReject is still false
    mockMvc
        .perform(
            get("/api/audits/" + auditId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canRejectFieldActivity").value(false));

    // 4. Auditor uploads Sign-off copy individually -> It stays saved and flags uploaded by auditor
    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "file", "signoff.pdf", "application/pdf", "auditor signoff content".getBytes());
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + auditId + "/sign-off-copy")
                .file(signOffFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.signOffCopyUrl").isNotEmpty());

    Audit auditAfterAuditorSign = auditRepository.findById(auditId).orElseThrow();
    assertNotNull(auditAfterAuditorSign.getCompleted().getSignOffCopyUrl());
    // Both variance and signoff are saved!
    assertNotNull(auditAfterAuditorSign.getCompleted().getVarianceReportUrl());
    assertTrue(Boolean.TRUE.equals(auditAfterAuditorSign.getCompleted().getSignOffCopyUploadedByAuditor()));

    // 5. Now that an auditor uploaded a document, canRejectFieldActivity is true!
    mockMvc
        .perform(
            get("/api/audits/" + auditId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canRejectFieldActivity").value(true));

    // 6. PM directly approves the field activity without waiting for anything else
    mockMvc
        .perform(
            post("/api/audits/" + auditId + "/approve")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("APPROVED"))
        .andExpect(jsonPath("$.completed.approvedByName").isNotEmpty());

    Audit approvedAudit = auditRepository.findById(auditId).orElseThrow();
    assertEquals("APPROVED", approvedAudit.getCompleted().getStatus());
    assertNotNull(approvedAudit.getCompleted().getApprovedAt());
  }
}
