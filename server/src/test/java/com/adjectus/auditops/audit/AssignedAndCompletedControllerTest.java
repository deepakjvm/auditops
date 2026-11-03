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
  @Autowired private AssignedVarRepository assignedVarRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private FreelancerRepository freelancerRepo;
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
                    objectMapper.writeValueAsString(
                        Map.of(
                            "scheduledDate",
                            newDate.toString(),
                            "reason",
                            "Store requested different date"))))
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

    // Audit 1: assigned to emp1, scheduled on 2026-10-06 (different day from Oct 10)
    Audit audit1 = new Audit();
    audit1.setStore(sampleAudit.getStore());
    audit1.setScheduledDate(LocalDate.of(2026, 10, 6));
    audit1 = auditRepo.save(audit1);
    assignedEmpRepo.save(new AssignedEmployee(null, audit1, emp1));

    // Audit 2: assigned to emp2, scheduled on 2026-10-10 (same day as target audit 1)
    Audit audit2 = new Audit();
    audit2.setStore(sampleAudit.getStore());
    audit2.setScheduledDate(LocalDate.of(2026, 10, 10));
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

    // Query via ScheduledService directly - all employees are returned, emp2 is auditing that day
    List<InternalAuditor> freeEmployees = scheduledService.getFreeEmployees(targetIds, null);
    List<Long> freeEmpIds = freeEmployees.stream().map(InternalAuditor::getId).toList();

    final Long emp1Id = emp1.getId();
    final Long emp2Id = emp2.getId();
    assertThat(freeEmpIds).contains(emp1Id, emp2Id);
    InternalAuditor matchedEmp1 =
        freeEmployees.stream().filter(e -> e.getId().equals(emp1Id)).findFirst().orElseThrow();
    InternalAuditor matchedEmp2 =
        freeEmployees.stream().filter(e -> e.getId().equals(emp2Id)).findFirst().orElseThrow();
    assertThat(matchedEmp1.getAuditingThatDay()).isFalse();
    assertThat(matchedEmp2.getAuditingThatDay()).isTrue();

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

    assertThat(apiFreeEmpIds).contains(emp1Id, emp2Id);
    Map<String, Object> apiEmp1 =
        responseList.stream()
            .filter(m -> ((Number) m.get("id")).longValue() == emp1Id)
            .findFirst()
            .orElseThrow();
    Map<String, Object> apiEmp2 =
        responseList.stream()
            .filter(m -> ((Number) m.get("id")).longValue() == emp2Id)
            .findFirst()
            .orElseThrow();
    assertThat(apiEmp1.get("auditingThatDay")).isEqualTo(false);
    assertThat(apiEmp2.get("auditingThatDay")).isEqualTo(true);
  }

  @Test
  void testVariableAvailabilityWith4DayRuleAndEarliestDate() throws Exception {
    String pmToken = getPmToken();

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Test Vendor Availability", List.of()));
    Variable var1 = variableRepo.save(new Variable(null, "Var 4DaysBefore", "9999922221", vendor));
    Variable var2 = variableRepo.save(new Variable(null, "Var TooClose", "9999922222", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);

    // Audit 1: assigned to var1, scheduled on 2026-10-06 (not Oct 10)
    Audit audit1 = new Audit();
    audit1.setStore(sampleAudit.getStore());
    audit1.setScheduledDate(LocalDate.of(2026, 10, 6));
    audit1.setVendor(vendor);
    audit1 = auditRepo.save(audit1);
    assignedVarRepo.save(new AssignedVariable(null, audit1, var1));

    // Audit 2: assigned to var2, scheduled on 2026-10-10 (same day as target audit 1)
    Audit audit2 = new Audit();
    audit2.setStore(sampleAudit.getStore());
    audit2.setScheduledDate(LocalDate.of(2026, 10, 10));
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

    // Check service directly - all variables are returned, var2 has auditingThatDay true
    List<Variable> freeVariables =
        scheduledService.getFreeVariables(vendor.getId(), targetIds, null);
    List<Long> freeVarIds = freeVariables.stream().map(Variable::getId).toList();

    assertThat(freeVarIds).contains(var1.getId(), var2.getId());
    Variable matchedVar1 =
        freeVariables.stream().filter(v -> v.getId().equals(var1.getId())).findFirst().orElseThrow();
    Variable matchedVar2 =
        freeVariables.stream().filter(v -> v.getId().equals(var2.getId())).findFirst().orElseThrow();
    assertThat(matchedVar1.getAuditingThatDay()).isFalse();
    assertThat(matchedVar2.getAuditingThatDay()).isTrue();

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

    assertThat(apiFreeVarIds).contains(var1.getId(), var2.getId());
    Map<String, Object> apiVar1 =
        responseList.stream()
            .filter(m -> ((Number) m.get("id")).longValue() == var1.getId())
            .findFirst()
            .orElseThrow();
    Map<String, Object> apiVar2 =
        responseList.stream()
            .filter(m -> ((Number) m.get("id")).longValue() == var2.getId())
            .findFirst()
            .orElseThrow();
    assertThat(apiVar1.get("auditingThatDay")).isEqualTo(false);
    assertThat(apiVar2.get("auditingThatDay")).isEqualTo(true);
  }

  @Test
  void testVendorAvailabilityWithAvailableVariableCount() throws Exception {
    String pmToken = getPmToken();

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Test Vendor Var Count", List.of()));
    Variable var1 = variableRepo.save(new Variable(null, "Var 4DaysBefore 2", "9999944441", vendor));
    Variable var2 = variableRepo.save(new Variable(null, "Var TooClose 2", "9999944442", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);

    // Audit 1: assigned to var1, scheduled on 2026-10-06 (not Oct 10) -> free
    Audit audit1 = new Audit();
    audit1.setStore(sampleAudit.getStore());
    audit1.setScheduledDate(LocalDate.of(2026, 10, 6));
    audit1.setVendor(vendor);
    audit1 = auditRepo.save(audit1);
    assignedVarRepo.save(new AssignedVariable(null, audit1, var1));

    // Audit 2: assigned to var2, scheduled on 2026-10-10 (same day as target audit) -> busy on that day
    Audit audit2 = new Audit();
    audit2.setStore(sampleAudit.getStore());
    audit2.setScheduledDate(LocalDate.of(2026, 10, 10));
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

    InternalAuditor emp1 = createTestEmployee("Reassign Emp 1");
    InternalAuditor emp2 = createTestEmployee("Reassign Emp 2");

    Vendor vendor =
        vendorRepo.save(new Vendor(null, "Reassign Vendor Test", List.of()));
    Variable var1 =
        variableRepo.save(new Variable(null, "Reassign Var Test", "9988776654", vendor));

    Audit sampleAudit = auditRepo.findAll().get(0);
    Audit audit = new Audit();
    audit.setStore(sampleAudit.getStore());
    audit.setScheduledDate(LocalDate.now().plusDays(40));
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
    audit.setScheduledDate(LocalDate.now().plusDays(40));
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

    // Re-assign via PUT /api/audits/assigned/{id} adding emp2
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
            put("/api/audits/assigned/" + audit.getId())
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
            put("/api/audits/scheduled/" + audit.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String response = result.getResponse().getContentAsString();
          assertThat(response).contains("Please select at least one employee for each selected vendor.");
        });
  }

  private InternalAuditor createTestEmployee(String namePrefix) {
    String suffix = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    InternalAuditor emp = new InternalAuditor();
    emp.setName(namePrefix + " " + suffix);
    emp.setEmployeeCode("E" + suffix);
    emp.setEmail("emp." + suffix + "@adjectus.com");
    emp.setPhoneNum("9999" + suffix.substring(0, 6));
    emp.setLocation("Delhi NCR");
    emp.setRole("ROLE_AUDITOR");
    return employeeRepo.save(emp);
  }

  @Test
  void testMultipleAuditsSameDayNonOverlappingTimeSucceeds() throws Exception {
    String pmToken = getPmToken();
    InternalAuditor emp = createTestEmployee("Emp NonOverlap");
    Audit sample = auditRepo.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
        .findFirst()
        .orElseThrow();
    LocalDate testDate = LocalDate.now().plusDays(40);

    // Audit 1 on testDate from 09:00 to 13:00 assigned to emp
    Audit audit1 = new Audit();
    audit1.setStore(sample.getStore());
    audit1.setScheduledDate(testDate);
    audit1 = auditRepo.save(audit1);

    scheduledService.assignAuditors(
        audit1.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(),
        java.time.LocalTime.of(9, 0),
        java.time.LocalTime.of(13, 0));

    // Audit 2 on same testDate from 14:00 to 18:00 (non-overlapping) assigned to emp
    Audit audit2 = new Audit();
    audit2.setStore(sample.getStore());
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
            "timeFrom", "14:00",
            "timeTo", "18:00");

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + audit2.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isOk());

    // Both audits should be successfully assigned to emp
    assertThat(assignedEmpRepo.findByAudit(audit1)).hasSize(1);
    assertThat(assignedEmpRepo.findByAudit(audit2)).hasSize(1);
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
    audit1.setStore(sample.getStore());
    audit1.setScheduledDate(testDate);
    audit1 = auditRepo.save(audit1);

    scheduledService.assignAuditors(
        audit1.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(),
        java.time.LocalTime.of(9, 0),
        java.time.LocalTime.of(13, 0));

    // Audit 2 on same testDate from 12:00 to 15:00 (overlaps with 09:00-13:00)
    Audit audit2 = new Audit();
    audit2.setStore(sample.getStore());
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
            put("/api/audits/scheduled/" + audit2.getId())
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

  @Test
  void testNightShiftOverlappingNextMorningFails() throws Exception {
    String pmToken = getPmToken();
    InternalAuditor emp = createTestEmployee("Emp NightOverlap");
    Audit sample = auditRepo.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
        .findFirst()
        .orElseThrow();
    LocalDate date1 = LocalDate.now().plusDays(42);
    LocalDate date2 = date1.plusDays(1);

    // Audit 1 is night shift on date1: 22:00 to 06:00 (ends on date2 at 06:00)
    Audit audit1 = new Audit();
    audit1.setStore(sample.getStore());
    audit1.setScheduledDate(date1);
    audit1 = auditRepo.save(audit1);

    scheduledService.assignAuditors(
        audit1.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(),
        java.time.LocalTime.of(22, 0),
        java.time.LocalTime.of(6, 0));

    // Audit 2 on date2: 05:00 to 09:00 (overlaps with audit 1 between 05:00 and 06:00)
    Audit audit2 = new Audit();
    audit2.setStore(sample.getStore());
    audit2.setScheduledDate(date2);
    audit2 = auditRepo.save(audit2);

    Map<String, Object> assignPayload =
        Map.of(
            "ids", List.of(audit2.getId()),
            "auditIds", List.of(audit2.getId()),
            "employeeIds", List.of(emp.getId()),
            "vendorIds", List.of(),
            "variableIds", List.of(),
            "freelancerIds", List.of(),
            "timeFrom", "05:00",
            "timeTo", "09:00");

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + audit2.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String response = result.getResponse().getContentAsString();
          assertThat(response).contains("already has an audit assigned between 22:00 and 06:00");
          assertThat(response).contains(emp.getName());
        });
  }

  @Test
  void testNightShiftNonOverlappingNextDaySucceeds() throws Exception {
    String pmToken = getPmToken();
    InternalAuditor emp = createTestEmployee("Emp NightNonOverlap");
    Audit sample = auditRepo.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
        .findFirst()
        .orElseThrow();
    LocalDate date1 = LocalDate.now().plusDays(44);
    LocalDate date2 = date1.plusDays(1);

    // Audit 1 is night shift on date1: 22:00 to 06:00 (ends on date2 at 06:00)
    Audit audit1 = new Audit();
    audit1.setStore(sample.getStore());
    audit1.setScheduledDate(date1);
    audit1 = auditRepo.save(audit1);

    scheduledService.assignAuditors(
        audit1.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(),
        java.time.LocalTime.of(22, 0),
        java.time.LocalTime.of(6, 0));

    // Audit 2 on date2: 06:00 to 10:00 (back-to-back, does not overlap!)
    Audit audit2 = new Audit();
    audit2.setStore(sample.getStore());
    audit2.setScheduledDate(date2);
    audit2 = auditRepo.save(audit2);

    Map<String, Object> assignPayload =
        Map.of(
            "ids", List.of(audit2.getId()),
            "auditIds", List.of(audit2.getId()),
            "employeeIds", List.of(emp.getId()),
            "vendorIds", List.of(),
            "variableIds", List.of(),
            "freelancerIds", List.of(),
            "timeFrom", "06:00",
            "timeTo", "10:00");

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + audit2.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isOk());

    assertThat(assignedEmpRepo.findByAudit(audit2)).hasSize(1);
  }

  @Test
  void testFreelancerAvailabilityAndCollision() throws Exception {
    String pmToken = getPmToken();
    Freelancer fl = freelancerRepo.save(new Freelancer(null, "Test FL Collide", "9988112233", 1000, "City"));
    Audit sample = auditRepo.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
        .findFirst()
        .orElseThrow();
    LocalDate testDate = LocalDate.now().plusDays(12);

    // Target audit 1 on testDate
    Audit audit1 = new Audit();
    audit1.setStore(sample.getStore());
    audit1.setScheduledDate(testDate);
    audit1 = auditRepo.save(audit1);

    // Free freelancers query before assignment -> auditingThatDay is false
    List<Freelancer> flList1 = scheduledService.getFreeFreelancers(List.of(audit1.getId()), null);
    Freelancer flMatch1 = flList1.stream().filter(f -> f.getId().equals(fl.getId())).findFirst().orElseThrow();
    assertThat(flMatch1.getAuditingThatDay()).isFalse();

    // Assign fl to audit1
    scheduledService.assignAuditors(
        audit1.getId(),
        List.of(),
        List.of(),
        List.of(),
        List.of(fl.getId()),
        java.time.LocalTime.of(10, 0),
        java.time.LocalTime.of(14, 0));

    // Target audit 2 on testDate
    Audit audit2 = new Audit();
    audit2.setStore(sample.getStore());
    audit2.setScheduledDate(testDate);
    audit2 = auditRepo.save(audit2);

    // Free freelancers query for audit2 -> auditingThatDay is now true!
    List<Freelancer> flList2 = scheduledService.getFreeFreelancers(List.of(audit2.getId()), null);
    Freelancer flMatch2 = flList2.stream().filter(f -> f.getId().equals(fl.getId())).findFirst().orElseThrow();
    assertThat(flMatch2.getAuditingThatDay()).isTrue();

    // Try assigning fl to audit2 with colliding time (12:00 to 16:00) -> should fail 400
    Map<String, Object> assignPayload =
        Map.of(
            "ids", List.of(audit2.getId()),
            "auditIds", List.of(audit2.getId()),
            "employeeIds", List.of(),
            "vendorIds", List.of(),
            "variableIds", List.of(),
            "freelancerIds", List.of(fl.getId()),
            "timeFrom", "12:00",
            "timeTo", "16:00");

    mockMvc
        .perform(
            put("/api/audits/scheduled/" + audit2.getId())
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignPayload)))
        .andExpect(status().isBadRequest())
        .andExpect(result -> {
          String response = result.getResponse().getContentAsString();
          assertThat(response).contains("already has an audit assigned between 10:00 and 14:00");
          assertThat(response).contains(fl.getName());
        });
  }

  @Test
  void testAuditsListReturnsPopulatedAuditorColumns() throws Exception {
    String pmToken = getPmToken();
    String suffix = java.util.UUID.randomUUID().toString().substring(0, 6);
    InternalAuditor emp = new InternalAuditor();
    emp.setName("Emp AuditsList " + suffix);
    emp.setEmail("emp." + suffix + "@test.com");
    emp.setPhoneNum("99" + System.currentTimeMillis() % 100000000);
    emp.setEmployeeCode("E" + suffix);
    emp.setLocation("Delhi");
    emp = employeeRepo.save(emp);

    Freelancer fl = freelancerRepo.save(new Freelancer(null, "FL " + suffix, "88" + System.currentTimeMillis() % 100000000, 1000, "City"));
    Audit sample = auditRepo.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail()))
        .findFirst()
        .orElseThrow();

    // Create an assigned audit
    Audit assignedAudit = new Audit();
    assignedAudit.setStore(sample.getStore());
    assignedAudit.setProforma(sample.getProforma());
    assignedAudit.setScheduledDate(LocalDate.now().plusDays(85));
    assignedAudit = auditRepo.save(assignedAudit);

    scheduledService.assignAuditors(
        assignedAudit.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(fl.getId()),
        java.time.LocalTime.of(9, 0),
        java.time.LocalTime.of(17, 0));

    // Request GET /api/audits for this audit
    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("filter", "{\"id\":" + assignedAudit.getId() + "}"))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(array.isArray()).isTrue();
    assertThat(array.size()).isGreaterThanOrEqualTo(1);

    JsonNode auditNode = null;
    for (JsonNode n : array) {
      if (n.get("id").asLong() == assignedAudit.getId()) {
        auditNode = n;
        break;
      }
    }
    assertThat(auditNode).isNotNull();

    // Verify assignedEmps has employee with name
    JsonNode assignedEmps = auditNode.get("assignedEmps");
    assertThat(assignedEmps).isNotNull();
    assertThat(assignedEmps.isArray()).isTrue();
    assertThat(assignedEmps.size()).isEqualTo(1);
    assertThat(assignedEmps.get(0).get("employee").get("name").asText()).isEqualTo(emp.getName());

    // Verify assignedFreelancers has freelancer with name
    JsonNode assignedFreelancers = auditNode.get("assignedFreelancers");
    assertThat(assignedFreelancers).isNotNull();
    assertThat(assignedFreelancers.isArray()).isTrue();
    assertThat(assignedFreelancers.size()).isEqualTo(1);
    assertThat(assignedFreelancers.get(0).get("freelancer").get("name").asText()).isEqualTo(fl.getName());

    // Verify internalEmployees list is populated
    JsonNode internalEmployees = auditNode.get("internalEmployees");
    assertThat(internalEmployees).isNotNull();
    assertThat(internalEmployees.isArray()).isTrue();
    assertThat(internalEmployees.get(0).asText()).isEqualTo(emp.getName());
  }
}
