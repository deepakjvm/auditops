package com.adjectus.auditops.proforma;

import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.Commercial;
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
import com.adjectus.auditops.audit.AuditService;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.AssignedAgentRepository;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedFreelancerRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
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
  @Autowired private AuditService auditService;
  @Autowired private ProformaService proformaService;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private AssignedAgentRepository assignedAgentRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private InternalAuditorRepository internalAuditorRepository;
  @Autowired private ProjectMgrRepository projectMgrRepository;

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
  void testAuditsTemplateHeadersAndExportWithTeam() throws Exception {
    String pmToken = getPmToken();

    // 1. Generate template headers
    byte[] templateBytes = auditService.generateAuditsTemplate();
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

      assertThat(headers).contains("From Date*", "To Date", "From Time*", "To Time*", "Shift*", "Metro/Non-Metro*", "GSTIN*", "Vendor", "Freelancers", "Note");
      assertThat(headers).doesNotContain("Client*", "RBM", "RBM No.", "Commercial*");
    }

    // 2. Export update template with team
    List<Audit> allAudits = auditRepository.findAll();
    assertThat(allAudits).isNotEmpty();
    Audit audit = allAudits.get(0);

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/export-update-template")
                    .param("ids", String.valueOf(audit.getId()))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    byte[] exportBytes = result.getResponse().getContentAsByteArray();
    assertThat(exportBytes).isNotEmpty();

    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(exportBytes))) {
      Sheet sheet = wb.getSheet("Audit Updates");
      assertThat(sheet).isNotNull();
      Row headerRow = sheet.getRow(0);
      List<String> updateHeaders = new java.util.ArrayList<>();
      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell cell = headerRow.getCell(i);
        if (cell != null) {
          updateHeaders.add(cell.getStringCellValue());
        }
      }
      assertThat(updateHeaders).contains("City*", "Metro/Non-Metro*", "GSTIN*", "Update note*");
    }
  }

  @Test
  void testVendorImportAndOptionalDatesValidation() throws Exception {
    String pmToken = getPmToken();
    ProjectManager pm =
        projectMgrRepository.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    Client existingClient =
        clientRepository
            .findByNameIgnoreCase("Test Client")
            .orElseGet(
                () -> {
                  Client c = new Client();
                  c.setName("Test Client");
                  c.setRegionalBizMgr("Test RBM");
                  c.setRbmNum("9876543210");
                  c.setActive(true);
                  c.setCreatedByPm(pm);
                  return clientRepository.save(c);
                });
    if (existingClient.getCreatedByPm() == null) {
      existingClient.setCreatedByPm(pm);
      existingClient = clientRepository.save(existingClient);
    }
    final Client client = existingClient;

    Brand brand =
        brandRepository
            .findByNameIgnoreCaseAndClient("Test Brand", client)
            .orElseGet(
                () -> {
                  Brand b = new Brand();
                  b.setName("Test Brand");
                  b.setClient(client);
                  b.setCurrentCommercial(Commercial.builder().commercialType("fixed").fixedPrice(5000.0).build());
                  return brandRepository.save(b);
                });

    // 1. Test optional dates validation: omitting required shift/from time fails
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*", "PI Amount", "Party Code", "Party Name", "From Date", "To Date", "From Time", "To Time",
        "Shift*", "Brand*", "City*", "Metro/Non-Metro*", "GSTIN*", "Type (Warehouse, Store, ...)*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("PIOPTDATE01");
      row1.createCell(1).setCellValue("5000");
      row1.createCell(2).setCellValue("STORE01");
      row1.createCell(3).setCellValue("Party One");
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue("Test Brand");
      row1.createCell(10).setCellValue("Delhi");
      row1.createCell(11).setCellValue("Metro");
      row1.createCell(12).setCellValue("27AABCU9603R1ZM");
      row1.createCell(13).setCellValue("Warehouse");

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
    }

    // 2. Direct creation of new vendor, freelancer, and vendor agent in import
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*", "PI Amount", "Party Code", "Party Name", "Location*",
        "Supervisor Name*", "Supervisor Contact*", "From Date*", "To Date*",
        "From Time*", "To Time*", "Shift*", "Brand*", "City*", "Metro/Non-Metro*", "GSTIN*", "Store Code*",
        "Store Name*", "Address*", "Type (Warehouse, Store, ...)*", "State*",
        "Store Contact Name*", "Store Contact Number*", "Store Contact Designation*",
        "Vendor", "Vendor Phone No.s", "Vendor Day Fee", "Vendor Night Fee",
        "Vendor Agents", "Vendor Agent Phone No.s", "Freelancers", "Freelancers Phone No.s",
        "Freelancers Fee", "Note"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      String uniqueVendorName = "Import Vendor " + System.currentTimeMillis();
      String uniqueVendorPhone = "98123" + (int)(Math.random() * 90000 + 10000);
      String uniqueAgentName = "Import Agent " + System.currentTimeMillis();
      String uniqueAgentPhone = "98234" + (int)(Math.random() * 90000 + 10000);
      String uniqueFreelancerName = "Import Freelancer " + System.currentTimeMillis();
      String uniqueFreelancerPhone = "98345" + (int)(Math.random() * 90000 + 10000);

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("PI-VEND-TEST");
      row.createCell(1).setCellValue("10000");
      row.createCell(2).setCellValue("PARTY-01");
      row.createCell(3).setCellValue("Party Name");
      row.createCell(4).setCellValue("Delhi");
      row.createCell(5).setCellValue("Supervisor");
      row.createCell(6).setCellValue("9999999999");
      row.createCell(7).setCellValue("2026-12-10");
      row.createCell(8).setCellValue("2026-12-10");
      row.createCell(9).setCellValue("09:00");
      row.createCell(10).setCellValue("18:00");
      row.createCell(11).setCellValue("Day shift");
      row.createCell(12).setCellValue(brand.getName());
      row.createCell(13).setCellValue("Delhi");
      row.createCell(14).setCellValue("Metro");
      row.createCell(15).setCellValue("27AABCU9603R1ZM");
      row.createCell(16).setCellValue("STORE-VEND-01");
      row.createCell(17).setCellValue("Store Vend 01");
      row.createCell(18).setCellValue("Test Address");
      row.createCell(19).setCellValue("Store");
      row.createCell(20).setCellValue("Delhi");
      row.createCell(21).setCellValue("Contact");
      row.createCell(22).setCellValue("8888888888");
      row.createCell(23).setCellValue("Manager");
      row.createCell(24).setCellValue(uniqueVendorName);
      row.createCell(25).setCellValue(uniqueVendorPhone);
      row.createCell(26).setCellValue("1500");
      row.createCell(27).setCellValue("2000");
      row.createCell(28).setCellValue(uniqueAgentName);
      row.createCell(29).setCellValue(uniqueAgentPhone);
      row.createCell(30).setCellValue(uniqueFreelancerName);
      row.createCell(31).setCellValue(uniqueFreelancerPhone);
      row.createCell(32).setCellValue("1200");
      row.createCell(33).setCellValue("Imported via test");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);

      MockMultipartFile file =
          new MockMultipartFile(
              "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

      MockMultipartFile piDoc =
          new MockMultipartFile(
              "piDoc_PI-VEND-TEST", "pi.pdf", "application/pdf", "%PDF-1.4 pi".getBytes());

      mockMvc
          .perform(
              multipart("/api/audits/import")
                  .file(file)
                  .file(piDoc)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk());

      // Verify vendor, agent, and freelancer created
      Vendor createdVendor = vendorRepository.findByNameIgnoreCase(uniqueVendorName).orElse(null);
      assertThat(createdVendor).isNotNull();
      assertThat(createdVendor.getPhoneNum()).isEqualTo(uniqueVendorPhone);

      Freelancer createdFreelancer = freelancerRepository.findByNameIgnoreCase(uniqueFreelancerName).orElse(null);
      assertThat(createdFreelancer).isNotNull();
      assertThat(createdFreelancer.getPhoneNum()).isEqualTo(uniqueFreelancerPhone);
    }
  }
}
