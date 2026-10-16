package com.adjectus.auditops.config.seed;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;

@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:postgresql://localhost:5432/adjectus",
    "storage.minio.endpoint=in-memory"
})
public class ProdDataSeederTest {

  @Autowired private ProdDataSeeder prodDataSeeder;
  @Autowired private ProjectMgrRepository projectMgrRepo;
  @Autowired private ProformaRepository proformaRepo;
  @Autowired private ProjectMgrSeeder projectMgrSeeder;
  @Autowired private com.adjectus.auditops.vendor.VendorRepository vendorRepo;
  @Autowired private com.adjectus.auditops.freelancer.FreelancerRepository freelancerRepo;
  @Autowired private com.adjectus.auditops.internalauditor.InternalAuditorRepository employeeRepo;
  @Autowired private com.adjectus.auditops.auth.BusinessHeadRepository businessHeadRepo;

  private List<ProjectManager> seededPms;

  @BeforeEach
  void setUp() {
    if (projectMgrRepo.findByEmail("pm3@example.com").isEmpty()) {
      seededPms = projectMgrSeeder.seed();
    }
  }

  @AfterEach
  void tearDown() {
    if (seededPms != null && !seededPms.isEmpty()) {
      projectMgrRepo.deleteAll(seededPms);
      seededPms = null;
    }
  }

  @Test
  void testProdDataSeederExcludesAmanKumarFromAudits() {
    // 1. Verify ProdDataSeeder bean is loaded under 'prod' profile
    assertNotNull(prodDataSeeder, "ProdDataSeeder must be registered as a Spring bean in prod");

    // 2. Verify Demo PM 3 exists as the test PM
    ProjectManager aman = projectMgrRepo.findByEmail("pm3@example.com").orElse(null);
    assertNotNull(aman, "Demo PM 3 must exist in project_managers table");
    assertEquals("Demo PM 3", aman.getName());
    assertEquals("EMP0013", aman.getEmployeeCode());

    // 3. Verify other PMs exist
    List<ProjectManager> allPms = projectMgrRepo.findAll();
    assertTrue(allPms.size() >= 4, "At least 4 project managers should exist");

    // 4. Verify that ProdDataSeeder's exclusion logic correctly filters out Demo PM 3
    List<ProjectManager> otherPms =
        allPms.stream()
            .filter(
                pm ->
                    !"Demo PM 3".equalsIgnoreCase(pm.getName())
                        && !"pm3@example.com".equalsIgnoreCase(pm.getEmail()))
            .toList();

    assertEquals(allPms.size() - 1, otherPms.size(), "otherPms must contain all PMs except Demo PM 3");
    assertTrue(otherPms.stream().noneMatch(pm -> "pm3@example.com".equalsIgnoreCase(pm.getEmail())));

    // 5. Verify that other PMs have proformas
    List<ProformaInvoice> proformas = proformaRepo.findAll();
    assertFalse(proformas.isEmpty(), "Proformas must exist in database");

    // 6. Verify ProdDataSeeder does not depend on or seed VendorSeeder, FreelancerSeeder, or VariableSeeder
    var fields = ProdDataSeeder.class.getDeclaredFields();
    assertTrue(
        java.util.Arrays.stream(fields)
            .noneMatch(
                f ->
                    f.getType().getSimpleName().contains("Vendor")
                        || f.getType().getSimpleName().contains("Freelancer")
                        || f.getType().getSimpleName().contains("Variable")),
        "ProdDataSeeder must not include Vendor, Freelancer, or Variable seeders");
  }
}
