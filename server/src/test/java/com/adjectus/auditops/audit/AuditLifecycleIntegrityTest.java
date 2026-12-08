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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.audit.dto.AssignAuditorsRequest;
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
  @Autowired private com.adjectus.auditops.store.StoreRepository storeRepo;
  @Autowired private AuditService auditService;
  @Autowired private AuditUpdateService auditUpdateService;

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
            put("/api/audits/1")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"scheduledDate\":null}"))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            put("/api/audits/1")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("scheduledDate", LocalDate.now().toString()))))
        .andExpect(status().isBadRequest());

    // 2. Cannot assign to completed audit
    Audit sample = auditRepo.findAll().get(0);
    com.adjectus.auditops.store.Store newStore = new com.adjectus.auditops.store.Store();
    newStore.setName("Lifecycle Integrity Test Store");
    newStore.setCode("LCI-" + System.nanoTime());
    if (sample.getStore() != null) {
      newStore.setBrand(sample.getStore().getBrand());
      newStore.setCity(sample.getStore().getCity());
      newStore.setStoreType(sample.getStore().getStoreType());
    }
    newStore = storeRepo.saveAndFlush(newStore);
    Audit completedAudit = new Audit();
    completedAudit.setStore(newStore);
    completedAudit.setProforma(sample.getProforma());
    completedAudit.setScheduledDate(LocalDate.now().plusDays(5));
    Completed completed = new Completed();
    completed.setSubmittedAt(java.time.LocalDateTime.now());
    completed = completedRepo.save(completed);
    completedAudit.setCompleted(completed);
    completedAudit = auditRepo.save(completedAudit);

    AssignAuditorsRequest assignReq =
        new AssignAuditorsRequest(List.of(completedAudit.getId()), List.of(validEmpId), null, null);

    mockMvc
        .perform(
            put("/api/audits/" + completedAudit.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isBadRequest());

    // 3. Assigning via AuditService without any workforce fails cleanly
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
      Long targetId = validScheduled.getId();
      assertThatThrownBy(
              () ->
                  auditService.assignAuditors(
                      targetId, List.of(), List.of(), List.of(), List.of(), null, null))
          .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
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
                get("/api/audits")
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
                get("/api/audits")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,49]")
                    .param("sort", "[\"scheduledDate\",\"ASC\"]")
                    .param("filter", "{\"status\":\"upcoming\"}"))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode upcomingNodes = objectMapper.readTree(upcomingResult.getResponse().getContentAsString());
    assertThat(upcomingNodes.isArray()).isTrue();
  }

  @Test
  @Transactional
  void testAuditUpdateServiceSetsAndClearsAssignedAt() {
    Audit sample = auditRepo.findAll().get(0);
    InternalAuditor emp = employeeRepo.findAll().get(0);

    com.adjectus.auditops.store.Store store = new com.adjectus.auditops.store.Store();
    store.setName("AssignedAt Update Test Store");
    store.setCode("AAT-" + System.nanoTime());
    if (sample.getStore() != null) {
      store.setBrand(sample.getStore().getBrand());
      store.setCity(sample.getStore().getCity());
      store.setStoreType(sample.getStore().getStoreType());
    }
    store = storeRepo.saveAndFlush(store);

    Audit audit = new Audit();
    audit.setStore(store);
    audit.setProforma(sample.getProforma());
    audit.setScheduledDate(LocalDate.now().plusDays(3));
    audit = auditRepo.saveAndFlush(audit);
    assertThat(audit.getAssignedAt()).isNull();

    auditUpdateService.applyAuditUpdate(
        audit, Map.of("internalTeam", emp.getName()), "Tester", "tester@adjectus.com");
    Audit afterAssign = auditRepo.findById(audit.getId()).orElseThrow();
    assertThat(afterAssign.getAssignedAt()).isNotNull();

    auditUpdateService.applyAuditUpdate(
        afterAssign, Map.of("internalTeam", ""), "Tester", "tester@adjectus.com");
    Audit afterClear = auditRepo.findById(audit.getId()).orElseThrow();
    assertThat(afterClear.getAssignedAt()).isNull();
  }
}
