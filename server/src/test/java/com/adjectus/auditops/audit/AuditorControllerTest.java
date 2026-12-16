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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
  @Autowired private com.adjectus.auditops.store.StoreRepository storeRepository;

  private com.adjectus.auditops.store.Store createTestStore(Audit sample) {
    com.adjectus.auditops.store.Store template = sample.getStore();
    com.adjectus.auditops.store.Store newStore = new com.adjectus.auditops.store.Store();
    newStore.setName("Auditor Test Store");
    newStore.setCode("AUDITOR-" + System.nanoTime());
    if (template != null) {
      newStore.setBrand(template.getBrand());
      newStore.setCity(template.getCity());
      newStore.setStoreType(template.getStoreType());
    }
    return storeRepository.saveAndFlush(newStore);
  }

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
  void testAuditorProfileAndAuditsList() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("deepak.emp@adjectus.com"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.stats.assignedCount").isNumber());

    mockMvc
        .perform(
            get("/api/auditor/audits")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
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

    // Upload Check-in selfie
    MockMultipartFile selfie1 =
        new MockMultipartFile("file", "checkin.jpg", "image/jpeg", "image bytes".getBytes());

    MvcResult uploadResult =
        mockMvc
            .perform(
                multipart("/api/auditor/audits/" + audit.getId() + "/selfies")
                    .file(selfie1)
                    .param("type", "CHECKIN")
                    .header("Authorization", "Bearer " + token1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("checkin"))
            .andReturn();

    Long selfieId =
        objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

    // Emp2 cannot delete emp1's selfie
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieId)
                .header("Authorization", "Bearer " + token2))
        .andExpect(status().isForbidden());

    // Emp1 can delete own selfie
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieId)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isNoContent());
  }

  @Test
  @Transactional
  void testAuditorCompleteAuditAndDraftUploads() throws Exception {
    String auditorToken = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    Audit sample = auditRepository.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(createTestStore(sample));
    audit.setScheduledDate(LocalDate.now());
    audit.setStockQty(100);
    audit.setStockValue(50000);
    audit = auditRepository.save(audit);

    assignedEmpRepository.save(new AssignedEmployee(null, audit, emp));

    // Upload Variance Report individually (Draft state)
    MockMultipartFile varianceFile =
        new MockMultipartFile(
            "file", "variance.xlsx", "application/vnd.ms-excel", "variance data".getBytes());

    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/variance-report")
                .file(varianceFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.varianceReportUrl").isNotEmpty())
        .andExpect(jsonPath("$.completed.status").value("DRAFT"));

    // Upload selfies and QC media
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKIN", "https://example.com/checkin.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKOUT", "https://example.com/checkout.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditQcMediaRepository.save(
        new AuditQcMedia(audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    // Upload Sign-Off copy
    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "file", "signoff.pdf", "application/pdf", "%PDF-1.4 signoff".getBytes());

    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/sign-off-copy")
                .file(signOffFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.signOffCopyUrl").isNotEmpty());

    // Auditor clicks final submit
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
  }

  @Test
  @Transactional
  void testInReviewAuditsPmApprovalAndRejectionLifecycle() throws Exception {
    String pmToken = getPmToken();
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
    audit.setStore(createTestStore(sample));
    audit.setProforma(pmProforma);
    audit.setScheduledDate(LocalDate.now());
    audit.setStockQty(100);
    audit.setStockValue(50000);
    audit = auditRepository.save(audit);

    assignedEmpRepository.save(new AssignedEmployee(null, audit, emp));

    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKIN", "https://example.com/checkin.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditSelfieRepository.save(
        new AuditSelfie(audit, "CHECKOUT", "https://example.com/checkout.jpg", "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));
    auditQcMediaRepository.save(
        new AuditQcMedia(audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    // Submit report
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
        .andExpect(status().isOk());

    Long auditId = audit.getId();

    // 1. PM rejects with reason
    String rejectionNote = "Stamp missing";
    mockMvc
        .perform(
            post("/api/audits/in-review/" + auditId + "/reject")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("rejectionReason", rejectionNote))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("REJECTED"))
        .andExpect(jsonPath("$.completed.rejectionReason").value(rejectionNote));

    // 2. Auditor resubmits
    mockMvc
        .perform(
            post("/api/auditor/audits/" + auditId + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeJson)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("IN_REVIEW"));

    // 3. PM cannot approve without physicalStockQty, then provides it and approves
    mockMvc
        .perform(
            post("/api/audits/in-review/" + auditId + "/approve")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            put("/api/audits/" + auditId + "/physical-stock")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("physicalStockQty", 95))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(95));

    mockMvc
        .perform(
            post("/api/audits/in-review/" + auditId + "/approve")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.status").value("APPROVED"));

    Audit approvedAudit = auditRepository.findById(auditId).orElseThrow();
    assertEquals("APPROVED", approvedAudit.getCompleted().getStatus());
    assertEquals(95, approvedAudit.getPhysicalStockQty());
  }
}
