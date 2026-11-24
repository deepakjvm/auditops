package com.adjectus.auditops.audit;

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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.audit.dto.AssignAuditorsRequest;
import com.adjectus.auditops.audit.dto.PendingRequest;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditLifecycleIntegrityTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private CancelledRepository cancelledRepo;
  @Autowired private CompletedRepository completedRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.pm@adjectus.com", "password", "password");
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
  void testCannotAssignAuditorsToCompletedAudit() throws Exception {
    String pmToken = getPmToken();

    Audit sample = auditRepo.findAll().get(0);
    Audit completedAudit = new Audit();
    completedAudit.setStore(sample.getStore());
    completedAudit.setProforma(sample.getProforma());
    completedAudit.setScheduledDate(LocalDate.now().plusDays(5));
    Completed completed = new Completed();
    completed.setDate(LocalDate.now());
    completed = completedRepo.save(completed);
    completedAudit.setCompleted(completed);
    completedAudit = auditRepo.save(completedAudit);

    InternalAuditor employee = employeeRepo.findAll().get(0);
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

  @Test
  void testUnassignedAuditScheduledTodayHasUnassignedStatusNotRunning() {
    Audit unassignedAudit = new Audit();
    unassignedAudit.setScheduledDate(LocalDate.now());
    unassignedAudit.setTimeFrom(java.time.LocalTime.now().minusHours(1));
    unassignedAudit.setTimeTo(java.time.LocalTime.now().plusHours(2));

    // Must be unassigned, not running
    assertThat(unassignedAudit.getStatus()).isEqualTo("unassigned");

    // Once assigned to an employee or vendor, it becomes running
    unassignedAudit.setVendor(new com.adjectus.auditops.vendor.Vendor());

    assertThat(unassignedAudit.getStatus()).isEqualTo("running");
  }
}
