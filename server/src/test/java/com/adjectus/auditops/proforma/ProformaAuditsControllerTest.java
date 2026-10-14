package com.adjectus.auditops.proforma;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.Map;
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
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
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
  @Autowired private CityRepository cityRepository;
  @Autowired private AuditRepository auditRepository;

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

    // Verify GET /api/proformas/{id} includes purchaseOrderDocumentUrl
    mockMvc
        .perform(get("/api/proformas/" + createdId).header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.purchaseOrderDocumentUrl").value(poUrl));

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
  }

  @Test
  void testProformaDocumentNotFoundWhenEmpty() throws Exception {
    String pmToken = getPmToken();

    // Proforma 1 has no documents attached by default
    mockMvc
        .perform(
            get("/api/proformas/1/purchase-order-document")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            get("/api/proformas/1/invoice-document").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isNotFound());
  }

  @Test
  void testDownloadAuditsTemplate() throws Exception {
    MvcResult result =
        mockMvc
            .perform(get("/api/proformas/audits-template"))
            .andExpect(status().isOk())
            .andExpect(
                header()
                    .string("Content-Disposition", "attachment; filename=\"audits_template.xlsx\""))
            .andExpect(
                header()
                    .string(
                        "Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .andReturn();

    byte[] content = result.getResponse().getContentAsByteArray();
    assertThat(content).isNotEmpty();

    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(content))) {
      Sheet sheet = wb.getSheet("Audits");
      assertThat(sheet).isNotNull();
      Row headerRow = sheet.getRow(0);
      assertThat(headerRow).isNotNull();

      String[] expectedHeaders = {
        "Party name",
        "Store Code*",
        "Phone",
        "Email",
        "Type (Warehouse, Store, ...)*",
        "Super/Sub-stockist (Warehouse)",
        "Shift*",
        "Address*",
        "City*",
        "Brand*",
        "SOH*",
        "Stock Value",
        "Scheduled Date"
      };

      for (int i = 0; i < expectedHeaders.length; i++) {
        assertThat(headerRow.getCell(i).getStringCellValue()).isEqualTo(expectedHeaders[i]);
      }
    }
  }

  @Test
  void testCreateProformaWithStandardAuditsTemplate() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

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
  void testCreateProformaWithPartyNameHeader() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Party name",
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

      String uniqueStoreCode = "STORE-PARTY-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Party Store Alpha");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(2).setCellValue("9123456789");
      row.createCell(3).setCellValue("party@store.com");
      row.createCell(4).setCellValue("Sub stockist");
      row.createCell(5).setCellValue("Retailer");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("100 Party Road");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Party Brand");
      row.createCell(10).setCellValue(50);
      row.createCell(11).setCellValue(10000);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-PARTY-" + System.currentTimeMillis();
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .header("Authorization", "Bearer " + pmToken)
                    .param("number", uniquePiNumber)
                    .param("amount", "180000")
                    .param("clientId", String.valueOf(client.getId()))
                    .param("client", client.getName()))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    Long piId = json.get("id").asLong();

    MvcResult auditsResult =
        mockMvc
            .perform(
                get("/api/proformas/" + piId + "/audits")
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
    assertThat(firstAudit.get("store").get("name").asText()).isEqualTo("Party Store Alpha");
  }

  @Test
  void testCreateProformaStandardTemplateValidationFailure() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);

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

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Incomplete Store");
      row.createCell(1).setCellValue("INC-01");
      // missing phone, stockist type, store type, shift, address, city, brand, soh, stock value
      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", "PI-ERR-" + System.currentTimeMillis())
                .param("amount", "10000")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testProformaFuzzyDuplicateRejection() throws Exception {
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
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Store Fuzzy 1");
      row.createCell(1).setCellValue("STORE-FUZZY-" + System.currentTimeMillis());
      row.createCell(2).setCellValue("9876543211");
      row.createCell(3).setCellValue("fuzzy@test.com");
      row.createCell(4).setCellValue("Super stockist");
      row.createCell(5).setCellValue(city.getName());
      row.createCell(8).setCellValue(client.getRegionalBizMgr());
      row.createCell(9).setCellValue(client.getRbmNum());
      row.createCell(12).setCellValue(client.getName());
      row.createCell(13).setCellValue("456 Fuzzy Lane");
      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    long suffix = System.currentTimeMillis();
    String formattedNumber = "INV-2026-" + suffix;
    String normalized = "INV2026" + suffix;

    // 1. First creation succeeds and normalizes number
    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", formattedNumber)
                .param("amount", "150000")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.number").value(normalized));

    // 2. Second creation with mixed-case and spaces is rejected as duplicate
    String duplicateVariant = "inv 2026 " + suffix;
    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", duplicateVariant)
                .param("amount", "150000")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("already in use")
                    .contains(normalized));
  }

  @Test
  void testProformaEmptyOrInvalidNumber() throws Exception {
    String pmToken = getPmToken();
    byte[] dummyBytes = new byte[10];
    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            dummyBytes);

    // Only dashes and spaces
    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", "---   ---")
                .param("amount", "50000")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testCreateProformaWithScheduledAuditDateDirectlyScheduled() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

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
    assertThat(firstAudit.get("status").asText()).isEqualTo("scheduled");
    assertThat(firstAudit.get("scheduledDate").asText()).isEqualTo(futureDate.toString());

    long auditId = firstAudit.get("id").asLong();

    // Verify it is present in scheduled audits details
    mockMvc
        .perform(
            get("/api/audits/scheduled/" + auditId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scheduledDate").value(futureDate.toString()))
        .andExpect(jsonPath("$.status").value("scheduled"));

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
  void testCreateProformaWithPastScheduledDateRejected() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    LocalDate pastDate = LocalDate.now().minusDays(1);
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
      row.createCell(0).setCellValue("Past Date Store");
      row.createCell(1).setCellValue("STORE-PAST-" + System.currentTimeMillis());
      row.createCell(2).setCellValue("9123456781");
      row.createCell(3).setCellValue("past@store.com");
      row.createCell(4).setCellValue("Super stockist");
      row.createCell(5).setCellValue("Wholesaler");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("123 Past Lane");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Past Brand");
      row.createCell(10).setCellValue(50);
      row.createCell(11).setCellValue(20000);
      row.createCell(12).setCellValue(pastDate.toString());

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", "PI-PAST-" + System.currentTimeMillis())
                .param("amount", "250000")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Scheduled date must be after the current date"));
  }

  @Test
  void testCreateProformaWithNewTemplateAndOptionalFieldsOmitted() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    String storeCode1 = "STORE-OPT-1-" + System.currentTimeMillis();
    String storeCode2 = "STORE-OPT-2-" + System.currentTimeMillis();
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Store",
        "Store Code*",
        "Phone",
        "Email",
        "Type (Warehouse, Store, ...)*",
        "Super/Sub-stockist (Warehouse)",
        "Shift*",
        "Address*",
        "City*",
        "Brand*",
        "SOH*",
        "Stock Value",
        "Scheduled Date"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      // Row 1: Optional fields (Store, Phone, Stockist Type, Stock Value, Email, Scheduled Date) omitted
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue(""); // Store omitted
      row1.createCell(1).setCellValue(storeCode1); // Store Code*
      row1.createCell(2).setCellValue(""); // Phone omitted
      row1.createCell(3).setCellValue(""); // Email omitted
      row1.createCell(4).setCellValue("Warehouse scanning"); // Type (Warehouse, Store, ...)*
      row1.createCell(5).setCellValue(""); // Super/Sub-stockist (Warehouse) omitted
      row1.createCell(6).setCellValue("Day shift"); // Shift*
      row1.createCell(7).setCellValue("100 Optional Way"); // Address*
      row1.createCell(8).setCellValue(city.getName()); // City*
      row1.createCell(9).setCellValue("Optional Brand"); // Brand*
      row1.createCell(10).setCellValue(80); // SOH*
      row1.createCell(11).setCellValue(""); // Stock Value omitted

      // Row 2: All fields populated
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Fully Populated Store");
      row2.createCell(1).setCellValue(storeCode2);
      row2.createCell(2).setCellValue("9876543210");
      row2.createCell(3).setCellValue("opt@test.com");
      row2.createCell(4).setCellValue("Distributor");
      row2.createCell(5).setCellValue("Super stockist");
      row2.createCell(6).setCellValue("Night shift");
      row2.createCell(7).setCellValue("200 Complete Way");
      row2.createCell(8).setCellValue(city.getName());
      row2.createCell(9).setCellValue("Complete Brand");
      row2.createCell(10).setCellValue(150);
      row2.createCell(11).setCellValue(75000);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-OPT-" + System.currentTimeMillis();
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .param("number", uniquePiNumber)
                    .param("amount", "200000")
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
    assertThat(auditsJson.size()).isEqualTo(2);

    // Verify first audit has optional fields as null
    JsonNode audit1 = auditsJson.get(0);
    assertThat(audit1.get("stockQty").asInt()).isEqualTo(80);
    assertThat(audit1.get("store").get("name").isNull()).isTrue();
    assertThat(audit1.get("store").get("phoneNum").isNull()).isTrue();
    assertThat(audit1.get("store").get("stockistType").isNull()).isTrue();
    assertThat(audit1.get("store").get("code").asText()).isEqualTo(storeCode1);
    assertThat(audit1.get("store").get("storeType").get("name").asText())
        .isEqualTo("Warehouse scanning");

    Audit savedAudit1 = auditRepository.findById(audit1.get("id").asLong()).orElseThrow();
    assertThat(savedAudit1.getStockValue()).isNull();
    assertThat(savedAudit1.getStore().getName()).isNull();
    assertThat(savedAudit1.getStore().getPhoneNum()).isNull();
    assertThat(savedAudit1.getStore().getStockistType()).isNull();

    // Verify second audit has optional fields populated
    JsonNode audit2 = auditsJson.get(1);
    assertThat(audit2.get("stockQty").asInt()).isEqualTo(150);
    assertThat(audit2.get("store").get("name").asText()).isEqualTo("Fully Populated Store");
    assertThat(audit2.get("store").get("phoneNum").asText()).isEqualTo("9876543210");
    assertThat(audit2.get("store").get("stockistType").asText()).isEqualTo("SUPER_STOCKIST");
    assertThat(audit2.get("store").get("code").asText()).isEqualTo(storeCode2);
    assertThat(audit2.get("store").get("storeType").get("name").asText())
        .isEqualTo("Distributor");

    Audit savedAudit2 = auditRepository.findById(audit2.get("id").asLong()).orElseThrow();
    assertThat(savedAudit2.getStockValue()).isEqualTo(75000);
    assertThat(savedAudit2.getStore().getName()).isEqualTo("Fully Populated Store");
    assertThat(savedAudit2.getStore().getPhoneNum()).isEqualTo("9876543210");
    assertThat(savedAudit2.getStore().getStockistType()).isEqualTo(StockistType.SUPER_STOCKIST);
  }

  @Test
  void testValidateAuditsValidFile() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().stream().findFirst().orElseThrow();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Store", "Store Code*", "Phone", "Email", "Type (Warehouse, Store, ...)*",
        "Super/Sub-stockist (Warehouse)", "Shift*", "Address*", "City*", "Brand*",
        "SOH*", "Stock Value", "Scheduled Date"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Valid Store");
      row1.createCell(1).setCellValue("STORE-VAL-1");
      row1.createCell(2).setCellValue("9998887776");
      row1.createCell(3).setCellValue("test@valid.com");
      row1.createCell(4).setCellValue("Warehouse");
      row1.createCell(5).setCellValue("Super stockist");
      row1.createCell(6).setCellValue("Day shift");
      row1.createCell(7).setCellValue("100 Sample Road");
      row1.createCell(8).setCellValue(city.getName());
      row1.createCell(9).setCellValue("Valid Brand");
      row1.createCell(10).setCellValue(250);
      row1.createCell(11).setCellValue(50000);
      row1.createCell(12).setCellValue(LocalDate.now().plusDays(10).toString());
      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.totalRows").value(1))
        .andExpect(jsonPath("$.errorCount").value(0))
        .andExpect(jsonPath("$.rows[0].storeCode").value("STORE-VAL-1"))
        .andExpect(jsonPath("$.rows[0].city").value(city.getName()));
  }

  @Test
  void testValidateAuditsInvalidFileHighlightsMistakes() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().stream().findFirst().orElseThrow();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Store", "Store Code*", "Phone", "Email", "Type (Warehouse, DB, ...)*",
        "Super/Sub-stockist (Warehouse)", "Shift*", "Address*", "City*", "Brand*",
        "SOH*", "Stock Value", "Scheduled Date"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      // Row 2: Invalid city and invalid shift
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store Bad City");
      row1.createCell(1).setCellValue("STORE-ERR-1");
      row1.createCell(4).setCellValue("Warehouse");
      row1.createCell(6).setCellValue("Afternoon shift"); // Invalid shift!
      row1.createCell(7).setCellValue("100 Road");
      row1.createCell(8).setCellValue("NonExistentCityXYZ"); // Invalid city!
      row1.createCell(9).setCellValue("Brand A");
      row1.createCell(10).setCellValue(100);

      // Row 3: Missing store code, invalid SOH, past scheduled date
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Store Missing Code");
      row2.createCell(1).setCellValue(""); // Missing store code!
      row2.createCell(4).setCellValue("Warehouse");
      row2.createCell(6).setCellValue("Night shift");
      row2.createCell(7).setCellValue("200 Road");
      row2.createCell(8).setCellValue(city.getName());
      row2.createCell(9).setCellValue("Brand B");
      row2.createCell(10).setCellValue("not-a-number"); // Invalid SOH!
      row2.createCell(12).setCellValue("2020-01-01"); // Past date!

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas/validate-audits")
                    .file(auditsFile)
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(false))
            .andExpect(jsonPath("$.totalRows").value(2))
            .andExpect(jsonPath("$.errorCount").isNumber())
            .andReturn();

    String content = result.getResponse().getContentAsString();
    JsonNode resNode = objectMapper.readTree(content);
    assertThat(resNode.get("errorCount").asInt()).isGreaterThanOrEqualTo(4);

    JsonNode errors = resNode.get("errors");
    boolean foundCityError = false;
    boolean foundShiftError = false;
    boolean foundStoreCodeError = false;
    boolean foundSohError = false;
    boolean foundDateError = false;

    for (JsonNode err : errors) {
      String field = err.get("field").asText();
      if ("city".equals(field)) foundCityError = true;
      if ("shift".equals(field)) foundShiftError = true;
      if ("storeCode".equals(field)) foundStoreCodeError = true;
      if ("soh".equals(field)) foundSohError = true;
      if ("scheduledDate".equals(field)) foundDateError = true;
    }

    assertThat(foundCityError).isTrue();
    assertThat(foundShiftError).isTrue();
    assertThat(foundStoreCodeError).isTrue();
    assertThat(foundSohError).isTrue();
    assertThat(foundDateError).isTrue();

    JsonNode rows = resNode.get("rows");
    assertThat(rows.get(0).get("_hasError").asBoolean()).isTrue();
    assertThat(rows.get(1).get("_hasError").asBoolean()).isTrue();
  }

  @Test
  void testValidateAuditsSuggestsSimilarCityNamesForTypo() throws Exception {
    String pmToken = getPmToken();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Store", "Store Code*", "Phone", "Email", "Type (Warehouse, DB, ...)*",
        "Super/Sub-stockist (Warehouse)", "Shift*", "Address*", "City*", "Brand*",
        "SOH*", "Stock Value", "Scheduled Date"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Store Typo City");
      row.createCell(1).setCellValue("STORE-TYPO-1");
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("100 Marine Drive");
      row.createCell(8).setCellValue("Mumbay"); // Typo for Mumbai!
      row.createCell(9).setCellValue("Brand Alpha");
      row.createCell(10).setCellValue(50);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas/validate-audits")
                    .file(auditsFile)
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(false))
            .andExpect(jsonPath("$.errorCount").value(1))
            .andReturn();

    JsonNode resNode = objectMapper.readTree(result.getResponse().getContentAsString());
    JsonNode errors = resNode.get("errors");
    assertThat(errors).isNotEmpty();

    JsonNode cityError = errors.get(0);
    assertThat(cityError.get("field").asText()).isEqualTo("city");
    assertThat(cityError.get("message").asText()).contains("City 'Mumbay' does not exist in the database. Did you mean:");
    assertThat(cityError.get("message").asText()).contains("Mumbai");

    JsonNode suggestions = cityError.get("suggestions");
    assertThat(suggestions).isNotNull();
    assertThat(suggestions.size()).isGreaterThanOrEqualTo(1);
    assertThat(suggestions.get(0).asText()).contains("Mumbai");
  }
}
