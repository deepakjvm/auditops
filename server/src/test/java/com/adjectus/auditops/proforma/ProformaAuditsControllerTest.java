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
  @Autowired private ProformaRepository proformaRepository;
  @Autowired private com.adjectus.auditops.internalauditor.InternalAuditorRepository internalAuditorRepository;
  @Autowired private com.adjectus.auditops.audit.AssignedEmpRepository assignedEmpRepository;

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
        "Client*",
        "RBM",
        "RBM No.",
        "PI No.*",
        "PI Amount",
        "Party Code",
        "Party Name",
        "Audit Date",
        "From Time",
        "To Time",
        "Brand*",
        "City*",
        "Phone",
        "Email",
        "Address",
        "SOH",
        "Stock Value",
        "Commercial*",
        "Sub/Super-stockist (Distributor)",
        "Internal Team",
        "Shift*",
        "Type (Warehouse, Store, ...)*",
        "Vendor",
        "Vendor Phone No.s",
        "Vendor Fee",
        "Vendor Agents",
        "Vendor Agent Phone No.s",
        "Freelancers",
        "Freelancers Phone No.s",
        "Freelancers Fee"
      };

      assertThat(headerRow.getLastCellNum()).isEqualTo((short) expectedHeaders.length);
      for (int i = 0; i < expectedHeaders.length; i++) {
        assertThat(headerRow.getCell(i).getStringCellValue()).isEqualTo(expectedHeaders[i]);
      }
    }
  }

  @Test
  void testDownloadAuditsTemplateFromAuditsEndpoint() throws Exception {
    MvcResult result =
        mockMvc
            .perform(get("/api/audits/audits-template"))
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
      assertThat(headerRow.getCell(0).getStringCellValue()).isEqualTo("Client*");
      assertThat(headerRow.getCell(1).getStringCellValue()).isEqualTo("RBM");
      assertThat(headerRow.getCell(2).getStringCellValue()).isEqualTo("RBM No.");
      assertThat(headerRow.getCell(3).getStringCellValue()).isEqualTo("PI No.*");
      assertThat(headerRow.getCell(4).getStringCellValue()).isEqualTo("PI Amount");
    }
  }

  @Test
  void testValidateAndImportAuditsWithPiDocument() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().get(0);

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
        "Type (Warehouse, Store, ...)*",
        "Brand*",
        "City*",
        "Shift*",
        "Party name",
        "Store Code",
        "Phone",
        "Email",
        "Super/Sub-stockist (Warehouse)",
        "Address",
        "SOH",
        "Stock Value",
        "Scheduled Date",
        "From Time",
        "To Time",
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
      row.createCell(5).setCellValue("Retail Store");
      row.createCell(6).setCellValue("Import Brand");
      row.createCell(7).setCellValue(city.getName());
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue("Import Store Party");
      row.createCell(10).setCellValue(storeCode);
      row.createCell(11).setCellValue("9123456780");
      row.createCell(12).setCellValue("import@store.com");
      row.createCell(13).setCellValue("Super stockist");
      row.createCell(14).setCellValue("456 Import Street");
      row.createCell(15).setCellValue(80);
      row.createCell(16).setCellValue(120000);
      row.createCell(17).setCellValue("2026-11-20");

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
  void testValidateAndImportAuditWithCityGoa() throws Exception {
    String pmToken = getPmToken();

    String piNum = "PI-GOA-" + System.currentTimeMillis();
    String piNum2 = "PI-DELHI-" + System.currentTimeMillis();
    String storeCode = "STORE-GOA-" + System.currentTimeMillis();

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
        "Type (Warehouse, Store, ...)*",
        "Brand*",
        "City*",
        "Shift*",
        "Party name",
        "Store Code",
        "Phone",
        "Email",
        "Super/Sub-stockist (Warehouse)",
        "Address",
        "SOH",
        "Stock Value",
        "Scheduled Date",
        "From Time",
        "To Time",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Goa Test Client");
      row.createCell(1).setCellValue("RBM Goa");
      row.createCell(2).setCellValue("9876543210");
      row.createCell(3).setCellValue(piNum);
      row.createCell(4).setCellValue(150000);
      row.createCell(5).setCellValue("Retail Store");
      row.createCell(6).setCellValue("Goa Brand");
      row.createCell(7).setCellValue("Goa");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue("Goa Beachside Mart");
      row.createCell(10).setCellValue(storeCode);
      row.createCell(11).setCellValue("9123456789");
      row.createCell(12).setCellValue("goa@store.com");
      row.createCell(13).setCellValue("Super stockist");
      row.createCell(14).setCellValue("Calangute Beach Road, Goa");
      row.createCell(15).setCellValue(50);
      row.createCell(16).setCellValue(100000);
      row.createCell(17).setCellValue(LocalDate.now().plusDays(5).toString());

      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Delhi Test Client");
      row2.createCell(1).setCellValue("RBM Delhi");
      row2.createCell(2).setCellValue("9876543211");
      row2.createCell(3).setCellValue(piNum2);
      row2.createCell(4).setCellValue(200000);
      row2.createCell(5).setCellValue("Retail Store");
      row2.createCell(6).setCellValue("Delhi Brand");
      row2.createCell(7).setCellValue("Delhi");
      row2.createCell(8).setCellValue("Day shift");
      row2.createCell(9).setCellValue("Delhi Connaught Place");
      row2.createCell(10).setCellValue("STORE-DELHI-" + System.currentTimeMillis());
      row2.createCell(11).setCellValue("9123456788");
      row2.createCell(12).setCellValue("delhi@store.com");
      row2.createCell(13).setCellValue("Super stockist");
      row2.createCell(14).setCellValue("Connaught Place, Delhi");
      row2.createCell(15).setCellValue(60);
      row2.createCell(16).setCellValue(150000);
      row2.createCell(17).setCellValue(LocalDate.now().plusDays(3).toString());

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "import_audits_goa_delhi.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    // 1. Validate file with City = "Goa" and "Delhi"
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.errorCount").value(0))
        .andExpect(jsonPath("$.totalRows").value(2))
        .andExpect(jsonPath("$.rows[0].city").value("Goa"))
        .andExpect(jsonPath("$.rows[0]._hasError").value(false))
        .andExpect(jsonPath("$.rows[0]._errors.city").doesNotExist())
        .andExpect(jsonPath("$.rows[1].city").value("Delhi"))
        .andExpect(jsonPath("$.rows[1]._hasError").value(false))
        .andExpect(jsonPath("$.rows[1]._errors.city").doesNotExist());

    // 2. Import file
    MockMultipartFile piDoc1 =
        new MockMultipartFile(
            "piDoc_" + ProformaService.normalizeInvoiceNumber(piNum), "pi1.pdf", "application/pdf", "PDF1".getBytes());
    MockMultipartFile piDoc2 =
        new MockMultipartFile(
            "piDoc_" + ProformaService.normalizeInvoiceNumber(piNum2), "pi2.pdf", "application/pdf", "PDF2".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(auditsFile)
                .file(piDoc1)
                .file(piDoc2)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(2))
        .andExpect(jsonPath("$.proformasCount").value(2));

    // Verify imported audit and store in DB
    String normalizedPi = ProformaService.normalizeInvoiceNumber(piNum);
    Optional<ProformaInvoice> createdPi = proformaRepository.findByNumber(normalizedPi);
    assertThat(createdPi).isPresent();
    List<Audit> audits = auditRepository.findByProforma(createdPi.get());
    assertThat(audits).hasSize(1);
    assertThat(audits.get(0).getStore().getCity().getName()).isEqualTo("Goa");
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

      // Row 3: Missing store code, party name, and address, invalid SOH, past scheduled date
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue(""); // Missing party name!
      row2.createCell(1).setCellValue(""); // Missing store code!
      row2.createCell(4).setCellValue("Warehouse");
      row2.createCell(6).setCellValue("Night shift");
      row2.createCell(7).setCellValue(""); // Missing address!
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
      row.createCell(8).setCellValue("Mumbay"); // Very close typo (Levenshtein dist 1) for Mumbai!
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

    // 1. Very close distance typo: accepted and auto-corrected to "Mumbai" with modification recorded
    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.errorCount").value(0))
        .andExpect(jsonPath("$.rows[0].city").value("Mumbai"))
        .andExpect(jsonPath("$.modifications[0].field").value("city"))
        .andExpect(jsonPath("$.modifications[0].originalValue").value("Mumbay"))
        .andExpect(jsonPath("$.modifications[0].modifiedValue").value("Mumbai"));

    // 2. Far off distance: rejected with suggestions and invalid value displayed
    ByteArrayOutputStream baosFarOff = new ByteArrayOutputStream();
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
      row.createCell(0).setCellValue("Store Far Off City");
      row.createCell(1).setCellValue("STORE-FAR-1");
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("200 Road");
      row.createCell(8).setCellValue("AtlantisFarAway");
      row.createCell(9).setCellValue("Brand Alpha");
      row.createCell(10).setCellValue(50);

      wb.write(baosFarOff);
    }

    MockMultipartFile farOffFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baosFarOff.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(farOffFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errorCount").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("city"))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("AtlantisFarAway")))
        .andExpect(jsonPath("$.rows[0].city").value("AtlantisFarAway"));
  }

  @Test
  void testValidateAuditsWithInternalAuditorsValidation() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().stream().findFirst().orElseThrow();
    List<com.adjectus.auditops.internalauditor.InternalAuditor> auditors = internalAuditorRepository.findAll();
    assertThat(auditors.size()).isGreaterThanOrEqualTo(2);
    String auditor1 = auditors.get(0).getName();
    String auditor2 = auditors.stream()
        .map(com.adjectus.auditops.internalauditor.InternalAuditor::getName)
        .filter(n -> !n.equalsIgnoreCase(auditor1))
        .findFirst()
        .orElseThrow();

    // 1. Valid audits file with single and comma-separated internal team auditors
    ByteArrayOutputStream baosValid = new ByteArrayOutputStream();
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
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store Alpha");
      row1.createCell(1).setCellValue("STORE-IT-VAL-1");
      row1.createCell(4).setCellValue("Warehouse");
      row1.createCell(6).setCellValue("Day shift");
      row1.createCell(7).setCellValue("100 Road");
      row1.createCell(8).setCellValue(city.getName());
      row1.createCell(9).setCellValue("Brand A");
      row1.createCell(10).setCellValue(100);
      row1.createCell(12).setCellValue(LocalDate.now().plusDays(2).toString());
      row1.createCell(13).setCellValue(auditor1 + ", " + auditor2);

      wb.write(baosValid);
    }

    MockMultipartFile validFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baosValid.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(validFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.errorCount").value(0))
        .andExpect(jsonPath("$.rows[0].internalTeam").value(auditor1 + ", " + auditor2));

    // 2. Invalid audits file with an unknown internal auditor name
    ByteArrayOutputStream baosInvalid = new ByteArrayOutputStream();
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
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store Beta");
      row1.createCell(1).setCellValue("STORE-IT-VAL-2");
      row1.createCell(4).setCellValue("Warehouse");
      row1.createCell(6).setCellValue("Day shift");
      row1.createCell(7).setCellValue("200 Road");
      row1.createCell(8).setCellValue(city.getName());
      row1.createCell(9).setCellValue("Brand B");
      row1.createCell(10).setCellValue(200);
      row1.createCell(12).setCellValue(LocalDate.now().plusDays(3).toString());
      row1.createCell(13).setCellValue("UnknownAuditorXYZ999");

      wb.write(baosInvalid);
    }

    MockMultipartFile invalidFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baosInvalid.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(invalidFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errorCount").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("internalTeam"))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("UnknownAuditorXYZ999")));

    // 3. Audits file with internal team auditor but MISSING scheduled date (business rule violation)
    ByteArrayOutputStream baosNoDate = new ByteArrayOutputStream();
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
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store Gamma");
      row1.createCell(1).setCellValue("STORE-IT-VAL-3");
      row1.createCell(4).setCellValue("Warehouse");
      row1.createCell(6).setCellValue("Day shift");
      row1.createCell(7).setCellValue("300 Road");
      row1.createCell(8).setCellValue(city.getName());
      row1.createCell(9).setCellValue("Brand C");
      row1.createCell(10).setCellValue(300);
      // Scheduled date deliberately omitted
      row1.createCell(13).setCellValue(auditor1);

      wb.write(baosNoDate);
    }

    MockMultipartFile noDateFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baosNoDate.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(noDateFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errorCount").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("internalTeam"))
        .andExpect(
            jsonPath("$.errors[0].message")
                .value("Scheduled date is required when internal team auditors are assigned."));
  }

  @Test
  void testCreateProformaWithInternalAuditorAssignment() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);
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

  @Test
  void testCreateProformaWithInvalidInternalAuditorFails() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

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

      String uniqueStoreCode = "STORE-BAD-AUDITOR-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Bad Auditor Store");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("123 Road");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Bad Brand");
      row.createCell(10).setCellValue(100);
      row.createCell(12).setCellValue(LocalDate.now().plusDays(5).toString());
      row.createCell(13).setCellValue("Ghost Auditor Not In DB");

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-BAD-AUDITOR-" + System.currentTimeMillis();
    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", uniquePiNumber)
                .param("amount", "100000")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Ghost Auditor Not In DB"));
  }

  @Test
  void testCreateProformaWithInternalAuditorsWithoutScheduledDateFails() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);
    List<com.adjectus.auditops.internalauditor.InternalAuditor> auditors = internalAuditorRepository.findAll();
    assertThat(auditors).isNotEmpty();
    String auditorName = auditors.get(0).getName();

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

      String uniqueStoreCode = "STORE-NO-SCHED-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("No Schedule Store");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("789 Road");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Brand X");
      row.createCell(10).setCellValue(100);
      // Scheduled date deliberately omitted (cell 12)
      row.createCell(13).setCellValue(auditorName);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-NO-SCHED-" + System.currentTimeMillis();
    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(auditsFile)
                .param("number", uniquePiNumber)
                .param("amount", "100000")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest())
        .andExpect(
            result ->
                assertThat(result.getResponse().getContentAsString())
                    .contains("Scheduled date is required when internal team auditors are assigned"));
  }

  @Test
  void testValidateAuditsWithUniqueFirstNameAuditorExpandsToFullName() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().get(0);
    List<com.adjectus.auditops.internalauditor.InternalAuditor> auditors = internalAuditorRepository.findAll();
    assertThat(auditors).isNotEmpty();
    com.adjectus.auditops.internalauditor.InternalAuditor auditor = auditors.get(0);
    String fullName = auditor.getName();
    String firstName = fullName.trim().split("\\s+")[0];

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

      String uniqueStoreCode = "STORE-FIRST-NAME-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("First Name Store");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("100 Road");
      row.createCell(8).setCellValue(city.getName());
      row.createCell(9).setCellValue("Brand F");
      row.createCell(10).setCellValue(100);
      row.createCell(12).setCellValue(LocalDate.now().plusDays(5).toString());
      // Provide only first name:
      row.createCell(13).setCellValue(firstName);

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
        .andExpect(jsonPath("$.errorCount").value(0))
        .andExpect(jsonPath("$.rows[0].internalTeam").value(fullName))
        .andExpect(jsonPath("$.modifications[0].field").value("internalTeam"))
        .andExpect(jsonPath("$.modifications[0].originalValue").value(firstName))
        .andExpect(jsonPath("$.modifications[0].modifiedValue").value(fullName));
  }

  @Test
  void testValidateAuditsWithDuplicateFirstNameAuditorDoesNotModify() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().get(0);
    List<com.adjectus.auditops.internalauditor.InternalAuditor> auditors = internalAuditorRepository.findAll();
    assertThat(auditors).isNotEmpty();
    String existingFullName = auditors.get(0).getName();
    String firstName = existingFullName.trim().split("\\s+")[0];

    // Create a temporary auditor with the same first name
    com.adjectus.auditops.internalauditor.InternalAuditor dupAuditor =
        new com.adjectus.auditops.internalauditor.InternalAuditor();
    dupAuditor.setName(firstName + " DuplicateSurName");
    dupAuditor.setEmail("dup" + System.currentTimeMillis() + "@test.com");
    dupAuditor.setEmployeeCode("DUP" + System.currentTimeMillis());
    dupAuditor.setPhoneNum("9888888888");
    dupAuditor.setLocation("Mumbai");
    dupAuditor = internalAuditorRepository.save(dupAuditor);

    try {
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

        Row row = sheet.createRow(1);
        row.createCell(0).setCellValue("Dup Store");
        row.createCell(1).setCellValue("STORE-DUP-" + System.currentTimeMillis());
        row.createCell(4).setCellValue("Warehouse");
        row.createCell(6).setCellValue("Day shift");
        row.createCell(7).setCellValue("100 Road");
        row.createCell(8).setCellValue(city.getName());
        row.createCell(9).setCellValue("Brand D");
        row.createCell(10).setCellValue(100);
        row.createCell(12).setCellValue(LocalDate.now().plusDays(5).toString());
        // Provide the shared first name:
        row.createCell(13).setCellValue(firstName);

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
          .andExpect(jsonPath("$.valid").value(false))
          .andExpect(jsonPath("$.errorCount").value(1))
          .andExpect(jsonPath("$.errors[0].field").value("internalTeam"))
          .andExpect(
              jsonPath("$.errors[0].message")
                  .value(
                      org.hamcrest.Matchers.containsString(
                          "Multiple internal auditors found with first name '" + firstName + "'")))
          .andExpect(jsonPath("$.rows[0].internalTeam").value(firstName));
    } finally {
      internalAuditorRepository.delete(dupAuditor);
    }
  }

  @Test
  void testCreateProformaWithCloseCityTypoAndFirstNameAuditorSucceeds() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    List<com.adjectus.auditops.internalauditor.InternalAuditor> auditors = internalAuditorRepository.findAll();
    assertThat(auditors).isNotEmpty();
    com.adjectus.auditops.internalauditor.InternalAuditor auditor = auditors.get(0);
    String fullName = auditor.getName();
    String firstName = fullName.trim().split("\\s+")[0];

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

      String uniqueStoreCode = "STORE-AUTO-MOD-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Auto Mod Store");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(4).setCellValue("Warehouse");
      row.createCell(6).setCellValue("Day shift");
      row.createCell(7).setCellValue("500 Auto Blvd");
      row.createCell(8).setCellValue("Mumbay"); // Typo for Mumbai (dist 1)
      row.createCell(9).setCellValue("Brand Auto");
      row.createCell(10).setCellValue(100);
      row.createCell(12).setCellValue(LocalDate.now().plusDays(5).toString());
      row.createCell(13).setCellValue(firstName); // First name only

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String uniquePiNumber = "PI-AUTO-MOD-" + System.currentTimeMillis();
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
            .andReturn();

    JsonNode jsonNode = objectMapper.readTree(result.getResponse().getContentAsString());
    long createdId = jsonNode.get("id").asLong();

    // Verify audit is created and city is resolved to "Mumbai"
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
    JsonNode auditNode = auditsJson.get(0);
    assertThat(auditNode.get("status").asText()).isEqualTo("assigned");

    long auditId = auditNode.get("id").asLong();
    Audit createdAudit = auditRepository.findById(auditId).orElseThrow();
    assertThat(createdAudit.getStore().getCity().getName()).isEqualTo("Mumbai");

    List<com.adjectus.auditops.audit.AssignedEmployee> assignments =
        assignedEmpRepository.findByAudit(createdAudit);
    assertThat(assignments).hasSize(1);
    assertThat(assignments.get(0).getEmployee().getName()).isEqualTo(fullName);
  }

  @Test
  void testCreateProformaWithFromAndToTimesSucceeds() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*",
        "Brand*",
        "City*",
        "Shift*",
        "Party name",
        "Store Code",
        "Phone",
        "Email",
        "Super/Sub-stockist (Warehouse)",
        "Address",
        "SOH",
        "Stock Value",
        "Scheduled Date",
        "From Time",
        "To Time",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      // Row 1: Day shift with from=09:30, to=17:30
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Brand Time Test 1");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Party Store With Times");
      row1.createCell(5).setCellValue("STORE-TIME-1-" + System.currentTimeMillis());
      row1.createCell(9).setCellValue("123 Time Street");
      row1.createCell(12).setCellValue(LocalDate.now().plusDays(5).toString());
      row1.createCell(13).setCellValue("09:30");
      row1.createCell(14).setCellValue("17:30");

      // Row 2: Night shift with from=21:00, to=06:00
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Warehouse");
      row2.createCell(1).setCellValue("Brand Time Test 2");
      row2.createCell(2).setCellValue(city.getName());
      row2.createCell(3).setCellValue("Night shift");
      row2.createCell(4).setCellValue("Night Store With Times");
      row2.createCell(5).setCellValue("STORE-TIME-2-" + System.currentTimeMillis());
      row2.createCell(9).setCellValue("456 Night Road");
      row2.createCell(12).setCellValue(LocalDate.now().plusDays(6).toString());
      row2.createCell(13).setCellValue("21:00");
      row2.createCell(14).setCellValue("06:00");

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    String piNumber = "PI-TIME-" + System.currentTimeMillis();
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .param("number", piNumber)
                    .param("amount", "150000")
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
    assertThat(auditsJson.size()).isEqualTo(2);

    Audit audit1 = auditRepository.findById(auditsJson.get(0).get("id").asLong()).orElseThrow();
    assertThat(audit1.getTimeFrom()).isEqualTo(java.time.LocalTime.of(9, 30));
    assertThat(audit1.getTimeTo()).isEqualTo(java.time.LocalTime.of(17, 30));

    Audit audit2 = auditRepository.findById(auditsJson.get(1).get("id").asLong()).orElseThrow();
    assertThat(audit2.getTimeFrom()).isEqualTo(java.time.LocalTime.of(21, 0));
    assertThat(audit2.getTimeTo()).isEqualTo(java.time.LocalTime.of(6, 0));
  }

  @Test
  void testValidateAuditsFile_OnlyFromOrOnlyTo_Invalid() throws Exception {
    String pmToken = getPmToken();
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*", "Brand*", "City*", "Shift*",
        "Party name", "Store Code", "Address", "From Time", "To Time"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      // Row 1: only From Time provided (To Time missing)
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Brand 1");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Store Only From");
      row1.createCell(7).setCellValue("10:00");

      // Row 2: only To Time provided (From Time missing)
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Store");
      row2.createCell(1).setCellValue("Brand 2");
      row2.createCell(2).setCellValue(city.getName());
      row2.createCell(3).setCellValue("Day shift");
      row2.createCell(4).setCellValue("Store Only To");
      row2.createCell(8).setCellValue("18:00");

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
            .andExpect(jsonPath("$.errorCount").value(2))
            .andReturn();

    JsonNode resNode = objectMapper.readTree(result.getResponse().getContentAsString());
    JsonNode errors = resNode.get("errors");
    assertThat(errors.size()).isEqualTo(2);

    boolean foundToRequiredError = false;
    boolean foundFromRequiredError = false;
    for (JsonNode err : errors) {
      if (err.get("field").asText().equals("toTime") && err.get("message").asText().contains("To time is required")) {
        foundToRequiredError = true;
      }
      if (err.get("field").asText().equals("fromTime") && err.get("message").asText().contains("From time is required")) {
        foundFromRequiredError = true;
      }
    }
    assertThat(foundToRequiredError).isTrue();
    assertThat(foundFromRequiredError).isTrue();
  }

  @Test
  void testCreateProforma_OptionalStoreCodeAddressSoh_AtLeastOneOfPartyCodeAddress() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    // 1. Valid cases: only party name, only store code, only address (SOH omitted)
    ByteArrayOutputStream baosValid = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*", "Brand*", "City*", "Shift*",
        "Party name", "Store Code", "Address", "SOH"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      // Row 1: only party name provided
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Brand Party Only");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Party Only Store");

      // Row 2: only store code provided
      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue("Store");
      row2.createCell(1).setCellValue("Brand Code Only");
      row2.createCell(2).setCellValue(city.getName());
      row2.createCell(3).setCellValue("Day shift");
      row2.createCell(5).setCellValue("CODE-ONLY-" + System.currentTimeMillis());

      // Row 3: only address provided
      Row row3 = sheet.createRow(3);
      row3.createCell(0).setCellValue("Store");
      row3.createCell(1).setCellValue("Brand Addr Only");
      row3.createCell(2).setCellValue(city.getName());
      row3.createCell(3).setCellValue("Day shift");
      row3.createCell(6).setCellValue("Address Only Location 789");

      wb.write(baosValid);
    }

    MockMultipartFile validAuditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baosValid.toByteArray());

    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(validAuditsFile)
                .param("number", "PI-PARTIAL-" + System.currentTimeMillis())
                .param("amount", "100000")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // 2. Invalid case: party name, store code, AND address all missing
    ByteArrayOutputStream baosInvalid = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*", "Brand*", "City*", "Shift*",
        "Party name", "Store Code", "Address"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Brand Invalid");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      // cells 4, 5, 6 omitted!

      wb.write(baosInvalid);
    }

    MockMultipartFile invalidAuditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baosInvalid.toByteArray());

    // validate-audits should flag it
    mockMvc
        .perform(
            multipart("/api/proformas/validate-audits")
                .file(invalidAuditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].message").value("At least one of party name, store code, or address must be provided"));

    // create proforma should reject with 400
    mockMvc
        .perform(
            multipart("/api/proformas")
                .file(invalidAuditsFile)
                .param("number", "PI-REJECT-" + System.currentTimeMillis())
                .param("amount", "100000")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());
  }

  @Test
  void testImportAudits_WithCityOverrides() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    String piNum = "PI-OVERRIDE-" + System.currentTimeMillis();

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*", "Brand*", "City*", "Shift*",
        "Party name", "Store Code", "Address", "PI No.*", "Client*", "PI Amount"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Brand Test");
      row1.createCell(2).setCellValue("Bengaluruxyz"); // Typo with distance > 2, suggestions suggest Bengaluru
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Store Override Test");
      row1.createCell(5).setCellValue("STORE-OVR-" + System.currentTimeMillis());
      row1.createCell(6).setCellValue("Test Address 123");
      row1.createCell(7).setCellValue(piNum);
      row1.createCell(8).setCellValue(client.getName());
      row1.createCell(9).setCellValue(50000);

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    // 1. Without cityOverrides: validate should return city error with suggestion
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].field").value("city"));

    // 2. With cityOverrides for row 2 overriding to "Bengaluru": validate should succeed
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .param("cityOverrides", "{\"2\":\"Bengaluru\"}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true));

    // 3. With cityOverrides: import audits should succeed and store city should be Bengaluru
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + ProformaService.normalizeInvoiceNumber(piNum), "pi.pdf", "application/pdf", "PDF".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(auditsFile)
                .file(piDoc)
                .param("cityOverrides", "{\"2\":\"Bengaluru\"}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1));

    String normalizedPi = ProformaService.normalizeInvoiceNumber(piNum);
    Optional<ProformaInvoice> createdPi = proformaRepository.findByNumber(normalizedPi);
    assertThat(createdPi).isPresent();
    List<Audit> audits = auditRepository.findByProforma(createdPi.get());
    assertThat(audits).hasSize(1);
    assertThat(audits.get(0).getStore().getCity().getName()).isEqualTo("Bengaluru");
  }

  @Test
  void testImportAuditsTodayWithLaterFromTimeSucceeds() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    String piNum = "PI-TODAY-" + System.currentTimeMillis();
    String storeCode = "STORE-TODAY-" + System.currentTimeMillis();

    LocalTime now = LocalTime.now();
    LocalTime futureFrom;
    LocalTime futureTo;
    if (now.isAfter(LocalTime.of(23, 0))) {
      futureFrom = now.plusMinutes(2);
      futureTo = now.plusMinutes(10);
    } else {
      futureFrom = now.plusMinutes(30);
      futureTo = now.plusHours(1);
    }
    DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*",
        "Brand*",
        "City*",
        "Shift*",
        "Party Name",
        "Party Code",
        "Address",
        "PI No.",
        "PI Amount",
        "Client*",
        "SOH",
        "Scheduled Date",
        "From Time",
        "To Time"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Test Brand");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Today Later Store");
      row1.createCell(5).setCellValue(storeCode);
      row1.createCell(6).setCellValue("Test Address Today");
      row1.createCell(7).setCellValue(piNum);
      row1.createCell(8).setCellValue(250000);
      row1.createCell(9).setCellValue(client.getName());
      row1.createCell(10).setCellValue(50000);
      row1.createCell(11).setCellValue(LocalDate.now().toString());
      row1.createCell(12).setCellValue(futureFrom.format(timeFmt));
      row1.createCell(13).setCellValue(futureTo.format(timeFmt));

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits_today.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + ProformaService.normalizeInvoiceNumber(piNum),
            "pi_" + piNum + ".pdf",
            "application/pdf",
            "Dummy PI Doc Content".getBytes());

    // 1. Validate import should succeed with valid=true
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true));

    // 2. Import should succeed
    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(auditsFile)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1));

    String normalizedPi = ProformaService.normalizeInvoiceNumber(piNum);
    Optional<ProformaInvoice> createdPi = proformaRepository.findByNumber(normalizedPi);
    assertThat(createdPi).isPresent();
    List<Audit> audits = auditRepository.findByProforma(createdPi.get());
    assertThat(audits).hasSize(1);
    Audit importedAudit = audits.get(0);
    assertThat(importedAudit.getScheduledDate()).isEqualTo(LocalDate.now());
    assertThat(importedAudit.getStatus()).isEqualTo("unassigned");
  }

  @Test
  void testImportAuditsTodayWithPastFromTimeRejected() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    LocalTime now = LocalTime.now();
    LocalTime pastFrom;
    LocalTime pastTo;
    if (now.isAfter(LocalTime.of(1, 0))) {
      pastFrom = now.minusHours(1);
      pastTo = now.minusMinutes(10);
    } else {
      pastFrom = LocalTime.of(0, 5);
      pastTo = LocalTime.of(0, 15);
    }
    DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*",
        "Brand*",
        "City*",
        "Shift*",
        "Party Name",
        "Party Code",
        "Address",
        "PI No.",
        "PI Amount",
        "Client*",
        "SOH",
        "Scheduled Date",
        "From Time",
        "To Time"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Test Brand");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Past Time Store");
      row1.createCell(5).setCellValue("STORE-PAST-" + System.currentTimeMillis());
      row1.createCell(6).setCellValue("Test Address");
      row1.createCell(7).setCellValue("PI-PAST-" + System.currentTimeMillis());
      row1.createCell(8).setCellValue(250000);
      row1.createCell(9).setCellValue(client.getName());
      row1.createCell(10).setCellValue(50000);
      row1.createCell(11).setCellValue(LocalDate.now().toString());
      row1.createCell(12).setCellValue(pastFrom.format(timeFmt));
      row1.createCell(13).setCellValue(pastTo.format(timeFmt));

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits_past_time.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    if (now.isAfter(LocalTime.of(1, 0))) {
      mockMvc
          .perform(
              multipart("/api/audits/validate-import")
                  .file(auditsFile)
                  .header("Authorization", "Bearer " + pmToken))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.valid").value(false))
          .andExpect(jsonPath("$.errors[0].field").value("fromTime"));
    }
  }

  @Test
  void testImportAuditsTodayWithoutFromTimeRejected() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type (Warehouse, Store, ...)*",
        "Brand*",
        "City*",
        "Shift*",
        "Party Name",
        "Party Code",
        "Address",
        "PI No.",
        "PI Amount",
        "Client*",
        "SOH",
        "Scheduled Date"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Test Brand");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("No Time Store");
      row1.createCell(5).setCellValue("STORE-NOTIME-" + System.currentTimeMillis());
      row1.createCell(6).setCellValue("Test Address");
      row1.createCell(7).setCellValue("PI-NOTIME-" + System.currentTimeMillis());
      row1.createCell(8).setCellValue(250000);
      row1.createCell(9).setCellValue(client.getName());
      row1.createCell(10).setCellValue(50000);
      row1.createCell(11).setCellValue(LocalDate.now().toString());

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits_no_time.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].field").value("fromTime"));
  }

  @Test
  void testImportAuditsFailsWhenPmDoesNotUploadPiDocForNewPi() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    String piNum = "PI-MISSING-DOC-" + System.currentTimeMillis();
    String storeCode = "STORE-DOC-TEST-" + System.currentTimeMillis();
    LocalDate futureDate = LocalDate.now().plusDays(5);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type",
        "Brand",
        "City",
        "Shift",
        "Party Name",
        "Party Code",
        "Address",
        "PI No.",
        "PI Amount",
        "Client*",
        "SOH",
        "Scheduled Date",
        "From Time",
        "To Time"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Test Brand");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Doc Test Store");
      row1.createCell(5).setCellValue(storeCode);
      row1.createCell(6).setCellValue("Test Address");
      row1.createCell(7).setCellValue(piNum);
      row1.createCell(8).setCellValue(250000);
      row1.createCell(9).setCellValue(client.getName());
      row1.createCell(10).setCellValue(50000);
      row1.createCell(11).setCellValue(futureDate.toString());
      row1.createCell(12).setCellValue("10:00 AM");
      row1.createCell(13).setCellValue("06:00 PM");

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits_missing_pi_doc.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    // PM import without attaching piDoc should fail with 400 Bad Request
    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.message")
                .value(org.hamcrest.Matchers.containsString("Uploading PI documents is mandatory")));
  }

  @Test
  void testImportAuditsSucceedsWithoutPiDocWhenPiAlreadyHasDocInStorage() throws Exception {
    String pmToken = getPmToken();
    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    String piNum = "PI-EXISTING-DOC-" + System.currentTimeMillis();
    String normalizedPi = ProformaService.normalizeInvoiceNumber(piNum);

    // Pre-create PI with invoiceDocumentUrl set in storage
    ProformaInvoice existingPi = new ProformaInvoice();
    existingPi.setNumber(normalizedPi);
    existingPi.setAmount(500000);
    existingPi.setGst(18);
    existingPi.setInvoiceDocumentUrl("storage/invoices/existing.pdf");
    existingPi.setCreationDate(LocalDate.now());
    proformaRepository.save(existingPi);

    String storeCode = "STORE-EXISTING-PI-" + System.currentTimeMillis();
    LocalDate futureDate = LocalDate.now().plusDays(5);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Type",
        "Brand",
        "City",
        "Shift",
        "Party Name",
        "Party Code",
        "Address",
        "PI No.",
        "PI Amount",
        "Client*",
        "SOH",
        "Scheduled Date",
        "From Time",
        "To Time"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue("Store");
      row1.createCell(1).setCellValue("Test Brand");
      row1.createCell(2).setCellValue(city.getName());
      row1.createCell(3).setCellValue("Day shift");
      row1.createCell(4).setCellValue("Existing Doc Store");
      row1.createCell(5).setCellValue(storeCode);
      row1.createCell(6).setCellValue("Test Address");
      row1.createCell(7).setCellValue(piNum);
      row1.createCell(8).setCellValue(500000);
      row1.createCell(9).setCellValue(client.getName());
      row1.createCell(10).setCellValue(50000);
      row1.createCell(11).setCellValue(futureDate.toString());
      row1.createCell(12).setCellValue("10:00 AM");
      row1.createCell(13).setCellValue("06:00 PM");

      wb.write(baos);
    }

    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits_existing_pi_doc.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            baos.toByteArray());

    // Import without uploading new PI doc should succeed because PI already has document
    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(auditsFile)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1));
  }
}
