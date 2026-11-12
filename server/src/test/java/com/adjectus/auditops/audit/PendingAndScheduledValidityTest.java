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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.audit.dto.AssignAuditorsRequest;
import com.adjectus.auditops.audit.dto.PendingRequest;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class PendingAndScheduledValidityTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private VendorRepository vendorRepo;
  @Autowired private VariableRepository variableRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private AssignedVarRepository assignedVarRepo;
  @Autowired private com.adjectus.auditops.freelancer.FreelancerRepository freelancerRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private AssignedVendorRepository assignedVendorRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    return getPmToken("deepak.pm@adjectus.com");
  }

  private String getPmToken(String email) throws Exception {
    Map<String, String> request = Map.of("email", email, "password", "password");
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
  void testSetScheduledDateValidationCases() throws Exception {
    String token = getPmToken();

    // 1. scheduledDate == null
    mockMvc
        .perform(
            put("/api/audits/pending/1")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString()).contains("must not be null"));

    // 2. scheduledDate <= today
    PendingRequest pastReq =
        new PendingRequest(1L, null, null, null, LocalDate.now(), null, null, null, null, null);
    mockMvc
        .perform(
            put("/api/audits/pending/1")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pastReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("must be after the current date"));

    // 3. Non-existent audit
    PendingRequest futureReq =
        new PendingRequest(
            999999L, null, null, null, LocalDate.now().plusDays(5), null, null, null, null, null);
    mockMvc
        .perform(
            put("/api/audits/pending/999999")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(futureReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString()).contains("does not exist"));

    // 4. Cancelled audit cannot be scheduled
    Audit cancelledAudit =
        auditRepo.findAll().stream().filter(a -> a.getCancelled() != null).findFirst().orElse(null);
    assertThat(cancelledAudit).isNotNull();
    PendingRequest cancelSchedReq =
        new PendingRequest(
            cancelledAudit.getId(),
            null,
            null,
            null,
            LocalDate.now().plusDays(10),
            null,
            null,
            null,
            null,
            null);
    mockMvc
        .perform(
            put("/api/audits/pending/" + cancelledAudit.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cancelSchedReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot schedule a cancelled audit"));

    // 5. Valid scheduling on an unscheduled audit
    Audit pendingAudit =
        auditRepo.findAll().stream()
            .filter(a -> a.getScheduledDate() == null && a.getCancelled() == null && a.getCompleted() == null)
            .findFirst()
            .orElse(null);
    assertThat(pendingAudit).isNotNull();
    PendingRequest validReq =
        new PendingRequest(
            pendingAudit.getId(),
            null,
            null,
            null,
            LocalDate.now().plusDays(7),
            null,
            null,
            null,
            null,
            null);
    mockMvc
        .perform(
            put("/api/audits/pending/" + pendingAudit.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validReq)))
        .andExpect(status().isOk());
  }

  @Test
  void testAssignAuditorsValidationCases() throws Exception {
    String token = getPmToken();
    Long validEmpId = employeeRepo.findAll().get(0).getId();

    // 1. Audit not found
    AssignAuditorsRequest reqNotFound =
        new AssignAuditorsRequest(List.of(999999L), List.of(validEmpId), null, null);
    mockMvc
        .perform(
            put("/api/audits/scheduled/999999")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqNotFound)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result -> assertThat(result.getResponse().getContentAsString()).contains("not found"));

    // 2. Cancelled audit cannot be assigned
    Audit cancelledAudit =
        auditRepo.findAll().stream().filter(a -> a.getCancelled() != null).findFirst().orElse(null);
    assertThat(cancelledAudit).isNotNull();
    AssignAuditorsRequest reqCancel =
        new AssignAuditorsRequest(List.of(cancelledAudit.getId()), List.of(validEmpId), null, null);
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + cancelledAudit.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqCancel)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString()).contains("cancelled audit"));

    // 3. Neither employees nor vendor
    Audit validScheduled =
        auditRepo.findAll().stream()
            .filter(
                a ->
                    a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now())
                        && a.getCancelled() == null)
            .findFirst()
            .orElse(null);
    assertThat(validScheduled).isNotNull();

    AssignAuditorsRequest emptyReq =
        new AssignAuditorsRequest(List.of(validScheduled.getId()), List.of(), null, List.of());
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + validScheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(emptyReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Either internal employees or a vendor"));

    // 4. Vendor without variables
    Vendor vendor = vendorRepo.findAll().get(0);
    AssignAuditorsRequest vendorWithoutVar =
        new AssignAuditorsRequest(
            List.of(validScheduled.getId()), List.of(), vendor.getId(), List.of());
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + validScheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(vendorWithoutVar)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Please select a variable"));

    // 5. Variables without vendor
    AssignAuditorsRequest varWithoutVendor =
        new AssignAuditorsRequest(List.of(validScheduled.getId()), List.of(), null, List.of(1L));
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + validScheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(varWithoutVendor)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Please select a vendor"));

    // 6. Duplicate employee IDs in list are deduplicated without false "employee does not exist"
    // error
    InternalAuditor employee = employeeRepo.findAll().get(0);
    AssignAuditorsRequest dupEmpReq =
        new AssignAuditorsRequest(
            List.of(validScheduled.getId()),
            List.of(employee.getId(), employee.getId()),
            null,
            List.of());
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + validScheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dupEmpReq)))
        .andExpect(status().isOk());

    // 7. Both employees AND vendor with variables can be chosen simultaneously
    List<Variable> vendorVars = variableRepo.findByVendorId(vendor.getId());
    if (!vendorVars.isEmpty()) {
      AssignAuditorsRequest combinedReq =
          new AssignAuditorsRequest(
              List.of(validScheduled.getId()),
              List.of(employee.getId()),
              vendor.getId(),
              List.of(vendorVars.get(0).getId()));
      mockMvc
          .perform(
              put("/api/audits/scheduled/" + validScheduled.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(objectMapper.writeValueAsString(combinedReq)))
          .andExpect(status().isOk());
    }
  }

  @Test
  void testPendingAndScheduledBrandFilter() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/audits/pending")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    mockMvc
        .perform(
            get("/api/audits/pending/aggregates")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/scheduled")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    mockMvc
        .perform(
            get("/api/audits/scheduled/aggregates")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{\"brandId\":1}"))
        .andExpect(status().isOk());
  }

  @Test
  void testScheduledAuditsSeparationAndMissedTab() throws Exception {
    String token = getPmToken();

    // 1. Check missed count endpoint
    MvcResult missedCountResult =
        mockMvc
            .perform(
                get("/api/audits/scheduled/missedCount").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    long missedCount = Long.parseLong(missedCountResult.getResponse().getContentAsString());
    assertThat(missedCount).isGreaterThan(0);

    // 2. Scheduled overview (future scheduled audits only)
    MvcResult futureResult =
        mockMvc
            .perform(
                get("/api/audits/scheduled")
                    .header("Authorization", "Bearer " + token)
                    .param("range", "[0,24]")
                    .param("sort", "[\"scheduledDate\",\"ASC\"]")
                    .param("filter", "{}"))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();
    var futureNodes = objectMapper.readTree(futureResult.getResponse().getContentAsString());
    assertThat(futureNodes.isArray()).isTrue();
    for (var node : futureNodes) {
      if (node.hasNonNull("scheduledDate")) {
        LocalDate sDate = LocalDate.parse(node.get("scheduledDate").asText());
        assertThat(sDate).isAfter(LocalDate.now());
      }
    }

    // 3. Missed audits endpoint (?filter={"missed":true})
    MvcResult missedResult =
        mockMvc
            .perform(
                get("/api/audits/scheduled")
                    .header("Authorization", "Bearer " + token)
                    .param("range", "[0,24]")
                    .param("sort", "[\"scheduledDate\",\"DESC\"]")
                    .param("filter", "{\"missed\":true}"))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();
    var missedNodes = objectMapper.readTree(missedResult.getResponse().getContentAsString());
    assertThat(missedNodes.isArray()).isTrue();
    assertThat(missedNodes.size()).isGreaterThan(0);
    for (var node : missedNodes) {
      if (node.hasNonNull("scheduledDate")) {
        LocalDate sDate = LocalDate.parse(node.get("scheduledDate").asText());
        assertThat(sDate).isBeforeOrEqualTo(LocalDate.now());
      }
    }

    // 4. Attempting to assign auditors to a missed audit must fail
    long missedAuditId = missedNodes.get(0).get("id").asLong();
    InternalAuditor employee = employeeRepo.findAll().get(0);
    AssignAuditorsRequest assignReq =
        new AssignAuditorsRequest(List.of(missedAuditId), List.of(employee.getId()), null, null);
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + missedAuditId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains(
                        "Cannot assign auditors to an audit whose scheduled date has arrived or passed."));

    // 5. Grouped by client endpoint only returns future audits
    mockMvc
        .perform(
            get("/api/audits/scheduled/groupedByClient")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testAssignAuditorsWithFreelancersTimeWindowAndMultipleVendors() throws Exception {
    String token = getPmToken();

    Audit scheduled =
        auditRepo.findAll().stream()
            .filter(
                a ->
                    a.getScheduledDate() != null
                        && a.getScheduledDate().isAfter(LocalDate.now())
                        && a.getCancelled() == null
                        && a.getCompleted() == null
                        && assignedEmpRepo.findByAudit(a).isEmpty()
                        && assignedVarRepo.findByAudit(a).isEmpty())
            .findFirst()
            .orElse(null);
    assertThat(scheduled).isNotNull();
    scheduled.setScheduledDate(LocalDate.now().plusDays(50));
    auditRepo.save(scheduled);

    InternalAuditor dedicatedEmp = new InternalAuditor();
    dedicatedEmp.setName("Test Night Auditor " + System.currentTimeMillis());
    dedicatedEmp.setEmail("test.night." + System.currentTimeMillis() + "@adjectus.com");
    dedicatedEmp.setEmployeeCode("T" + (System.currentTimeMillis() % 1000000));
    dedicatedEmp.setPhoneNum("9876543210");
    dedicatedEmp.setLocation("Delhi NCR");
    dedicatedEmp.setPassword("password");
    dedicatedEmp.setRole("ROLE_AUDITOR");
    dedicatedEmp = employeeRepo.save(dedicatedEmp);

    // 1. Invalid time window (identical departure and arrival time) should fail with 400
    Map<String, Object> invalidTimeReq =
        Map.of(
            "employeeIds", List.of(dedicatedEmp.getId()),
            "timeFrom", "18:00",
            "timeTo", "18:00");
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + scheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidTimeReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Departure time cannot be the same as arrival time"));

    // 1b. Night shift time window (timeTo < timeFrom, departure next morning) is allowed and succeeds!
    Map<String, Object> nightShiftTimeReq =
        Map.of(
            "employeeIds", List.of(dedicatedEmp.getId()),
            "timeFrom", "18:00",
            "timeTo", "09:00");
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + scheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(nightShiftTimeReq)))
        .andExpect(status().isOk());

    Audit nightShiftAssigned = auditRepo.findById(scheduled.getId()).orElseThrow();
    assertThat(nightShiftAssigned.getTimeFrom()).isEqualTo(java.time.LocalTime.of(18, 0));
    assertThat(nightShiftAssigned.getTimeTo()).isEqualTo(java.time.LocalTime.of(9, 0));

    // 2. Assigning Freelancer and valid time window
    var freelancer =
        freelancerRepo.save(
            new Freelancer(
                null, "Test FL Ded " + System.currentTimeMillis(), "9811009988", 1200, "Delhi"));

    Map<String, Object> freelancerReq =
        Map.of(
            "freelancerIds", List.of(freelancer.getId()),
            "timeFrom", "09:30",
            "timeTo", "17:30");
    mockMvc
        .perform(
            put("/api/audits/scheduled/" + scheduled.getId())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(freelancerReq)))
        .andExpect(status().isOk());

    Audit assignedAudit = auditRepo.findById(scheduled.getId()).orElseThrow();
    assertThat(assignedAudit.getTimeFrom()).isEqualTo(java.time.LocalTime.of(9, 30));
    assertThat(assignedAudit.getTimeTo()).isEqualTo(java.time.LocalTime.of(17, 30));
    var assignedFls = assignedFreelancerRepo.findByAudit(assignedAudit);
    assertThat(assignedFls).hasSize(1);
    assertThat(assignedFls.get(0).getFreelancer().getId()).isEqualTo(freelancer.getId());

    // 3. Multi-vendor assignment
    var vendors = vendorRepo.findAll();
    if (vendors.size() >= 2) {
      Vendor v1 = vendors.get(0);
      Vendor v2 = vendors.get(1);
      Variable testVar1 =
          variableRepo.save(
              new Variable(null, "Test Var 1 " + System.currentTimeMillis(), "9999990001", v1));
      Variable testVar2 =
          variableRepo.save(
              new Variable(null, "Test Var 2 " + System.currentTimeMillis(), "9999990002", v2));

      Audit anotherScheduled =
          auditRepo.findAll().stream()
              .filter(
                  a ->
                      !a.getId().equals(scheduled.getId())
                          && a.getScheduledDate() != null
                          && a.getScheduledDate().isAfter(LocalDate.now())
                          && a.getCancelled() == null
                          && a.getCompleted() == null
                          && assignedEmpRepo.findByAudit(a).isEmpty()
                          && assignedVarRepo.findByAudit(a).isEmpty())
              .findFirst()
              .orElse(null);

      if (anotherScheduled != null) {
        anotherScheduled.setScheduledDate(LocalDate.now().plusDays(52));
        anotherScheduled = auditRepo.save(anotherScheduled);
        Map<String, Object> multiVendorReq =
            Map.of(
                "vendorIds", List.of(v1.getId(), v2.getId()),
                "variableIds", List.of(testVar1.getId(), testVar2.getId()),
                "timeFrom", "10:00",
                "timeTo", "18:00");

        mockMvc
            .perform(
                put("/api/audits/scheduled/" + anotherScheduled.getId())
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(multiVendorReq)))
            .andExpect(status().isOk());

        Audit multiAssigned = auditRepo.findById(anotherScheduled.getId()).orElseThrow();
        var assignedVendors = assignedVendorRepo.findByAudit(multiAssigned);
        assertThat(assignedVendors).hasSize(2);
        var assignedVariables = assignedVarRepo.findByAudit(multiAssigned);
        assertThat(assignedVariables).hasSize(2);
      }
    }
  }

  @Test
  void testUnscheduledAndUnassignedUrlAliases() throws Exception {
    String token = getPmToken();

    // Verify /api/audits/unscheduled
    mockMvc
        .perform(
            get("/api/audits/unscheduled")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    mockMvc
        .perform(
            get("/api/audits/unscheduled/aggregates")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/unscheduled/count")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Verify /api/audits/unassigned
    mockMvc
        .perform(
            get("/api/audits/unassigned")
                .header("Authorization", "Bearer " + token)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    mockMvc
        .perform(
            get("/api/audits/unassigned/aggregates")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/unassigned/missedCount")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/unassigned/count")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testPmCanUpdateAuditorsUpToTimeTo() throws Exception {
    String token = getPmToken();

    InternalAuditor dedicatedEmp = new InternalAuditor();
    dedicatedEmp.setName("Test PM Update Emp " + System.currentTimeMillis());
    dedicatedEmp.setEmail("test.pm.update." + System.currentTimeMillis() + "@adjectus.com");
    dedicatedEmp.setEmployeeCode("U" + (System.currentTimeMillis() % 1000000));
    dedicatedEmp.setPhoneNum("9876543211");
    dedicatedEmp.setLocation("Delhi NCR");
    dedicatedEmp.setPassword("password");
    dedicatedEmp.setRole("ROLE_AUDITOR");
    dedicatedEmp = employeeRepo.save(dedicatedEmp);

    var sampleStore = auditRepo.findAll().stream().map(Audit::getStore).filter(java.util.Objects::nonNull).findFirst().orElseThrow();

    // 1. Audit scheduled for TODAY, with timeFrom 1 hour ago, but timeTo 2 hours from now
    // PM MUST be allowed to assign/update auditors because timeTo has not arrived!
    Audit todayAudit = new Audit();
    todayAudit.setStore(sampleStore);
    todayAudit.setScheduledDate(LocalDate.now());
    todayAudit.setTimeFrom(java.time.LocalTime.now().minusHours(1).withNano(0));
    todayAudit.setTimeTo(java.time.LocalTime.now().plusHours(2).withNano(0));
    todayAudit = auditRepo.save(todayAudit);

    Map<String, Object> assignReq =
        Map.of("employeeIds", List.of(dedicatedEmp.getId()));

    mockMvc
        .perform(
            put("/api/audits/" + todayAudit.getId() + "/assign")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isOk());

    Audit updatedAudit = auditRepo.findById(todayAudit.getId()).orElseThrow();
    assertThat(updatedAudit.getStatus()).isIn("assigned", "running");

    // 2. Audit scheduled for TODAY, where timeTo has ALREADY passed (1 hour ago)
    // PM MUST NOT be allowed to assign/update auditors
    Audit passedAudit = new Audit();
    passedAudit.setStore(sampleStore);
    passedAudit.setScheduledDate(LocalDate.now());
    passedAudit.setTimeFrom(java.time.LocalTime.now().minusHours(3).withNano(0));
    passedAudit.setTimeTo(java.time.LocalTime.now().minusHours(1).withNano(0));
    passedAudit = auditRepo.save(passedAudit);

    mockMvc
        .perform(
            put("/api/audits/" + passedAudit.getId() + "/assign")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(assignReq)))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Cannot assign auditors to an audit whose scheduled date has arrived or passed."));

    assertThat(passedAudit.getStatus()).isEqualTo("missed");
  }

  @Test
  void testBulkAssignAndBulkSetAuditDateEndpointsRemoved() throws Exception {
    String token = getPmToken();
    var emp = employeeRepo.findAll().stream().findFirst().orElseThrow();

    Map<String, Object> req =
        Map.of(
            "auditIds", List.of(1L, 2L),
            "employeeIds", List.of(emp.getId()));

    // Verify /api/audits/scheduled/bulk-assign does not exist
    mockMvc
        .perform(
            put("/api/audits/scheduled/bulk-assign")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(404, 405));

    // Verify /api/audits/assigned/bulk-assign does not exist
    mockMvc
        .perform(
            put("/api/audits/assigned/bulk-assign")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(404, 405));

    // Verify /api/audits/bulk-assign does not exist
    mockMvc
        .perform(
            put("/api/audits/bulk-assign")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(404, 405));
  }

  @Test
  void testDeleteOnlyAllowedOnPendingAudits() throws Exception {
    String token = getPmToken();
    var sampleStore =
        auditRepo.findAll().stream()
            .map(Audit::getStore)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .orElseThrow();

    // 1. Create a pending audit (no scheduled date, not cancelled, not completed)
    Audit pendingAudit = new Audit();
    pendingAudit.setStore(sampleStore);
    pendingAudit = auditRepo.save(pendingAudit);

    assertThat(pendingAudit.getStatus()).isIn("pending", "unscheduled");

    // Deleting the pending audit should succeed
    mockMvc
        .perform(
            delete("/api/audits/" + pendingAudit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    assertThat(auditRepo.findById(pendingAudit.getId())).isEmpty();

    // 2. Create a scheduled audit
    Audit scheduledAudit = new Audit();
    scheduledAudit.setStore(sampleStore);
    scheduledAudit.setScheduledDate(LocalDate.now().plusDays(5));
    scheduledAudit = auditRepo.save(scheduledAudit);

    assertThat(scheduledAudit.getStatus()).isIn("scheduled", "unassigned");

    // Attempting to delete a scheduled audit should fail
    mockMvc
        .perform(
            delete("/api/audits/" + scheduledAudit.getId())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Only pending audits can be deleted"));

    // Attempting bulk delete on scheduled audit should also fail
    mockMvc
        .perform(
            delete("/api/audits")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("ids", List.of(scheduledAudit.getId())))))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Only pending audits can be deleted"));

    // Verify it still exists in the database
    assertThat(auditRepo.findById(scheduledAudit.getId())).isPresent();
  }
}
