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

  private static final List<String> REAL_PM_EMAILS =
      List.of(
          "bh2@example.com",
          "pm1@example.com",
          "pm2@example.com",
          "pm3@example.com",
          "pm4@example.com");

  @BeforeEach
  void setUp() {
    for (String email : REAL_PM_EMAILS) {
      projectMgrRepo.findByEmailIgnoreCase(email).ifPresent(projectMgrRepo::delete);
    }
    seededPms = projectMgrSeeder.seed();
  }

  @AfterEach
  void tearDown() {
    if (seededPms != null && !seededPms.isEmpty()) {
      projectMgrRepo.deleteAll(seededPms);
      seededPms = null;
    }
    for (String email : REAL_PM_EMAILS) {
      projectMgrRepo.findByEmailIgnoreCase(email).ifPresent(projectMgrRepo::delete);
    }
  }

  @Test
  void testProdDataSeederSeedsPersonnelAndMasterDataOnlyWithoutAuditsOrClients() {
    // 1. Verify ProdDataSeeder bean is loaded under 'prod' profile
    assertNotNull(prodDataSeeder, "ProdDataSeeder must be registered as a Spring bean in prod");

    // 2. Verify all 4 real PMs exist, including Demo PM 3 without special treatment
    List<ProjectManager> allPms = projectMgrRepo.findAll();
    assertTrue(allPms.size() >= 4, "At least 4 project managers should exist");
    ProjectManager aman = projectMgrRepo.findByEmail("pm3@example.com").orElse(null);
    assertNotNull(aman, "Demo PM 3 must exist in project_managers table as a standard PM");
    assertEquals("Demo PM 3", aman.getName());
    assertEquals("EMP0013", aman.getEmployeeCode());
    assertFalse(aman.getIsOyo(), "Demo PM 3 must have isOyo = false");

    ProjectManager prashant = projectMgrRepo.findByEmail("pm4@example.com").orElse(null);
    assertNotNull(prashant, "Demo PM 4 must exist in project_managers table as the Oyo PM");
    assertEquals("Demo PM 4", prashant.getName());
    assertEquals("EMP0014", prashant.getEmployeeCode());
    assertTrue(prashant.getIsOyo(), "Demo PM 4 must have isOyo = true in prod");

    // 3. Verify ProdDataSeeder does NOT depend on audit, client, proforma, store, brand, or vendor seeders
    var fields = ProdDataSeeder.class.getDeclaredFields();
    List<String> prohibitedSeederTypes = List.of(
        "AuditSeeder",
        "ProformaSeeder",
        "ClientSeeder",
        "BrandSeeder",
        "StoreSeeder",
        "CompletedSeeder",
        "CancelledSeeder",
        "AssignedEmpSeeder",
        "BillingSeeder",
        "VendorSeeder",
        "FreelancerSeeder",
        "VariableSeeder",
        "NotificationSeeder"
    );

    for (String prohibited : prohibitedSeederTypes) {
      assertTrue(
          java.util.Arrays.stream(fields)
              .noneMatch(f -> f.getType().getSimpleName().equals(prohibited)),
          "ProdDataSeeder must NOT contain field of type: " + prohibited);
    }

    // 4. Verify ProdDataSeeder only retains master & personnel seeders
    List<String> allowedFieldTypes = List.of(
        "BusinessHeadSeeder",
        "CitySeeder",
        "StoreTypeSeeder",
        "InternalAuditorSeeder",
        "ProjectMgrSeeder",
        "ProjectMgrRepository"
    );

    for (var field : fields) {
      assertTrue(
          allowedFieldTypes.contains(field.getType().getSimpleName()),
          "ProdDataSeeder contains unexpected field: " + field.getType().getSimpleName());
    }
  }
}
