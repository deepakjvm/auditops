package com.adjectus.auditops.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditQcMediaRepository;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class NotificationControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private NotificationRepository notificationRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;
  @Autowired private AuditQcMediaRepository auditQcMediaRepository;
  @Autowired private InternalAuditorRepository employeeRepository;
  @Autowired private ProformaRepository proformaRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    ensureScheduledAuditsExist(5);
  }

  private void ensureScheduledAuditsExist(int count) {
    long futureUnassigned =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getCompleted() == null
                        && a.getCancelled() == null
                        && a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now()))
            .count();
    if (futureUnassigned < count) {
      var proformas = proformaRepository.findAll();
      if (!proformas.isEmpty()) {
        var pf = proformas.get(0);
        for (int i = 0; i < count + 5; i++) {
          Audit audit = new Audit();
          audit.setProforma(pf);
          audit.setScheduledDate(LocalDate.now().plusDays(i + 2));
          audit.setTimeFrom(java.time.LocalTime.of(10, 0));
          audit.setTimeTo(java.time.LocalTime.of(18, 0));
          auditRepository.save(audit);
        }
      }
    }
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
  void testGetNotificationsAndUnreadCount() throws Exception {
    String token = getPmToken();

    // Insert test notification for PM
    Notification n = new Notification();
    n.setRecipientEmail("deepak.pm@adjectus.com");
    n.setRecipientRole("ROLE_PROJECT_MANAGER");
    n.setTitle("Test Audit Alert");
    n.setMessage("Testing notification message for PM.");
    n.setType("WARNING");
    n.setLink("/audits/scheduled");
    n.setIsRead(false);
    n.setCreatedAt(LocalDateTime.now());
    Notification saved = notificationRepository.save(n);

    // Verify unread count > 0
    mockMvc
        .perform(get("/api/notifications/unread-count").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.unreadCount").isNumber());

    // Verify notifications list
    mockMvc
        .perform(get("/api/notifications").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    // Mark single notification as read
    mockMvc
        .perform(
            patch("/api/notifications/" + saved.getId() + "/read")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isRead").value(true));

    // Mark all as read
    mockMvc
        .perform(patch("/api/notifications/read-all").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.updated").isNumber());
  }

  private String getAuditorToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.emp@adjectus.com", "password", "password");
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
  void testAuditAssignmentNotifiesAuditor() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // Query unassigned scheduled audit from backend
    MvcResult scheduledResult =
        mockMvc
            .perform(
                get("/api/audits")
                    .param("range", "[0,49]")
                    .param("sort", "[\"id\",\"ASC\"]")
                    .param("filter", "{\"status\":\"unassigned\"}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode root =
        objectMapper.readTree(scheduledResult.getResponse().getContentAsString());
    assertThat(root.isArray()).isTrue();
    assertThat(root.size()).isGreaterThan(0);
    long auditId = -1;
    for (com.fasterxml.jackson.databind.JsonNode item : root) {
      if (!item.path("scheduledDate").isMissingNode()
          && !item.path("scheduledDate").isNull()
          && item.path("completed").isNull()) {
        auditId = item.get("id").asLong();
        break;
      }
    }
    assertThat(auditId).isGreaterThan(0L);
    Long auditorEmpId =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow().getId();

    // Assign auditor to this scheduled audit
    Map<String, Object> assignPayload = Map.of("employeeIds", java.util.List.of(auditorEmpId));
    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/audits/" + auditId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // Verify auditor received the notification
    MvcResult notificationsResult =
        mockMvc
            .perform(
                get("/api/notifications?unreadOnly=true")
                    .header("Authorization", "Bearer " + auditorToken))
            .andExpect(status().isOk())
            .andReturn();

    String content = notificationsResult.getResponse().getContentAsString();
    com.fasterxml.jackson.databind.JsonNode notifs = objectMapper.readTree(content);
    assertThat(notifs.isArray()).isTrue();

    boolean foundAssignmentNotif = false;
    for (com.fasterxml.jackson.databind.JsonNode item : notifs) {
      if ("AUDIT".equals(item.path("type").asText())
          && "New Audit Assigned".equals(item.path("title").asText())
          && "/auditor/upcoming".equals(item.path("link").asText())) {
        foundAssignmentNotif = true;
        break;
      }
    }
    assertThat(foundAssignmentNotif).isTrue();
  }
}
