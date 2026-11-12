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
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class CancellationControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepository;
  @Autowired private ProformaRepository proformaRepository;
  @Autowired private CompletedRepository completedRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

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
    Map response = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
    return (String) response.get("token");
  }

@Test
  void testSingleAndBulkAuditCancellation() throws Exception {
    String token = getPmToken();

    List<Audit> available =
        auditRepository.findAll().stream()
            .filter(a -> a.getCompleted() == null && a.getCancelled() == null)
            .toList();
    assertThat(available.size()).isGreaterThanOrEqualTo(2);

    Audit audit1 = available.get(0);
    Audit audit2 = available.get(1);

    // Cancel single audit
    mockMvc
        .perform(
            put("/api/audits/" + audit1.getId() + "/cancel")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "Store temporarily closed"))))
        .andExpect(status().isOk());

    Audit updated1 = auditRepository.findById(audit1.getId()).orElseThrow();
    assertThat(updated1.getCancelled()).isNotNull();
    assertThat(updated1.getCancelled().getReason()).isEqualTo("Store temporarily closed");

    // Cancel via bulk
    mockMvc
        .perform(
            put("/api/audits/bulk-cancel")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("ids", List.of(audit2.getId()), "reason", "Cancelled by client"))))
        .andExpect(status().isOk());

    Audit updated2 = auditRepository.findById(audit2.getId()).orElseThrow();
    assertThat(updated2.getCancelled()).isNotNull();
    assertThat(updated2.getCancelled().getReason()).isEqualTo("Cancelled by client");
  }

@Test
  void testCancelledAuditsEndpointsAndResetToPending() throws Exception {
    String token = getPmToken();

    // Find or create a cancelled audit
    Audit sample =
        auditRepository.findAll().stream()
            .filter(
                a ->
                    a.getProforma() != null
                        && a.getProforma().getProjectManager() != null
                        && "deepak.pm@adjectus.com"
                            .equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
            .findFirst()
            .orElseGet(() -> auditRepository.findAll().get(0));
    Audit audit = new Audit();
    audit.setStore(sample.getStore());
    audit.setProforma(sample.getProforma());
    audit.setScheduledDate(LocalDate.now().plusDays(3));
    audit = auditRepository.save(audit);

    // Cancel it
    mockMvc
        .perform(
            put("/api/audits/" + audit.getId() + "/cancel")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "Testing reset"))))
        .andExpect(status().isOk());

    // Verify it shows up in /api/audits/cancelled
    MvcResult listResult =
        mockMvc
            .perform(
                get("/api/audits/cancelled")
                    .header("Authorization", "Bearer " + token)
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"DESC\"]")
                    .param("filter", "{}"))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(listResult.getResponse().getContentAsString()).contains("\"id\":" + audit.getId());

    // Verify /api/audits/cancelled/groupedByClient works
    mockMvc
        .perform(
            get("/api/audits/cancelled/groupedByClient")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"DESC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk());

    // Verify /api/audits/cancelled/aggregates works
    mockMvc
        .perform(
            get("/api/audits/cancelled/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Reset to pending
    mockMvc
        .perform(
            put("/api/audits/cancelled/" + audit.getId() + "/reset-to-pending")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    Audit resetAudit = auditRepository.findById(audit.getId()).orElseThrow();
    assertThat(resetAudit.getCancelled()).isNull();
    assertThat(resetAudit.getScheduledDate()).isNull();
    assertThat(resetAudit.getScheduledAt()).isNull();
    assertThat(resetAudit.getAssignedAt()).isNull();
    assertThat(resetAudit.getVendor()).isNull();

    // Verify it shows up in /api/audits/pending
    MvcResult pendingResult =
        mockMvc
            .perform(
                get("/api/audits/pending")
                    .header("Authorization", "Bearer " + token)
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"DESC\"]")
                    .param("filter", "{}"))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(pendingResult.getResponse().getContentAsString()).contains("\"id\":" + audit.getId());
  }
}
