package com.adjectus.silver.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.CompletedRepository;
import com.adjectus.silver.repository.EmployeeRepository;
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
public class AuditorControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;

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

  @Test
  void testAuditorProfile() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/profile").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("auditor.emp@adjectus.com"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.stats.assignedCount").isNumber())
        .andExpect(jsonPath("$.stats.next7DaysCount").isNumber());
  }

  @Test
  void testNext7DaysCountEndpoint() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/next7DaysCount").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());
  }

  @Test
  void testAuditorAuditsListAndFiltering() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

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
    String token = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp =
        employeeRepository.findByEmailIgnoreCase("auditor.emp@adjectus.com").orElseThrow();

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
    }
    targetAudit.setCompleted(null);
    targetAudit.setCancelled(null);
    targetAudit.setScheduledDate(LocalDate.now());
    auditRepository.save(targetAudit);

    String requestJson =
        """
        {
          "stockQty": 520,
          "stockValue": 310000,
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
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.completed.stockQty").value(520))
        .andExpect(jsonPath("$.completed.stockValue").value(310000))
        .andExpect(
            jsonPath("$.completed.notes").value("Physical count verified with store manager"));
  }

  @Test
  @Transactional
  void testAuditorCompleteAuditWithSignOffCopyMultipart() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp =
        employeeRepository.findByEmailIgnoreCase("auditor.emp@adjectus.com").orElseThrow();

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
    targetAudit.setCompleted(null);
    targetAudit.setCancelled(null);
    targetAudit.setScheduledDate(LocalDate.now());
    auditRepository.save(targetAudit);

    MockMultipartFile signOffFile =
        new MockMultipartFile(
            "signOffCopy",
            "sign_off_signed.pdf",
            "application/pdf",
            "%PDF-1.4 Mock signed document by store supervisor".getBytes());

    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + targetAudit.getId() + "/complete")
                .file(signOffFile)
                .param("stockQty", "480")
                .param("stockValue", "290000")
                .param("date", LocalDate.now().toString())
                .param("notes", "Physical stock audit completed with supervisor")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.completed.stockQty").value(480))
        .andExpect(jsonPath("$.completed.stockValue").value(290000))
        .andExpect(jsonPath("$.completed.signOffCopyUrl").isString());
  }

  @Test
  @Transactional
  void testAuditorCannotCompleteFutureAudit() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp =
        employeeRepository.findByEmailIgnoreCase("auditor.emp@adjectus.com").orElseThrow();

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
          "stockQty": 100,
          "stockValue": 50000,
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
    String token = getAuditorToken("auditor.emp@adjectus.com");

    mockMvc
        .perform(get("/api/auditor/audits/999999999").header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());
  }

  @Test
  void testUpcomingAuditsResourceAndAggregates() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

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
    String token = getAuditorToken("auditor.emp@adjectus.com");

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
    String token = getAuditorToken("auditor.emp@adjectus.com");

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
    String token = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp =
        employeeRepository.findByEmailIgnoreCase("auditor.emp@adjectus.com").orElseThrow();

    List<Audit> allAudits = auditRepository.findAll();
    Audit auditToday = allAudits.get(0);
    Audit auditFuture = allAudits.get(1);
    Audit auditPast = allAudits.get(2);

    auditToday.setScheduledDate(LocalDate.now());
    auditToday.setCompleted(null);
    auditRepository.save(auditToday);

    auditFuture.setScheduledDate(LocalDate.now().plusDays(3));
    auditFuture.setCompleted(null);
    auditRepository.save(auditFuture);

    auditPast.setScheduledDate(LocalDate.now().minusDays(2));
    auditPast.setCompleted(null);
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
  void testBillingEndpoints() throws Exception {
    String token = getAuditorToken("auditor.emp@adjectus.com");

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
      long auditId = nodes.get(0).get("id").asLong();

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
    String token = getAuditorToken("auditor.emp@adjectus.com");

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
}
