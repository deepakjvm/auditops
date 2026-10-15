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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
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
  @Autowired private AssignedVarRepository assignedVarRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private VendorRepository vendorRepo;
  @Autowired private VariableRepository variableRepo;
  @Autowired private ScheduledService scheduledService;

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

  @Test
  void testGetAssignedAudits() throws Exception {
    String pmToken = getPmToken();

    // Anonymous should be unauthorized
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isUnauthorized());

    // PM should be authorized and get Content-Range header
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testGetCompletedAudits() throws Exception {
    String pmToken = getPmToken();

    // Anonymous should be unauthorized
    mockMvc
        .perform(
            get("/api/audits/completed")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isUnauthorized());

    // PM should be authorized and get Content-Range header
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testPmCanGetEmployees() throws Exception {
    String pmToken = getPmToken();

    mockMvc
        .perform(
            get("/api/internal-auditors")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,9]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by q
    mockMvc
        .perform(
            get("/api/internal-auditors")
                .header("Authorization", "Bearer " + pmToken)
                .param("filter", "{\"q\":\"a\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test getMany by ids
    mockMvc
        .perform(
            get("/api/internal-auditors")
                .header("Authorization", "Bearer " + pmToken)
                .param("filter", "{\"id\":[1,2]}"))
        .andExpect(status().isOk());
  }

  @Test
  void testAssignedAuditsFilters() throws Exception {
    String pmToken = getPmToken();

    // Test filter by vendorId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"vendorId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by employeeId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"employeeId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by variableId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"variableId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by brandId
    mockMvc
        .perform(
            get("/api/audits/assigned")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test aggregates with filters
    mockMvc
        .perform(
            get("/api/audits/assigned/aggregates")
                .header("Authorization", "Bearer " + pmToken)
                .param(
                    "filter", "{\"vendorId\":1,\"employeeId\":1,\"variableId\":1,\"brandId\":1}"))
        .andExpect(status().isOk());
  }

  @Test
  void testCompletedAuditsFiltersAndForClient() throws Exception {
    String pmToken = getPmToken();

    // Test filter by vendorId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"vendorId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by employeeId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"employeeId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by variableId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"variableId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test filter by brandId
    mockMvc
        .perform(
            get("/api/audits/completed")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test getForClient endpoint
    mockMvc
        .perform(
            get("/api/audits/completed/forClient/1")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Test completed aggregates with filters
    mockMvc
        .perform(
            get("/api/audits/completed/aggregates")
                .header("Authorization", "Bearer " + pmToken)
                .param(
                    "filter", "{\"vendorId\":1,\"employeeId\":1,\"variableId\":1,\"brandId\":1}"))
        .andExpect(status().isOk());
  }

  @Test
  void testRescheduleAssignedAuditUnassignsAuditors() throws Exception {
    String pmToken = getPmToken();

    // Find an assigned audit (with assignedEmps or vendor)
    Audit assignedAudit =
        auditRepo.findAll().stream()
            .filter(
                a ->
                    a.getCancelled() == null
                        && a.getCompleted() == null
                        && a.getScheduledDate() != null)
            .filter(
                a -> a.getVendor() != null || !assignedEmpRepo.findByAuditIn(List.of(a)).isEmpty())
            .findFirst()
            .orElse(null);
    assertThat(assignedAudit).isNotNull();

    Long auditId = assignedAudit.getId();
    LocalDate newDate = LocalDate.now().plusDays(20);

    mockMvc
        .perform(
            put("/api/audits/assigned/" + auditId)
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(Map.of("scheduledDate", newDate.toString()))))
        .andExpect(status().isOk());

    Audit updatedAudit = auditRepo.findById(auditId).orElseThrow();
    assertThat(updatedAudit.getScheduledDate()).isEqualTo(newDate);
    assertThat(updatedAudit.getVendor()).isNull();
    assertThat(updatedAudit.getAssignedAt()).isNull();
    assertThat(assignedEmpRepo.findByAuditIn(List.of(updatedAudit))).isEmpty();
    assertThat(assignedVarRepo.findByAuditIn(List.of(updatedAudit))).isEmpty();
  }

  @Test
  void testAuditorAvailabilityWith4DayRuleAndEarliestDate() throws Exception {
    String pmToken = getPmToken();

    String suffix = String.valueOf(System.currentTimeMillis());
    // Create 2 test employees
    InternalAuditor emp1 = new InternalAuditor();
    emp1.setName("Emp 4DaysBefore");
    emp1.setEmployeeCode("A" + (suffix.length() > 6 ? suffix.substring(suffix.length() - 6) : suffix));
    emp1.setEmail("emp1." + suffix + "@adjectus.com");
    emp1.setPhoneNum("9999900001");
    emp1.setLocation("Delhi NCR");
    emp1.setRole("ROLE_AUDITOR");
    emp1 = employeeRepo.save(emp1);

    InternalAuditor emp2 = new InternalAuditor();
    emp2.setName("Emp TooClose");
    emp2.setEmployeeCode("B" + (suffix.length() > 6 ? suffix.substring(suffix.length() - 6) : suffix));
    emp2.setEmail("emp2." + suffix + "@adjectus.com");
    emp2.setPhoneNum("9999900002");
    emp2.setLocation("Delhi NCR");
    emp2.setRole("ROLE_AUDITOR");
    emp2 = employeeRepo.save(emp2);

    // Find any store to attach test audits to
    Audit sampleAudit = auditRepo.findAll().get(0);

    // Audit 1: assigned to emp1, scheduled on 2026-10-06 (4 days before Oct 10)
    Audit audit1 = new Audit();
    audit1.setStore(sampleAudit.getStore());
    audit1.setScheduledDate(LocalDate.of(2026, 10, 6));
    audit1 = auditRepo.save(audit1);
    assignedEmpRepo.save(new AssignedEmployee(null, audit1, emp1));

    // Audit 2: assigned to emp2, scheduled on 2026-10-07 (3 days before Oct 10, too close)
    Audit audit2 = new Audit();
    audit2.setStore(sampleAudit.getStore());
    audit2.setScheduledDate(LocalDate.of(2026, 10, 7));
    audit2 = auditRepo.save(audit2);
    assignedEmpRepo.save(new AssignedEmployee(null, audit2, emp2));

    // Create 3 target audits scheduled on Oct 10, Oct 11, Oct 12
    Audit targetAudit1 = new Audit();
    targetAudit1.setStore(sampleAudit.getStore());
    targetAudit1.setScheduledDate(LocalDate.of(2026, 10, 10));
    targetAudit1 = auditRepo.save(targetAudit1);

    Audit targetAudit2 = new Audit();
    targetAudit2.setStore(sampleAudit.getStore());
    targetAudit2.setScheduledDate(LocalDate.of(2026, 10, 11));
    targetAudit2 = auditRepo.save(targetAudit2);

    Audit targetAudit3 = new Audit();
    targetAudit3.setStore(sampleAudit.getStore());
    targetAudit3.setScheduledDate(LocalDate.of(2026, 10, 12));
    targetAudit3 = auditRepo.save(targetAudit3);

    List<Long> targetIds =
        List.of(targetAudit1.getId(), targetAudit2.getId(), targetAudit3.getId());

    // Query via ScheduledService directly
    List<InternalAuditor> freeEmployees = scheduledService.getFreeEmployees(targetIds, null);
    List<Long> freeEmpIds = freeEmployees.stream().map(InternalAuditor::getId).toList();

    // emp1 (scheduled on Oct 6) falls at least 4 days before Oct 10 -> MUST be available
    assertThat(freeEmpIds).contains(emp1.getId());

    // emp2 (scheduled on Oct 7) falls only 3 days before Oct 10 -> MUST NOT be available
    assertThat(freeEmpIds).doesNotContain(emp2.getId());

    // Query via REST API with filter JSON
    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/scheduled/getAvailableEmployees")
                    .header("Authorization", "Bearer " + pmToken)
                    .param(
                        "filter", objectMapper.writeValueAsString(Map.of("auditIds", targetIds))))
            .andExpect(status().isOk())
            .andReturn();

    List<Map<String, Object>> responseList =
        objectMapper.readValue(result.getResponse().getContentAsString(), List.class);
    List<Long> apiFreeEmpIds =
        responseList.stream().map(m -> ((Number) m.get("id")).longValue()).toList();

    assertThat(apiFreeEmpIds).contains(emp1.getId());
    assertThat(apiFreeEmpIds).doesNotContain(emp2.getId());
  }

  @Test
  void testVariableAvailabilityWith4DayRuleAndEarliestDate() throws Exception {
    String pmToken = getPmToken();

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Test Vendor Availability", List.of()));
    Variable var1 = variableRepo.save(new Variable(null, "Var 4DaysBefore", "9999922221", vendor));
    Variable var2 = variableRepo.save(new Variable(null, "Var TooClose", "9999922222", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);

    // Audit 1: assigned to var1, scheduled on 2026-10-06 (4 days before Oct 10)
    Audit audit1 = new Audit();
    audit1.setStore(sampleAudit.getStore());
    audit1.setScheduledDate(LocalDate.of(2026, 10, 6));
    audit1.setVendor(vendor);
    audit1 = auditRepo.save(audit1);
    assignedVarRepo.save(new AssignedVariable(null, audit1, var1));

    // Audit 2: assigned to var2, scheduled on 2026-10-07 (3 days before Oct 10, too close)
    Audit audit2 = new Audit();
    audit2.setStore(sampleAudit.getStore());
    audit2.setScheduledDate(LocalDate.of(2026, 10, 7));
    audit2.setVendor(vendor);
    audit2 = auditRepo.save(audit2);
    assignedVarRepo.save(new AssignedVariable(null, audit2, var2));

    // Target audits on Oct 10, 11, 12
    Audit targetAudit1 = new Audit();
    targetAudit1.setStore(sampleAudit.getStore());
    targetAudit1.setScheduledDate(LocalDate.of(2026, 10, 10));
    targetAudit1 = auditRepo.save(targetAudit1);

    Audit targetAudit2 = new Audit();
    targetAudit2.setStore(sampleAudit.getStore());
    targetAudit2.setScheduledDate(LocalDate.of(2026, 10, 11));
    targetAudit2 = auditRepo.save(targetAudit2);

    List<Long> targetIds = List.of(targetAudit1.getId(), targetAudit2.getId());

    // Check service directly
    List<Variable> freeVariables =
        scheduledService.getFreeVariables(vendor.getId(), targetIds, null);
    List<Long> freeVarIds = freeVariables.stream().map(Variable::getId).toList();

    assertThat(freeVarIds).contains(var1.getId());
    assertThat(freeVarIds).doesNotContain(var2.getId());

    // Check REST API
    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/scheduled/getAvailableVariables")
                    .header("Authorization", "Bearer " + pmToken)
                    .param(
                        "filter",
                        objectMapper.writeValueAsString(
                            Map.of("vendorId", vendor.getId(), "auditIds", targetIds))))
            .andExpect(status().isOk())
            .andReturn();

    List<Map<String, Object>> responseList =
        objectMapper.readValue(result.getResponse().getContentAsString(), List.class);
    List<Long> apiFreeVarIds =
        responseList.stream().map(m -> ((Number) m.get("id")).longValue()).toList();

    assertThat(apiFreeVarIds).contains(var1.getId());
    assertThat(apiFreeVarIds).doesNotContain(var2.getId());
  }

  @Test
  void testVendorAvailabilityWithAvailableVariableCount() throws Exception {
    String pmToken = getPmToken();

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Test Vendor Var Count", List.of()));
    Variable var1 = variableRepo.save(new Variable(null, "Var 4DaysBefore 2", "9999944441", vendor));
    Variable var2 = variableRepo.save(new Variable(null, "Var TooClose 2", "9999944442", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);

    // Audit 1: assigned to var1, scheduled on 2026-10-06 (4 days before Oct 10) -> free
    Audit audit1 = new Audit();
    audit1.setStore(sampleAudit.getStore());
    audit1.setScheduledDate(LocalDate.of(2026, 10, 6));
    audit1.setVendor(vendor);
    audit1 = auditRepo.save(audit1);
    assignedVarRepo.save(new AssignedVariable(null, audit1, var1));

    // Audit 2: assigned to var2, scheduled on 2026-10-07 (3 days before Oct 10) -> busy
    Audit audit2 = new Audit();
    audit2.setStore(sampleAudit.getStore());
    audit2.setScheduledDate(LocalDate.of(2026, 10, 7));
    audit2.setVendor(vendor);
    audit2 = auditRepo.save(audit2);
    assignedVarRepo.save(new AssignedVariable(null, audit2, var2));

    // Target audit on Oct 10
    Audit targetAudit = new Audit();
    targetAudit.setStore(sampleAudit.getStore());
    targetAudit.setScheduledDate(LocalDate.of(2026, 10, 10));
    targetAudit = auditRepo.save(targetAudit);

    List<Long> targetIds = List.of(targetAudit.getId());

    // Check service directly
    List<AvailableVendorDto> availableVendors =
        scheduledService.getAvailableVendors(targetIds, null);
    AvailableVendorDto matchedDto =
        availableVendors.stream()
            .filter(v -> v.id().equals(vendor.getId()))
            .findFirst()
            .orElseThrow();

    assertThat(matchedDto.totalVariablesCount()).isEqualTo(2);
    assertThat(matchedDto.availableVariablesCount()).isEqualTo(1);
    assertThat(matchedDto.displayName()).isEqualTo("Test Vendor Var Count (1)");

    // Check REST API
    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/scheduled/getAvailableVendors")
                    .header("Authorization", "Bearer " + pmToken)
                    .param(
                        "filter",
                        objectMapper.writeValueAsString(Map.of("auditIds", targetIds))))
            .andExpect(status().isOk())
            .andReturn();

    List<Map<String, Object>> responseList =
        objectMapper.readValue(result.getResponse().getContentAsString(), List.class);
    Map<String, Object> apiVendor =
        responseList.stream()
            .filter(m -> ((Number) m.get("id")).longValue() == vendor.getId())
            .findFirst()
            .orElseThrow();

    assertThat(((Number) apiVendor.get("availableVariablesCount")).intValue()).isEqualTo(1);
    assertThat(((Number) apiVendor.get("totalVariablesCount")).intValue()).isEqualTo(2);
    assertThat(apiVendor.get("displayName")).isEqualTo("Test Vendor Var Count (1)");
  }

  @Test
  void testSeededAssignedAuditsDoNotAllHaveInternalEmployees() {
    List<Audit> allAudits = auditRepo.findAll();

    // Assigned audits are non-completed, non-cancelled audits that have either an employee or vendor assigned
    List<Audit> assignedAudits =
        allAudits.stream()
            .filter(
                a ->
                    a.getCompleted() == null
                        && a.getCancelled() == null
                        && a.getScheduledDate() != null)
            .filter(
                a -> a.getVendor() != null || !assignedEmpRepo.findByAuditIn(List.of(a)).isEmpty())
            .toList();

    assertThat(assignedAudits).isNotEmpty();

    // Verify that some assigned audits have NO internal employees assigned (vendor-only audits)
    List<Audit> vendorOnlyAssignedAudits =
        assignedAudits.stream()
            .filter(a -> assignedEmpRepo.findByAuditIn(List.of(a)).isEmpty())
            .toList();

    assertThat(vendorOnlyAssignedAudits).isNotEmpty();

    // Verify that every assigned audit without internal employees has a vendor assigned
    for (Audit a : vendorOnlyAssignedAudits) {
      assertThat(a.getVendor()).isNotNull();
      assertThat(assignedVarRepo.findByAuditIn(List.of(a))).isNotEmpty();
    }

    // Verify that some assigned audits DO have internal employees assigned
    List<Audit> auditsWithEmployees =
        assignedAudits.stream()
            .filter(a -> !assignedEmpRepo.findByAuditIn(List.of(a)).isEmpty())
            .toList();

    assertThat(auditsWithEmployees).isNotEmpty();
  }

  @Test
  void testReassignAuditWithEmployeeAndVendorVariables() throws Exception {
    String pmToken = getPmToken();

    List<InternalAuditor> emps = employeeRepo.findAll();
    assertThat(emps.size()).isGreaterThanOrEqualTo(2);
    InternalAuditor emp1 = emps.get(0);
    InternalAuditor emp2 = emps.get(1);

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Reassign Vendor Test", List.of()));
    Variable var1 =
        variableRepo.save(new Variable(null, "Reassign Var Test", "9988776654", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sampleAudit.getStore());
    audit.setScheduledDate(LocalDate.now().plusDays(10));
    audit = auditRepo.save(audit);

    // Initial assignment: emp1 + vendor + var1
    scheduledService.assignAuditors(
        audit.getId(),
        List.of(emp1.getId()),
        List.of(vendor.getId()),
        List.of(var1.getId()),
        List.of(),
        null,
        null);

    // Re-assign via single PUT /api/audits/assigned/{id} adding emp2, passing vendorIds and variableIds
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
            put("/api/audits/assigned/" + audit.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reassignPayload)))
        .andExpect(status().isOk());

    // Verify both employees are assigned and variable is assigned
    Audit reloaded = auditRepo.findById(audit.getId()).orElseThrow();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(List.of(reloaded));
    assertThat(assignedEmps).hasSize(2);
    List<AssignedVariable> assignedVars = assignedVarRepo.findByAuditIn(List.of(reloaded));
    assertThat(assignedVars).hasSize(1);
    assertThat(assignedVars.get(0).getVariable().getId()).isEqualTo(var1.getId());
  }

  @Test
  void testReassignAuditsBulkWithEmployeeAndVendorVariables() throws Exception {
    String pmToken = getPmToken();

    List<InternalAuditor> emps = employeeRepo.findAll();
    assertThat(emps.size()).isGreaterThanOrEqualTo(2);
    InternalAuditor emp1 = emps.get(0);
    InternalAuditor emp2 = emps.get(1);

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Reassign Vendor Bulk Test", List.of()));
    Variable var1 =
        variableRepo.save(new Variable(null, "Reassign Var Bulk Test", "9988776632", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sampleAudit.getStore());
    audit.setScheduledDate(LocalDate.now().plusDays(10));
    audit = auditRepo.save(audit);

    // Initial assignment: emp1 + vendor + var1
    scheduledService.assignAuditors(
        audit.getId(),
        List.of(emp1.getId()),
        List.of(vendor.getId()),
        List.of(var1.getId()),
        List.of(),
        null,
        null);

    // Re-assign via bulk PUT /api/audits/assigned/bulk-assign adding emp2
    Map<String, Object> reassignPayload =
        Map.of(
            "ids", List.of(audit.getId()),
            "auditIds", List.of(audit.getId()),
            "employeeIds", List.of(emp1.getId(), emp2.getId()),
            "vendorIds", List.of(vendor.getId()),
            "variableIds", List.of(var1.getId()),
            "freelancerIds", List.of());

    mockMvc
        .perform(
            put("/api/audits/assigned/bulk-assign")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reassignPayload)))
        .andExpect(status().isOk());

    Audit reloaded = auditRepo.findById(audit.getId()).orElseThrow();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(List.of(reloaded));
    assertThat(assignedEmps).hasSize(2);
    List<AssignedVariable> assignedVars = assignedVarRepo.findByAuditIn(List.of(reloaded));
    assertThat(assignedVars).hasSize(1);
    assertThat(assignedVars.get(0).getVariable().getId()).isEqualTo(var1.getId());
  }

  @Test
  void testAssignFailsWhenSelectedVendorHasNoEmployee() throws Exception {
    String pmToken = getPmToken();

    Vendor vendor1 =
        vendorRepo.save(new Vendor(null, "Vendor 1 With Emp", List.of()));
    Vendor vendor2 =
        vendorRepo.save(new Vendor(null, "Vendor 2 Without Emp", List.of()));
    Variable var1 =
        variableRepo.save(new Variable(null, "Var For Vendor 1", "9988776699", vendor1));

    Audit sampleAudit = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sampleAudit.getStore());
    audit.setScheduledDate(LocalDate.now().plusDays(10));
    audit = auditRepo.save(audit);

    Map<String, Object> assignPayload =
        Map.of(
            "ids", List.of(audit.getId()),
            "auditIds", List.of(audit.getId()),
            "vendorIds", List.of(vendor1.getId(), vendor2.getId()),
            "variableIds", List.of(var1.getId()),
            "timeFrom", "09:00",
            "timeTo", "18:00");

    mockMvc
        .perform(
            put("/api/audits/scheduled/bulk-assign")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String response = result.getResponse().getContentAsString();
          assertThat(response).contains("Please select at least one employee for each selected vendor.");
        });
  }
}
