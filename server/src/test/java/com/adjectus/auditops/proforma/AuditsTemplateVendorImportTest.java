package com.adjectus.auditops.proforma;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedVendor;
import com.adjectus.auditops.audit.AssignedVendorRepository;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVarRepository;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedFreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class AuditsTemplateVendorImportTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private VendorRepository vendorRepository;
  @Autowired private VariableRepository variableRepository;
  @Autowired private FreelancerRepository freelancerRepository;
  @Autowired private ProformaService proformaService;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private AssignedVendorRepository assignedVendorRepo;
  @Autowired private AssignedVarRepository assignedVarRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private InternalAuditorRepository internalAuditorRepository;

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
  void testGenerateAuditsTemplateHeaders() throws Exception {
    byte[] templateBytes = proformaService.generateAuditsTemplate();
    assertThat(templateBytes).isNotEmpty();

    try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(templateBytes))) {
      Sheet sheet = workbook.getSheet("Audits");
      assertThat(sheet).isNotNull();

      Row headerRow = sheet.getRow(0);
      assertThat(headerRow).isNotNull();

      List<String> headers = new java.util.ArrayList<>();
      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell cell = headerRow.getCell(i);
        if (cell != null) {
          headers.add(cell.getStringCellValue());
        }
      }

      assertThat(headers).contains(
          "Vendor",
          "Vendor Phone No.s",
          "Vendor Day Fee",
          "Vendor Night Fee",
          "Vendor Agents",
          "Vendor Agent Phone No.s",
          "Freelancers",
          "Freelancers Phone No.s",
          "Freelancers Fee",
          "Note"
      );
      assertThat(headers).hasSize(28);
      assertThat(headers).doesNotContain("Client*", "RBM", "RBM No.", "Commercial*");
      assertThat(headers.indexOf("Shift*")).isLessThan(headers.indexOf("From Time"));
      assertThat(headers.indexOf("Type (Warehouse, Store, ...)*")).isGreaterThan(headers.indexOf("Address"));
      assertThat(headers.get(headers.size() - 1)).isEqualTo("Note");
    }
  }

@Test
  void testDirectCreationOfNewVendorFreelancerAndSingleVendorAgent() throws Exception {
    String pmToken = getPmToken();

    long vendorCountBefore = vendorRepository.count();
    long varCountBefore = variableRepository.count();
    long flCountBefore = freelancerRepository.count();

    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row headerRow = sheet.createRow(0);
      String[] headers = {
        "Client*", "RBM", "RBM No.", "PI No.*", "PI Amount",
        "Type (Warehouse, Store, ...)*", "Brand*", "City*", "Shift*",
        "Party name", "Store Code", "Phone", "Email", "Super/Sub-stockist (Warehouse)",
        "Address", "SOH", "Stock Value", "Scheduled Date", "From Time", "To Time",
        "Internal Team", "Vendor", "Vendor Phone No.s", "Vendor Fee",
        "Vendor Agents", "Vendor Agent Phone No.s", "Freelancers", "Freelancers Phone No.s", "Freelancers Fee"
      };
      for (int i = 0; i < headers.length; i++) {
        headerRow.createCell(i).setCellValue(headers[i]);
      }

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Test Client");
      row.createCell(3).setCellValue("PI-DIRECT-NEW-01");
      row.createCell(4).setCellValue("6000");
      row.createCell(5).setCellValue("Retail");
      row.createCell(6).setCellValue("Test Brand");
      row.createCell(7).setCellValue("New Delhi");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue("Store Direct New");
      row.createCell(10).setCellValue("SC-DIR-NEW-01");
      row.createCell(17).setCellValue(LocalDate.now().plusDays(3).toString());

      // Single new vendor
      row.createCell(21).setCellValue("Brand New Prime Vendor");
      row.createCell(22).setCellValue("9888812345");
      row.createCell(23).setCellValue("1800");

      // New vendor agent (associated with the single new vendor)
      row.createCell(24).setCellValue("Agent Of Prime Vendor");
      row.createCell(25).setCellValue("9888867890");

      // New freelancer
      row.createCell(26).setCellValue("Brand New Independent Freelancer");
      row.createCell(27).setCellValue("9777712345");
      row.createCell(28).setCellValue("950");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      byte[] bytes = baos.toByteArray();

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

      MvcResult valResult =
          mockMvc
              .perform(
                  multipart("/api/audits/validate-import")
                      .file(file)
                      .header("Authorization", "Bearer " + pmToken))
              .andExpect(status().isOk())
              .andReturn();

      String json = valResult.getResponse().getContentAsString();
      assertThat(json).contains("\"valid\":true");

      MockMultipartFile piDoc =
          new MockMultipartFile(
              "piDoc_PIDIRECTNEW01", "invoice.pdf", "application/pdf", "Dummy PDF".getBytes());

      mockMvc
          .perform(
              multipart("/api/audits/import")
                  .file(file)
                  .file(piDoc)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk());

      // Verify new vendor created in DB
      long vendorCountAfter = vendorRepository.count();
      assertThat(vendorCountAfter).isEqualTo(vendorCountBefore + 1);
      Vendor createdVendor =
          vendorRepository.findAll().stream()
              .filter(v -> "Brand New Prime Vendor".equals(v.getName()))
              .findFirst()
              .orElse(null);
      assertThat(createdVendor).isNotNull();
      assertThat(createdVendor.getPhoneNum()).isEqualTo("9888812345");
      assertThat(createdVendor.getFee()).isEqualTo(1800);
      assertThat(createdVendor.getActive()).isTrue();
      assertThat(createdVendor.getCreatedByName()).isEqualTo("Deepak Chauhan");

      // Verify new agent created and linked to the new vendor
      long varCountAfter = variableRepository.count();
      assertThat(varCountAfter).isEqualTo(varCountBefore + 1);
      Variable createdVar =
          variableRepository.findAll().stream()
              .filter(v -> "Agent Of Prime Vendor".equals(v.getName()))
              .findFirst()
              .orElse(null);
      assertThat(createdVar).isNotNull();
      assertThat(createdVar.getPhoneNum()).isEqualTo("9888867890");
      assertThat(createdVar.getVendor()).isNotNull();
      assertThat(createdVar.getVendor().getId()).isEqualTo(createdVendor.getId());

      // Verify new freelancer created in DB
      long flCountAfter = freelancerRepository.count();
      assertThat(flCountAfter).isEqualTo(flCountBefore + 1);
      Freelancer createdFl =
          freelancerRepository.findAll().stream()
              .filter(f -> "Brand New Independent Freelancer".equals(f.getName()))
              .findFirst()
              .orElse(null);
      assertThat(createdFl).isNotNull();
      assertThat(createdFl.getPhoneNum()).isEqualTo("9777712345");
      assertThat(createdFl.getFee()).isEqualTo(950);
      assertThat(createdFl.getActive()).isTrue();
      assertThat(createdFl.getLocation()).isEqualTo("New Delhi");
      assertThat(createdFl.getCreatedByName()).isEqualTo("Deepak Chauhan");

      // Verify audit created in DB with createdAt = LocalDate.now()
      Audit createdAudit =
          auditRepository.findAll().stream()
              .filter(a -> a.getStore() != null && "SC-DIR-NEW-01".equals(a.getStore().getCode()))
              .findFirst()
              .orElse(null);
      assertThat(createdAudit).isNotNull();
      assertThat(createdAudit.getCreatedAt()).isEqualTo(LocalDate.now());
    }
  }

  @Test
  void testExportUpdateTemplateWithCommaSeparatedTeam() throws Exception {
    String pmToken = getPmToken();

    // 1. Pick an existing audit or create one
    List<Audit> allAudits = auditRepository.findAll();
    assertThat(allAudits).isNotEmpty();
    Audit audit = allAudits.get(0);

    // 2. Assign 2 internal auditors
    List<InternalAuditor> allAuditors = internalAuditorRepository.findAll();
    if (allAuditors.size() >= 2) {
      assignedEmpRepo.deleteByAudit(audit);
      assignedEmpRepo.save(new AssignedEmployee(null, audit, allAuditors.get(0)));
      assignedEmpRepo.save(new AssignedEmployee(null, audit, allAuditors.get(1)));
    }

    // 3. Assign 2 vendors
    Vendor v1 = new Vendor();
    v1.setName("Test Bulk Vendor 1");
    v1.setPhoneNum("9811100001");
    v1.setFee(1500);
    v1 = vendorRepository.save(v1);

    Vendor v2 = new Vendor();
    v2.setName("Test Bulk Vendor 2");
    v2.setPhoneNum("9811100002");
    v2.setFee(2500);
    v2 = vendorRepository.save(v2);
    assignedVendorRepo.deleteByAudit(audit);
    assignedVendorRepo.save(new AssignedVendor(null, audit, v1, 1500));
    assignedVendorRepo.save(new AssignedVendor(null, audit, v2, 2500));

    // 4. Assign 2 vendor agents
    Variable var1 = variableRepository.save(new Variable(null, "Test Bulk Agent 1", "9822200001", v1));
    Variable var2 = variableRepository.save(new Variable(null, "Test Bulk Agent 2", "9822200002", v2));
    assignedVarRepo.deleteByAudit(audit);
    assignedVarRepo.save(new AssignedVariable(null, audit, var1));
    assignedVarRepo.save(new AssignedVariable(null, audit, var2));

    // 5. Assign 2 freelancers
    Freelancer fl1 = freelancerRepository.save(new Freelancer(null, "Test Bulk Freelancer 1", "9833300001", 1200, "Delhi"));
    Freelancer fl2 = freelancerRepository.save(new Freelancer(null, "Test Bulk Freelancer 2", "9833300002", 1800, "Mumbai"));
    assignedFreelancerRepo.deleteByAudit(audit);
    assignedFreelancerRepo.save(new AssignedFreelancer(null, audit, fl1, null, null, null, null, 1200));
    assignedFreelancerRepo.save(new AssignedFreelancer(null, audit, fl2, null, null, null, null, 1800));

    // 6. Call /api/audits/export-update-template?ids={audit.getId()}
    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/export-update-template?ids=" + audit.getId())
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    byte[] content = result.getResponse().getContentAsByteArray();
    assertThat(content).isNotEmpty();

    // 7. Verify Excel cells
    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(content))) {
      Sheet sheet = wb.getSheet("Audit Updates");
      assertThat(sheet).isNotNull();
      Row row = sheet.getRow(1);
      assertThat(row).isNotNull();

      // Col 18: Internal Team
      if (allAuditors.size() >= 2) {
        String teamStr = row.getCell(18).getStringCellValue();
        assertThat(teamStr).contains(allAuditors.get(0).getName());
        assertThat(teamStr).contains(allAuditors.get(1).getName());
        assertThat(teamStr).contains(", ");
      }

      // Col 19: Vendor
      String vendorStr = row.getCell(19).getStringCellValue();
      assertThat(vendorStr).contains("Test Bulk Vendor 1, Test Bulk Vendor 2");

      // Col 20: Vendor Phone
      String vendorPhoneStr = row.getCell(20).getStringCellValue();
      assertThat(vendorPhoneStr).contains("9811100001, 9811100002");

      // Col 21: Vendor Day Fee
      String vendorFeeStr = row.getCell(21).getStringCellValue();
      assertThat(vendorFeeStr).contains("1500, 2500");

      // Col 23: Vendor Agents
      String agentStr = row.getCell(23).getStringCellValue();
      assertThat(agentStr).contains("Test Bulk Agent 1, Test Bulk Agent 2");

      // Col 24: Vendor Agent Phone
      String agentPhoneStr = row.getCell(24).getStringCellValue();
      assertThat(agentPhoneStr).contains("9822200001, 9822200002");

      // Col 25: Freelancers
      String flStr = row.getCell(25).getStringCellValue();
      assertThat(flStr).contains("Test Bulk Freelancer 1, Test Bulk Freelancer 2");

      // Col 26: Freelancer Phone
      String flPhoneStr = row.getCell(26).getStringCellValue();
      assertThat(flPhoneStr).contains("9833300001, 9833300002");

      // Col 27: Freelancer Fee
      String flFeeStr = row.getCell(27).getStringCellValue();
      assertThat(flFeeStr).contains("1200, 1800");
    }
  }
}
