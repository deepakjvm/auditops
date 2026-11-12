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

    // 4. Vendor without variables (vendors not self-assigned if no agent provided)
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
}
