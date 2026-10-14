package com.adjectus.auditops.config.seed;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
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
    BusinessHead businessHead = businessHeadRepo.findByEmailIgnoreCase("deepak.chauhan@adjectus.com").orElse(null);
    assertNotNull(businessHead, "Developer business head record must exist");
    assertEquals("Deepak Chauhan", businessHead.getName());
    assertEquals("ROLE_BUSINESS_HEAD", businessHead.getRole());

    // 2. Verify Project Manager record
    ProjectManager pm = projectMgrRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElse(null);
    assertNotNull(pm, "Developer PM record must exist");
    assertEquals("Deepak Chauhan", pm.getName());
    assertEquals("ROLE_PROJECT_MANAGER", pm.getRole());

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
                        Map.of("email", "deepak.chauhan@adjectus.com", "password", "password"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ROLE_BUSINESS_HEAD"))
        .andExpect(jsonPath("$.name").value("Deepak Chauhan"));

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

    // 9. Verify demo accounts are NOT seeded in DevDataSeeder
    assertTrue(
        businessHeadRepo.findByEmailIgnoreCase("businesshead@adjectus.com").isEmpty(),
        "Demo Business Head (Demo Business Head 1) must not exist in dev");
    assertTrue(
        employeeRepo.findByEmailIgnoreCase("auditor.emp@adjectus.com").isEmpty(),
        "Demo Auditor (Chandravati Malik) must not exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm@adjectus.com").isEmpty(),
        "Demo PM (Demo PM 3) must not exist in dev");
  }
}
