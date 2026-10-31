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
                get("/api/audits/scheduled?range=[0,9]&sort=[\"id\",\"ASC\"]&filter={}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode root =
        objectMapper.readTree(scheduledResult.getResponse().getContentAsString());
    assertThat(root.isArray()).isTrue();
    assertThat(root.size()).isGreaterThan(0);
    long auditId = root.get(0).get("id").asLong();
    Long auditorEmpId =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow().getId();

    // Assign auditor to this scheduled audit
    Map<String, Object> assignPayload = Map.of("employeeIds", java.util.List.of(auditorEmpId));
    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/audits/scheduled/" + auditId)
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

  @Test
  void testMultipleAuditAssignmentCreatesSingleNotificationWithCountForAuditor() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // Mark previous notifications as read for auditor
    mockMvc
        .perform(patch("/api/notifications/read-all").header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk());

    // Query unassigned scheduled audits from backend
    MvcResult scheduledResult =
        mockMvc
            .perform(
                get("/api/audits/scheduled?range=[1,10]&sort=[\"id\",\"ASC\"]&filter={}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode root =
        objectMapper.readTree(scheduledResult.getResponse().getContentAsString());
    assertThat(root.size()).isGreaterThanOrEqualTo(3);

    java.util.List<Long> auditIds =
        java.util.List.of(
            root.get(0).get("id").asLong(),
            root.get(1).get("id").asLong(),
            root.get(2).get("id").asLong());

    Long auditorEmpId =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow().getId();
    Map<String, Object> bulkAssignPayload =
        Map.of("auditIds", auditIds, "employeeIds", java.util.List.of(auditorEmpId));

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/audits/scheduled/bulk-assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bulkAssignPayload))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // Verify auditor received ONLY 1 notification indicating 3 audits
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
    assertThat(notifs.size()).isEqualTo(1);

    com.fasterxml.jackson.databind.JsonNode singleNotif = notifs.get(0);
    assertThat(singleNotif.path("type").asText()).isEqualTo("AUDIT");
    assertThat(singleNotif.path("title").asText()).isEqualTo("New Audits Assigned");
    assertThat(singleNotif.path("message").asText()).contains("3 audits");
    assertThat(singleNotif.path("link").asText()).isEqualTo("/auditor/upcoming");
  }

  @Test
  @Transactional
  void testRescheduleAssignedAuditTriggersNotificationForAuditor() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // 1. Find and assign audit to auditor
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
    Long auditId = audit.getId();

    InternalAuditor employee =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    assignedEmpRepository.deleteByAudit(audit);
    assignedEmpRepository.flush();
    assignedEmpRepository.saveAndFlush(new AssignedEmployee(null, audit, employee));

    // Clear notifications for auditor
    mockMvc.perform(
        patch("/api/notifications/read-all").header("Authorization", "Bearer " + auditorToken));

    // 2. Reschedule audit as PM
    LocalDate newDate = audit.getScheduledDate().plusDays(5);
    Map<String, Object> reschedulePayload =
        Map.of("scheduledDate", newDate.toString(), "reason", "Auditor requested rescheduling");

    mockMvc
        .perform(
            put("/api/audits/assigned/" + auditId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reschedulePayload))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // 3. Verify auditor received notification for reschedule
    MvcResult result =
        mockMvc
            .perform(
                get("/api/notifications?unreadOnly=true")
                    .header("Authorization", "Bearer " + auditorToken))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode notifs =
        objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(notifs.size()).isGreaterThanOrEqualTo(1);
    com.fasterxml.jackson.databind.JsonNode notif = notifs.get(0);
    assertThat(notif.path("type").asText()).isEqualTo("WARNING");
    assertThat(notif.path("title").asText()).contains("Rescheduled");
    assertThat(notif.path("message").asText()).contains(String.valueOf(auditId));
    assertThat(notif.path("link").asText()).isEqualTo("/auditor/upcoming");
  }

  @Test
  @Transactional
  void testCancelAssignedAuditTriggersNotificationForAuditor() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    Audit audit =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getCompleted() == null
                        && a.getCancelled() == null
                        && a.getScheduledDate() != null)
            .findFirst()
            .orElseThrow();
    Long auditId = audit.getId();

    InternalAuditor employee =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    assignedEmpRepository.deleteByAudit(audit);
    assignedEmpRepository.save(new AssignedEmployee(null, audit, employee));

    // Clear existing notifications
    mockMvc.perform(
        patch("/api/notifications/read-all").header("Authorization", "Bearer " + auditorToken));

    // Cancel audit via PUT /api/audits/{id}/cancel
    Map<String, Object> cancelPayload =
        Map.of("reason", "Store temporarily closed for maintenance");
    mockMvc
        .perform(
            put("/api/audits/" + auditId + "/cancel")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cancelPayload))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // Verify auditor got cancellation alert
    MvcResult result =
        mockMvc
            .perform(
                get("/api/notifications?unreadOnly=true")
                    .header("Authorization", "Bearer " + auditorToken))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode notifs =
        objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(notifs.size()).isGreaterThanOrEqualTo(1);
    com.fasterxml.jackson.databind.JsonNode notif = notifs.get(0);
    assertThat(notif.path("type").asText()).isEqualTo("WARNING");
    assertThat(notif.path("title").asText()).contains("Cancelled");
    assertThat(notif.path("message").asText()).contains("Store temporarily closed for maintenance");
    assertThat(notif.path("link").asText()).isEqualTo("/auditor/upcoming");
  }

  @Test
  @Transactional
  void testCriticalOverdueAuditAlertAndThrottling() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // Delete existing notifications so test starts fresh and un-throttled
    notificationRepository.deleteAll();

    // Create an audit that is 4 days overdue
    Audit audit =
        auditRepository.findAll().stream()
            .filter(a -> a.getCompleted() == null && a.getCancelled() == null)
            .findFirst()
            .orElseThrow();
    audit.setScheduledDate(LocalDate.now().minusDays(4));
    audit = auditRepository.saveAndFlush(audit);

    InternalAuditor employee =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    assignedEmpRepository.deleteByAudit(audit);
    assignedEmpRepository.saveAndFlush(new AssignedEmployee(null, audit, employee));

    // Trigger overdue check
    mockMvc
        .perform(
            post("/api/notifications/check-overdue").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.notificationsSent").isNumber());

    // Verify PM received critical overdue alert
    MvcResult pmResult =
        mockMvc
            .perform(
                get("/api/notifications?unreadOnly=true").header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();
    com.fasterxml.jackson.databind.JsonNode pmNotifs =
        objectMapper.readTree(pmResult.getResponse().getContentAsString());
    assertThat(pmNotifs.size()).isGreaterThanOrEqualTo(1);
    com.fasterxml.jackson.databind.JsonNode pmNotif =
        java.util.stream.StreamSupport.stream(pmNotifs.spliterator(), false)
            .filter(n -> "Critical Overdue Audits Alert".equals(n.path("title").asText()))
            .findFirst()
            .orElse(null);
    assertThat(pmNotif).isNotNull();
    assertThat(pmNotif.path("type").asText()).isEqualTo("WARNING");
    assertThat(pmNotif.path("message").asText()).contains("3+ days overdue");

    // Verify Auditor received overdue reminder
    MvcResult auditorResult =
        mockMvc
            .perform(
                get("/api/notifications?unreadOnly=true")
                    .header("Authorization", "Bearer " + auditorToken))
            .andExpect(status().isOk())
            .andReturn();
    com.fasterxml.jackson.databind.JsonNode auditorNotifs =
        objectMapper.readTree(auditorResult.getResponse().getContentAsString());
    assertThat(auditorNotifs.size()).isGreaterThanOrEqualTo(1);
    com.fasterxml.jackson.databind.JsonNode auditorNotif =
        java.util.stream.StreamSupport.stream(auditorNotifs.spliterator(), false)
            .filter(n -> "Overdue Audits Reminder".equals(n.path("title").asText()))
            .findFirst()
            .orElse(null);
    assertThat(auditorNotif).isNotNull();
    assertThat(auditorNotif.path("type").asText()).isEqualTo("WARNING");
    assertThat(auditorNotif.path("message").asText()).contains("3+ days overdue");

    // Trigger overdue check again immediately -> throttling should send 0 new notifications
    mockMvc
        .perform(
            post("/api/notifications/check-overdue").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.notificationsSent").value(0));
  }

  @Test
  @Transactional
  void testProforma100PercentCompletedTrigger() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // Find a proforma and complete all its audits
    ProformaInvoice proforma =
        proformaRepository.findAll().stream()
            .filter(
                p ->
                    p.getProjectManager() != null
                        && "deepak.pm@adjectus.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail())
                        && !auditRepository.findByProforma(p).isEmpty())
            .findFirst()
            .orElseThrow();
    String proformaLink = "/proformas/" + proforma.getId() + "/audits";
    notificationRepository.findAll().stream()
        .filter(n -> proformaLink.equals(n.getLink()))
        .forEach(notificationRepository::delete);
    java.util.List<Audit> pAudits = auditRepository.findByProforma(proforma);
    assertThat(pAudits).isNotEmpty();

    // Ensure the last audit is not completed yet so 100% completion trigger fires only on its completion
    Audit lastAudit = pAudits.get(pAudits.size() - 1);
    lastAudit.setCompleted(null);
    lastAudit.setCancelled(null);
    lastAudit.setScheduledDate(LocalDate.now());
    lastAudit.setTimeFrom(null);
    auditRepository.save(lastAudit);

    InternalAuditor employee =
        employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    // Assign auditor and prepare earlier audits for completion
    for (int i = 0; i < pAudits.size() - 1; i++) {
      Audit a = pAudits.get(i);
      if (a.getCompleted() != null && "IN_REVIEW".equalsIgnoreCase(a.getCompleted().getStatus())) {
        mockMvc
            .perform(
                post("/api/audits/in-review/" + a.getId() + "/approve")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk());
      } else if (a.getCompleted() == null) {
        a.setScheduledDate(LocalDate.now());
        a.setTimeFrom(null);
        a.setCancelled(null);
        auditRepository.save(a);
        assignedEmpRepository.deleteByAudit(a);
        AssignedEmployee ae = new AssignedEmployee(null, a, employee);
        ae.setReachedSelfieUrl("https://example.com/reached.jpg");
        ae.setLeavingSelfieUrl("https://example.com/leaving.jpg");
        assignedEmpRepository.save(ae);
        auditQcMediaRepository.save(
            new com.adjectus.auditops.audit.AuditQcMedia(
                a, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", employee.getId(), employee.getName(), employee.getEmail()));

        String completeJson =
            """
            {
              "date": "%s",
              "notes": "Completed early audit"
            }
            """
                .formatted(LocalDate.now());
        mockMvc
            .perform(
                post("/api/auditor/audits/" + a.getId() + "/complete")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(completeJson)
                    .header("Authorization", "Bearer " + auditorToken))
            .andExpect(status().isOk());

        mockMvc
            .perform(
                post("/api/audits/in-review/" + a.getId() + "/approve")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk());
      }
    }

    // Clear notifications before final audit completion
    mockMvc.perform(
        patch("/api/notifications/read-all").header("Authorization", "Bearer " + pmToken));

    // Complete the final audit of this proforma
    lastAudit.setScheduledDate(LocalDate.now());
    lastAudit.setTimeFrom(null);
    lastAudit.setCompleted(null);
    lastAudit.setCancelled(null);
    auditRepository.save(lastAudit);
    assignedEmpRepository.deleteByAudit(lastAudit);
    AssignedEmployee lastAe = new AssignedEmployee(null, lastAudit, employee);
    lastAe.setReachedSelfieUrl("https://example.com/reached.jpg");
    lastAe.setLeavingSelfieUrl("https://example.com/leaving.jpg");
    assignedEmpRepository.save(lastAe);
    auditQcMediaRepository.save(
        new com.adjectus.auditops.audit.AuditQcMedia(
            lastAudit, "IMAGE", "https://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", employee.getId(), employee.getName(), employee.getEmail()));

    String lastCompleteJson =
        """
        {
          "date": "%s",
          "notes": "Completed final audit"
        }
        """
            .formatted(LocalDate.now());

    mockMvc
        .perform(
            post("/api/auditor/audits/" + lastAudit.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(lastCompleteJson)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            post("/api/audits/in-review/" + lastAudit.getId() + "/approve")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // Verify PM received SUCCESS notification for 100% completion
    MvcResult result =
        mockMvc
            .perform(
                get("/api/notifications?unreadOnly=true").header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode notifs =
        objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(notifs.size()).isGreaterThanOrEqualTo(1);
    com.fasterxml.jackson.databind.JsonNode completionNotif =
        java.util.stream.StreamSupport.stream(notifs.spliterator(), false)
            .filter(n -> "SUCCESS".equals(n.path("type").asText()))
            .findFirst()
            .orElse(null);

    assertThat(completionNotif).isNotNull();
    assertThat(completionNotif.path("title").asText()).contains("100% Completed");
    assertThat(completionNotif.path("message").asText()).contains("Ready for final billing");
    assertThat(completionNotif.path("link").asText())
        .isEqualTo("/audits?proformaId=" + proforma.getId());
  }
}
