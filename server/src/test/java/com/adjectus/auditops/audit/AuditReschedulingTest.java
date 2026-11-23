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
  @Autowired private com.adjectus.auditops.vendor.VendorRepository vendorRepository;
  @Autowired private com.adjectus.auditops.vendor.VariableRepository variableRepository;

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
  void testSettingInitialDateDoesNotRequireReasonAndDoesNotCreateRescheduling() throws Exception {
    String pmToken = getPmToken();

    Audit unscheduledAudit =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getScheduledDate() == null
                        && a.getCancelled() == null
                        && a.getCompleted() == null)
            .findFirst()
            .orElseGet(
                () -> {
                  Audit a = findScheduledFutureAudit();
                  a.setScheduledDate(null);
                  return auditRepository.save(a);
                });

    Long auditId = unscheduledAudit.getId();
    LocalDate newDate = LocalDate.now().plusDays(10);

    // Initial scheduling via /api/audits/{id} without reason should succeed
    mockMvc
        .perform(
            put("/api/audits/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("scheduledDate", newDate.toString()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scheduledDate").value(newDate.toString()));

    // Verify NO rescheduling entry recorded
    List<AuditRescheduling> history =
        reschedulingRepository.findByAuditIdOrderByRescheduledAtDesc(auditId);
    assertThat(history).isEmpty();

    // Verify audit details update on unscheduled audit does not require updateNote and does not log rescheduling
    Audit anotherUnscheduled = findScheduledFutureAudit();
    anotherUnscheduled.setScheduledDate(null);
    anotherUnscheduled = auditRepository.save(anotherUnscheduled);
    Long auditId2 = anotherUnscheduled.getId();
    LocalDate newDate2 = LocalDate.now().plusDays(12);

    mockMvc
        .perform(
            put("/api/audits/" + auditId2 + "/update-details")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "auditDate", newDate2.toString(),
                            "client", anotherUnscheduled.getStore().getBrand().getClient().getName(),
                            "brand", anotherUnscheduled.getStore().getBrand().getName(),
                            "city", anotherUnscheduled.getStore().getCity().getName()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rescheduled").value(false));

    assertThat(reschedulingRepository.findByAuditIdOrderByRescheduledAtDesc(auditId2)).isEmpty();
  }

  @Test
  @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
  void updateAuditDetails_withVendorAndVariables_succeedsWithoutTransactionError() throws Exception {
    String pmToken = getPmToken();
    Audit audit = findScheduledFutureAudit();
    Long auditId = audit.getId();

    var vendors = vendorRepository.findAll();
    if (!vendors.isEmpty()) {
      var vendor = vendors.get(0);
      var variables =
          variableRepository.findAll().stream()
              .filter(v -> v.getVendor() != null && v.getVendor().getId().equals(vendor.getId()))
              .toList();
      List<Long> varIds =
          variables.stream().map(com.adjectus.auditops.vendor.Variable::getId).toList();

      mockMvc
          .perform(
              put("/api/audits/" + auditId + "/update-details")
                  .header("Authorization", "Bearer " + pmToken)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "vendorIds", List.of(vendor.getId()),
                              "variableIds", varIds,
                              "updateNote", "Assigning vendor agent test",
                              "client", audit.getStore().getBrand().getClient().getName(),
                              "brand", audit.getStore().getBrand().getName(),
                              "city", audit.getStore().getCity().getName()))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.success").value(true));
    }
  }
}
