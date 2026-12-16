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
import com.adjectus.auditops.oyo.address.Address;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.oyo.hotel.HotelRepository;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.proforma.ProformaService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
  @Autowired private HotelRepository hotelRepository;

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
      auditor.setActive(true);
      internalAuditorRepository.save(auditor);
    }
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
        "Metro/Non-Metro*",
        "Cluster",
        "Hub*",
        "Landmark",
        "Address*",
        "PIN",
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
      dataRow.createCell(8).setCellValue("Metro");
      dataRow.createCell(9).setCellValue("North Cluster");
      dataRow.createCell(10).setCellValue("Delhi Central Hub");
      dataRow.createCell(11).setCellValue("Near Metro Gate 2");
      dataRow.createCell(12).setCellValue("Plot 12, Pusa Road, Karol Bagh");
      dataRow.createCell(13).setCellValue(""); // PIN is optional for Oyo audits!
      dataRow.createCell(14).setCellValue("https://maps.google.com/?q=28.64,77.18");
      dataRow.createCell(15).setCellValue("9876543210");
      dataRow.createCell(16).setCellValue("Deepak Auditor");
      dataRow.createCell(17).setCellValue("Oyo Vendor Corp");
      dataRow.createCell(18).setCellValue("9811223344");
      dataRow.createCell(19).setCellValue("3500");
      dataRow.createCell(20).setCellValue("Vendor Agent Raj");
      dataRow.createCell(21).setCellValue("9811223355");
      dataRow.createCell(22).setCellValue("Freelancer Amit");
      dataRow.createCell(23).setCellValue("9811223366");
      dataRow.createCell(24).setCellValue("2500");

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
    Hotel savedHotel =
        hotelRepository.findAll().stream()
            .filter(h -> "OYO-TEST-101".equals(h.getCode()))
            .findFirst()
            .orElse(null);
    assertThat(savedHotel).isNotNull();
    assertThat(savedHotel.getOyoName()).isEqualTo("Townhouse Oak 101");
    assertThat(savedHotel.getName()).isEqualTo("Hotel Grand Residency");
    assertThat(savedHotel.getOperator()).isEqualTo("Prime Hospitality");
    assertThat(savedHotel.getRoomCnt()).isEqualTo(45);
    Address savedAddr = savedHotel.getAddress();
    assertThat(savedAddr).isNotNull();
    assertThat(savedAddr.getCluster()).isEqualTo("North Cluster");
    assertThat(savedAddr.getHub()).isEqualTo("Delhi Central Hub");
    assertThat(savedAddr.getLandmark()).isEqualTo("Near Metro Gate 2");
    assertThat(savedAddr.getFullAddress()).isEqualTo("Plot 12, Pusa Road, Karol Bagh");
    assertThat(savedAddr.getPin()).isNull();
    assertThat(savedAddr.getMapLink()).isEqualTo("https://maps.google.com/?q=28.64,77.18");

    // Verify Vendor, Variable, Freelancer auto-created
    assertThat(vendorRepository.findAll().stream().anyMatch(v -> "Oyo Vendor Corp".equals(v.getName()))).isTrue();
    assertThat(variableRepository.findAll().stream().anyMatch(v -> "Vendor Agent Raj".equals(v.getName()))).isTrue();
    assertThat(freelancerRepository.findAll().stream().anyMatch(f -> "Freelancer Amit".equals(f.getName()))).isTrue();

    // Verify Audit and ProformaInvoice created
    List<Audit> audits = auditRepository.findAll();
    Audit createdAudit =
        audits.stream()
            .filter(a -> a.getHotel() != null && "OYO-TEST-101".equals(a.getHotel().getCode()))
            .findFirst()
            .orElse(null);
    assertThat(createdAudit).isNotNull();
    assertThat(createdAudit.getStore()).isNull();
    assertThat(createdAudit.getIsMetro()).isTrue();
    assertThat(createdAudit.getStatus()).isNotNull();
    assertThat(createdAudit.getProforma()).isNotNull();
    assertThat(createdAudit.getProforma().getNumber()).isEqualTo("PIOYO9001");
    assertThat(createdAudit.getProforma().getAmount()).isEqualTo(50000);
    assertThat(createdAudit.getProforma().getGst()).isEqualTo(9000);

    // Verify Oyo update template export
    MvcResult updateTemplateResult =
        mockMvc
            .perform(
                get("/api/audits/export-update-template?isOyo=true")
                    .header("Authorization", "Bearer " + oyoToken))
            .andExpect(status().isOk())
            .andReturn();

    byte[] updateTemplateBytes = updateTemplateResult.getResponse().getContentAsByteArray();
    try (Workbook wb = WorkbookFactory.create(new java.io.ByteArrayInputStream(updateTemplateBytes))) {
      Sheet s = wb.getSheetAt(0);
      Row h = s.getRow(0);
      assertThat(h.getCell(0).getStringCellValue()).isEqualTo("Audit ID");
      assertThat(h.getCell(1).getStringCellValue()).isEqualTo("PI No.*");
      assertThat(h.getCell(3).getStringCellValue()).isEqualTo("Code*");
      assertThat(h.getCell(4).getStringCellValue()).isEqualTo("Oyo Name*");
      assertThat(h.getCell(9).getStringCellValue()).isEqualTo("Metro/Non-Metro*");
      assertThat(h.getCell(14).getStringCellValue()).isEqualTo("PIN");
      assertThat(h.getCell(28).getStringCellValue()).isEqualTo("Update note*");
    }

    // Verify Oyo proformas list handles null storeType cleanly
    mockMvc
        .perform(
            get("/api/proformas")
                .header("Authorization", "Bearer " + oyoToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"DESC\"]")
                .param("filter", "{\"q\":\"PIOYO9001\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].proformaNum").value("PIOYO9001"))
        .andExpect(jsonPath("$[0].auditTypes").isArray())
        .andExpect(jsonPath("$[0].auditTypes").isEmpty());
  }

  @Test
  void testOyoPmSharedVendorsAndFreelancersScope() throws Exception {
    ProjectManager oyo1 =
        projectManagerRepository
            .findByEmailIgnoreCase("oyo1@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Oyo PM One");
                  pm.setEmail("oyo1@adjectus.com");
                  pm.setPhoneNum("9811001111");
                  return pm;
                });
    oyo1.setPassword(passwordEncoder.encode("password"));
    oyo1.setIsOyo(true);
    projectManagerRepository.save(oyo1);

    ProjectManager oyo2 =
        projectManagerRepository
            .findByEmailIgnoreCase("oyo2@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Oyo PM Two");
                  pm.setEmail("oyo2@adjectus.com");
                  pm.setPhoneNum("9811001112");
                  return pm;
                });
    oyo2.setPassword(passwordEncoder.encode("password"));
    oyo2.setIsOyo(true);
    projectManagerRepository.save(oyo2);

    ProjectManager retail =
        projectManagerRepository
            .findByEmailIgnoreCase("retail.pm@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Retail PM");
                  pm.setEmail("retail.pm@adjectus.com");
                  pm.setPhoneNum("9811001113");
                  return pm;
                });
    retail.setPassword(passwordEncoder.encode("password"));
    retail.setIsOyo(false);
    projectManagerRepository.save(retail);

    String oyo1Token = login("oyo1@adjectus.com", "password");
    String oyo2Token = login("oyo2@adjectus.com", "password");
    String retailToken = login("retail.pm@adjectus.com", "password");

    // 1. oyo1 creates an Oyo vendor
    String vendorJson =
        """
        {
          "name": "Oyo Shared Vendor 1",
          "phoneNum": "9812345678",
          "dayFee": 1500,
          "nightFee": 2000,
          "active": true
        }
        """;
    MvcResult createVendorRes =
        mockMvc
            .perform(
                post("/api/vendors")
                    .header("Authorization", "Bearer " + oyo1Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(vendorJson))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode createdVendorNode = objectMapper.readTree(createVendorRes.getResponse().getContentAsString());
    long vendorId = createdVendorNode.get("id").asLong();
    assertThat(createdVendorNode.get("isOyo").asBoolean()).isTrue();
    assertThat(createdVendorNode.get("createdByEmail").asText()).isEqualTo("oyo1@adjectus.com");
    assertThat(createdVendorNode.get("createdByName").asText()).isEqualTo("Oyo PM One");

    // 2. oyo1 creates an Oyo freelancer
    String freelancerJson =
        """
        {
          "name": "Oyo Shared Freelancer 1",
          "phoneNum": "9876543210",
          "fee": 1200,
          "location": "Gurgaon",
          "email": "fl.oyo@adjectus.com",
          "active": true
        }
        """;
    MvcResult createFlRes =
        mockMvc
            .perform(
                post("/api/freelancers")
                    .header("Authorization", "Bearer " + oyo1Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(freelancerJson))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode createdFlNode = objectMapper.readTree(createFlRes.getResponse().getContentAsString());
    long flId = createdFlNode.get("id").asLong();
    assertThat(createdFlNode.get("isOyo").asBoolean()).isTrue();
    assertThat(createdFlNode.get("createdByEmail").asText()).isEqualTo("oyo1@adjectus.com");
    assertThat(createdFlNode.get("createdByName").asText()).isEqualTo("Oyo PM One");

    // 3. oyo2 (a different Oyo PM) lists vendors and freelancers -> CAN see both
    MvcResult oyo2VendorsRes =
        mockMvc
            .perform(
                get("/api/vendors")
                    .header("Authorization", "Bearer " + oyo2Token))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode oyo2Vendors = objectMapper.readTree(oyo2VendorsRes.getResponse().getContentAsString());
    boolean foundVendorForOyo2 = false;
    for (JsonNode v : oyo2Vendors) {
      if (v.get("id").asLong() == vendorId) {
        foundVendorForOyo2 = true;
        assertThat(v.get("createdByEmail").asText()).isEqualTo("oyo1@adjectus.com");
      }
    }
    assertThat(foundVendorForOyo2).isTrue();

    MvcResult oyo2FlRes =
        mockMvc
            .perform(
                get("/api/freelancers")
                    .header("Authorization", "Bearer " + oyo2Token))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode oyo2Fls = objectMapper.readTree(oyo2FlRes.getResponse().getContentAsString());
    boolean foundFlForOyo2 = false;
    for (JsonNode f : oyo2Fls) {
      if (f.get("id").asLong() == flId) {
        foundFlForOyo2 = true;
        assertThat(f.get("createdByEmail").asText()).isEqualTo("oyo1@adjectus.com");
      }
    }
    assertThat(foundFlForOyo2).isTrue();

    // 4. oyo2 can view single vendor and freelancer
    mockMvc
        .perform(
            get("/api/vendors/" + vendorId)
                .header("Authorization", "Bearer " + oyo2Token))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/api/freelancers/" + flId)
                .header("Authorization", "Bearer " + oyo2Token))
        .andExpect(status().isOk());

    // 5. retail PM CANNOT see Oyo vendor or Oyo freelancer
    MvcResult retailVendorsRes =
        mockMvc
            .perform(
                get("/api/vendors")
                    .header("Authorization", "Bearer " + retailToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode retailVendors = objectMapper.readTree(retailVendorsRes.getResponse().getContentAsString());
    for (JsonNode v : retailVendors) {
      assertThat(v.get("id").asLong()).isNotEqualTo(vendorId);
    }

    MvcResult retailFlRes =
        mockMvc
            .perform(
                get("/api/freelancers")
                    .header("Authorization", "Bearer " + retailToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode retailFls = objectMapper.readTree(retailFlRes.getResponse().getContentAsString());
    for (JsonNode f : retailFls) {
      assertThat(f.get("id").asLong()).isNotEqualTo(flId);
    }

    mockMvc
        .perform(
            get("/api/vendors/" + vendorId)
                .header("Authorization", "Bearer " + retailToken))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            get("/api/freelancers/" + flId)
                .header("Authorization", "Bearer " + retailToken))
        .andExpect(status().isNotFound());
  }
}
