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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditDeleteTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private CompletedRepository completedRepo;
  @Autowired private ProformaRepository proformaRepo;
  @Autowired private StoreRepository storeRepo;
  @Autowired private ProjectMgrRepository pmRepo;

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
  void testAuditDeletionAndCascadeRules() throws Exception {
    String pmToken = getPmToken();
    Store store = storeRepo.findAll().stream().findFirst().orElseThrow();

    // 1. Delete scheduled audit succeeds
    Audit audit = new Audit();
    audit.setStore(store);
    audit.setScheduledDate(LocalDate.now().plusDays(2));
    audit = auditRepo.saveAndFlush(audit);

    mockMvc
        .perform(delete("/api/audits/" + audit.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());
    assertThat(auditRepo.findById(audit.getId())).isEmpty();

    // 2. Delete completed audit fails with 400
    Audit completedAudit = new Audit();
    completedAudit.setStore(store);
    completedAudit.setScheduledDate(LocalDate.now().minusDays(1));
    Completed completed = new Completed();
    completed = completedRepo.saveAndFlush(completed);
    completedAudit.setCompleted(completed);
    completedAudit = auditRepo.saveAndFlush(completedAudit);

    mockMvc
        .perform(delete("/api/audits/" + completedAudit.getId()).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
    assertThat(auditRepo.findById(completedAudit.getId())).isPresent();

    // 3. Deleting all audits of a PI auto-deletes the PI
    ProjectManager pm = pmRepo.findByEmail("deepak.pm@adjectus.com").orElse(null);
    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-DEL-CASCADE-" + System.currentTimeMillis());
    pi.setProjectManager(pm);
    pi = proformaRepo.saveAndFlush(pi);

    Audit audit1 = new Audit();
    audit1.setStore(store);
    audit1.setProforma(pi);
    audit1.setScheduledDate(LocalDate.now().plusDays(3));
    audit1 = auditRepo.saveAndFlush(audit1);

    Long piId = pi.getId();
    Long audit1Id = audit1.getId();

    mockMvc
        .perform(delete("/api/audits/" + audit1Id).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    assertThat(auditRepo.findById(audit1Id)).isEmpty();
    assertThat(proformaRepo.findById(piId)).isEmpty();
  }

  @Test
  void testAuditCancellationAndResetToPending() throws Exception {
    String token = getPmToken();

    List<Audit> available =
        auditRepo.findAll().stream()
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

    Audit updated1 = auditRepo.findById(audit1.getId()).orElseThrow();
    assertThat(updated1.getCancelled()).isNotNull();

    // Bulk cancel
    mockMvc
        .perform(
            put("/api/audits/bulk-cancel")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("ids", List.of(audit2.getId()), "reason", "Client request"))))
        .andExpect(status().isOk());

    // Reset cancelled audit to pending
    mockMvc
        .perform(
            put("/api/audits/cancelled/" + audit1.getId() + "/reset-to-pending")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    Audit resetAudit = auditRepo.findById(audit1.getId()).orElseThrow();
    assertThat(resetAudit.getCancelled()).isNull();
    assertThat(resetAudit.getScheduledDate()).isNull();
  }
}
