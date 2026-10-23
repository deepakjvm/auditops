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
import org.springframework.web.context.WebApplicationContext;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class OngoingAuditInactivePreventionTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditRepository auditRepo;
  @Autowired private ProjectMgrRepository projectMgrRepo;
  @Autowired private ProformaRepository proformaRepo;
  @Autowired private InternalAuditorRepository internalAuditorRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private VendorRepository vendorRepo;
  @Autowired private FreelancerRepository freelancerRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private ClientRepository clientRepo;
  @Autowired private BrandRepository brandRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    cleanUp();
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  @org.junit.jupiter.api.AfterEach
  void tearDown() {
    cleanUp();
  }

  private void cleanUp() {
    projectMgrRepo.findByEmailIgnoreCase("ongoing.pm@adjectus.com").ifPresent(projectMgrRepo::delete);
    internalAuditorRepo.findByEmailIgnoreCase("ongoing.ia@adjectus.com").ifPresent(internalAuditorRepo::delete);
    freelancerRepo.findByEmail("ongoing.fl@adjectus.com").ifPresent(freelancerRepo::delete);
  }

  private String getBusinessHeadToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.bh@adjectus.com", "password", "password");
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

  private Audit findOngoingAudit() {
    return auditRepo.findAll().stream()
        .filter(a -> a.getCompleted() == null && a.getCancelled() == null)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("No ongoing audit found in dev database"));
  }

  @Test
  void testPmWithOngoingAuditsCannotBeMarkedInactive() throws Exception {
    String token = getBusinessHeadToken();

    ProjectManager pm = new ProjectManager();
    pm.setName("Test Ongoing Audits PM");
    pm.setEmail("ongoing.pm@adjectus.com");
    pm.setPhoneNum("9876543211");
    pm.setEmployeeCode("PM-ONG-1");
    pm.setRole("ROLE_PROJECT_MANAGER");
    pm.setActive(true);
    pm = projectMgrRepo.save(pm);

    Audit audit = findOngoingAudit();
    ProformaInvoice originalProforma = audit.getProforma();

    ProformaInvoice testPi = new ProformaInvoice();
    testPi.setProjectManager(pm);
    testPi.setAmount(50000);
    testPi.setGst(9000);
    testPi.setNumber("PI-ONG-" + System.currentTimeMillis());
    testPi.setCreationDate(LocalDate.now());
    testPi = proformaRepo.save(testPi);

    audit.setProforma(testPi);
    auditRepo.save(audit);

    try {
      // 1. Verify hasOngoingAudits is true
      mockMvc
          .perform(get("/api/project-managers/" + pm.getId()).header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.hasOngoingAudits").value(true));

      // 2. Attempting to mark inactive must fail with 400 Bad Request
      String updateInactive =
          """
          {
            "active": false
          }
          """;
      mockMvc
          .perform(
              put("/api/project-managers/" + pm.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(updateInactive))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("Cannot mark project manager inactive because they have created audits that are not completed."));

      // 3. Clear audit's proforma
      audit.setProforma(originalProforma);
      auditRepo.save(audit);

      // 4. Now marking inactive must succeed
      mockMvc
          .perform(
              put("/api/project-managers/" + pm.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(updateInactive))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(false));

      // 5. Marking active back must succeed
      mockMvc
          .perform(
              put("/api/project-managers/" + pm.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": true}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(true));
    } finally {
      audit.setProforma(originalProforma);
      auditRepo.save(audit);
      proformaRepo.delete(testPi);
      projectMgrRepo.delete(pm);
    }
  }

  @Test
  void testInternalAuditorWithOngoingAuditsCannotBeMarkedInactive() throws Exception {
    String token = getBusinessHeadToken();

    InternalAuditor ia = new InternalAuditor();
    ia.setName("Test Ongoing Audits IA");
    ia.setEmail("ongoing.ia@adjectus.com");
    ia.setPhoneNum("9876543212");
    ia.setEmployeeCode("IA-ONG-1");
    ia.setLocation("Delhi");
    ia.setRole("ROLE_AUDITOR");
    ia.setActive(true);
    ia = internalAuditorRepo.save(ia);

    Audit audit = findOngoingAudit();
    AssignedEmployee ae = assignedEmpRepo.save(new AssignedEmployee(null, audit, ia));

    try {
      // 1. Verify hasOngoingAudits is true
      mockMvc
          .perform(get("/api/internal-auditors/" + ia.getId()).header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.hasOngoingAudits").value(true));

      // 2. Attempting to mark inactive must fail with 400 Bad Request
      mockMvc
          .perform(
              put("/api/internal-auditors/" + ia.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("Cannot mark internal auditor inactive because they are assigned to ongoing audits."));

      // 3. Remove assignment
      assignedEmpRepo.delete(ae);

      // 4. Now marking inactive must succeed
      mockMvc
          .perform(
              put("/api/internal-auditors/" + ia.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(false));

      // 5. Marking active back must succeed
      mockMvc
          .perform(
              put("/api/internal-auditors/" + ia.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": true}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(true));
    } finally {
      assignedEmpRepo.delete(ae);
      internalAuditorRepo.delete(ia);
    }
  }

  @Test
  void testVendorWithOngoingAuditsCannotBeMarkedInactive() throws Exception {
    String token = getBusinessHeadToken();

    Vendor vendor = new Vendor();
    vendor.setName("Test Ongoing Audits Vendor");
    vendor.setPhoneNum("9876543213");
    vendor.setActive(true);
    vendor = vendorRepo.save(vendor);

    Audit audit = findOngoingAudit();
    Vendor originalVendor = audit.getVendor();
    audit.setVendor(vendor);
    auditRepo.save(audit);

    try {
      // 1. Verify hasOngoingAudits is true
      mockMvc
          .perform(get("/api/vendors/" + vendor.getId()).header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.hasOngoingAudits").value(true));

      // 2. Attempting to mark inactive must fail with 400 Bad Request
      mockMvc
          .perform(
              put("/api/vendors/" + vendor.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("Cannot mark vendor inactive because they are assigned to ongoing audits."));

      // 3. Unlink vendor from audit
      audit.setVendor(originalVendor);
      auditRepo.save(audit);

      // 4. Now marking inactive must succeed
      mockMvc
          .perform(
              put("/api/vendors/" + vendor.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(false));

      // 5. Marking active back must succeed
      mockMvc
          .perform(
              put("/api/vendors/" + vendor.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": true}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(true));
    } finally {
      audit.setVendor(originalVendor);
      auditRepo.save(audit);
      vendorRepo.delete(vendor);
    }
  }

  @Test
  void testFreelancerWithOngoingAuditsCannotBeMarkedInactive() throws Exception {
    String token = getBusinessHeadToken();

    Freelancer fl = new Freelancer();
    fl.setName("Test Ongoing Audits Freelancer");
    fl.setEmail("ongoing.fl@adjectus.com");
    fl.setPhoneNum("9876543214");
    fl.setFee(2500);
    fl.setLocation("Bangalore");
    fl.setActive(true);
    fl = freelancerRepo.save(fl);

    Audit audit = findOngoingAudit();
    AssignedFreelancer af = assignedFreelancerRepo.save(new AssignedFreelancer(null, audit, fl));

    try {
      // 1. Verify hasOngoingAudits is true
      mockMvc
          .perform(get("/api/freelancers/" + fl.getId()).header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.hasOngoingAudits").value(true));

      // 2. Attempting to mark inactive must fail with 400 Bad Request
      mockMvc
          .perform(
              put("/api/freelancers/" + fl.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("Cannot mark freelancer inactive because they are assigned to ongoing audits."));

      // 3. Remove assignment
      assignedFreelancerRepo.delete(af);

      // 4. Now marking inactive must succeed
      mockMvc
          .perform(
              put("/api/freelancers/" + fl.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(false));

      // 5. Marking active back must succeed
      mockMvc
          .perform(
              put("/api/freelancers/" + fl.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": true}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(true));
    } finally {
      assignedFreelancerRepo.delete(af);
      freelancerRepo.delete(fl);
    }
  }

  @Test
  void testClientWithOngoingAuditsCannotBeMarkedInactive() throws Exception {
    String token = getBusinessHeadToken();

    Client client = new Client(null, "Test Ongoing Audits Client", "RBM Name", "9876543215");
    client.setActive(true);
    client = clientRepo.save(client);

    Audit audit = findOngoingAudit();
    Brand brand = audit.getStore().getBrand();
    Client originalClient = brand.getClient();

    brand.setClient(client);
    brandRepo.save(brand);

    try {
      // 1. Verify hasOngoingAudits is true
      mockMvc
          .perform(get("/api/clients/" + client.getId()).header("Authorization", "Bearer " + token))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.hasOngoingAudits").value(true));

      // 2. Attempting to mark inactive must fail with 400 Bad Request
      mockMvc
          .perform(
              put("/api/clients/" + client.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("Cannot mark client inactive because they have audits that are not completed."));

      // 3. Restore brand's client
      brand.setClient(originalClient);
      brandRepo.save(brand);

      // 4. Now marking inactive must succeed
      mockMvc
          .perform(
              put("/api/clients/" + client.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": false}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(false));

      // 5. Marking active back must succeed
      mockMvc
          .perform(
              put("/api/clients/" + client.getId())
                  .header("Authorization", "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"active\": true}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(true));
    } finally {
      brand.setClient(originalClient);
      brandRepo.save(brand);
      clientRepo.delete(client);
    }
  }
}
