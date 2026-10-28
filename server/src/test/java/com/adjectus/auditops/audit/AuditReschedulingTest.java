package com.adjectus.auditops.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
@Transactional
public class AuditReschedulingTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AuditReschedulingRepository reschedulingRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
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

  private String getBhToken() throws Exception {
    Map<String, String> request = Map.of("email", "deepak.bh@adjectus.com", "password", "password");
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

  private Audit findScheduledFutureAudit() {
    return auditRepository.findAll().stream()
        .filter(
            a ->
                a.getScheduledDate() != null
                    && a.getScheduledDate().isAfter(LocalDate.now())
                    && a.getCancelled() == null
                    && a.getCompleted() == null)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("No scheduled future audit found for testing"));
  }

  @Test
  void testReschedulingWithoutReasonFailsWith400() throws Exception {
    String pmToken = getPmToken();
    Audit audit = findScheduledFutureAudit();
    Long auditId = audit.getId();
    LocalDate newDate = audit.getScheduledDate().plusDays(10);

    // Rescheduling via PUT /api/audits/scheduled/{id} without reason
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("scheduledDate", newDate.toString()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Reason for rescheduling is required"));

    // Rescheduling with blank reason
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("scheduledDate", newDate.toString(), "reason", "   "))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Reason for rescheduling is required"));
  }

  @Test
  void testReschedulingWithReasonCreatesHistoryAndAllowsMultipleReschedules() throws Exception {
    String pmToken = getPmToken();
    Audit audit = findScheduledFutureAudit();
    Long auditId = audit.getId();
    LocalDate initialDate = audit.getScheduledDate();

    // First rescheduling
    LocalDate firstNewDate = initialDate.plusDays(7);
    String reason1 = "Store manager requested postponement due to renovation";

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("scheduledDate", firstNewDate.toString(), "reason", reason1))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scheduledDate").value(firstNewDate.toString()));

    // Verify first history entry recorded
    List<AuditRescheduling> history1 =
        reschedulingRepository.findByAuditIdOrderByRescheduledAtDesc(auditId);
    assertThat(history1).isNotEmpty();
    AuditRescheduling entry1 = history1.get(0);
    assertThat(entry1.getPreviousDate()).isEqualTo(initialDate);
    assertThat(entry1.getNewDate()).isEqualTo(firstNewDate);
    assertThat(entry1.getReason()).isEqualTo(reason1);
    assertThat(entry1.getRescheduledByEmail()).isEqualTo("deepak.pm@adjectus.com");
    assertThat(entry1.getRescheduledByName()).isNotBlank();
    assertThat(entry1.getRescheduledAt()).isNotNull();

    // Second rescheduling on the same audit (Multiple history records)
    LocalDate secondNewDate = firstNewDate.plusDays(5);
    String reason2 = "Auditor fell sick, postponing to next week";

    mockMvc
        .perform(
            put("/api/audits/assigned/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("scheduledDate", secondNewDate.toString(), "reason", reason2))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scheduledDate").value(secondNewDate.toString()));

    // Verify both history entries exist
    List<AuditRescheduling> history2 =
        reschedulingRepository.findByAuditIdOrderByRescheduledAtDesc(auditId);
    assertThat(history2).hasSizeGreaterThanOrEqualTo(2);
    AuditRescheduling latestEntry = history2.get(0);
    assertThat(latestEntry.getPreviousDate()).isEqualTo(firstNewDate);
    assertThat(latestEntry.getNewDate()).isEqualTo(secondNewDate);
    assertThat(latestEntry.getReason()).isEqualTo(reason2);

    // Verify audit specific reschedulings endpoint
    mockMvc
        .perform(
            get("/api/audits/" + auditId + "/reschedulings")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray())
        .andExpect(jsonPath("$[0].reason").value(reason2))
        .andExpect(jsonPath("$[1].reason").value(reason1));
  }

  @Test
  void testBulkReschedulingRequiresReasonAndRecordsHistory() throws Exception {
    String pmToken = getPmToken();
    List<Audit> futureAudits =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now())
                        && a.getCancelled() == null
                        && a.getCompleted() == null)
            .limit(2)
            .toList();
    assertThat(futureAudits).hasSizeGreaterThanOrEqualTo(2);

    List<Long> ids = futureAudits.stream().map(Audit::getId).toList();
    LocalDate newBulkDate = LocalDate.now().plusDays(25);

    // Bulk reschedule without reason -> 400
    mockMvc
        .perform(
            put("/api/audits/scheduled/bulk")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("ids", ids, "scheduledDate", newBulkDate.toString()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Reason for rescheduling is required"));

    // Bulk reschedule with reason -> 200 and records history for each
    String bulkReason = "Regional holiday declared, rescheduled all audits";
    mockMvc
        .perform(
            put("/api/audits/scheduled/bulk")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "ids", ids,
                            "scheduledDate", newBulkDate.toString(),
                            "reason", bulkReason))))
        .andExpect(status().isOk());

    for (Long id : ids) {
      List<AuditRescheduling> entries =
          reschedulingRepository.findByAuditIdOrderByRescheduledAtDesc(id);
      assertThat(entries).isNotEmpty();
      assertThat(entries.get(0).getReason()).isEqualTo(bulkReason);
      assertThat(entries.get(0).getNewDate()).isEqualTo(newBulkDate);
    }
  }

  @Test
  void testBusinessHeadCanAccessReschedulingsEndpoint() throws Exception {
    String bhToken = getBhToken();
    String pmToken = getPmToken();

    // Ensure at least one rescheduling event exists
    Audit audit = findScheduledFutureAudit();
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + audit.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "scheduledDate",
                            audit.getScheduledDate().plusDays(3).toString(),
                            "reason",
                            "Client requested new slot"))))
        .andExpect(status().isOk());

    // BH retrieves /api/audits/reschedulings
    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/reschedulings")
                    .header("Authorization", "Bearer " + bhToken)
                    .param("range", "[0,9]")
                    .param("sort", "[\"id\",\"DESC\"]"))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andExpect(jsonPath("$").isArray())
            .andReturn();

    JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(array.size()).isGreaterThan(0);
    JsonNode first = array.get(0);
    assertThat(first.has("auditId")).isTrue();
    assertThat(first.has("previousDate")).isTrue();
    assertThat(first.has("newDate")).isTrue();
    assertThat(first.has("reason")).isTrue();
    assertThat(first.has("rescheduledByName")).isTrue();
    assertThat(first.has("rescheduledAt")).isTrue();
  }
}
