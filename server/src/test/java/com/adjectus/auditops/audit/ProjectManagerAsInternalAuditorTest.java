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

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorService;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class ProjectManagerAsInternalAuditorTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ProjectMgrRepository projectMgrRepository;
  @Autowired private InternalAuditorRepository internalAuditorRepository;
  @Autowired private InternalAuditorService internalAuditorService;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;
  @Autowired private ScheduledService scheduledService;
  @Autowired private AuditorService auditorService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken(String email) throws Exception {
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
  void testPmIsAvailableAsInternalAuditorAndCanBeAssignedToAudit() throws Exception {
    String pmEmail = "deepak.pm@adjectus.com";
    String pmToken = getPmToken(pmEmail);

    ProjectManager pm = projectMgrRepository.findByEmailIgnoreCase(pmEmail).orElseThrow();

    // 1. Verify PM is returned in /api/internal-auditors
    MvcResult iaResult =
        mockMvc
            .perform(
                get("/api/internal-auditors?range=[0,50]&sort=[\"id\",\"ASC\"]&filter={}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    String iaResponse = iaResult.getResponse().getContentAsString();
    assertThat(iaResponse).contains(pmEmail);

    // 2. Verify PM is returned in getAvailableEmployees endpoint
    MvcResult availResult =
        mockMvc
            .perform(
                get("/api/audits/unassigned/getAvailableEmployees")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    String availResponse = availResult.getResponse().getContentAsString();
    assertThat(availResponse).contains(pmEmail);

    // 3. Find an unassigned audit
    Audit audit =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getCompleted() == null
                        && a.getCancelled() == null
                        && a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now()))
            .findFirst()
            .orElseThrow();

    // Get the InternalAuditor record for the PM
    InternalAuditor pmAsAuditor =
        internalAuditorRepository.findByEmailIgnoreCase(pmEmail).orElseThrow();

    // 4. Assign the PM as internal auditor via REST API
    Map<String, Object> assignPayload =
        Map.of(
            "employeeIds", List.of(pmAsAuditor.getId()),
            "vendorIds", List.of(),
            "variableIds", List.of(),
            "freelancerIds", List.of());

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + audit.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // 5. Verify the assignment was persisted in database
    List<AssignedEmployee> assigned = assignedEmpRepository.findByAuditIn(List.of(audit));
    assertThat(assigned).isNotEmpty();
    assertThat(assigned.get(0).getEmployee().getEmail()).isEqualToIgnoringCase(pmEmail);

    // 6. Verify PM's identity as auditor resolves cleanly
    AuditorService.AuditorIdentity identity = auditorService.getAuditorIdentity(pmEmail);
    assertThat(identity).isNotNull();
    assertThat(identity.email()).isEqualToIgnoringCase(pmEmail);
    assertThat(identity.type()).isEqualTo("EMPLOYEE");
    assertThat(identity.id()).isEqualTo(pmAsAuditor.getId());

    // 7. Verify PM can reassign the audit to another internal auditor
    InternalAuditor anotherAuditor =
        internalAuditorRepository.findAll().stream()
            .filter(ia -> !ia.getId().equals(pmAsAuditor.getId()))
            .findFirst()
            .orElseThrow();

    Map<String, Object> reassignPayload =
        Map.of(
            "employeeIds", List.of(anotherAuditor.getId()),
            "vendorIds", List.of(),
            "variableIds", List.of(),
            "freelancerIds", List.of());

    mockMvc
        .perform(
            put("/api/audits/assigned/" + audit.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reassignPayload))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    List<AssignedEmployee> afterReassign = assignedEmpRepository.findByAuditIn(List.of(audit));
    assertThat(afterReassign).isNotEmpty();
    assertThat(afterReassign.get(0).getEmployee().getId()).isEqualTo(anotherAuditor.getId());
  }

  @Test
  void testPmCanBeAssignedViaScheduledService() throws Exception {
    String pmEmail = "deepak.pm@adjectus.com";
    InternalAuditor pmAsAuditor =
        internalAuditorService.ensureInternalAuditorForPm(
            projectMgrRepository.findByEmailIgnoreCase(pmEmail).orElseThrow());

    Audit audit =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getCompleted() == null
                        && a.getCancelled() == null
                        && a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now()))
            .findFirst()
            .orElseThrow();

    Audit assigned =
        scheduledService.assignAuditors(
            audit.getId(),
            List.of(pmAsAuditor.getId()),
            List.of(),
            List.of(),
            List.of(),
            null,
            null);

    assertThat(assigned).isNotNull();
    List<AssignedEmployee> emps = assignedEmpRepository.findByAuditIn(List.of(assigned));
    assertThat(emps).isNotEmpty();
    assertThat(emps.get(0).getEmployee().getEmail()).isEqualToIgnoringCase(pmEmail);
  }
}
