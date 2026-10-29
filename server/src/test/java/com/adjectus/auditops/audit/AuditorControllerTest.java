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
  void testNext7DaysCountEndpoint() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/next7DaysCount").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());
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
          "notes": "Physical count verified with store manager"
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
  void testAuditorCompleteAuditWithSignOffCopyMultipart() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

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

    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "signOffCopy",
            "sign_off_signed.pdf",
            "application/pdf",
            "%PDF-1.4 Mock signed document by store supervisor".getBytes());
    MockMultipartFile varianceFile =
        new MockMultipartFile(
            "varianceReport",
            "variance_report.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "Mock variance report content".getBytes());

    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + targetAudit.getId() + "/complete")
                .file(signOffFile)
                .file(varianceFile)
                .param("date", LocalDate.now().toString())
                .param("notes", "Physical stock audit completed with supervisor")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"))
        .andExpect(jsonPath("$.completed.signOffCopyUrl").isString())
        .andExpect(jsonPath("$.completed.varianceReportUrl").isString())
        .andExpect(jsonPath("$.completed.date").value(targetAudit.getScheduledDate().toString()));
  }

  @Test
  @Transactional
  void testUploadSelfie() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    Audit audit = auditRepository.findAll().get(0);
    AssignedEmployee pastAe = new AssignedEmployee(null, audit, emp);
    pastAe.setReachedSelfieUrl("https://example.com/checkin.jpg");
    pastAe.setLeavingSelfieUrl("https://example.com/checkout.jpg");
    assignedEmpRepository.save(pastAe);
    auditQcMediaRepository.save(
        new AuditQcMedia(
            audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    MockMultipartFile selfieFile =
        new MockMultipartFile(
            "file", "selfie.jpg", "image/jpeg", "fake image data".getBytes());

    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/selfie?type=reached")
                .file(selfieFile)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  @Transactional
  void testAuditorCompleteAuditSetsDateToScheduledDate() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    Audit audit = auditRepository.findAll().get(0);
    AssignedEmployee pastAe = new AssignedEmployee(null, audit, emp);
    pastAe.setReachedSelfieUrl("https://example.com/checkin.jpg");
    pastAe.setLeavingSelfieUrl("https://example.com/checkout.jpg");
    assignedEmpRepository.save(pastAe);
    auditQcMediaRepository.save(
        new AuditQcMedia(
            audit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", emp.getId(), emp.getName(), emp.getEmail()));

    LocalDate pastScheduledDate = LocalDate.now().minusDays(4);
    audit.setCompleted(null);
    audit.setCancelled(null);
    audit.setScheduledDate(pastScheduledDate);
    auditRepository.save(audit);

    // 1. Submit JSON complete request without date, or even with today's date
    String requestJson =
        """
        {
          "date": "%s",
          "notes": "Completed later than scheduled date"
        }
        """
            .formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"))
        .andExpect(jsonPath("$.completed.date").value(pastScheduledDate.toString()));
  }

  @Test
  @Transactional
  void testAuditorCannotCompleteFutureAudit() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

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
    }
    targetAudit.setScheduledDate(LocalDate.now().plusDays(5));
    auditRepository.save(targetAudit);

    String requestJson =
        """
        {
          "date": "%s"
        }
        """
            .formatted(LocalDate.now().plusDays(5));

    mockMvc
        .perform(
            post("/api/auditor/audits/" + targetAudit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testAuditorCannotAccessNonAssignedAudit() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/audits/999999999").header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());
  }

  @Test
  void testUpcomingAuditsResourceAndAggregates() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/upcoming")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/auditor/upcoming/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.clientsCount").isNumber());

    mockMvc
        .perform(
            get("/api/auditor/upcoming/groupedByClient")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testCompletedAuditsResourceAndAggregates() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/completed")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/auditor/completed/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.totalStockCounted").isNumber());

    mockMvc
        .perform(
            get("/api/auditor/completed/groupedByClient")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testDueAuditsResourceAndAggregates() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    mockMvc
        .perform(
            get("/api/auditor/due")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/auditor/due/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.todayCount").isNumber())
        .andExpect(jsonPath("$.overdueCount").isNumber())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.criticalOverdueCount").isNumber());

    mockMvc
        .perform(
            get("/api/auditor/due/groupedByClient")
                .param("range", "[0,9]")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  @Transactional
  void testDueAndUpcomingFilteringRules() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    List<Audit> allAudits = auditRepository.findAll();
    Audit auditToday = allAudits.get(0);
    Audit auditFuture = allAudits.get(1);
    Audit auditPast = allAudits.get(2);

    auditToday.setScheduledDate(LocalDate.now());
    auditToday.setCompleted(null);
    auditToday.setCancelled(null);
    auditRepository.save(auditToday);

    auditFuture.setScheduledDate(LocalDate.now().plusDays(3));
    auditFuture.setCompleted(null);
    auditFuture.setCancelled(null);
    auditRepository.save(auditFuture);

    auditPast.setScheduledDate(LocalDate.now().minusDays(2));
    auditPast.setCompleted(null);
    auditPast.setCancelled(null);
    auditRepository.save(auditPast);

    assignedEmpRepository.save(new AssignedEmployee(null, auditToday, emp));
    assignedEmpRepository.save(new AssignedEmployee(null, auditFuture, emp));
    assignedEmpRepository.save(new AssignedEmployee(null, auditPast, emp));

    // Verify /api/auditor/upcoming contains future audit, but does NOT contain today or past audit
    MvcResult upcomingResult =
        mockMvc
            .perform(
                get("/api/auditor/upcoming")
                    .param("range", "[0,99]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    String upcomingJson = upcomingResult.getResponse().getContentAsString();
    com.fasterxml.jackson.databind.JsonNode upcomingNodes = objectMapper.readTree(upcomingJson);
    List<Long> upcomingIds = new java.util.ArrayList<>();
    for (com.fasterxml.jackson.databind.JsonNode node : upcomingNodes) {
      upcomingIds.add(node.get("id").asLong());
    }
    assertThat(upcomingIds).contains(auditFuture.getId());
    assertThat(upcomingIds).doesNotContain(auditToday.getId());
    assertThat(upcomingIds).doesNotContain(auditPast.getId());

    // Verify /api/auditor/due contains today and past audits, but does NOT contain future audit
    MvcResult dueResult =
        mockMvc
            .perform(
                get("/api/auditor/due")
                    .param("range", "[0,99]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    String dueJson = dueResult.getResponse().getContentAsString();
    com.fasterxml.jackson.databind.JsonNode dueNodes = objectMapper.readTree(dueJson);
    List<Long> dueIds = new java.util.ArrayList<>();
    for (com.fasterxml.jackson.databind.JsonNode node : dueNodes) {
      dueIds.add(node.get("id").asLong());
    }
    assertThat(dueIds).contains(auditToday.getId());
    assertThat(dueIds).contains(auditPast.getId());
    assertThat(dueIds).doesNotContain(auditFuture.getId());
  }

  @Test
  @Transactional
  void testBillingEndpoints() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    // 1. Verify GET /api/auditor/billing returns list of completed audits
    MvcResult billingListResult =
        mockMvc
            .perform(
                get("/api/auditor/billing")
                    .param("range", "[0,24]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    String content = billingListResult.getResponse().getContentAsString();
    com.fasterxml.jackson.databind.JsonNode nodes = objectMapper.readTree(content);
    assertThat(nodes.isArray()).isTrue();

    if (!nodes.isEmpty()) {
      Long auditId = null;
      for (com.fasterxml.jackson.databind.JsonNode n : nodes) {
        if (!n.has("billing") || n.get("billing").isNull() || "NOT_SUBMITTED".equals(n.get("billing").path("status").asText())) {
          auditId = n.get("id").asLong();
          break;
        }
      }
      assertThat(auditId).isNotNull();

      // 2. Verify GET /api/auditor/billing/{id}/request
      mockMvc
          .perform(
              get("/api/auditor/billing/" + auditId + "/request")
                  .header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.auditId").value(auditId));

      // 3. Verify POST /api/auditor/billing/{id}/request
      String jsonBody =
          """
          {
            "notes": "Train and Oyo expenses for the audit trip",
            "items": [
              {
                "category": "TRAVEL",
                "expenseType": "TRAIN",
                "amount": 1250,
                "billDate": "2026-08-25",
                "billNumber": "IRCTC-789012",
                "description": "3AC Train ticket",
                "fileUrl": "http://127.0.0.1:9000/proforma-invoices/train.pdf",
                "fileName": "train.pdf"
              },
              {
                "category": "ACCOMMODATION",
                "expenseType": "OYO",
                "amount": 1800,
                "billDate": "2026-08-26",
                "billNumber": "OYO-45612",
                "description": "1 night stay near store",
                "fileUrl": "http://127.0.0.1:9000/proforma-invoices/oyo.pdf",
                "fileName": "oyo.pdf"
              },
              {
                "category": "TRAVEL",
                "expenseType": "RAPIDO",
                "amount": 150,
                "billDate": "2026-08-26",
                "billNumber": "RAPIDO-3312",
                "description": "Station to store ride",
                "fileUrl": "http://127.0.0.1:9000/proforma-invoices/rapido.pdf",
                "fileName": "rapido.pdf"
              }
            ]
          }
          """;

      mockMvc
          .perform(
              post("/api/auditor/billing/" + auditId + "/request")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonBody)
                  .header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.auditId").value(auditId))
          .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
          .andExpect(jsonPath("$.travelAmount").value(1400))
          .andExpect(jsonPath("$.accommodationAmount").value(1800))
          .andExpect(jsonPath("$.totalAmount").value(3200))
          .andExpect(jsonPath("$.items.length()").value(3));
    }
  }

  @Test
  void testCompletedAuditsResource() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    // 1. Verify GET /api/auditor/completed returns audits with APPROVED billing
    MvcResult completedResult =
        mockMvc
            .perform(
                get("/api/auditor/completed")
                    .param("range", "[0,24]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    String content = completedResult.getResponse().getContentAsString();
    com.fasterxml.jackson.databind.JsonNode completedNodes = objectMapper.readTree(content);
    assertThat(completedNodes.isArray()).isTrue();
    for (com.fasterxml.jackson.databind.JsonNode node : completedNodes) {
      if (node.has("billing") && !node.get("billing").isNull()) {
        assertThat(node.get("billing").get("status").asText()).isEqualTo("APPROVED");
      }
    }

    // 2. Verify GET /api/auditor/completed/aggregates
    mockMvc
        .perform(
            get("/api/auditor/completed/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.clientsCount").isNumber());

    // 3. Verify GET /api/auditor/billing does NOT contain APPROVED audits
    MvcResult billingResult =
        mockMvc
            .perform(
                get("/api/auditor/billing")
                    .param("range", "[0,24]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode billingNodes =
        objectMapper.readTree(billingResult.getResponse().getContentAsString());
    assertThat(billingNodes.isArray()).isTrue();
    for (com.fasterxml.jackson.databind.JsonNode node : billingNodes) {
      if (node.has("billing") && !node.get("billing").isNull()) {
        assertThat(node.get("billing").get("status").asText()).isNotEqualTo("APPROVED");
      }
    }
  }

  @Test
  @Transactional
  void testSubmitNoClaimReimbursements() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    // 1. Get an audit from billing list
    MvcResult billingListResult =
        mockMvc
            .perform(
                get("/api/auditor/billing")
                    .param("range", "[0,24]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode nodes =
        objectMapper.readTree(billingListResult.getResponse().getContentAsString());
    assertThat(nodes.isArray()).isTrue();

    if (!nodes.isEmpty()) {
      Long auditId = null;
      for (com.fasterxml.jackson.databind.JsonNode n : nodes) {
        if (!n.has("billing") || n.get("billing").isNull() || "NOT_SUBMITTED".equals(n.get("billing").path("status").asText())) {
          auditId = n.get("id").asLong();
          break;
        }
      }
      assertThat(auditId).isNotNull();

      // 2. Submit no-claim request via /no-claim endpoint
      mockMvc
          .perform(
              post("/api/auditor/billing/" + auditId + "/no-claim")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"notes\": \"Local audit, no travel expenses incurred\"}")
                  .header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.auditId").value(auditId))
          .andExpect(jsonPath("$.status").value("APPROVED"))
          .andExpect(jsonPath("$.totalAmount").value(0))
          .andExpect(jsonPath("$.travelAmount").value(0))
          .andExpect(jsonPath("$.accommodationAmount").value(0))
          .andExpect(jsonPath("$.otherAmount").value(0))
          .andExpect(jsonPath("$.items").isEmpty());

      // 3. Verify audit is now in GET /api/auditor/completed
      MvcResult completedResult =
          mockMvc
              .perform(
                  get("/api/auditor/completed")
                      .param("range", "[0,50]")
                      .header("Authorization", "Bearer " + token))
              .andExpect(status().isOk())
              .andReturn();

      com.fasterxml.jackson.databind.JsonNode completedNodes =
          objectMapper.readTree(completedResult.getResponse().getContentAsString());
      boolean foundInCompleted = false;
      for (com.fasterxml.jackson.databind.JsonNode cNode : completedNodes) {
        if (cNode.get("id").asLong() == auditId) {
          foundInCompleted = true;
          assertThat(cNode.has("billing")).isTrue();
          assertThat(cNode.get("billing").get("status").asText()).isEqualTo("APPROVED");
          assertThat(cNode.get("billing").get("totalAmount").asInt()).isEqualTo(0);
          break;
        }
      }
      assertThat(foundInCompleted).isTrue();

      // 4. Verify audit is NO LONGER in GET /api/auditor/billing
      MvcResult remainingBillingResult =
          mockMvc
              .perform(
                  get("/api/auditor/billing")
                      .param("range", "[0,50]")
                      .header("Authorization", "Bearer " + token))
              .andExpect(status().isOk())
              .andReturn();

      com.fasterxml.jackson.databind.JsonNode remainingNodes =
          objectMapper.readTree(remainingBillingResult.getResponse().getContentAsString());
      for (com.fasterxml.jackson.databind.JsonNode rNode : remainingNodes) {
        assertThat(rNode.get("id").asLong()).isNotEqualTo(auditId);
      }
    }
  }

  @Test
  @Transactional
  void testPendingAndApprovedBillingCannotBeUpdatedByAuditor() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    // 1. Get an unsubmitted completed audit from /api/auditor/billing
    MvcResult billingListResult =
        mockMvc
            .perform(
                get("/api/auditor/billing")
                    .param("range", "[0,50]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode nodes =
        objectMapper.readTree(billingListResult.getResponse().getContentAsString());
    assertThat(nodes.isArray()).isTrue();

    Long targetAuditId = null;
    for (com.fasterxml.jackson.databind.JsonNode n : nodes) {
      if (!n.has("billing") || n.get("billing").isNull() || "NOT_SUBMITTED".equals(n.get("billing").path("status").asText())) {
        targetAuditId = n.get("id").asLong();
        break;
      }
    }

    if (targetAuditId != null) {
      String jsonBody =
          """
          {
            "notes": "Initial travel claim",
            "items": [
              {
                "category": "TRAVEL",
                "expenseType": "CAB",
                "amount": 500,
                "billDate": "2026-08-25",
                "description": "Taxi ride"
              }
            ]
          }
          """;

      // Initial submit succeeds -> status becomes PENDING_APPROVAL
      mockMvc
          .perform(
              post("/api/auditor/billing/" + targetAuditId + "/request")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonBody)
                  .header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

      // Attempt to update billing while PENDING_APPROVAL must be rejected with 400
      mockMvc
          .perform(
              post("/api/auditor/billing/" + targetAuditId + "/request")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonBody)
                  .header("Authorization", "Bearer " + token))
          .andExpect(status().isBadRequest())
          .andExpect(result -> {
            String resp = result.getResponse().getContentAsString();
            assertThat(resp).contains("Cannot update billing request while it is pending project manager review");
          });

      // Attempt to mark no-claim while PENDING_APPROVAL must also be rejected with 400
      mockMvc
          .perform(
              post("/api/auditor/billing/" + targetAuditId + "/no-claim")
                  .header("Authorization", "Bearer " + token))
          .andExpect(status().isBadRequest())
          .andExpect(result -> {
            String resp = result.getResponse().getContentAsString();
            assertThat(resp).contains("Cannot update billing request while it is pending project manager review");
          });
    }
  }

  @Test
  void testAuditorDisputedBillingIsSortedByLastInteractionDateDescByDefault() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");

    // 1. Verify /api/auditor/billing/disputed
    MvcResult result =
        mockMvc
            .perform(
                get("/api/auditor/billing/disputed")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode list =
        objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(list.isArray()).isTrue();

    List<java.time.LocalDateTime> interactionDates = new java.util.ArrayList<>();
    for (com.fasterxml.jackson.databind.JsonNode item : list) {
      com.fasterxml.jackson.databind.JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull()) {
        String dt = null;
        if (!billing.path("lastInteractionAt").isNull() && !billing.path("lastInteractionAt").asText().isBlank()) {
          dt = billing.path("lastInteractionAt").asText();
        } else if (!billing.path("disputedAt").isNull() && !billing.path("disputedAt").asText().isBlank()) {
          dt = billing.path("disputedAt").asText();
        }
        if (dt != null) {
          interactionDates.add(java.time.LocalDateTime.parse(dt));
        }
      }
    }

    for (int i = 1; i < interactionDates.size(); i++) {
      assertThat(interactionDates.get(i - 1))
          .as("Disputed item at index %d should have interaction date >= item at index %d", i - 1, i)
          .isAfterOrEqualTo(interactionDates.get(i));
    }

    // 2. Verify /api/auditor/billing?filter={"billingStatus":"DISPUTED"}
    MvcResult resultFiltered =
        mockMvc
            .perform(
                get("/api/auditor/billing")
                    .param("filter", "{\"billingStatus\":\"DISPUTED\"}")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode listFiltered =
        objectMapper.readTree(resultFiltered.getResponse().getContentAsString());
    assertThat(listFiltered.isArray()).isTrue();

    List<java.time.LocalDateTime> filteredInteractionDates = new java.util.ArrayList<>();
    for (com.fasterxml.jackson.databind.JsonNode item : listFiltered) {
      com.fasterxml.jackson.databind.JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull()) {
        String dt = null;
        if (!billing.path("lastInteractionAt").isNull() && !billing.path("lastInteractionAt").asText().isBlank()) {
          dt = billing.path("lastInteractionAt").asText();
        } else if (!billing.path("disputedAt").isNull() && !billing.path("disputedAt").asText().isBlank()) {
          dt = billing.path("disputedAt").asText();
        }
        if (dt != null) {
          filteredInteractionDates.add(java.time.LocalDateTime.parse(dt));
        }
      }
    }

    for (int i = 1; i < filteredInteractionDates.size(); i++) {
      assertThat(filteredInteractionDates.get(i - 1))
          .as("Disputed item via filter at index %d should have interaction date >= item at index %d", i - 1, i)
          .isAfterOrEqualTo(filteredInteractionDates.get(i));
    }
  }

  @Test
  @Transactional
  void testCompleteAuditBlockedWithoutSelfies() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    Audit audit = auditRepository.findAll().get(0);
    audit.setCompleted(null);
    audit.setCancelled(null);
    audit.setScheduledDate(LocalDate.now());
    audit.setTimeFrom(null);
    auditRepository.save(audit);

    auditSelfieRepository.deleteByAuditId(audit.getId());
    assignedEmpRepository.deleteByAudit(audit);

    AssignedEmployee ae = new AssignedEmployee(null, audit, emp);
    assignedEmpRepository.save(ae);

    String requestJson =
        """
        {
          "date": "%s",
          "notes": "Testing missing selfie validation"
        }
        """.formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(
            result -> {
              String body = result.getResponse().getContentAsString();
              assertThat(body).contains("At least one check-in selfie and one check-out selfie must be uploaded");
            });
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

    Audit audit = auditRepository.findAll().get(0);
    audit.setCompleted(null);
    audit.setCancelled(null);
    audit.setScheduledDate(LocalDate.now());
    audit.setTimeFrom(null);
    auditRepository.save(audit);

    auditSelfieRepository.deleteByAuditId(audit.getId());
    assignedEmpRepository.deleteByAudit(audit);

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

    String requestJson =
        """
        {
          "date": "%s",
          "notes": "Completed after selfies uploaded"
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
  void testQcMediaEndpointsAndConstraints() throws Exception {
    String token1 = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp1 =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    InternalAuditor emp2 =
        employeeRepository.findAll().stream()
            .filter(e -> !e.getEmail().equalsIgnoreCase(emp1.getEmail()))
            .findFirst()
            .orElseThrow();
    String token2 = getAuditorToken(emp2.getEmail());

    Audit audit = auditRepository.findAll().get(0);
    audit.setCompleted(null);
    audit.setCancelled(null);
    audit.setScheduledDate(LocalDate.now());
    audit.setTimeFrom(null);
    auditRepository.save(audit);

    assignedEmpRepository.deleteByAudit(audit);
    AssignedEmployee ae1 = new AssignedEmployee(null, audit, emp1);
    ae1.setReachedSelfieUrl("https://example.com/reached.jpg");
    ae1.setLeavingSelfieUrl("https://example.com/leaving.jpg");
    assignedEmpRepository.save(ae1);
    AssignedEmployee ae2 = new AssignedEmployee(null, audit, emp2);
    assignedEmpRepository.save(ae2);

    // Ensure audit_qc_media is empty for this audit initially
    auditQcMediaRepository.deleteAll(auditQcMediaRepository.findByAuditOrderByCreatedAtAsc(audit));

    // 1. Initial GET /qc-media: 0 items, hasQcMedia is false
    mockMvc
        .perform(get("/api/auditor/audits/" + audit.getId() + "/qc-media").header("Authorization", "Bearer " + token1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasQcMedia").value(false))
        .andExpect(jsonPath("$.imageCount").value(0))
        .andExpect(jsonPath("$.videoCount").value(0));

    // 2. Submit report fails because QC media is missing
    String completeJson = """
        {
          "date": "%s",
          "notes": "Testing missing QC media"
        }
        """.formatted(LocalDate.now());
    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeJson)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String body = result.getResponse().getContentAsString();
          assertThat(body).contains("At least one quality check media file (QC image or QC video) must be uploaded");
        });

    // 3. Upload a QC image by Auditor 1
    MockMultipartFile qcImage =
        new MockMultipartFile("file", "qc1.jpg", "image/jpeg", "fake qc image bytes".getBytes());
    MvcResult imgResult =
        mockMvc
            .perform(
                multipart("/api/auditor/audits/" + audit.getId() + "/qc-media")
                    .file(qcImage)
                    .param("mediaType", "IMAGE")
                    .header("Authorization", "Bearer " + token1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mediaType").value("IMAGE"))
            .andExpect(jsonPath("$.isOwner").value(true))
            .andReturn();

    Long imgMediaId = objectMapper.readTree(imgResult.getResponse().getContentAsString()).get("id").asLong();

    // 4. Video duration > 30 seconds is rejected
    MockMultipartFile longVideo =
        new MockMultipartFile("file", "long_video.mp4", "video/mp4", "video bytes".getBytes());
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/qc-media")
                .file(longVideo)
                .param("mediaType", "VIDEO")
                .param("duration", "35.2")
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String body = result.getResponse().getContentAsString();
          assertThat(body).contains("Video duration exceeds the 30-second limit");
        });

    // 5. Valid QC video upload by Auditor 2 (<= 30s)
    MockMultipartFile validVideo =
        new MockMultipartFile("file", "store_qc.mp4", "video/mp4", "compressed store video bytes".getBytes());
    MvcResult videoResult =
        mockMvc
            .perform(
                multipart("/api/auditor/audits/" + audit.getId() + "/qc-media")
                    .file(validVideo)
                    .param("mediaType", "VIDEO")
                    .param("duration", "24.5")
                    .header("Authorization", "Bearer " + token2))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mediaType").value("VIDEO"))
            .andExpect(jsonPath("$.isOwner").value(true))
            .andReturn();

    Long videoMediaId = objectMapper.readTree(videoResult.getResponse().getContentAsString()).get("id").asLong();

    // 6. Attempting to upload a second QC video fails (max 1 video)
    MockMultipartFile secondVideo =
        new MockMultipartFile("file", "second.mp4", "video/mp4", "another video".getBytes());
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/qc-media")
                .file(secondVideo)
                .param("mediaType", "VIDEO")
                .param("duration", "15.0")
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String body = result.getResponse().getContentAsString();
          assertThat(body).contains("Only one QC video is allowed per audit");
        });

    // 7. Verify GET /qc-media reflects 1 image and 1 video
    mockMvc
        .perform(get("/api/auditor/audits/" + audit.getId() + "/qc-media").header("Authorization", "Bearer " + token1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasQcMedia").value(true))
        .andExpect(jsonPath("$.imageCount").value(1))
        .andExpect(jsonPath("$.videoCount").value(1))
        .andExpect(jsonPath("$.video.id").value(videoMediaId));

    // 8. Stream video file via /api/auditor/audits/{id}/qc-media/{mediaId}/file
    mockMvc
        .perform(get("/api/auditor/audits/" + audit.getId() + "/qc-media/" + videoMediaId + "/file"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("video")))
        .andExpect(content().bytes("compressed store video bytes".getBytes()));

    // 9. Now report submission succeeds since selfies and QC media exist!
    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeJson)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"));

    // 10. Auditor 1 cannot delete Auditor 2's video (403 Forbidden)
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/qc-media/" + videoMediaId)
                .header("Authorization", "Bearer " + token1))
        .andExpect(status().isForbidden());

    // 11. Auditor 2 can delete their own video
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/qc-media/" + videoMediaId)
                .header("Authorization", "Bearer " + token2))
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
          "notes": "Submitted for PM review"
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
  void testSelfieUploadedStatusResetsOnDeleteWhenNoImageLeft() throws Exception {
    String token = getAuditorToken("deepak.emp@adjectus.com");
    InternalAuditor emp =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    Audit audit = auditRepository.findAll().get(0);
    audit.setCompleted(null);
    audit.setCancelled(null);
    audit.setScheduledDate(LocalDate.now());
    audit.setTimeFrom(null);
    auditRepository.save(audit);

    assignedEmpRepository.deleteByAudit(audit);
    AssignedEmployee ae = new AssignedEmployee(null, audit, emp);
    assignedEmpRepository.save(ae);

    auditSelfieRepository.deleteByAuditId(audit.getId());

    // 1. Initial state: 0 selfies, hasCheckInSelfie is false, reachedSelfieUrl is null
    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckInSelfie").value(false))
        .andExpect(jsonPath("$.hasCheckOutSelfie").value(false))
        .andExpect(jsonPath("$.checkInCount").value(0))
        .andExpect(jsonPath("$.checkOutCount").value(0))
        .andExpect(jsonPath("$.reachedSelfieUrl").doesNotExist());

    // 2. Upload check-in selfie 1
    MockMultipartFile checkInFile1 =
        new MockMultipartFile("file", "ci1.jpg", "image/jpeg", "test image 1".getBytes());
    MvcResult uploadResult1 =
        mockMvc
            .perform(
                multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKIN")
                    .file(checkInFile1)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("checkin"))
            .andReturn();

    Long selfieId1 =
        objectMapper.readTree(uploadResult1.getResponse().getContentAsString()).get("id").asLong();

    // Verify status is now uploaded
    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckInSelfie").value(true))
        .andExpect(jsonPath("$.checkInCount").value(1))
        .andExpect(jsonPath("$.reachedSelfieUrl").isNotEmpty());

    // Also check assigned employee in repository has reachedSelfieUrl
    AssignedEmployee savedAe =
        assignedEmpRepository.findByAuditIn(List.of(audit)).stream().findFirst().orElseThrow();
    assertThat(savedAe.getReachedSelfieUrl()).isNotEmpty();

    // 3. Delete check-in selfie 1 -> status MUST reset to not uploaded
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieId1)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNoContent());

    // Verify GET /api/auditor/audits/{id} has reset
    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckInSelfie").value(false))
        .andExpect(jsonPath("$.checkInCount").value(0))
        .andExpect(jsonPath("$.reachedSelfieUrl").doesNotExist());

    // Verify assigned employee entity in DB has been reset to null
    savedAe = assignedEmpRepository.findByAuditIn(List.of(audit)).stream().findFirst().orElseThrow();
    assertThat(savedAe.getReachedSelfieUrl()).isNull();
    assertThat(savedAe.getReachedAt()).isNull();

    // Verify GET /api/auditor/due also reflects reset status
    mockMvc
        .perform(
            get("/api/auditor/due")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$[?(@.id == " + audit.getId() + ")].hasCheckInSelfie").value(false))
        .andExpect(
            jsonPath("$[?(@.id == " + audit.getId() + ")].checkInCount").value(0));

    // Verify report submission fails because check-in selfie was deleted
    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"" + LocalDate.now() + "\",\"notes\":\"test\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(
            result -> {
              String body = result.getResponse().getContentAsString();
              assertThat(body).contains("check-in selfie");
            });

    // 4. Test check-out upload and delete reset
    MockMultipartFile checkOutFile =
        new MockMultipartFile("file", "co1.jpg", "image/jpeg", "checkout image".getBytes());
    MvcResult uploadResultCo =
        mockMvc
            .perform(
                multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKOUT")
                    .file(checkOutFile)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    Long selfieIdCo =
        objectMapper.readTree(uploadResultCo.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckOutSelfie").value(true))
        .andExpect(jsonPath("$.checkOutCount").value(1))
        .andExpect(jsonPath("$.leavingSelfieUrl").isNotEmpty());

    // Delete check-out selfie
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + selfieIdCo)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckOutSelfie").value(false))
        .andExpect(jsonPath("$.checkOutCount").value(0))
        .andExpect(jsonPath("$.leavingSelfieUrl").doesNotExist());

    savedAe = assignedEmpRepository.findByAuditIn(List.of(audit)).stream().findFirst().orElseThrow();
    assertThat(savedAe.getLeavingSelfieUrl()).isNull();
    assertThat(savedAe.getLeavingAt()).isNull();

    // 5. Test multiple selfies: upload 2 check-ins, delete 1, then delete the remaining 1
    MockMultipartFile ci1 =
        new MockMultipartFile("file", "ci1.jpg", "image/jpeg", "ci 1".getBytes());
    Long id1 =
        objectMapper
            .readTree(
                mockMvc
                    .perform(
                        multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKIN")
                            .file(ci1)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .get("id")
            .asLong();

    MockMultipartFile ci2 =
        new MockMultipartFile("file", "ci2.jpg", "image/jpeg", "ci 2".getBytes());
    Long id2 =
        objectMapper
            .readTree(
                mockMvc
                    .perform(
                        multipart("/api/auditor/audits/" + audit.getId() + "/selfies?type=CHECKIN")
                            .file(ci2)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .get("id")
            .asLong();

    // Deleting selfie 2 should leave selfie 1 intact
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + id2)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckInSelfie").value(true))
        .andExpect(jsonPath("$.checkInCount").value(1));

    // Deleting selfie 1 should now reset to false / 0 / null
    mockMvc
        .perform(
            delete("/api/auditor/audits/" + audit.getId() + "/selfies/" + id1)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            get("/api/auditor/audits/" + audit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasCheckInSelfie").value(false))
        .andExpect(jsonPath("$.checkInCount").value(0))
        .andExpect(jsonPath("$.reachedSelfieUrl").doesNotExist());
  }
}
