package com.adjectus.silver.proforma;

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
import com.adjectus.silver.city.City;
import com.adjectus.silver.city.CityRepository;
import com.adjectus.silver.client.Client;
import com.adjectus.silver.client.ClientRepository;

@SpringBootTest
@ActiveProfiles("dev")
public class ProformaAuditsControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepository;
  @Autowired private CityRepository cityRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    Map<String, String> request = Map.of("email", "pm@adjectus.com", "password", "password");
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
}
