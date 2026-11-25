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
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditorControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private InternalAuditorRepository employeeRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;
  @Autowired private AuditSelfieRepository auditSelfieRepository;
  @Autowired private AuditQcMediaRepository auditQcMediaRepository;
  @Autowired private com.adjectus.auditops.proforma.ProformaRepository proformaRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getAuditorToken(String email) throws Exception {
    Map<String, String> request = Map.of("email", email, "password", "password");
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

@Test
  void testAuditorProfile() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("deepak.emp@adjectus.com"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.stats.assignedCount").isNumber())
        .andExpect(jsonPath("$.stats.next7DaysCount").isNumber());
  }

@Test
  void testAuditorAuditsListAndFiltering() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/audits")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

@Test
  @Transactional
  void testAuditorCompleteAudit() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    // Find or create an audit assigned to this employee
    List<AssignedEmployee> assignments = assignedEmpRepository.findAll();
    AssignedEmployee myAssignment =
        assignments.stream()
            .filter(ae -> ae.getEmployee() != null && ae.getEmployee().getId().equals(emp.getId()))
            .findFirst()
            .orElse(null);

    Audit targetAudit;
    if (myAssignment != null) {
      targetAudit = myAssignment.getAudit();
    } else {
      Audit audit = auditRepository.findAll().get(0);
      AssignedEmployee newAssignment = new AssignedEmployee(null, audit, emp);
      assignedEmpRepository.save(newAssignment);
      targetAudit = audit;
      myAssignment = newAssignment;
    }
    myAssignment.setReachedSelfieUrl("https://example.com/checkin.jpg");
    myAssignment.setLeavingSelfieUrl("https://example.com/checkout.jpg");
    assignedEmpRepository.save(myAssignment);
    auditQcMediaRepository.save(
        new AuditQcMedia(
            targetAudit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    targetAudit.setCompleted(null);
    targetAudit.setCancelled(null);
    targetAudit.setScheduledDate(LocalDate.now());
    targetAudit.setTimeFrom(null);
    auditRepository.save(targetAudit);

    String requestJson =
        """
        {
          "date": "%s",
          "notes": "Physical count verified with store manager",
          "signOffCopyUrl": "https://example.com/sign-off.pdf",
          "varianceReportUrl": "https://example.com/variance.xlsx"
        }
        """
            .formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + targetAudit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"))
        .andExpect(
            jsonPath("$.completed.notes").value("Physical count verified with store manager"));
  }

@Test
  @Transactional
  void testSelfieEndpointsAndMaxLimitAndOwnership() throws Exception {
    String token1 = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp1 =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    InternalAuditor emp2 =
        employeeRepository.findAll().stream()
            .filter(e -> !e.getEmail().equalsIgnoreCase(emp1.getEmail()))
            .findFirst()
            .orElseThrow();
    String token2 = getAuditorToken(emp2.getEmail());

    Audit audit =
        auditRepository.findAll().stream()
            .filter(a -> assignedEmpRepository.findByAudit(a).isEmpty())
            .findFirst()
            .orElseGet(() -> auditRepository.findAll().get(0));
    audit.setCompleted(null);
    audit.setCancelled(null);
    audit.setScheduledDate(LocalDate.now());
    audit.setTimeFrom(null);
    audit = auditRepository.save(audit);

    auditSelfieRepository.deleteByAuditId(audit.getId());
    assignedEmpRepository.deleteByAudit(audit);
    assignedEmpRepository.flush();

    assignedEmpRepository.save(new AssignedEmployee(null, audit, emp1));
    assignedEmpRepository.save(new AssignedEmployee(null, audit, emp2));

    // Initially 0 selfies
    mockMvc
        .perform(get("/api/auditor/audits/" + audit.getId() + "/selfies").header("Authorization", "Bearer " + token1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckIn").value(false))
        .andExpect(jsonPath("$.hasCheckOut").value(false))
        .andExpect(jsonPath("$.checkInCount").value(0))
        .andExpect(jsonPath("$.checkOutCount").value(0));

    // Auditor 1 uploads check-in selfie
    MockMultipartFile checkInFile1 =
        new MockMultipartFile("file", "ci1.jpg", "image/jpeg", "image data 1".getBytes());
    MvcResult uploadResult1 =
        mockMvc
            .perform(
                multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKIN")
                    .file(checkInFile1)
                    .header("Authorization", "Bearer " + token1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("checkin"))
            .andExpect(jsonPath("$.isOwner").value(true))
            .andExpect(jsonPath("$.uploaderEmail").value(emp1.getEmail()))
            .andReturn();

    Long selfieId1 =
        objectMapper.readTree(uploadResult1.getResponse().getContentAsString()).get("id").asLong();

    // Auditor 2 views selfies: Auditor 2 sees selfie 1, but isOwner is false for Auditor 2
    mockMvc
        .perform(get("/api/auditor/audits/" + audit.getId() + "/selfies").header("Authorization", "Bearer " + token2))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckIn").value(true))
        .andExpect(jsonPath("$.checkInCount").value(1))
        .andExpect(jsonPath("$.checkInSelfies[0].isOwner").value(false));

    // Auditor 2 attempts to delete Auditor 1's selfie -> 403 Forbidden
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieId1)
                .header("Authorization", "Bearer " + token2))
        .andExpect(status().isForbidden());

    // Upload remaining check-ins up to 5
    for (int i = 2; i <= 5; i++) {
      MockMultipartFile ci =
          new MockMultipartFile("file", "ci" + i + ".jpg", "image/jpeg", ("image data " + i).getBytes());
      mockMvc
          .perform(
              multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKIN")
                  .file(ci)
                  .header("Authorization", "Bearer " + token1))
          .andExpect(status().isOk());
    }

    // 6th check-in upload should fail with 400 Bad Request
    MockMultipartFile ci6 =
        new MockMultipartFile("file", "ci6.jpg", "image/jpeg", "image data 6".getBytes());
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKIN")
                .file(ci6)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isBadRequest())
        .andExpect(
            result -> {
              String body = result.getResponse().getContentAsString();
              assertThat(body).contains("Maximum 5 check-in selfies allowed for this audit");
            });

    // Upload 1 check-out selfie by Auditor 2
    MockMultipartFile co1 =
        new MockMultipartFile("file", "co1.jpg", "image/jpeg", "co image data".getBytes());
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKOUT")
                .file(co1)
                .header("Authorization", "Bearer " + token2))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.type").value("checkout"))
        .andExpect(jsonPath("$.isOwner").value(true));

    // Check-in (5) and check-out (1) are present
    auditQcMediaRepository.save(
        new AuditQcMedia(
            audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp1.getId(), emp1.getName(), emp1.getEmail()));

    // Attempting submit without sign-off copy -> 400 Bad Request
    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {
                  "date": "%s",
                  "notes": "Missing signoff",
                  "varianceReportUrl": "https://example.com/variance.xlsx"
                }
                """.formatted(LocalDate.now()))
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isBadRequest());

    // Attempting submit without variance report -> 400 Bad Request
    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {
                  "date": "%s",
                  "notes": "Missing variance",
                  "signOffCopyUrl": "https://example.com/sign-off.pdf"
                }
                """.formatted(LocalDate.now()))
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isBadRequest());

    String requestJson =
        """
        {
          "date": "%s",
          "notes": "Completed after selfies uploaded",
          "signOffCopyUrl": "https://example.com/sign-off.pdf",
          "varianceReportUrl": "https://example.com/variance.xlsx"
        }
        """.formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"));

    // Check that selfie image can be downloaded/viewed via streaming endpoint
    mockMvc
        .perform(get("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieId1 + "/file"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("image")))
        .andExpect(content().bytes("image data 1".getBytes()));

    // Also via /api/audits/{id}/selfies/{selfieId}/file
    mockMvc
        .perform(get("/api/audits/" + audit.getId() + "/selfies/" + selfieId1 + "/file"))
        .andExpect(status().isOk())
        .andExpect(content().bytes("image data 1".getBytes()));

    // Auditor 1 can delete their own selfie
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieId1)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isNoContent());
  }

@Test
  @Transactional
  void testInReviewAuditsAndPmApprovalLifecycle() throws Exception {
    String auditorToken = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    com.adjectus.auditops.proforma.ProformaInvoice pmProforma =
        proformaRepository.findAll().stream()
            .filter(
                p ->
                    p.getProjectManager() != null
                        && "deepak.pm@adjectus.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail()))
            .findFirst()
            .orElseThrow();
    Audit sample = auditRepository.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sample.getStore());
    audit.setProforma(pmProforma);
    audit.setScheduledDate(LocalDate.now());
    audit.setStockQty(100);
    audit.setStockValue(50000);
    audit = auditRepository.save(audit);

    assignedEmpRepository.save(new AssignedEmployee(null, audit, emp));

    // Upload check-in selfie and check-out selfie
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKIN", "https://example.com/checkin.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKOUT", "https://example.com/checkout.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    // Upload QC media
    auditQcMediaRepository.save(
        new AuditQcMedia(audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    // 1. Auditor submits report
    String completeJson =
        """
        {
          "date": "%s",
          "notes": "Submitted for PM review",
          "signOffCopyUrl": "https://example.com/sign-off.pdf",
          "varianceReportUrl": "https://example.com/variance.xlsx"
        }
        """
            .formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeJson)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"))
        .andExpect(jsonPath("$.completed.status").value("IN_REVIEW"));

    // 2. Auditor checks GET /api/auditor/in-review -> audit is present!
    mockMvc
        .perform(
            get("/api/auditor/in-review")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 3. Auditor GET /api/auditor/in-review/aggregates
    mockMvc
        .perform(
            get("/api/auditor/in-review/aggregates")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

    // 4. Auditor GET /api/auditor/in-review/groupedByClient
    mockMvc
        .perform(
            get("/api/auditor/in-review/groupedByClient")
                .param("range", "[0,24]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    // 5. Auditor checks GET /api/auditor/billing -> audit is NOT present before PM approval!
    mockMvc
        .perform(
            get("/api/auditor/billing")
                .param("range", "[0,24]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").doesNotExist());

    // 6. PM checks GET /api/audits/in-review -> audit is present!
    String pmToken = getPmToken();
    mockMvc
        .perform(
            get("/api/audits/in-review")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 7. PM checks GET /api/audits/completed -> audit is NOT present yet!
    mockMvc
        .perform(
            get("/api/audits/completed")
                .param("range", "[0,24]")
                .param("sort", "[\"scheduledDate\",\"DESC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").doesNotExist());

    // 8. PM approves audit via POST /api/audits/in-review/{id}/approve
    mockMvc
        .perform(
            post("/api/audits/in-review/" + audit.getId() + "/approve")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("APPROVED"));

    // 9. Now PM checks GET /api/audits/completed -> audit IS present!
    mockMvc
        .perform(
            get("/api/audits/completed")
                .param("range", "[0,99]")
                .param("sort", "[\"scheduledDate\",\"DESC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 10. Auditor checks GET /api/auditor/billing -> audit IS now present in billing!
    mockMvc
        .perform(
            get("/api/auditor/billing")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 11. Auditor checks GET /api/auditor/in-review -> audit is NO longer in review!
    mockMvc
        .perform(
            get("/api/auditor/in-review")
                .param("range", "[0,24]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").doesNotExist());
  }

  @Test
  @Transactional
  void testDraftVarianceReportUploadKeepsAuditInDueRunningAuditsUntilFinalSubmit() throws Exception {
    String auditorToken = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    Audit sample = auditRepository.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sample.getStore());
    audit.setScheduledDate(LocalDate.now());
    audit.setStockQty(100);
    audit.setStockValue(50000);
    audit = auditRepository.save(audit);

    assignedEmpRepository.save(new AssignedEmployee(null, audit, emp));

    // 1. Audit is in /api/auditor/due (Running audits)
    mockMvc
        .perform(
            get("/api/auditor/due")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 2. Auditor uploads Variance Report individually (without final submit)
    org.springframework.mock.web.MockMultipartFile varianceFile =
        new org.springframework.mock.web.MockMultipartFile(
            "file", "variance.xlsx", "application/vnd.ms-excel", "variance data".getBytes());

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(
                    "/api/auditor/audits/" + audit.getId() + "/variance-report")
                .file(varianceFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.varianceReportUrl").isNotEmpty())
        .andExpect(jsonPath("$.completed.status").value("DRAFT"));

    // 3. Audit MUST STILL BE in /api/auditor/due (Running audits navitem)!
    mockMvc
        .perform(
            get("/api/auditor/due")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 4. Also upload selfies and QC media
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKIN", "https://example.com/checkin.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKOUT", "https://example.com/checkout.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditQcMediaRepository.save(
        new AuditQcMedia(audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    // 5. Auditor uploads Sign-Off copy individually
    org.springframework.mock.web.MockMultipartFile signOffFile =
        new org.springframework.mock.web.MockMultipartFile(
            "file", "signoff.pdf", "application/pdf", "%PDF-1.4 signoff".getBytes());

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(
                    "/api/auditor/audits/" + audit.getId() + "/sign-off-copy")
                .file(signOffFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.signOffCopyUrl").isNotEmpty());

    // 6. Audit MUST STILL BE in /api/auditor/due (Running audits) before clicking final submit!
    mockMvc
        .perform(
            get("/api/auditor/due")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());

    // 7. Auditor clicks final submit -> must succeed without "Audit has already been completed"
    String completeJson =
        """
        {
          "date": "%s",
          "notes": "Final submit from auditor"
        }
        """
            .formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeJson)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"))
        .andExpect(jsonPath("$.completed.status").value("IN_REVIEW"));

    // 8. NOW it must leave /api/auditor/due (Running audits)
    mockMvc
        .perform(
            get("/api/auditor/due")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").doesNotExist());

    // 9. And enter /api/auditor/in-review
    mockMvc
        .perform(
            get("/api/auditor/in-review")
                .param("range", "[0,99]")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id == " + audit.getId() + ")]").exists());
  }
}
