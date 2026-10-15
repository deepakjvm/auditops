package com.adjectus.auditops.config.seed;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import com.adjectus.auditops.proforma.ProformaInvoice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class DevDataSeederTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private BusinessHeadRepository businessHeadRepo;
  @Autowired private ProjectMgrRepository projectMgrRepo;
  @Autowired private InternalAuditorRepository employeeRepo;
  @Autowired private VariableRepository variableRepo;
  @Autowired private com.adjectus.auditops.proforma.ProformaRepository proformaRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  @Test
  void testDeveloperRecordsSeededAndLogin() throws Exception {
    // 1. Verify Business Head record
    BusinessHead businessHead = businessHeadRepo.findByEmailIgnoreCase("deepak.bh@adjectus.com").orElse(null);
    assertNotNull(businessHead, "Developer business head record must exist");
    assertEquals("Deepak Chauhan", businessHead.getName());
    assertEquals("ROLE_BUSINESS_HEAD", businessHead.getRole());

    // 2. Verify Project Manager record
    ProjectManager pm = projectMgrRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElse(null);
    assertNotNull(pm, "Developer PM record must exist");
    assertEquals("Deepak Chauhan", pm.getName());
    assertEquals("ROLE_PROJECT_MANAGER", pm.getRole());

    // 2b. Verify manual test PM record (unassigned, password null)
    ProjectManager manualPm = projectMgrRepo.findByEmailIgnoreCase("deepak.chauhan@adjectus.com").orElse(null);
    assertNotNull(manualPm, "Manual test PM record must exist");
    assertEquals("Deepak Chauhan", manualPm.getName());
    assertEquals("ROLE_PROJECT_MANAGER", manualPm.getRole());
    assertNull(manualPm.getPassword(), "Manual test PM must have null password for password setup testing");

    // 3. Verify Internal Auditor (Employee) record
    InternalAuditor emp = employeeRepo.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElse(null);
    assertNotNull(emp, "Developer employee auditor record must exist");
    assertEquals("Deepak Chauhan", emp.getName());
    assertEquals("ADJ0697", emp.getEmployeeCode());
    assertEquals("9014816328", emp.getPhoneNum());
    assertEquals("ROLE_AUDITOR", emp.getRole());
    assertEquals("Delhi NCR", emp.getLocation());

    // 4. Verify Variable Auditor record
    Variable var = variableRepo.findByEmailIgnoreCase("deepak.var@adjectus.com").orElse(null);
    assertNotNull(var, "Developer variable auditor record must exist");
    assertEquals("Deepak Chauhan", var.getName());
    assertEquals("9014816328", var.getPhoneNum());
    assertEquals("ROLE_AUDITOR", var.getRole());
    assertNotNull(var.getVendor(), "Developer variable auditor must have a vendor assigned");

    // 5. Test login for Business Head
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", "deepak.bh@adjectus.com", "password", "password"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_BUSINESS_HEAD"))
        .andExpect(jsonPath("$.name").value("Deepak Chauhan"));

    // 5b. Test login for manual test PM returns passwordNotSet: true
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", "deepak.chauhan@adjectus.com", "password", "anyAttempt"))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.passwordNotSet").value(true));

    // 6. Test login for Project Manager
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", "deepak.pm@adjectus.com", "password", "password"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_PROJECT_MANAGER"))
        .andExpect(jsonPath("$.name").value("Deepak Chauhan"));

    // 7. Test login for Internal Auditor (Employee)
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", "deepak.emp@adjectus.com", "password", "password"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.auditorType").value("EMPLOYEE"))
        .andExpect(jsonPath("$.name").value("Deepak Chauhan"))
        .andExpect(jsonPath("$.phoneNum").value("9014816328"));

    // 8. Test login for Variable Auditor
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("email", "deepak.var@adjectus.com", "password", "password"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_AUDITOR"))
        .andExpect(jsonPath("$.auditorType").value("VARIABLE"))
        .andExpect(jsonPath("$.name").value("Deepak Chauhan"))
        .andExpect(jsonPath("$.phoneNum").value("9014816328"));

    // 9. Verify demo accounts are NOT seeded in DevDataSeeder, but company Business Head & PMs ARE seeded
    assertTrue(
        businessHeadRepo.findByEmailIgnoreCase("businesshead@adjectus.com").isEmpty(),
        "Demo Business Head must not exist in dev");
    assertTrue(
        businessHeadRepo.findByEmailIgnoreCase("bh1@example.com").isPresent(),
        "Company Business Head (Demo Business Head 1) must exist in dev");
    assertTrue(
        employeeRepo.findByEmailIgnoreCase("auditor.emp@adjectus.com").isEmpty(),
        "Demo Auditor must not exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm@adjectus.com").isEmpty(),
        "Demo PM must not exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm3@example.com").isPresent(),
        "Company PM (Demo PM 3) must exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("bh2@example.com").isPresent(),
        "Company PM (Demo Business Head 2) must exist in dev");

    // 10. Verify proformas are assigned to seeded PMs including Demo PM 3
    List<ProformaInvoice> proformas = proformaRepo.findAll();
    assertTrue(
        proformas.stream()
            .anyMatch(
                p ->
                    p.getProjectManager() != null
                        && "pm3@example.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail())),
        "Demo PM 3 must have proformas in dev");

    assertTrue(
        proformas.stream()
            .anyMatch(
                p ->
                    p.getProjectManager() != null
                        && "bh2@example.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail())),
        "Demo Business Head 2 must have proformas in dev");
  }
}
