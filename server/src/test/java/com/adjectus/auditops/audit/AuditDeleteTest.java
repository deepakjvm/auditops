package com.adjectus.auditops.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
  void testDeleteScheduledAuditSucceeds() throws Exception {
    String pmToken = getPmToken();
    Store store = storeRepo.findAll().stream().findFirst().orElseThrow();

    Audit audit = new Audit();
    audit.setStore(store);
    audit.setScheduledDate(LocalDate.now().plusDays(2));
    audit = auditRepo.saveAndFlush(audit);

    mockMvc
        .perform(
            delete("/api/audits/" + audit.getId())
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    assertThat(auditRepo.findById(audit.getId())).isEmpty();
  }

  @Test
  @Transactional
  void testDeleteCompletedAuditFailsWithBadRequest() throws Exception {
    String pmToken = getPmToken();
    Store store = storeRepo.findAll().stream().findFirst().orElseThrow();

    Audit audit = new Audit();
    audit.setStore(store);
    audit.setScheduledDate(LocalDate.now().minusDays(1));

    Completed completed = new Completed();
    completed = completedRepo.saveAndFlush(completed);
    audit.setCompleted(completed);
    audit = auditRepo.saveAndFlush(audit);

    mockMvc
        .perform(
            delete("/api/audits/" + audit.getId())
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    assertThat(auditRepo.findById(audit.getId())).isPresent();
  }

  @Test
  @Transactional
  void testDeletingAllAuditsOfPiDeletesPi() throws Exception {
    String pmToken = getPmToken();
    Store store = storeRepo.findAll().stream().findFirst().orElseThrow();
    ProjectManager pm = pmRepo.findByEmail("deepak.pm@adjectus.com").orElse(null);

    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-DEL-TEST-001");
    pi.setProjectManager(pm);
    pi = proformaRepo.saveAndFlush(pi);

    Audit audit1 = new Audit();
    audit1.setStore(store);
    audit1.setProforma(pi);
    audit1.setScheduledDate(LocalDate.now().plusDays(3));
    audit1 = auditRepo.saveAndFlush(audit1);

    Audit audit2 = new Audit();
    audit2.setStore(store);
    audit2.setProforma(pi);
    audit2.setScheduledDate(LocalDate.now().plusDays(4));
    audit2 = auditRepo.saveAndFlush(audit2);

    Long piId = pi.getId();
    Long audit1Id = audit1.getId();
    Long audit2Id = audit2.getId();

    // Delete 1st audit: PI should still exist
    mockMvc
        .perform(
            delete("/api/audits/" + audit1Id)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    assertThat(auditRepo.findById(audit1Id)).isEmpty();
    assertThat(auditRepo.findById(audit2Id)).isPresent();
    assertThat(proformaRepo.findById(piId)).isPresent();

    // Delete 2nd audit: PI should now be automatically deleted
    mockMvc
        .perform(
            delete("/api/audits/" + audit2Id)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    assertThat(auditRepo.findById(audit2Id)).isEmpty();
    assertThat(proformaRepo.findById(piId)).isEmpty();
  }
}
