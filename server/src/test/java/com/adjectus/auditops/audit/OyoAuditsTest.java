package com.adjectus.auditops.audit;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.config.seed.ProjectMgrSeeder;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.proforma.ProformaService;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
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

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class OyoAuditsTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ProjectMgrRepository projectManagerRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private ProjectMgrSeeder projectMgrSeeder;
  @Autowired private ProformaService proformaService;
  @Autowired private CityRepository cityRepository;
  @Autowired private InternalAuditorRepository internalAuditorRepository;
  @Autowired private VendorRepository vendorRepository;
  @Autowired private VariableRepository variableRepository;
  @Autowired private FreelancerRepository freelancerRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private StoreRepository storeRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();

    ProjectManager amit =
        projectManagerRepository
            .findByEmailIgnoreCase("amit.p@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Amit Patel");
                  pm.setEmail("amit.p@adjectus.com");
                  pm.setEmployeeCode("ADJ9003");
                  pm.setPhoneNum("9811001103");
                  pm.setRole("ROLE_PROJECT_MANAGER");
                  return pm;
                });
    amit.setPassword(passwordEncoder.encode("password"));
    amit.setIsOyo(true);
    projectManagerRepository.save(amit);

    if (cityRepository.findByName("Delhi").isEmpty()) {
      City c = new City();
      c.setName("Delhi");
      c.setState("Delhi");
      cityRepository.save(c);
    }

    if (internalAuditorRepository.findByEmailIgnoreCase("deepak.auditor@adjectus.com").isEmpty()) {
      InternalAuditor auditor = new InternalAuditor();
      auditor.setName("Deepak Auditor");
      auditor.setEmail("deepak.auditor@adjectus.com");
      auditor.setEmployeeCode("ADJ9999");
      auditor.setPhoneNum("9876543211");
      auditor.setLocation("Delhi NCR");
      auditor.setRole("ROLE_AUDITOR");
      auditor.setActive(true);
      internalAuditorRepository.save(auditor);
    }
  }

  @Test
  void testProjectMgrSeederSeedsPrashantSoniAsOyoForProd() {
    List<ProjectManager> pms = projectMgrSeeder.seed();
    ProjectManager prashant =
        pms.stream()
            .filter(pm -> "pm4@example.com".equalsIgnoreCase(pm.getEmail()))
            .findFirst()
            .orElse(null);
    assertThat(prashant).isNotNull();
    assertThat(prashant.getIsOyo()).isTrue();
  }

  @Test
  void testProjectMgrSeederSeedsAmitPatelAsOyoForDev() {
    List<ProjectManager> pms = projectMgrSeeder.seedFake(3);
    ProjectManager amit =
        pms.stream()
            .filter(pm -> "amit.p@adjectus.com".equalsIgnoreCase(pm.getEmail()))
            .findFirst()
            .orElse(null);
    assertThat(amit).isNotNull();
    assertThat(amit.getIsOyo()).isTrue();
  }

  private String login(String email, String password) throws Exception {
    Map<String, String> request = Map.of("email", email, "password", password);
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
  void testAmitPatelIsFakeOyoPmAndLoginReturnsIsOyo() throws Exception {
    ProjectManager pm = projectManagerRepository.findByEmail("amit.p@adjectus.com").orElse(null);
    assertThat(pm).isNotNull();
    assertThat(pm.getIsOyo()).isTrue();

    Map<String, String> request = Map.of("email", "amit.p@adjectus.com", "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(json.has("isOyo")).isTrue();
    assertThat(json.get("isOyo").asBoolean()).isTrue();
  }

  @Test
  void testOyoAuditsTemplateHeadersAndOrder() throws Exception {
    byte[] templateBytes = proformaService.generateOyoAuditsTemplate();
    assertThat(templateBytes).isNotEmpty();

    List<String> expectedHeaders =
        List.of(
            "PI No.*",
            "PI Amount",
            "Code*",
            "Oyo Name*",
            "Hotel Name",
            "Operator",
            "Total Rooms",
            "City*",
            "Cluster",
            "Hub*",
            "Landmark",
            "Address*",
            "PIN*",
            "Map Link",
            "Phone",
            "Internal Auditor(s)",
            "Vendor(s)",
            "Vendor Phone(s)",
            "Vendor fee",
            "Vendor agent(s)",
            "Vendor agent phones",
            "Freelancer(s)",
            "Freelancer phones",
            "Freelancers fee");

    try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(templateBytes))) {
      Sheet sheet = workbook.getSheet("Audits");
      assertThat(sheet).isNotNull();

      Row headerRow = sheet.getRow(0);
      assertThat(headerRow).isNotNull();

      List<String> actualHeaders = new ArrayList<>();
      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell cell = headerRow.getCell(i);
        if (cell != null) {
          actualHeaders.add(cell.getStringCellValue());
        }
      }

      assertThat(actualHeaders).containsExactlyElementsOf(expectedHeaders);
    }
  }

  @Test
  void testDownloadOyoAuditsTemplateEndpoint() throws Exception {
    String oyoToken = login("amit.p@adjectus.com", "password");

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/audits-template")
                    .header("Authorization", "Bearer " + oyoToken))
            .andExpect(status().isOk())
            .andReturn();

    String contentDisposition = result.getResponse().getHeader("Content-Disposition");
    assertThat(contentDisposition).contains("oyo_audits_template.xlsx");
  }

  @Test
  void testValidateAndImportOyoAudits() throws Exception {
    String oyoToken = login("amit.p@adjectus.com", "password");

    // Create an Oyo excel workbook
    byte[] excelBytes;
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row headerRow = sheet.createRow(0);

      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Code*",
        "Oyo Name*",
        "Hotel Name",
        "Operator",
        "Total Rooms",
        "City*",
        "Cluster",
        "Hub*",
        "Landmark",
        "Address*",
        "PIN*",
        "Map Link",
        "Phone",
        "Internal Auditor(s)",
        "Vendor(s)",
        "Vendor Phone(s)",
        "Vendor fee",
        "Vendor agent(s)",
        "Vendor agent phones",
        "Freelancer(s)",
        "Freelancer phones",
        "Freelancers fee"
      };

      for (int i = 0; i < headers.length; i++) {
        headerRow.createCell(i).setCellValue(headers[i]);
      }

      // Add a valid Oyo row
      Row dataRow = sheet.createRow(1);
      dataRow.createCell(0).setCellValue("PI-OYO-9001");
      dataRow.createCell(1).setCellValue(50000);
      dataRow.createCell(2).setCellValue("OYO-TEST-101");
      dataRow.createCell(3).setCellValue("Townhouse Oak 101");
      dataRow.createCell(4).setCellValue("Hotel Grand Residency");
      dataRow.createCell(5).setCellValue("Prime Hospitality");
      dataRow.createCell(6).setCellValue(45);
      dataRow.createCell(7).setCellValue("Delhi");
      dataRow.createCell(8).setCellValue("North Cluster");
      dataRow.createCell(9).setCellValue("Delhi Central Hub");
      dataRow.createCell(10).setCellValue("Near Metro Gate 2");
      dataRow.createCell(11).setCellValue("Plot 12, Pusa Road, Karol Bagh");
      dataRow.createCell(12).setCellValue("110005");
      dataRow.createCell(13).setCellValue("https://maps.google.com/?q=28.64,77.18");
      dataRow.createCell(14).setCellValue("9876543210");
      dataRow.createCell(15).setCellValue("Deepak Auditor");
      dataRow.createCell(16).setCellValue("Oyo Vendor Corp");
      dataRow.createCell(17).setCellValue("9811223344");
      dataRow.createCell(18).setCellValue("3500");
      dataRow.createCell(19).setCellValue("Vendor Agent Raj");
      dataRow.createCell(20).setCellValue("9811223355");
      dataRow.createCell(21).setCellValue("Freelancer Amit");
      dataRow.createCell(22).setCellValue("9811223366");
      dataRow.createCell(23).setCellValue("2500");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      excelBytes = baos.toByteArray();
    }

    MockMultipartFile multipartFile =
        new MockMultipartFile(
            "auditsFile", "test_oyo_audits.xlsx", MediaType.APPLICATION_OCTET_STREAM_VALUE, excelBytes);

    // 1. Validate
    MvcResult valResult =
        mockMvc
            .perform(
                multipart("/api/audits/validate-import")
                    .file(multipartFile)
                    .header("Authorization", "Bearer " + oyoToken))
            .andExpect(status().isOk())
            .andReturn();

    AuditsValidationResponse validationResponse =
        objectMapper.readValue(valResult.getResponse().getContentAsString(), AuditsValidationResponse.class);
    assertThat(validationResponse.valid()).isTrue();
    assertThat(validationResponse.totalRows()).isEqualTo(1);
    assertThat(validationResponse.errorCount()).isEqualTo(0);

    // 2. Import
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + ProformaService.normalizeInvoiceNumber("PI-OYO-9001"),
            "pi_oyo_9001.pdf",
            "application/pdf",
            "Dummy PI document content".getBytes());

    MvcResult impResult =
        mockMvc
            .perform(
                multipart("/api/audits/import")
                    .file(multipartFile)
                    .file(piDoc)
                    .header("Authorization", "Bearer " + oyoToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode impJson = objectMapper.readTree(impResult.getResponse().getContentAsString());
    assertThat(impJson.get("importedAuditsCount").asInt()).isEqualTo(1);

    // Verify database entities
    Store savedStore =
        storeRepository.findAll().stream()
            .filter(s -> "OYO-TEST-101".equals(s.getCode()))
            .findFirst()
            .orElse(null);
    assertThat(savedStore).isNotNull();
    assertThat(savedStore.getName()).isEqualTo("Townhouse Oak 101");
    assertThat(savedStore.getHotelName()).isEqualTo("Hotel Grand Residency");
    assertThat(savedStore.getOperator()).isEqualTo("Prime Hospitality");
    assertThat(savedStore.getTotalRooms()).isEqualTo(45);
    assertThat(savedStore.getCluster()).isEqualTo("North Cluster");
    assertThat(savedStore.getHub()).isEqualTo("Delhi Central Hub");
    assertThat(savedStore.getLandmark()).isEqualTo("Near Metro Gate 2");
    assertThat(savedStore.getPin()).isEqualTo("110005");
    assertThat(savedStore.getMapLink()).isEqualTo("https://maps.google.com/?q=28.64,77.18");

    // Verify Vendor, Variable, Freelancer auto-created
    assertThat(vendorRepository.findAll().stream().anyMatch(v -> "Oyo Vendor Corp".equals(v.getName()))).isTrue();
    assertThat(variableRepository.findAll().stream().anyMatch(v -> "Vendor Agent Raj".equals(v.getName()))).isTrue();
    assertThat(freelancerRepository.findAll().stream().anyMatch(f -> "Freelancer Amit".equals(f.getName()))).isTrue();

    // Verify Audit and ProformaInvoice created
    List<Audit> audits = auditRepository.findAll();
    Audit createdAudit =
        audits.stream()
            .filter(a -> a.getStore() != null && "OYO-TEST-101".equals(a.getStore().getCode()))
            .findFirst()
            .orElse(null);
    assertThat(createdAudit).isNotNull();
    assertThat(createdAudit.getStatus()).isNotNull();
    assertThat(createdAudit.getProforma()).isNotNull();
    assertThat(createdAudit.getProforma().getNumber()).isEqualTo("PIOYO9001");
    assertThat(createdAudit.getProforma().getAmount()).isEqualTo(50000);
    assertThat(createdAudit.getProforma().getGst()).isEqualTo(9000);
  }
}
