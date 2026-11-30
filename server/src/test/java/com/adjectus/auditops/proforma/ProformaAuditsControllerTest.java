package com.adjectus.auditops.proforma;

import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.Commercial;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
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
  @Autowired(required = false) private com.adjectus.auditops.storage.StorageService storageService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    return getTokenFor("deepak.pm@adjectus.com", "password");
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
        "Client*", "Regional Biz Mgr", "RBM No.", "PI No.*", "PI Amount", "Party name",
        "From Date*", "To Date*", "From Time*", "To Time*", "Shift*", "Brand*",
        "City*", "Store Code", "Phone", "Email", "Super/Sub-stockist (Warehouse)",
        "Type (Warehouse, Store, ...)*", "Address", "SOH", "Stock Value"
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
                      Client c = new Client();
                      c.setName(clientVal);
                      c.setRegionalBizMgr("Test RBM");
                      c.setRbmNum("9876543210");
                      projectMgrRepository.findByEmailIgnoreCase("deepak.pm@adjectus.com").ifPresent(c::setCreatedByPm);
                      return clientRepository.save(c);
                    });
        brandRepository
            .findByNameIgnoreCaseAndClient(brandVal, client)
            .orElseGet(
                () -> {
                  Brand b = new Brand();
                  b.setName(brandVal);
                  b.setClient(client);
                  b.setCurrentCommercial(Commercial.builder().commercialType("fixed").fixedPrice(5000.0).build());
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
  void testGetProformaAuditsAndPurchaseOrderDocument() throws Exception {
    String pmToken = getPmToken();

    // 1. Query audits with status filter
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"pending\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // 2. Verify PO document retrieval
    byte[] poBytes = "%PDF-1.4 sample purchase order document content".getBytes();
    MockMultipartFile poFile =
        new MockMultipartFile(
            "purchaseOrderDocument", "po-document.pdf", "application/pdf", poBytes);

    String poUrl = storageService.upload(poFile, "purchase-orders");
    String uniquePiNumber = "PI-PO-" + System.currentTimeMillis();
    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber(uniquePiNumber);
    pi.setAmount(250000);
    pi.setCreationDate(LocalDate.now());
    pi.setPurchaseOrderDocumentUrl(poUrl);
    pi = proformaRepository.save(pi);

    mockMvc
        .perform(get("/api/proformas/" + pi.getId() + "/purchase-order-document").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(poBytes));
  }

  @Test
  void testValidateAndImportAuditsWithStandardTemplate() throws Exception {
    String pmToken = getPmToken();
    String uniquePi = "PI-STD-IMPORT-" + System.currentTimeMillis();
    String normalizedPi = ProformaService.normalizeInvoiceNumber(uniquePi);

    byte[] excelBytes =
        createRetailAuditExcel(
            List.of(
                Map.of(
                    "client", "Retail Test Client",
                    "proformaNum", uniquePi,
                    "proformaAmount", "50000",
                    "city", "Delhi")));

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excelBytes);

    // Validate
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(file)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true));

    // Import with PI document
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + normalizedPi, "invoice.pdf", "application/pdf", "%PDF-1.4 invoice content".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(file)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1));
  }

  @Test
  void testCreateProformaWithAuditsAndAssignments() throws Exception {
    String pmToken = getPmToken();
    String uniquePi = "PI-ASSIGN-" + System.currentTimeMillis();
    String normalizedPi = ProformaService.normalizeInvoiceNumber(uniquePi);
    String futureDateStr = LocalDate.now().plusDays(10).toString();

    byte[] excel =
        createRetailAuditExcel(
            List.of(
                Map.of(
                    "client", "Scheduled Client",
                    "proformaNum", uniquePi,
                    "proformaAmount", "35000",
                    "city", "Delhi",
                    "fromDate", futureDateStr,
                    "toDate", futureDateStr,
                    "fromTime", "10:00",
                    "toTime", "18:00")));

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "sched_audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excel);

    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + normalizedPi, "invoice.pdf", "application/pdf", "%PDF-1.4 invoice".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(file)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importedAuditsCount").value(1));
  }

  @Test
  void testProformaCrossValidationRules() throws Exception {
    ProjectManager pm1 =
        projectMgrRepository.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();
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
                    "client", "Retail Guard Client",
                    "proformaNum", uniquePi,
                    "proformaAmount", "25000",
                    "city", "Delhi")));

    MockMultipartFile filePm1 =
        new MockMultipartFile(
            "auditsFile", "pm1_audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", excelPm1);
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

    // 2. PM 2 cannot use PM 1's PI
    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(filePm1)
                .header("Authorization", "Bearer " + pm2Token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("belongs to another project manager")));

    // 3. PI cannot have multiple clients in the same file
    String multiCliPi = "PI-MULTI-CLI-" + System.currentTimeMillis();
    byte[] multiCliExcel =
        createRetailAuditExcel(
            List.of(
                Map.of("client", "Client Alpha", "proformaNum", multiCliPi, "proformaAmount", "15000", "city", "Delhi"),
                Map.of("client", "Client Beta", "proformaNum", multiCliPi, "proformaAmount", "15000", "city", "Delhi")));

    MockMultipartFile multiCliFile =
        new MockMultipartFile(
            "auditsFile", "multi.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", multiCliExcel);

    mockMvc
        .perform(
            multipart("/api/audits/validate-import")
                .file(multiCliFile)
                .header("Authorization", "Bearer " + pm1Token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.containsString("cannot be associated with multiple clients")));
  }
}
