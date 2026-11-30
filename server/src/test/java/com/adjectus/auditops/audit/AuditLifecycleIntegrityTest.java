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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.audit.dto.AssignAuditorsRequest;
import com.adjectus.auditops.audit.dto.PendingRequest;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditLifecycleIntegrityTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private CompletedRepository completedRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private VendorRepository vendorRepo;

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

  @Test
  @Transactional
  void testAuditSchedulingAndAssignmentValidationRules() throws Exception {
    String token = getPmToken();
    Long validEmpId = employeeRepo.findAll().get(0).getId();

    // 1. Invalid scheduling: past/today date or null fails with 400
    mockMvc
        .perform(
            put("/api/audits/pending/1")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest());

    PendingRequest pastReq =
        new PendingRequest(1L, null, null, null, LocalDate.now(), null, null, null, null, null);
    mockMvc
        .perform(
            put("/api/audits/pending/1")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pastReq)))
        .andExpect(status().isBadRequest());

    // 2. Cannot assign to completed audit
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

    AssignAuditorsRequest assignReq =
        new AssignAuditorsRequest(List.of(completedAudit.getId()), List.of(validEmpId), null, null);

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + completedAudit.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isBadRequest());

    // 3. Assign without any workforce fails
    Audit validScheduled =
        auditRepo.findAll().stream()
            .filter(
                a ->
                    a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now())
                        && a.getCancelled() == null
                        && a.getCompleted() == null)
            .findFirst()
            .orElse(null);

    if (validScheduled != null) {
      AssignAuditorsRequest emptyReq =
          new AssignAuditorsRequest(List.of(validScheduled.getId()), List.of(), null, List.of());
      mockMvc
          .perform(
              put("/api/audits/scheduled/" + validScheduled.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(objectMapper.writeValueAsString(emptyReq)))
          .andExpect(status().isBadRequest());
    }
  }

  @Test
  void testAuditStatusIntegrityAndDueVsUpcomingFilters() throws Exception {
    String pmToken = getPmToken();

    // 1. Unit check for unassigned status
    Audit unassignedAudit = new Audit();
    unassignedAudit.setScheduledDate(LocalDate.now());
    unassignedAudit.setTimeFrom(java.time.LocalTime.now().minusHours(1));
    unassignedAudit.setTimeTo(java.time.LocalTime.now().plusHours(2));
    assertThat(unassignedAudit.getStatus()).isEqualTo("unassigned");

    // 2. Due filter
    MvcResult dueResult =
        mockMvc
            .perform(
                get("/api/audits/assigned")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,49]")
                    .param("sort", "[\"scheduledDate\",\"DESC\"]")
                    .param("filter", "{\"status\":\"due\"}"))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode dueNodes = objectMapper.readTree(dueResult.getResponse().getContentAsString());
    assertThat(dueNodes.isArray()).isTrue();

    // 3. Upcoming filter
    MvcResult upcomingResult =
        mockMvc
            .perform(
                get("/api/audits/assigned")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,49]")
                    .param("sort", "[\"scheduledDate\",\"ASC\"]")
                    .param("filter", "{\"status\":\"upcoming\"}"))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode upcomingNodes = objectMapper.readTree(upcomingResult.getResponse().getContentAsString());
    assertThat(upcomingNodes.isArray()).isTrue();
  }
}
