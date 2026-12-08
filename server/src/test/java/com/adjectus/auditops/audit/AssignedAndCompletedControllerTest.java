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
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import com.adjectus.auditops.vendor.dto.AvailableVendorDto;

@SpringBootTest
@ActiveProfiles("dev")
public class AssignedAndCompletedControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private AssignedAgentRepository assignedAgentRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private FreelancerRepository freelancerRepo;
  @Autowired private VendorRepository vendorRepo;
  @Autowired private VariableRepository variableRepo;
  @Autowired private AuditService auditService;
  @Autowired private com.adjectus.auditops.store.StoreRepository storeRepo;

  private com.adjectus.auditops.store.Store createTestStore(Audit sample) {
    com.adjectus.auditops.store.Store template = sample.getStore();
    com.adjectus.auditops.store.Store newStore = new com.adjectus.auditops.store.Store();
    newStore.setName("Assigned Test Store");
    newStore.setCode("ASSIGN-" + System.nanoTime());
    if (template != null) {
      newStore.setBrand(template.getBrand());
      newStore.setCity(template.getCity());
      newStore.setStoreType(template.getStoreType());
    }
    return storeRepo.saveAndFlush(newStore);
  }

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
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  private InternalAuditor createTestEmployee(String namePrefix) {
    String suffix = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    InternalAuditor emp = new InternalAuditor();
    emp.setName(namePrefix + " " + suffix);
    emp.setEmployeeCode("E" + suffix);
    emp.setEmail("emp." + suffix + "@adjectus.com");
    emp.setPhoneNum("9999" + suffix.substring(0, 6));
    emp.setLocation("Delhi NCR");
    return employeeRepo.save(emp);
  }

@Test
  void testGetPendingAuditsAndRejectsAssignedStatus() throws Exception {
    String pmToken = getPmToken();

    // Anonymous should be unauthorized
    mockMvc
        .perform(
            get("/api/audits")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"pending\"}"))
        .andExpect(status().isUnauthorized());

    // PM should be authorized and get Content-Range header
    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"pending\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Legacy status=assigned is no longer accepted
    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"assigned\"}"))
        .andExpect(status().isBadRequest());
  }

@Test
  void testReassignAuditWithEmployeeAndVendorVariables() throws Exception {
    String pmToken = getPmToken();

    InternalAuditor emp1 = createTestEmployee("Reassign Emp 1");
    InternalAuditor emp2 = createTestEmployee("Reassign Emp 2");

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Reassign Vendor Test", List.of()));
    Variable var1 =
        variableRepo.save(new Variable(null, "Reassign Var Test", "9988776654", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(createTestStore(sampleAudit));
    audit.setScheduledDate(LocalDate.now().plusDays(40));
    audit = auditRepo.save(audit);

    // Initial assignment: emp1 + vendor + var1
    auditService.assignAuditors(
        audit.getId(),
        List.of(emp1.getId()),
        List.of(vendor.getId()),
        List.of(var1.getId()),
        List.of(),
        null,
        null);

    // Re-assign via single PUT /api/audits/{id} adding emp2, passing vendorIds and variableIds
    Map<String, Object> reassignPayload =
        Map.of(
            "employeeIds", List.of(emp1.getId(), emp2.getId()),
            "vendorIds", List.of(vendor.getId()),
            "variableIds", List.of(var1.getId()),
            "freelancerIds", List.of(),
            "timeFrom", "09:00",
            "timeTo", "18:00");

    mockMvc
        .perform(
            put("/api/audits/" + audit.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reassignPayload)))
        .andExpect(status().isOk());

    // Verify both employees are assigned and variable is assigned
    Audit reloaded = auditRepo.findById(audit.getId()).orElseThrow();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(List.of(reloaded));
    assertThat(assignedEmps).hasSize(2);
    List<AssignedAgent> assignedVars = assignedAgentRepo.findByAuditIn(List.of(reloaded));
    assertThat(assignedVars).hasSize(1);
    assertThat(assignedVars.get(0).getVariable().getId()).isEqualTo(var1.getId());
  }

@Test
  void testMultipleAuditsSameDayOverlappingTimeFails() throws Exception {
    String pmToken = getPmToken();
    InternalAuditor emp = createTestEmployee("Emp Overlap");
    Audit sample = auditRepo.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
        .findFirst()
        .orElseThrow();
    LocalDate testDate = LocalDate.now().plusDays(41);

    // Audit 1 on testDate from 09:00 to 13:00 assigned to emp
    Audit audit1 = new Audit();
    audit1.setStore(createTestStore(sample));
    audit1.setScheduledDate(testDate);
    audit1 = auditRepo.save(audit1);

    auditService.assignAuditors(
        audit1.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(),
        java.time.LocalTime.of(9, 0),
        java.time.LocalTime.of(13, 0));

    // Audit 2 on same testDate from 12:00 to 15:00 (overlaps with 09:00-13:00)
    Audit audit2 = new Audit();
    audit2.setStore(createTestStore(sample));
    audit2.setScheduledDate(testDate);
    audit2 = auditRepo.save(audit2);

    Map<String, Object> assignPayload =
        Map.of(
            "ids", List.of(audit2.getId()),
            "auditIds", List.of(audit2.getId()),
            "employeeIds", List.of(emp.getId()),
            "vendorIds", List.of(),
            "variableIds", List.of(),
            "freelancerIds", List.of(),
            "timeFrom", "12:00",
            "timeTo", "15:00");

    mockMvc
        .perform(
            put("/api/audits/" + audit2.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String response = result.getResponse().getContentAsString();
          assertThat(response).contains("already has an audit assigned between 09:00 and 13:00");
          assertThat(response).contains(emp.getName());
        });
  }
}
