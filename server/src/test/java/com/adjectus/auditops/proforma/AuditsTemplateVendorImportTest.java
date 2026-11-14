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
          "Freelancers Fee",
          "Note"
      );
      assertThat(headers).hasSize(31);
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
    }
  }
}
