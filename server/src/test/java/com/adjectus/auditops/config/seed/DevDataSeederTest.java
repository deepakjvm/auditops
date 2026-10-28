package com.adjectus.auditops.config.seed;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditQcMedia;
import com.adjectus.auditops.audit.AuditQcMediaRepository;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditSelfie;
import com.adjectus.auditops.audit.AuditSelfieRepository;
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
  @Autowired private AuditRepository auditRepo;
  @Autowired private AuditSelfieRepository auditSelfieRepo;
  @Autowired private AuditQcMediaRepository auditQcMediaRepo;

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

    // 4. Verify Vendor Agent record
    Variable var = variableRepo.findByEmailIgnoreCase("deepak.var@adjectus.com").orElse(null);
    assertNotNull(var, "Developer vendor agent record must exist");
    assertEquals("Deepak Chauhan", var.getName());
    assertEquals("9014816328", var.getPhoneNum());
    assertEquals("ROLE_AUDITOR", var.getRole());
    assertNotNull(var.getVendor(), "Developer vendor agent must have a vendor assigned");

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

    // 8. Test login for Vendor Agent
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

    // 9. Verify real company people are NOT seeded in dev, only dev and fake users exist
    assertTrue(
        businessHeadRepo.findByEmailIgnoreCase("businesshead@adjectus.com").isEmpty(),
        "Demo Business Head must not exist in dev");
    assertTrue(
        businessHeadRepo.findByEmailIgnoreCase("bh1@example.com").isEmpty(),
        "Company Business Head (Demo Business Head 1) must NOT exist in dev");
    assertEquals(1, businessHeadRepo.count(), "Only dev Business Head must exist in dev");

    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm@adjectus.com").isEmpty(),
        "Demo PM must not exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm3@example.com").isEmpty(),
        "Company PM (Demo PM 3) must NOT exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("bh2@example.com").isEmpty(),
        "Company PM (Demo Business Head 2) must NOT exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm1@example.com").isEmpty(),
        "Company PM (Demo PM 1) must NOT exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm2@example.com").isEmpty(),
        "Company PM (Demo PM 2) must NOT exist in dev");
    assertTrue(
        projectMgrRepo.findByEmailIgnoreCase("pm4@example.com").isEmpty(),
        "Company PM (Demo PM 4) must NOT exist in dev");

    // Verify 3 fake PMs exist
    assertTrue(projectMgrRepo.findByEmailIgnoreCase("rohan.v@adjectus.com").isPresent(), "Fake PM Rohan must exist");
    assertTrue(projectMgrRepo.findByEmailIgnoreCase("priya.s@adjectus.com").isPresent(), "Fake PM Priya must exist");
    assertTrue(projectMgrRepo.findByEmailIgnoreCase("amit.p@adjectus.com").isPresent(), "Fake PM Amit must exist");
    assertTrue(projectMgrRepo.findByEmailIgnoreCase("amit.p@adjectus.com").get().getIsOyo(), "Fake PM Amit must be Oyo PM in dev");
    assertEquals(5, projectMgrRepo.count(), "Exactly 5 PMs (1 dev, 1 auth test, 3 fake) must exist in dev");

    // Verify internal auditors: 1 dev + 14 fake = 15 total, no real auditors
    assertTrue(employeeRepo.count() >= 15, "At least 15 internal auditors (1 dev + 14 fake) must exist in dev");
    assertTrue(employeeRepo.findByEmailIgnoreCase("auditor1@example.com").isEmpty(), "Real auditor Manoj must NOT exist in dev");
    assertTrue(employeeRepo.findByEmailIgnoreCase("auditor2@example.com").isEmpty(), "Real auditor Basid must NOT exist in dev");
    assertTrue(employeeRepo.findByEmailIgnoreCase("aarav.s@adjectus.com").isPresent(), "Fake auditor Aarav must exist in dev");

    // 10. Verify proformas are assigned to dev PM and fake PMs, but NOT manualTestPm
    List<ProformaInvoice> proformas = proformaRepo.findAll();
    assertFalse(proformas.isEmpty(), "Proformas must exist");
    assertTrue(
        proformas.stream()
            .anyMatch(
                p ->
                    p.getProjectManager() != null
                        && "deepak.pm@adjectus.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail())),
        "Developer PM must have proformas in dev");

    assertTrue(
        proformas.stream()
            .anyMatch(
                p ->
                    p.getProjectManager() != null
                        && "rohan.v@adjectus.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail())),
        "Fake PM Rohan must have proformas in dev");

    assertTrue(
        proformas.stream()
            .noneMatch(
                p ->
                    p.getProjectManager() != null
                        && "deepak.chauhan@adjectus.com"
                            .equalsIgnoreCase(p.getProjectManager().getEmail())),
        "Manual test PM must NOT have proformas (kept separate for auth flow)");
  }

  @Test
  void testInReviewAuditsSeeded() {
    List<Audit> inReviewAudits =
        auditRepo.findAll().stream()
            .filter(
                a ->
                    a.getCompleted() != null
                        && "IN_REVIEW".equalsIgnoreCase(a.getCompleted().getStatus()))
            .toList();

    assertFalse(inReviewAudits.isEmpty(), "In-review audits must be seeded in dev profile");
    assertTrue(inReviewAudits.size() >= 10, "At least 10 in-review audits should be seeded");

    // Verify developer PM has in-review audits
    assertTrue(
        inReviewAudits.stream()
            .anyMatch(
                a ->
                    a.getProforma() != null
                        && a.getProforma().getProjectManager() != null
                        && "deepak.pm@adjectus.com"
                            .equalsIgnoreCase(a.getProforma().getProjectManager().getEmail())),
        "Developer PM must have in-review audits");

    // Verify sample selfies and QC media exist for in-review audit
    Audit sampleInReview = inReviewAudits.get(0);
    assertNotNull(sampleInReview.getCompleted());
    assertEquals("IN_REVIEW", sampleInReview.getCompleted().getStatus());

    List<AuditSelfie> selfies = auditSelfieRepo.findByAuditOrderByCreatedAtAsc(sampleInReview);
    assertFalse(selfies.isEmpty(), "Sample in-review audit must have selfies seeded");
    assertTrue(selfies.stream().anyMatch(s -> "CHECKIN".equalsIgnoreCase(s.getType())));
    assertTrue(selfies.stream().anyMatch(s -> "CHECKOUT".equalsIgnoreCase(s.getType())));

    List<AuditQcMedia> qcMedia = auditQcMediaRepo.findByAuditOrderByCreatedAtAsc(sampleInReview);
    assertFalse(qcMedia.isEmpty(), "Sample in-review audit must have QC media seeded");
  }
}
