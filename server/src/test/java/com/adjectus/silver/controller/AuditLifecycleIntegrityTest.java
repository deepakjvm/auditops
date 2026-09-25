package com.adjectus.silver.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.silver.dto.request.AssignAuditorsRequest;
import com.adjectus.silver.dto.request.PendingRequest;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.CancelledRepository;
import com.adjectus.silver.repository.CompletedRepository;
import com.adjectus.silver.repository.EmployeeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditLifecycleIntegrityTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private CancelledRepository cancelledRepo;
  @Autowired private CompletedRepository completedRepo;
  @Autowired private EmployeeRepository employeeRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    Map<String, String> request = Map.of("email", "pm@adjectus.com", "password", "password");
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
  @Transactional
  void testCannotRescheduleCompletedAuditFromPendingScheduledOrAssigned() throws Exception {
    String pmToken = getPmToken();

    // 1. Create a Completed audit
    Audit sample = auditRepo.findAll().get(0);
    Audit completedAudit = new Audit();
    completedAudit.setStore(sample.getStore());
    completedAudit.setProforma(sample.getProforma());
    completedAudit.setScheduledDate(LocalDate.now().minusDays(5));
    Completed completed = completedRepo.save(new Completed(null, LocalDate.now().minusDays(5), 100, 50000));
    completedAudit.setCompleted(completed);
    completedAudit = auditRepo.save(completedAudit);

    Long auditId = completedAudit.getId();
    LocalDate futureDate = LocalDate.now().plusDays(10);

    // Try rescheduling via /api/audits/pending/{id}
    PendingRequest pendingReq =
        new PendingRequest(auditId, null, null, null, futureDate, null, null, null, null, null);
    mockMvc
        .perform(
            put("/api/audits/pending/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pendingReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot schedule a completed audit"));

    // Try rescheduling via /api/audits/scheduled/{id}
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("scheduledDate", futureDate.toString()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot reschedule a completed audit"));

    // Try rescheduling via /api/audits/assigned/{id}
    mockMvc
        .perform(
            put("/api/audits/assigned/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("scheduledDate", futureDate.toString()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot reschedule a completed audit"));
  }

  @Test
  @Transactional
  void testCannotRescheduleCancelledAuditFromPendingScheduledOrAssigned() throws Exception {
    String pmToken = getPmToken();

    // 1. Create a Cancelled audit
    Audit sample = auditRepo.findAll().get(0);
    Audit cancelledAudit = new Audit();
    cancelledAudit.setStore(sample.getStore());
    cancelledAudit.setProforma(sample.getProforma());
    cancelledAudit.setScheduledDate(LocalDate.now().plusDays(5));
    Cancelled cancelled = cancelledRepo.save(new Cancelled(null, LocalDate.now(), "Cancelled reason"));
    cancelledAudit.setCancelled(cancelled);
    cancelledAudit = auditRepo.save(cancelledAudit);

    Long auditId = cancelledAudit.getId();
    LocalDate futureDate = LocalDate.now().plusDays(15);

    // Try rescheduling via /api/audits/pending/{id}
    PendingRequest pendingReq =
        new PendingRequest(auditId, null, null, null, futureDate, null, null, null, null, null);
    mockMvc
        .perform(
            put("/api/audits/pending/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pendingReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot schedule a cancelled audit"));

    // Try rescheduling via /api/audits/scheduled/{id}
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("scheduledDate", futureDate.toString()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot reschedule a cancelled audit"));

    // Try rescheduling via /api/audits/assigned/{id}
    mockMvc
        .perform(
            put("/api/audits/assigned/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("scheduledDate", futureDate.toString()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot reschedule a cancelled audit"));
  }

  @Test
  @Transactional
  void testCannotAssignAuditorsToUnscheduledPendingAudit() throws Exception {
    String pmToken = getPmToken();

    // Find unscheduled audit
    Audit pendingAudit =
        auditRepo.findAll().stream()
            .filter(a -> a.getScheduledDate() == null && a.getCancelled() == null)
            .findFirst()
            .orElse(null);
    assertThat(pendingAudit).isNotNull();

    Employee employee = employeeRepo.findAll().get(0);
    AssignAuditorsRequest assignReq =
        new AssignAuditorsRequest(List.of(pendingAudit.getId()), List.of(employee.getId()), null, null);

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + pendingAudit.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Audit does not have a scheduled date"));
  }

  @Test
  @Transactional
  void testCannotAssignAuditorsToCompletedAudit() throws Exception {
    String pmToken = getPmToken();

    Audit sample = auditRepo.findAll().get(0);
    Audit completedAudit = new Audit();
    completedAudit.setStore(sample.getStore());
    completedAudit.setProforma(sample.getProforma());
    completedAudit.setScheduledDate(LocalDate.now().plusDays(5));
    Completed completed = completedRepo.save(new Completed(null, LocalDate.now(), 100, 50000));
    completedAudit.setCompleted(completed);
    completedAudit = auditRepo.save(completedAudit);

    Employee employee = employeeRepo.findAll().get(0);
    AssignAuditorsRequest assignReq =
        new AssignAuditorsRequest(List.of(completedAudit.getId()), List.of(employee.getId()), null, null);

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + completedAudit.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot assign auditors to a completed audit"));
  }

  @Test
  @Transactional
  void testAuditorCannotCompleteCancelledAudit() throws Exception {
    String auditorToken = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp = employeeRepo.findByEmailIgnoreCase("auditor.emp@adjectus.com").orElseThrow();

    Audit sample = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sample.getStore());
    audit.setProforma(sample.getProforma());
    audit.setScheduledDate(LocalDate.now());
    Cancelled cancelled = cancelledRepo.save(new Cancelled(null, LocalDate.now(), "Cancelled reason"));
    audit.setCancelled(cancelled);
    audit = auditRepo.save(audit);

    assignedEmpRepo.save(new AssignedEmployee(null, audit, emp));

    String completeReq =
        """
        {
          "stockQty": 200,
          "stockValue": 100000,
          "date": "%s"
        }
        """.formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .header("Authorization", "Bearer " + auditorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeReq))
        .andExpect(status().isBadRequest())
        .andExpect(
            result -> {
              String err = result.getResponse().getErrorMessage() != null
                  ? result.getResponse().getErrorMessage()
                  : result.getResponse().getContentAsString();
              assertThat(err).contains("Cannot complete a cancelled audit");
            });
  }

  @Test
  @Transactional
  void testAuditorCannotCompleteAlreadyCompletedAudit() throws Exception {
    String auditorToken = getAuditorToken("auditor.emp@adjectus.com");
    Employee emp = employeeRepo.findByEmailIgnoreCase("auditor.emp@adjectus.com").orElseThrow();

    Audit sample = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sample.getStore());
    audit.setProforma(sample.getProforma());
    audit.setScheduledDate(LocalDate.now());
    Completed completed = completedRepo.save(new Completed(null, LocalDate.now(), 150, 75000));
    audit.setCompleted(completed);
    audit = auditRepo.save(audit);

    assignedEmpRepo.save(new AssignedEmployee(null, audit, emp));

    String completeReq =
        """
        {
          "stockQty": 300,
          "stockValue": 150000,
          "date": "%s"
        }
        """.formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + audit.getId() + "/complete")
                .header("Authorization", "Bearer " + auditorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeReq))
        .andExpect(status().isBadRequest())
        .andExpect(
            result -> {
              String err = result.getResponse().getErrorMessage() != null
                  ? result.getResponse().getErrorMessage()
                  : result.getResponse().getContentAsString();
              assertThat(err).contains("Audit has already been completed");
            });
  }

  @Test
  void testPmAssignedAuditsDueVsUpcomingStatusFilter() throws Exception {
    String pmToken = getPmToken();

    // 1. GET /api/audits/assigned?filter={"status":"due"} -> all scheduledDate <= today
    MvcResult dueResult =
        mockMvc
            .perform(
                get("/api/audits/assigned")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,49]")
                    .param("sort", "[\"scheduledDate\",\"DESC\"]")
                    .param("filter", "{\"status\":\"due\"}"))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();

    JsonNode dueNodes = objectMapper.readTree(dueResult.getResponse().getContentAsString());
    assertThat(dueNodes.isArray()).isTrue();
    for (JsonNode node : dueNodes) {
      if (node.hasNonNull("scheduledDate")) {
        LocalDate sDate = LocalDate.parse(node.get("scheduledDate").asText());
        assertThat(sDate).isBeforeOrEqualTo(LocalDate.now());
      }
    }

    // 2. GET /api/audits/assigned?filter={"status":"upcoming"} -> all scheduledDate > today
    MvcResult upcomingResult =
        mockMvc
            .perform(
                get("/api/audits/assigned")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,49]")
                    .param("sort", "[\"scheduledDate\",\"ASC\"]")
                    .param("filter", "{\"status\":\"upcoming\"}"))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();

    JsonNode upcomingNodes = objectMapper.readTree(upcomingResult.getResponse().getContentAsString());
    assertThat(upcomingNodes.isArray()).isTrue();
    for (JsonNode node : upcomingNodes) {
      if (node.hasNonNull("scheduledDate")) {
        LocalDate sDate = LocalDate.parse(node.get("scheduledDate").asText());
        assertThat(sDate).isAfter(LocalDate.now());
      }
    }
  }
}
