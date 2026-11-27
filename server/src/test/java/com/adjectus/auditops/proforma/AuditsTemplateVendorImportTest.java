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
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class AuditsTemplateVendorImportTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepository;
  @Autowired private BrandRepository brandRepository;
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
          "From Date*",
          "To Date",
          "From Time*",
          "To Time*",
          "Shift*",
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
      assertThat(headers).hasSize(29);
      assertThat(headers).doesNotContain("Client*", "RBM", "RBM No.", "Commercial*");
      assertThat(headers.indexOf("From Date*")).isLessThan(headers.indexOf("To Date"));
      assertThat(headers.indexOf("To Date")).isLessThan(headers.indexOf("From Time*"));
      assertThat(headers.indexOf("From Time*")).isLessThan(headers.indexOf("To Time*"));
      assertThat(headers.indexOf("To Time*")).isLessThan(headers.indexOf("Shift*"));
      assertThat(headers.indexOf("Type (Warehouse, Store, ...)*")).isGreaterThan(headers.indexOf("Address"));
      assertThat(headers.get(headers.size() - 1)).isEqualTo("Note");
    }
  }

@Test
  void testDirectCreationOfNewVendorFreelancerAndSingleVendorAgent() throws Exception {
    String pmToken = getPmToken();

    Client client =
        clientRepository
            .findByNameIgnoreCase("Test Client")
            .orElseGet(
                () -> {
                  Client c = new Client();
                  c.setName("Test Client");
                  c.setRegionalBizMgr("Test RBM");
                  c.setRbmNum("9876543210");
                  c.setActive(true);
                  return clientRepository.save(c);
                });
    brandRepository
        .findByNameIgnoreCaseAndClient("Test Brand", client)
        .orElseGet(
            () -> {
              Brand b = new Brand(null, "Test Brand", client);
              b.setCommercialType("fixed");
              b.setFixedPrice(5000.0);
              return brandRepository.save(b);
            });

    long vendorCountBefore = vendorRepository.count();
    long varCountBefore = variableRepository.count();
    long flCountBefore = freelancerRepository.count();

    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row headerRow = sheet.createRow(0);
      String[] headers = {
        "Client*", "RBM", "RBM No.", "PI No.*", "PI Amount",
        "Party name", "From Date*", "To Date*", "From Time*", "To Time*", "Shift*",
        "Brand*", "City*", "Store Code", "Phone", "Email", "Super/Sub-stockist (Warehouse)",
        "Type (Warehouse, Store, ...)*", "Address", "SOH", "Stock Value",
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
      row.createCell(5).setCellValue("Store Direct New");
      row.createCell(6).setCellValue(LocalDate.now().plusDays(3).toString());
      row.createCell(7).setCellValue(LocalDate.now().plusDays(3).toString());
      row.createCell(8).setCellValue("10:00");
      row.createCell(9).setCellValue("18:00");
      row.createCell(10).setCellValue("Day shift");
      row.createCell(11).setCellValue("Test Brand");
      row.createCell(12).setCellValue("New Delhi");
      row.createCell(13).setCellValue("SC-DIR-NEW-01");
      row.createCell(17).setCellValue("Retail");

      // Single new vendor
      row.createCell(22).setCellValue("Brand New Prime Vendor");
      row.createCell(23).setCellValue("9888812345");
      row.createCell(24).setCellValue("1800");

      // New vendor agent (associated with the single new vendor)
      row.createCell(25).setCellValue("Agent Of Prime Vendor");
      row.createCell(26).setCellValue("9888867890");

      // New freelancer
      row.createCell(27).setCellValue("Brand New Independent Freelancer");
      row.createCell(28).setCellValue("9777712345");
      row.createCell(29).setCellValue("950");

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

    // 1. Pick an existing audit or create one not already assigned
    List<Audit> allAudits = auditRepository.findAll();
    assertThat(allAudits).isNotEmpty();
    Audit audit =
        allAudits.stream()
            .filter(a -> assignedEmpRepo.findByAudit(a).isEmpty())
            .findFirst()
            .orElse(allAudits.get(0));

    // 2. Assign 2 internal auditors
    List<InternalAuditor> allAuditors = internalAuditorRepository.findAll();
    if (allAuditors.size() >= 2) {
      assignedEmpRepo.deleteByAudit(audit);
      assignedEmpRepo.flush();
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

      Row headerRow = sheet.getRow(0);
      assertThat(headerRow).isNotNull();
      assertThat(headerRow.getLastCellNum()).isEqualTo((short) 31);
      assertThat(headerRow.getCell(4).getStringCellValue()).isEqualTo("Party Name");
      assertThat(headerRow.getCell(5).getStringCellValue()).isEqualTo("From Date*");
      assertThat(headerRow.getCell(6).getStringCellValue()).isEqualTo("To Date*");
      assertThat(headerRow.getCell(7).getStringCellValue()).isEqualTo("From Time*");
      assertThat(headerRow.getCell(8).getStringCellValue()).isEqualTo("To Time*");
      assertThat(headerRow.getCell(9).getStringCellValue()).isEqualTo("Shift*");
      assertThat(headerRow.getCell(10).getStringCellValue()).isEqualTo("Brand*");

      Row row = sheet.getRow(1);
      assertThat(row).isNotNull();

      // Col 19: Internal Team
      if (allAuditors.size() >= 2) {
        String teamStr = row.getCell(19).getStringCellValue();
        assertThat(teamStr).contains(allAuditors.get(0).getName());
        assertThat(teamStr).contains(allAuditors.get(1).getName());
        assertThat(teamStr).contains(", ");
      }

      // Col 20: Vendor
      String vendorStr = row.getCell(20).getStringCellValue();
      assertThat(vendorStr).contains("Test Bulk Vendor 1, Test Bulk Vendor 2");

      // Col 21: Vendor Phone
      String vendorPhoneStr = row.getCell(21).getStringCellValue();
      assertThat(vendorPhoneStr).contains("9811100001, 9811100002");

      // Col 22: Vendor Day Fee
      String vendorFeeStr = row.getCell(22).getStringCellValue();
      assertThat(vendorFeeStr).contains("1500, 2500");

      // Col 24: Vendor Agents
      String agentStr = row.getCell(24).getStringCellValue();
      assertThat(agentStr).contains("Test Bulk Agent 1, Test Bulk Agent 2");

      // Col 25: Vendor Agent Phone
      String agentPhoneStr = row.getCell(25).getStringCellValue();
      assertThat(agentPhoneStr).contains("9822200001, 9822200002");

      // Col 26: Freelancers
      String flStr = row.getCell(26).getStringCellValue();
      assertThat(flStr).contains("Test Bulk Freelancer 1, Test Bulk Freelancer 2");

      // Col 27: Freelancer Phone
      String flPhoneStr = row.getCell(27).getStringCellValue();
      assertThat(flPhoneStr).contains("9833300001, 9833300002");

      // Col 28: Freelancer Fee
      String flFeeStr = row.getCell(28).getStringCellValue();
      assertThat(flFeeStr).contains("1200, 1800");
    }
  }

  @Test
  void testOptionalDatesAndTimesValidation() throws Exception {
    String pmToken = getPmToken();

    Client client =
        clientRepository
            .findByNameIgnoreCase("Test Client")
            .orElseGet(
                () -> {
                  Client c = new Client();
                  c.setName("Test Client");
                  c.setRegionalBizMgr("Test RBM");
                  c.setRbmNum("9876543210");
                  c.setActive(true);
                  return clientRepository.save(c);
                });
    brandRepository
        .findByNameIgnoreCaseAndClient("Test Brand", client)
        .orElseGet(
            () -> {
              Brand b = new Brand(null, "Test Brand", client);
              b.setCommercialType("fixed");
              b.setFixedPrice(5000.0);
              return brandRepository.save(b);
            });

    // 1. Omit dates and times completely -> should be invalid (required in import audits)
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*", "PI Amount", "Party Code", "Party Name", "From Date", "To Date", "From Time", "To Time",
        "Shift*", "Brand*", "City*", "Type (Warehouse, Store, ...)*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("PIOPTDATE01");
      row1.createCell(1).setCellValue("5000");
      row1.createCell(2).setCellValue("STORE01");
      row1.createCell(3).setCellValue("Party One");
      // from date (col 4), to date (col 5), from time (col 6), to time (col 7) left blank
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue("Test Brand");
      row1.createCell(10).setCellValue("Delhi");
      row1.createCell(11).setCellValue("Warehouse");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

      MvcResult valResult =
          mockMvc
              .perform(
                  multipart("/api/audits/validate-import")
                      .file(file)
                      .header("Authorization", "Bearer " + pmToken))
              .andExpect(status().isOk())
              .andReturn();

      String json = valResult.getResponse().getContentAsString();
      assertThat(json).contains("\"valid\":false");
      assertThat(json).contains("From date is required");
      assertThat(json).contains("From time is required");
      assertThat(json).contains("To time is required");
    }

    // 2. To Date provided without From Date -> should be invalid
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*", "PI Amount", "Party Code", "Party Name", "From Date", "To Date", "From Time", "To Time",
        "Shift*", "Brand*", "City*", "Type (Warehouse, Store, ...)*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("PIOPTDATE02");
      row1.createCell(1).setCellValue("5000");
      row1.createCell(2).setCellValue("STORE02");
      row1.createCell(3).setCellValue("Party Two");
      // From date (col 4) left blank, To date (col 5) filled
      row1.createCell(5).setCellValue("2026-12-05");
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue("Test Brand");
      row1.createCell(10).setCellValue("Delhi");
      row1.createCell(11).setCellValue("Warehouse");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

      MvcResult valResult =
          mockMvc
              .perform(
                  multipart("/api/audits/validate-import")
                      .file(file)
                      .header("Authorization", "Bearer " + pmToken))
              .andExpect(status().isOk())
              .andReturn();

      String json = valResult.getResponse().getContentAsString();
      assertThat(json).contains("\"valid\":false");
      assertThat(json).contains("To date cannot be provided without From date");
    }

    // 3. From Date provided without From Time and To Time -> should be invalid
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*", "PI Amount", "Party Code", "Party Name", "From Date", "To Date", "From Time", "To Time",
        "Shift*", "Brand*", "City*", "Type (Warehouse, Store, ...)*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("PIOPTDATE03");
      row1.createCell(1).setCellValue("5000");
      row1.createCell(2).setCellValue("STORE03");
      row1.createCell(3).setCellValue("Party Three");
      // From date (col 4) filled, from time (col 6) and to time (col 7) left blank
      row1.createCell(4).setCellValue("2026-12-05");
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue("Test Brand");
      row1.createCell(10).setCellValue("Delhi");
      row1.createCell(11).setCellValue("Warehouse");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

      MvcResult valResult =
          mockMvc
              .perform(
                  multipart("/api/audits/validate-import")
                      .file(file)
                      .header("Authorization", "Bearer " + pmToken))
              .andExpect(status().isOk())
              .andReturn();

      String json = valResult.getResponse().getContentAsString();
      assertThat(json).contains("\"valid\":false");
      assertThat(json).contains("From time is required");
      assertThat(json).contains("To time is required");
    }

    // 4. From Date provided without To Date, but with From Time and To Time -> valid 1-day audit
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*", "PI Amount", "Party Code", "Party Name", "From Date", "To Date", "From Time", "To Time",
        "Shift*", "Brand*", "City*", "Type (Warehouse, Store, ...)*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("PIOPTDATE04");
      row1.createCell(1).setCellValue("5000");
      row1.createCell(2).setCellValue("STORE04");
      row1.createCell(3).setCellValue("Party Four");
      // From date (col 4) filled, To date (col 5) omitted, From time (col 6) 09:00, To time (col 7) 18:00
      row1.createCell(4).setCellValue("2026-12-05");
      row1.createCell(6).setCellValue("09:00");
      row1.createCell(7).setCellValue("18:00");
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue("Test Brand");
      row1.createCell(10).setCellValue("Delhi");
      row1.createCell(11).setCellValue("Warehouse");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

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
      assertThat(json).contains("\"toDate\":\"2026-12-05\"");
    }
  }
}
