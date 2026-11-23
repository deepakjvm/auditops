package com.adjectus.auditops.proforma;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.store.StockistType;

@SpringBootTest
@ActiveProfiles("dev")
public class ProformaAuditsControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepository;
  @Autowired private BrandRepository brandRepository;
  @Autowired private CityRepository cityRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private ProformaRepository proformaRepository;
  @Autowired private com.adjectus.auditops.internalauditor.InternalAuditorRepository internalAuditorRepository;
  @Autowired private com.adjectus.auditops.audit.AssignedEmpRepository assignedEmpRepository;
  @Autowired private ProjectMgrRepository projectMgrRepository;
  @Autowired private PasswordEncoder passwordEncoder;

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
  void testGetProformaAuditsWithStatus() throws Exception {
    String pmToken = getPmToken();

    // Query audits for proforma 1 without filter
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Query audits with status filter "pending"
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"pending\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Query audits with status filter "all" or empty string
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

@Test
  void testCreateProformaWithPurchaseOrderDocumentAndDownload() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet();
      Row header = sheet.createRow(0);
      for (int i = 0; i <= 13; i++) {
        header.createCell(i).setCellValue("Header " + i);
      }
      String uniqueStoreCode = "STORE-PO-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Store Alpha");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(2).setCellValue("9876543210");
      row.createCell(3).setCellValue("store@test.com");
      row.createCell(4).setCellValue("Super stockist");
      row.createCell(5).setCellValue(city.getName());
      row.createCell(8).setCellValue(client.getRegionalBizMgr());
      row.createCell(9).setCellValue(client.getRbmNum());
      row.createCell(12).setCellValue(client.getName());
      row.createCell(13).setCellValue("123 Test Street");
      wb.write(baos);
    }

    byte[] excelBytes = baos.toByteArray();
    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excelBytes);

    byte[] poBytes = "%PDF-1.4 sample purchase order document content".getBytes();
    MockMultipartFile poFile =
        new MockMultipartFile(
            "purchaseOrderDocument", "po-document.pdf", "application/pdf", poBytes);

    String uniquePiNumber = "PI-PO-" + System.currentTimeMillis();
    MvcResult createResult =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .file(poFile)
                    .param("number", uniquePiNumber)
                    .param("amount", "250000")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.number").value(ProformaService.normalizeInvoiceNumber(uniquePiNumber)))
            .andExpect(jsonPath("$.purchaseOrderDocumentUrl").isNotEmpty())
            .andReturn();

    JsonNode jsonNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
    long createdId = jsonNode.get("id").asLong();
    String poUrl = jsonNode.get("purchaseOrderDocumentUrl").asText();
    assertThat(poUrl).contains("proforma-invoices/purchase-orders/");

    // Verify GET /api/proformas/{id} includes purchaseOrderDocumentUrl (presigned S3 URL)
    mockMvc
        .perform(get("/api/proformas/" + createdId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.purchaseOrderDocumentUrl").value(org.hamcrest.Matchers.containsString("proforma-invoices/purchase-orders/")));

    // Verify GET /api/proformas/{id}/purchase-order-document returns binary content
    mockMvc
        .perform(
            get("/api/proformas/" + createdId + "/purchase-order-document")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(
            result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(poBytes));

    // Also verify alias /api/proformas/{id}/purchase-order
    mockMvc
        .perform(
            get("/api/proformas/" + createdId + "/purchase-order")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(
            result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(poBytes));

    // Verify unauthenticated browser requests succeed (e.g. opened in target="_blank")
    mockMvc
        .perform(get("/api/proformas/" + createdId + "/purchase-order-document"))
        .andExpect(status().isOk())
        .andExpect(
            result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(poBytes));
  }

@Test
  void testValidateAndImportAuditsWithPiDocument() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().get(0);

    Client importClient =
        clientRepository
            .findFirstByNameIgnoreCase("New Import Client")
            .orElseGet(
                () -> {
                  Client c = new Client(null, "New Import Client", "Import RBM", "9876543210");
                  c.setCreatedByEmail("deepak.pm@adjectus.com");
                  return clientRepository.save(c);
                });
    brandRepository
        .findByNameIgnoreCaseAndClient("Import Brand", importClient)
        .orElseGet(
            () -> {
              Brand b = new Brand(null, "Import Brand", importClient);
              b.setCommercialType("fixed");
              b.setFixedPrice(5000.0);
              return brandRepository.save(b);
            });

    String piNum = "PI-IMP-" + System.currentTimeMillis();
    String storeCode = "STORE-IMP-" + System.currentTimeMillis();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Client*",
        "RBM",
        "RBM No.",
        "PI No.*",
        "PI Amount",
        "Party name",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Store Code",
        "Phone",
        "Email",
        "Super/Sub-stockist (Warehouse)",
        "Type (Warehouse, Store, ...)*",
        "Address",
        "SOH",
        "Stock Value",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("New Import Client");
      row.createCell(1).setCellValue("Import RBM");
      row.createCell(2).setCellValue("9876543210");
      row.createCell(3).setCellValue(piNum);
      row.createCell(4).setCellValue(250000);
      row.createCell(5).setCellValue("Import Store Party");
      row.createCell(6).setCellValue(LocalDate.now().plusDays(5).toString());
      row.createCell(7).setCellValue(LocalDate.now().plusDays(5).toString());
      row.createCell(8).setCellValue("10:00");
      row.createCell(9).setCellValue("18:00");
      row.createCell(10).setCellValue("Day shift");
      row.createCell(11).setCellValue("Import Brand");
      row.createCell(12).setCellValue(city.getName());
      row.createCell(13).setCellValue(storeCode);
      row.createCell(14).setCellValue("9123456780");
      row.createCell(15).setCellValue("import@store.com");
      row.createCell(16).setCellValue("Super stockist");
      row.createCell(17).setCellValue("Retail Store");
      row.createCell(18).setCellValue("456 Import Street");
      row.createCell(19).setCellValue(80);
      row.createCell(20).setCellValue(120000);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "import_audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    // 1. Validate file (before PI document exists)
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.totalRows").value(1))
        .andExpect(jsonPath("$.rows[0].hasPiDocument").value(false))
        .andExpect(jsonPath("$.rows[0].client").value("New Import Client"))
        .andExpect(jsonPath("$.rows[0].proformaNum").value(piNum));

    // 2. Import file with PI document attached
    String normalizedPi = ProformaService.normalizeInvoiceNumber(piNum);
    MockMultipartFile piDocFile =
        new MockMultipartFile(
            "piDoc_" + normalizedPi,
            "invoice_" + normalizedPi + ".pdf",
            "application/pdf",
            "Dummy PDF Content for Proforma Invoice".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(auditsFile)
                .file(piDocFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1))
        .andExpect(jsonPath("$.proformasCount").value(1));

    // Verify proforma was created and invoice document was saved
    Optional<ProformaInvoice> createdPi = proformaRepository.findByNumber(normalizedPi);
    assertThat(createdPi).isPresent();
    assertThat(createdPi.get().getInvoiceDocumentUrl()).isNotNull();

    // 3. Re-validate the same file -> hasPiDocument should now be TRUE!
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.rows[0].hasPiDocument").value(true))
        .andExpect(jsonPath("$.rows[0].piDocumentUrl").isNotEmpty());
  }

@Test
  void testCreateProformaWithStandardAuditsTemplate() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);
    brandRepository
        .findByNameIgnoreCaseAndClient("Standard Brand", client)
        .orElseGet(
            () -> {
              Brand b = new Brand(null, "Standard Brand", client);
              b.setCommercialType("fixed");
              b.setFixedPrice(5000.0);
              return brandRepository.save(b);
            });

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Store*",
        "Store Code*",
        "Phone*",
        "Email",
        "Stockist Type*",
        "Store Type*",
        "Shift*",
        "Address*",
        "City*",
        "Brand*",
        "SOH*",
        "Stock Value*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      String uniqueStoreCode = "STORE-STD-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Standard Store 1");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(2).setCellValue("9123456789");
      row.createCell(3).setCellValue("standard@store.com");
      row.createCell(4).setCellValue("Sub stockist");
      row.createCell(5).setCellValue("Retailer");
      row.createCell(6).setCellValue("Night shift");
      row.createCell(7).setCellValue("789 Standard Lane");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Standard Brand");
      row.createCell(10).setCellValue(120);
      row.createCell(11).setCellValue(45000);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-STD-" + System.currentTimeMillis();
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .param("number", uniquePiNumber)
                    .param("amount", "180000")
                    .param("clientId", String.valueOf(client.getId()))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.number").value(ProformaService.normalizeInvoiceNumber(uniquePiNumber)))
            .andReturn();

    JsonNode jsonNode = objectMapper.readTree(result.getResponse().getContentAsString());
    long createdId = jsonNode.get("id").asLong();

    MvcResult auditsResult =
        mockMvc
            .perform(
                get("/api/proformas/" + createdId + "/audits")
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"ASC\"]")
                    .param("filter", "{}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode auditsJson = objectMapper.readTree(auditsResult.getResponse().getContentAsString());
    assertThat(auditsJson.isArray()).isTrue();
    assertThat(auditsJson.size()).isEqualTo(1);

    JsonNode firstAudit = auditsJson.get(0);
    assertThat(firstAudit.get("stockQty").asInt()).isEqualTo(120);
    assertThat(firstAudit.get("store").get("name").asText()).isEqualTo("Standard Store 1");
    assertThat(firstAudit.get("store").get("shift").asText()).isEqualTo("NIGHT_SHIFT");
    assertThat(firstAudit.get("store").get("stockistType").asText()).isEqualTo("SUB_STOCKIST");
    assertThat(firstAudit.get("store").get("brand").get("name").asText())
        .isEqualTo("Standard Brand");
    assertThat(firstAudit.get("store").get("brand").get("client").get("id").asLong())
        .isEqualTo(client.getId());
  }

@Test
  void testCreateProformaWithScheduledAuditDateDirectlyScheduled() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);
    brandRepository
        .findByNameIgnoreCaseAndClient("Scheduled Brand", client)
        .orElseGet(
            () -> {
              Brand b = new Brand(null, "Scheduled Brand", client);
              b.setCommercialType("fixed");
              b.setFixedPrice(5000.0);
              return brandRepository.save(b);
            });

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    LocalDate futureDate = LocalDate.now().plusDays(5);
    String uniqueStoreName = "Scheduled Store " + System.currentTimeMillis();
    String uniqueStoreCode = "STORE-SCHED-" + System.currentTimeMillis();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Store*",
        "Store Code*",
        "Phone*",
        "Email",
        "Stockist Type*",
        "Store Type*",
        "Shift*",
        "Address*",
        "City*",
        "Brand*",
        "SOH*",
        "Stock Value*",
        "Scheduled Date"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue(uniqueStoreName);
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(2).setCellValue("9123456780");
      row.createCell(3).setCellValue("sched@store.com");
      row.createCell(4).setCellValue("Super stockist");
      row.createCell(5).setCellValue("Wholesaler");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("123 Future Lane");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Scheduled Brand");
      row.createCell(10).setCellValue(50);
      row.createCell(11).setCellValue(20000);
      row.createCell(12).setCellValue(futureDate.toString());

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-SCHED-" + System.currentTimeMillis();
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .param("number", uniquePiNumber)
                    .param("amount", "250000")
                    .param("clientId", String.valueOf(client.getId()))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode jsonNode = objectMapper.readTree(result.getResponse().getContentAsString());
    long createdId = jsonNode.get("id").asLong();

    MvcResult auditsResult =
        mockMvc
            .perform(
                get("/api/proformas/" + createdId + "/audits")
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"ASC\"]")
                    .param("filter", "{}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode auditsJson = objectMapper.readTree(auditsResult.getResponse().getContentAsString());
    assertThat(auditsJson.size()).isEqualTo(1);
    JsonNode firstAudit = auditsJson.get(0);
    assertThat(firstAudit.get("status").asText()).isEqualTo("unassigned");
    assertThat(firstAudit.get("scheduledDate").asText()).isEqualTo(futureDate.toString());

    long auditId = firstAudit.get("id").asLong();

    // Verify it is present in scheduled audits details
    mockMvc
        .perform(
            get("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scheduledDate").value(futureDate.toString()))
        .andExpect(jsonPath("$.status").value("unassigned"));

    // Verify it is returned in scheduled audits list
    mockMvc
        .perform(
            get("/api/audits/scheduled")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"DESC\"]")
                .param("filter", "{\"q\":\"" + uniqueStoreName + "\"}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].scheduledDate").value(futureDate.toString()));
  }

@Test
  void testCreateProformaWithInternalAuditorAssignment() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);
    brandRepository
        .findByNameIgnoreCaseAndClient("Assigned Brand", client)
        .orElseGet(
            () -> {
              Brand b = new Brand(null, "Assigned Brand", client);
              b.setCommercialType("fixed");
              b.setFixedPrice(5000.0);
              return brandRepository.save(b);
            });
    List<com.adjectus.auditops.internalauditor.InternalAuditor> auditors = internalAuditorRepository.findAll();
    assertThat(auditors.size()).isGreaterThanOrEqualTo(2);
    String auditor1 = auditors.get(0).getName();
    String auditor2 = auditors.stream()
        .map(com.adjectus.auditops.internalauditor.InternalAuditor::getName)
        .filter(n -> !n.equalsIgnoreCase(auditor1))
        .findFirst()
        .orElseThrow();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Party name", "Store Code*", "Phone", "Email", "Type (Warehouse, Store, ...)*",
        "Super/Sub-stockist (Warehouse)", "Shift*", "Address*", "City*", "Brand*",
        "SOH*", "Stock Value", "Scheduled Date", "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      String uniqueStoreCode = "STORE-INT-TEAM-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Assigned Store 1");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(2).setCellValue("9123456780");
      row.createCell(3).setCellValue("assigned@store.com");
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(5).setCellValue("Super stockist");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("123 Assigned Boulevard");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Assigned Brand");
      row.createCell(10).setCellValue(150);
      row.createCell(11).setCellValue(50000);
      row.createCell(12).setCellValue(LocalDate.now().plusDays(5).toString());
      row.createCell(13).setCellValue(auditor1 + ", " + auditor2);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-INT-TEAM-" + System.currentTimeMillis();
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .param("number", uniquePiNumber)
                    .param("amount", "250000")
                    .param("clientId", String.valueOf(client.getId()))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode jsonNode = objectMapper.readTree(result.getResponse().getContentAsString());
    long createdId = jsonNode.get("id").asLong();

    // Verify audits for proforma have status "assigned"
    MvcResult auditsResult =
        mockMvc
            .perform(
                get("/api/proformas/" + createdId + "/audits")
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"ASC\"]")
                    .param("filter", "{}")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode auditsJson = objectMapper.readTree(auditsResult.getResponse().getContentAsString());
    assertThat(auditsJson.isArray()).isTrue();
    assertThat(auditsJson.size()).isEqualTo(1);

    JsonNode firstAuditNode = auditsJson.get(0);
    long auditId = firstAuditNode.get("id").asLong();
    assertThat(firstAuditNode.get("status").asText()).isEqualTo("assigned");

    // Verify AssignedEmployee records created in database
    Audit loadedAudit = auditRepository.findById(auditId).orElseThrow();
    assertThat(loadedAudit.getAssignedAt()).isNotNull();

    List<com.adjectus.auditops.audit.AssignedEmployee> assignments =
        assignedEmpRepository.findByAudit(loadedAudit);
    assertThat(assignments).hasSize(2);
    List<String> assignedNames =
        assignments.stream().map(ae -> ae.getEmployee().getName()).toList();
    assertThat(assignedNames).containsExactlyInAnyOrder(auditor1, auditor2);

    // Querying with filter {"status": "assigned"} should return this audit
    mockMvc
        .perform(
            get("/api/proformas/" + createdId + "/audits")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"assigned\"}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(auditId))
        .andExpect(jsonPath("$[0].status").value("assigned"));
  }

  private String getTokenFor(String email, String password) throws Exception {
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

  private byte[] createRetailAuditExcel(List<Map<String, Object>> rowsData) throws Exception {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Client*",
        "Regional Biz Mgr",
        "RBM No.",
        "PI No.*",
        "PI Amount",
        "Party name",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Store Code",
        "Phone",
        "Email",
        "Super/Sub-stockist (Warehouse)",
        "Type (Warehouse, Store, ...)*",
        "Address",
        "SOH",
        "Stock Value"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      for (int r = 0; r < rowsData.size(); r++) {
        Map<String, Object> data = rowsData.get(r);
        String clientVal = String.valueOf(data.getOrDefault("client", "Test Client"));
        String brandVal = String.valueOf(data.getOrDefault("brand", "Test Brand"));
        Client client =
            clientRepository
                .findFirstByNameIgnoreCase(clientVal)
                .orElseGet(
                    () -> {
                      Client c = new Client(null, clientVal, "Test RBM", "9876543210");
                      c.setCreatedByEmail("deepak.pm@adjectus.com");
                      return clientRepository.save(c);
                    });
        brandRepository
            .findByNameIgnoreCaseAndClient(brandVal, client)
            .orElseGet(
                () -> {
                  Brand b = new Brand(null, brandVal, client);
                  b.setCommercialType("fixed");
                  b.setFixedPrice(5000.0);
                  return brandRepository.save(b);
                });

        Row row = sheet.createRow(r + 1);
        row.createCell(0).setCellValue(clientVal);
        row.createCell(1).setCellValue(String.valueOf(data.getOrDefault("rbm", "Test RBM")));
        row.createCell(2).setCellValue(String.valueOf(data.getOrDefault("rbmNum", "9876543210")));
        row.createCell(3).setCellValue(String.valueOf(data.getOrDefault("proformaNum", "PI-TEST-1")));
        row.createCell(4).setCellValue(Double.parseDouble(String.valueOf(data.getOrDefault("proformaAmount", "10000"))));
        row.createCell(5).setCellValue(String.valueOf(data.getOrDefault("store", "Test Store " + r)));
        row.createCell(6).setCellValue(String.valueOf(data.getOrDefault("fromDate", LocalDate.now().plusDays(5).toString())));
        row.createCell(7).setCellValue(String.valueOf(data.getOrDefault("toDate", LocalDate.now().plusDays(5).toString())));
        row.createCell(8).setCellValue(String.valueOf(data.getOrDefault("fromTime", "10:00")));
        row.createCell(9).setCellValue(String.valueOf(data.getOrDefault("toTime", "18:00")));
        row.createCell(10).setCellValue(String.valueOf(data.getOrDefault("shift", "Day shift")));
        row.createCell(11).setCellValue(brandVal);
        row.createCell(12).setCellValue(String.valueOf(data.getOrDefault("city", "Delhi")));
        row.createCell(13).setCellValue(String.valueOf(data.getOrDefault("storeCode", "CODE-" + r + "-" + System.currentTimeMillis())));
        row.createCell(14).setCellValue("9123456780");
        row.createCell(15).setCellValue("test@store.com");
        row.createCell(16).setCellValue("Super stockist");
        row.createCell(17).setCellValue(String.valueOf(data.getOrDefault("storeType", "Store")));
        row.createCell(18).setCellValue("123 Street");
        row.createCell(19).setCellValue(10);
        row.createCell(20).setCellValue(5000);
      }
      wb.write(baos);
    }
    return baos.toByteArray();
  }

  @Test
  void testRetailPmCannotUseOtherRetailPmPi() throws Exception {
    ProjectManager pm1 =
        projectMgrRepository
            .findByEmailIgnoreCase("deepak.pm@adjectus.com")
            .orElseThrow();
    pm1.setPassword(passwordEncoder.encode("password"));
    pm1.setIsOyo(false);
    projectMgrRepository.save(pm1);

    ProjectManager pm2 =
        projectMgrRepository
            .findByEmailIgnoreCase("rohan.v@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Rohan Verma");
                  pm.setEmail("rohan.v@adjectus.com");
                  pm.setRole("ROLE_PROJECT_MANAGER");
                  return pm;
                });
    pm2.setPassword(passwordEncoder.encode("password"));
    pm2.setIsOyo(false);
    projectMgrRepository.save(pm2);

    String pm1Token = getTokenFor("deepak.pm@adjectus.com", "password");
    String pm2Token = getTokenFor("rohan.v@adjectus.com", "password");

    String uniquePi = "PI-GUARD-PM1-" + System.currentTimeMillis();
    String normalizedPi = ProformaService.normalizeInvoiceNumber(uniquePi);

    // 1. PM 1 imports an audit with uniquePi
    byte[] excelPm1 =
        createRetailAuditExcel(
            List.of(
                Map.of(
                    "client", "Retail Client 1",
                    "proformaNum", uniquePi,
                    "proformaAmount", "25000",
                    "city", "Delhi")));

    MockMultipartFile filePm1 =
        new MockMultipartFile(
            "auditsFile",
            "pm1_audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excelPm1);
    MockMultipartFile piDocPm1 =
        new MockMultipartFile(
            "piDoc_" + normalizedPi, "doc.pdf", "application/pdf", "Dummy PDF".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(filePm1)
                .file(piDocPm1)
                .header("Authorization", "Bearer " + pm1Token))
        .andExpect(status().isOk());

    // 2. PM 2 tries to validate an Excel file using PM 1's PI
    byte[] excelPm2 =
        createRetailAuditExcel(
            List.of(
                Map.of(
                    "client", "Retail Client 1",
                    "proformaNum", uniquePi,
                    "proformaAmount", "25000",
                    "city", "Delhi")));

    MockMultipartFile filePm2 =
        new MockMultipartFile(
            "auditsFile",
            "pm2_audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excelPm2);

    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(filePm2)
                .header("Authorization", "Bearer " + pm2Token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].field").value("proformaNum"))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("belongs to another project manager")));

    // 3. PM 2 directly attempts import -> should return 400 Bad Request
    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(filePm2)
                .file(piDocPm1)
                .header("Authorization", "Bearer " + pm2Token))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testPiCannotHaveMultipleClientsInSameFile() throws Exception {
    String pmToken = getPmToken();
    String uniquePi = "PI-MULTI-CLI-" + System.currentTimeMillis();

    Client clientAlpha = clientRepository.save(new Client(null, "Client Alpha", "RBM Alpha", "9876543210"));
    brandRepository.save(new Brand(null, "Brand Alpha", clientAlpha));

    Client clientBeta = clientRepository.save(new Client(null, "Client Beta", "RBM Beta", "9876543211"));
    brandRepository.save(new Brand(null, "Brand Beta", clientBeta));

    byte[] excel =
        createRetailAuditExcel(
            List.of(
                Map.of("client", "Client Alpha", "brand", "Brand Alpha", "proformaNum", uniquePi, "proformaAmount", "15000", "city", "Delhi"),
                Map.of("client", "Client Beta", "brand", "Brand Beta", "proformaNum", uniquePi, "proformaAmount", "15000", "city", "Delhi")));

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "multi_client.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excel);

    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(file)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].field").value("proformaNum"))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("cannot be associated with multiple clients")));
  }

  @Test
  void testPiCannotBeUsedForDifferentClientThanExisting() throws Exception {
    String pmToken = getPmToken();
    String uniquePi = "PI-DIFF-CLI-" + System.currentTimeMillis();
    String normalizedPi = ProformaService.normalizeInvoiceNumber(uniquePi);

    Client clientOrig = clientRepository.save(new Client(null, "Client Original", "RBM 1", "9876543210"));
    brandRepository.save(new Brand(null, "Brand Original", clientOrig));

    Client clientDiff = clientRepository.save(new Client(null, "Client New Different", "RBM 2", "9876543211"));
    brandRepository.save(new Brand(null, "Brand Different", clientDiff));

    // 1. Create audit under Client Original
    byte[] excel1 =
        createRetailAuditExcel(
            List.of(
                Map.of("client", "Client Original", "brand", "Brand Original", "proformaNum", uniquePi, "proformaAmount", "30000", "city", "Delhi")));

    MockMultipartFile file1 =
        new MockMultipartFile(
            "auditsFile",
            "orig.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excel1);
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + normalizedPi, "doc.pdf", "application/pdf", "Dummy PDF".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(file1)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // 2. Validate with same PI but different client
    byte[] excel2 =
        createRetailAuditExcel(
            List.of(
                Map.of("client", "Client New Different", "brand", "Brand Different", "proformaNum", uniquePi, "proformaAmount", "30000", "city", "Delhi")));

    MockMultipartFile file2 =
        new MockMultipartFile(
            "auditsFile",
            "diff.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excel2);

    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(file2)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].field").value("proformaNum"))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("is already associated with client 'Client Original'")));
  }

  @Test
  void testOyoPiCannotBeUsedInRetail() throws Exception {
    ProjectManager oyoPm =
        projectMgrRepository
            .findByEmailIgnoreCase("amit.p@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Amit Patel");
                  pm.setEmail("amit.p@adjectus.com");
                  pm.setRole("ROLE_PROJECT_MANAGER");
                  return pm;
                });
    oyoPm.setIsOyo(true);
    oyoPm.setPassword(passwordEncoder.encode("password"));
    projectMgrRepository.save(oyoPm);

    String oyoPiNum = "PI-OYO-DISALLOW-" + System.currentTimeMillis();
    ProformaInvoice oyoPi = new ProformaInvoice();
    oyoPi.setNumber(ProformaService.normalizeInvoiceNumber(oyoPiNum));
    oyoPi.setAmount(50000);
    oyoPi.setGst(9000);
    oyoPi.setCreationDate(LocalDate.now());
    oyoPi.setProjectManager(oyoPm);
    proformaRepository.save(oyoPi);

    // Retail PM tries to use oyoPiNum in retail import
    String retailPmToken = getPmToken();
    byte[] excel =
        createRetailAuditExcel(
            List.of(
                Map.of("client", "Some Retail Client", "proformaNum", oyoPiNum, "proformaAmount", "50000", "city", "Delhi")));

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "retail_disallow.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excel);

    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(file)
                .header("Authorization", "Bearer " + retailPmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].field").value("proformaNum"))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("is an Oyo PI number")));
  }

  @Test
  void testValidateAndImportAuditScheduledForAnyDayOrTime() throws Exception {
    String pmToken = getPmToken();
    String piNum = "PI-PAST-DATE-TIME-" + System.currentTimeMillis();
    String pastDateStr = LocalDate.now().minusDays(5).toString();
    String pastFromTime = "00:01";

    byte[] excel =
        createRetailAuditExcel(
            List.of(
                Map.of(
                    "client", "Past Time Client",
                    "proformaNum", piNum,
                    "proformaAmount", "25000",
                    "city", "Delhi",
                    "fromDate", pastDateStr,
                    "toDate", pastDateStr,
                    "fromTime", pastFromTime,
                    "toTime", "23:59")));

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "past_date_time.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excel);

    // 1. Validate should be valid (not rejected for past date or past time)
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(file)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true));

    // 2. Import should succeed
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + piNum,
            "invoice.pdf",
            "application/pdf",
            "dummy invoice content".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(file)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1));
  }
}
