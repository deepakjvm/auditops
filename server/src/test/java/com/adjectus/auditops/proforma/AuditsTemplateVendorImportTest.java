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

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class AuditsTemplateVendorImportTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private VendorRepository vendorRepository;
  @Autowired private VariableRepository variableRepository;
  @Autowired private FreelancerRepository freelancerRepository;
  @Autowired private ProformaService proformaService;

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
          "Vendor Fee",
          "Vendor Agents",
          "Vendor Agent Phone No.s",
          "Freelancers",
          "Freelancers Phone No.s",
          "Freelancers Fee"
      );
      assertThat(headers).hasSize(29);
    }
  }

  @Test
  void testValidationCountMismatch() throws Exception {
    String pmToken = getPmToken();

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

      Row dataRow = sheet.createRow(1);
      dataRow.createCell(0).setCellValue("Test Client");
      dataRow.createCell(3).setCellValue("PI-TEST-001");
      dataRow.createCell(4).setCellValue("5000");
      dataRow.createCell(5).setCellValue("Retail");
      dataRow.createCell(6).setCellValue("Test Brand");
      dataRow.createCell(7).setCellValue("New Delhi");
      dataRow.createCell(8).setCellValue("Day shift");
      dataRow.createCell(9).setCellValue("Store 1");
      dataRow.createCell(10).setCellValue("SC-TEST-99");
      dataRow.createCell(17).setCellValue(LocalDate.now().plusDays(2).toString());
      // Mismatched vendors: 2 vendors, 1 phone, 1 fee
      dataRow.createCell(21).setCellValue("Vendor A, Vendor B");
      dataRow.createCell(22).setCellValue("9876543210");
      dataRow.createCell(23).setCellValue("1000");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      byte[] bytes = baos.toByteArray();

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

      MvcResult result =
          mockMvc
              .perform(
                  multipart("/api/audits/validate-import")
                      .file(file)
                      .header("Authorization", "Bearer " + pmToken))
              .andExpect(status().isOk())
              .andReturn();

      String json = result.getResponse().getContentAsString();
      assertThat(json).contains("Mismatch in vendor count");
      assertThat(json).contains("\"valid\":false");
    }
  }

  @Test
  void testVendorSimilarityMatching() throws Exception {
    String pmToken = getPmToken();

    // Create a pre-existing vendor "Apex Logistics" with phone "9999988888"
    Vendor existing = new Vendor();
    existing.setName("Apex Logistics");
    existing.setPhoneNum("9999988888");
    existing.setFee(1200);
    existing.setActive(true);
    existing = vendorRepository.save(existing);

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

      // Row 1: Assigns "Apex Services" with phone "9999988888" (same phone + word "Apex" overlap)
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Test Client");
      row1.createCell(3).setCellValue("PI-VENDOR-01");
      row1.createCell(4).setCellValue("5000");
      row1.createCell(5).setCellValue("Retail");
      row1.createCell(6).setCellValue("Test Brand");
      row1.createCell(7).setCellValue("New Delhi");
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue("Store 1");
      row1.createCell(10).setCellValue("SC-VEND-01");
      row1.createCell(17).setCellValue(LocalDate.now().plusDays(2).toString());
      row1.createCell(21).setCellValue("Apex Services");
      row1.createCell(22).setCellValue("9999988888");
      row1.createCell(23).setCellValue("1500");

      // Row 2: Assigns "Global Express" with phone "9888877777" (new vendor)
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Test Client");
      row2.createCell(3).setCellValue("PI-VENDOR-02");
      row2.createCell(4).setCellValue("5000");
      row2.createCell(5).setCellValue("Retail");
      row2.createCell(6).setCellValue("Test Brand");
      row2.createCell(7).setCellValue("New Delhi");
      row2.createCell(8).setCellValue("Day shift");
      row2.createCell(9).setCellValue("Store 2");
      row2.createCell(10).setCellValue("SC-VEND-02");
      row2.createCell(17).setCellValue(LocalDate.now().plusDays(2).toString());
      row2.createCell(21).setCellValue("Global Express");
      row2.createCell(22).setCellValue("9888877777");
      row2.createCell(23).setCellValue("2000");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      byte[] bytes = baos.toByteArray();

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

      // Validate
      MvcResult valResult =
          mockMvc
              .perform(
                  multipart("/api/audits/validate-import")
                      .file(file)
                      .header("Authorization", "Bearer " + pmToken))
              .andExpect(status().isOk())
              .andReturn();

      long vendorCountBefore = vendorRepository.count();

      MockMultipartFile piDoc1 =
          new MockMultipartFile(
              "piDoc_PIVENDOR01", "invoice1.pdf", "application/pdf", "Dummy PDF".getBytes());
      MockMultipartFile piDoc2 =
          new MockMultipartFile(
              "piDoc_PIVENDOR02", "invoice2.pdf", "application/pdf", "Dummy PDF".getBytes());

      // Import
      mockMvc
          .perform(
              multipart("/api/audits/import")
                  .file(file)
                  .file(piDoc1)
                  .file(piDoc2)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk());

      // Only ONE new vendor should have been added ("Global Express") because "Apex Services" matched existing "Apex Logistics"
      long vendorCountAfter = vendorRepository.count();
      assertThat(vendorCountAfter).isEqualTo(vendorCountBefore + 1);

      // Verify "Global Express" exists in DB
      assertThat(vendorRepository.findAll().stream().anyMatch(v -> "Global Express".equals(v.getName()))).isTrue();
    }
  }

  @Test
  void testVariableAndFreelancerSimilarityMatching() throws Exception {
    String pmToken = getPmToken();

    Vendor vendor = new Vendor();
    vendor.setName("Delta Logistics");
    vendor.setPhoneNum("9111111111");
    vendor.setFee(1000);
    vendor.setActive(true);
    vendor = vendorRepository.save(vendor);

    Variable existingVar = new Variable();
    existingVar.setName("John Doe");
    existingVar.setPhoneNum("9222222222");
    existingVar.setVendor(vendor);
    existingVar = variableRepository.save(existingVar);

    Freelancer existingFl = new Freelancer();
    existingFl.setName("Jane Smith");
    existingFl.setPhoneNum("9333333333");
    existingFl.setFee(500);
    existingFl.setActive(true);
    existingFl = freelancerRepository.save(existingFl);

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
      row.createCell(3).setCellValue("PI-VAR-01");
      row.createCell(4).setCellValue("5000");
      row.createCell(5).setCellValue("Retail");
      row.createCell(6).setCellValue("Test Brand");
      row.createCell(7).setCellValue("New Delhi");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue("Store 1");
      row.createCell(10).setCellValue("SC-VAR-01");
      row.createCell(17).setCellValue(LocalDate.now().plusDays(2).toString());
      row.createCell(21).setCellValue("Delta Logistics");
      row.createCell(22).setCellValue("9111111111");
      row.createCell(23).setCellValue("1000");

      // John D (matches John Doe via 'John') + Mark New (new agent)
      row.createCell(24).setCellValue("John D, Mark New");
      row.createCell(25).setCellValue("9222222222, 9444444444");

      // Jane S (matches Jane Smith via 'Jane') + Bob New (new freelancer)
      row.createCell(26).setCellValue("Jane S, Bob New");
      row.createCell(27).setCellValue("9333333333, 9555555555");
      row.createCell(28).setCellValue("550, 650");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      byte[] bytes = baos.toByteArray();

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);

      mockMvc
          .perform(
              multipart("/api/audits/validate-import")
                  .file(file)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk());

      MockMultipartFile piDoc =
          new MockMultipartFile(
              "piDoc_PIVAR01", "invoice.pdf", "application/pdf", "Dummy PDF".getBytes());

      mockMvc
          .perform(
              multipart("/api/audits/import")
                  .file(file)
                  .file(piDoc)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk());

      // Exactly 1 new variable ("Mark New") should have been created
      long varCountAfter = variableRepository.count();
      assertThat(varCountAfter).isEqualTo(varCountBefore + 1);
      assertThat(variableRepository.findAll().stream().anyMatch(v -> "Mark New".equals(v.getName()))).isTrue();

      // Exactly 1 new freelancer ("Bob New") should have been created
      long flCountAfter = freelancerRepository.count();
      assertThat(flCountAfter).isEqualTo(flCountBefore + 1);
      assertThat(freelancerRepository.findAll().stream().anyMatch(f -> "Bob New".equals(f.getName()))).isTrue();
    }
  }

  @Test
  void testMultipleVendorsWithNewVendorAgentFailsValidation() throws Exception {
    String pmToken = getPmToken();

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
      row.createCell(3).setCellValue("PI-MULTI-01");
      row.createCell(4).setCellValue("5000");
      row.createCell(5).setCellValue("Retail");
      row.createCell(6).setCellValue("Test Brand");
      row.createCell(7).setCellValue("New Delhi");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue("Store Multi");
      row.createCell(10).setCellValue("SC-MULTI-01");
      row.createCell(17).setCellValue(LocalDate.now().plusDays(2).toString());

      // Multiple vendors provided
      row.createCell(21).setCellValue("Vendor Alpha, Vendor Beta");
      row.createCell(22).setCellValue("9111111110, 9222222220");
      row.createCell(23).setCellValue("1000, 1200");

      // New vendor agent (not in DB)
      row.createCell(24).setCellValue("BrandNewAgent");
      row.createCell(25).setCellValue("9333333330");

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
      assertThat(json).contains("\"valid\":false");
      assertThat(json).contains("Cannot add new vendor agent 'BrandNewAgent' because multiple vendors are provided");

      // Attempting to import should fail with 400 Bad Request
      mockMvc
          .perform(
              multipart("/api/audits/import")
                  .file(file)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isBadRequest());
    }
  }

  @Test
  void testMultipleVendorsWithExistingVendorAgentSucceeds() throws Exception {
    String pmToken = getPmToken();

    Vendor vendorA = new Vendor();
    vendorA.setName("Existing Vendor Alpha");
    vendorA.setPhoneNum("9111111115");
    vendorA.setFee(1100);
    vendorA.setActive(true);
    vendorA = vendorRepository.save(vendorA);

    Variable existingVar = new Variable();
    existingVar.setName("Known Agent");
    existingVar.setPhoneNum("9222222225");
    existingVar.setVendor(vendorA);
    existingVar = variableRepository.save(existingVar);

    long varCountBefore = variableRepository.count();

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
      row.createCell(3).setCellValue("PI-MULTI-EXIST-01");
      row.createCell(4).setCellValue("5000");
      row.createCell(5).setCellValue("Retail");
      row.createCell(6).setCellValue("Test Brand");
      row.createCell(7).setCellValue("New Delhi");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue("Store Multi Exist");
      row.createCell(10).setCellValue("SC-MULTI-EX-01");
      row.createCell(17).setCellValue(LocalDate.now().plusDays(2).toString());

      // Multiple vendors provided
      row.createCell(21).setCellValue("Existing Vendor Alpha, Vendor Beta Secondary");
      row.createCell(22).setCellValue("9111111115, 9333333335");
      row.createCell(23).setCellValue("1100, 1300");

      // Existing vendor agent already in DB belonging to Vendor Alpha
      row.createCell(24).setCellValue("Known Agent");
      row.createCell(25).setCellValue("9222222225");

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
              "piDoc_PIMULTIEXIST01", "invoice.pdf", "application/pdf", "Dummy PDF".getBytes());

      mockMvc
          .perform(
              multipart("/api/audits/import")
                  .file(file)
                  .file(piDoc)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk());

      // No new variable should have been created (existing one reused)
      long varCountAfter = variableRepository.count();
      assertThat(varCountAfter).isEqualTo(varCountBefore);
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
    }
  }
}

