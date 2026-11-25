package com.adjectus.auditops.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.proforma.ProformaService;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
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

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class ClientBillingAndPhysicalStockTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientBillingService clientBillingService;
  @Autowired private ProformaService proformaService;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AssignedEmpRepository assignedEmpRepository;
  @Autowired private AuditSelfieRepository auditSelfieRepository;
  @Autowired private AuditQcMediaRepository auditQcMediaRepository;
  @Autowired private BrandRepository brandRepository;
  @Autowired private ClientRepository clientRepository;
  @Autowired private CityRepository cityRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private com.adjectus.auditops.internalauditor.InternalAuditorRepository employeeRepository;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    Map<String, String> request = Map.of("email", "deepak.pm@adjectus.com", "password", "password");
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

  private String getAuditorToken() throws Exception {
    Map<String, String> request = Map.of("email", "deepak.emp@adjectus.com", "password", "password");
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
  void testClientBillingServiceDirectCalculations() {
    // 1. Fixed Commercial
    Brand fixedBrand = new Brand();
    fixedBrand.setCommercialType("fixed");
    fixedBrand.setFixedPrice(15000.0);

    Audit audit = new Audit();
    audit.setStockQty(500);
    audit.setPhysicalStockQty(480);

    ClientBillingService.BillingCalculationResult resFixed =
        clientBillingService.calculateBilling(fixedBrand, null, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resFixed.amount()).isEqualTo(15000.0);
    assertThat(resFixed.explanation()).contains("Fixed price");

    // 2. Per-piece Metro vs Non-Metro with stock threshold
    Brand perPieceBrand = new Brand();
    perPieceBrand.setCommercialType("per-piece");
    perPieceBrand.setPerPieceMetro(2.50);
    perPieceBrand.setPerPieceNonMetro(2.00);
    perPieceBrand.setStockThreshold(1000);
    perPieceBrand.setFixedPrice(2000.0); // Covers up to 1000 pieces

    City metroCity = new City();
    metroCity.setIsMetro(true);

    City nonMetroCity = new City();
    nonMetroCity.setIsMetro(false);

    // Physical stock is 1200 (excess 200). Metro: 2000 + (200 * 2.50) = 2500
    audit.setPhysicalStockQty(1200);
    ClientBillingService.BillingCalculationResult resMetro =
        clientBillingService.calculateBilling(perPieceBrand, metroCity, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resMetro.amount()).isEqualTo(2500.0);
    assertThat(resMetro.explanation()).contains("Fixed base");
    assertThat(resMetro.explanation()).contains("200 excess pcs");

    // Non-metro: 2000 + (200 * 2.00) = 2400
    ClientBillingService.BillingCalculationResult resNonMetro =
        clientBillingService.calculateBilling(perPieceBrand, nonMetroCity, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resNonMetro.amount()).isEqualTo(2400.0);

    // If qty <= threshold, amount is base fixed price
    audit.setPhysicalStockQty(800);
    ClientBillingService.BillingCalculationResult resUnderThreshold =
        clientBillingService.calculateBilling(perPieceBrand, metroCity, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resUnderThreshold.amount()).isEqualTo(2000.0);

    // 3. Slab Commercial
    Brand slabBrand = new Brand();
    slabBrand.setCommercialType("slab");
    slabBrand.setCommercialSlabs(
        "[{\"minQty\": 0, \"maxQty\": 500, \"slabType\": \"fixed\", \"fixedPrice\": 3000},"
            + "{\"minQty\": 501, \"maxQty\": 1000, \"slabType\": \"per-piece\", \"perPieceMetro\": 4.0, \"perPieceNonMetro\": 3.5}]");

    // Fall in slab 1: qty = 400 -> Fixed 3000
    audit.setPhysicalStockQty(400);
    ClientBillingService.BillingCalculationResult resSlab1 =
        clientBillingService.calculateBilling(slabBrand, metroCity, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resSlab1.amount()).isEqualTo(3000.0);

    // Fall in slab 2: qty = 800 -> Metro per-piece 4.0 * 800 = 3200
    audit.setPhysicalStockQty(800);
    ClientBillingService.BillingCalculationResult resSlab2 =
        clientBillingService.calculateBilling(slabBrand, metroCity, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resSlab2.amount()).isEqualTo(3200.0);

    // 4. Mandays Commercial
    Brand mandaysBrand = new Brand();
    mandaysBrand.setCommercialType("mandays");
    mandaysBrand.setPerAuditorPrice(1200.0);
    audit.setMandaysFormula(3);

    ClientBillingService.BillingCalculationResult resMandays =
        clientBillingService.calculateBilling(mandaysBrand, null, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resMandays.amount()).isEqualTo(3600.0);

    // 5. isBrandPerPieceOrSlabWithPerPiece
    assertTrue(clientBillingService.isBrandPerPieceOrSlabWithPerPiece(perPieceBrand));
    assertTrue(clientBillingService.isBrandPerPieceOrSlabWithPerPiece(slabBrand));
    assertFalse(clientBillingService.isBrandPerPieceOrSlabWithPerPiece(fixedBrand));
    assertFalse(clientBillingService.isBrandPerPieceOrSlabWithPerPiece(mandaysBrand));
  }

  @Test
  void testPhysicalStockEndpointsAndPermissions() throws Exception {
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    // Pick an existing audit
    Audit audit = auditRepository.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail())
            && a.getCancelled() == null)
        .findFirst()
        .orElseThrow();

    Long auditId = audit.getId();
    audit.setCompleted(null);
    if (audit.getExternalAccessToken() == null) {
      audit.setExternalAccessToken(java.util.UUID.randomUUID().toString());
    }
    audit = auditRepository.save(audit);

    // 1. PM updates physical stock via /api/audits/{id}/physical-stock
    mockMvc
        .perform(
            put("/api/audits/" + auditId + "/physical-stock")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("physicalStockQty", 1250, "physicalStockValue", 250000.50))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(1250))
        .andExpect(jsonPath("$.physicalStockValue").value(250000.50));

    Audit updatedAudit = auditRepository.findById(auditId).orElseThrow();
    assertEquals(1250, updatedAudit.getPhysicalStockQty());
    assertEquals(250000.50, updatedAudit.getPhysicalStockValue());

    // 2. Auditor updates physical stock via /api/auditor/audits/{id}/physical-stock
    mockMvc
        .perform(
            put("/api/auditor/audits/" + auditId + "/physical-stock")
                .header("Authorization", "Bearer " + auditorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("physicalStockQty", 1300, "physicalStockValue", 260000.0))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(1300))
        .andExpect(jsonPath("$.physicalStockValue").value(260000.0));

    updatedAudit = auditRepository.findById(auditId).orElseThrow();
    assertEquals(1300, updatedAudit.getPhysicalStockQty());
    assertEquals(260000.0, updatedAudit.getPhysicalStockValue());

    // 3. External auditor updates physical stock via /api/public/audits/{token}/physical-stock
    String externalToken = updatedAudit.getExternalAccessToken();
    assertNotNull(externalToken);

    mockMvc
        .perform(
            put("/api/public/audits/" + externalToken + "/physical-stock")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("physicalStockQty", 1350, "physicalStockValue", 270000.0))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(1350))
        .andExpect(jsonPath("$.physicalStockValue").value(270000.0));

    Audit afterExtUpdate = auditRepository.findById(auditId).orElseThrow();
    assertEquals(1350, afterExtUpdate.getPhysicalStockQty());
    assertEquals(270000.0, afterExtUpdate.getPhysicalStockValue());

    // 4. Details endpoint returns physical stock and client billing info
    mockMvc
        .perform(
            get("/api/audits/" + auditId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(1350))
        .andExpect(jsonPath("$.physicalStockValue").value(270000.0));

    // 5. PM resets field activity -> physical stock is cleared to null
    mockMvc
        .perform(
            post("/api/audits/" + auditId + "/reset-activity")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    Audit afterReset = auditRepository.findById(auditId).orElseThrow();
    assertNull(afterReset.getPhysicalStockQty());
    assertNull(afterReset.getPhysicalStockValue());
  }

  @Test
  void testPerPieceBrandRequiresPhysicalStockOnFinalSubmit() throws Exception {
    String auditorToken = getAuditorToken();

    // Create a brand with per-piece commercial
    Brand brand = new Brand();
    brand.setName("PerPieceTestBrand_" + System.currentTimeMillis());
    brand.setCommercialType("per-piece");
    brand.setPerPieceMetro(3.0);
    brand.setPerPieceNonMetro(2.5);
    brand = brandRepository.save(brand);

    Store store = new Store();
    store.setName("Store Test");
    store.setBrand(brand);
    store = storeRepository.save(store);

    Audit audit = new Audit();
    audit.setStore(store);
    audit.setScheduledDate(LocalDate.now().minusDays(1));
    audit.setTimeFrom(LocalTime.of(9, 0));
    audit.setTimeTo(LocalTime.of(18, 0));
    audit.setStockQty(500);
    audit.setStockValue(50000);
    audit = auditRepository.save(audit);

    // Assign deepak.emp
    var auditor = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    AssignedEmployee ae = new AssignedEmployee();
    ae.setAudit(audit);
    ae.setEmployee(auditor);
    assignedEmpRepository.save(ae);

    // Add checkin and checkout selfies and QC media
    auditSelfieRepository.save(new AuditSelfie(audit, "CHECKIN", "http://example.com/checkin.jpg", "EMPLOYEE", auditor.getId(), auditor.getName(), auditor.getEmail()));
    auditSelfieRepository.save(new AuditSelfie(audit, "CHECKOUT", "http://example.com/checkout.jpg", "EMPLOYEE", auditor.getId(), auditor.getName(), auditor.getEmail()));
    auditQcMediaRepository.save(new AuditQcMedia(audit, "IMAGE", "http://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", auditor.getId(), auditor.getName(), auditor.getEmail()));

    MockMultipartFile varianceFile =
        new MockMultipartFile("varianceReport", "v.xlsx", "application/vnd.ms-excel", "v".getBytes());
    MockMultipartFile signOffFile =
        new MockMultipartFile("signOffCopy", "s.pdf", "application/pdf", "s".getBytes());

    // 1. Submit without physicalStockQty & physicalStockValue -> Fails with 400 Bad Request
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/complete")
                .file(varianceFile)
                .file(signOffFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isBadRequest());

    // 2. Submit with physicalStockQty & physicalStockValue -> Succeeds
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/complete")
                .file(varianceFile)
                .file(signOffFile)
                .param("physicalStockQty", "495")
                .param("physicalStockValue", "49500.0")
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isOk());

    Audit completedAudit = auditRepository.findById(audit.getId()).orElseThrow();
    assertEquals(495, completedAudit.getPhysicalStockQty());
    assertEquals(49500.0, completedAudit.getPhysicalStockValue());
    assertNotNull(completedAudit.getCompleted());
    assertEquals(495, completedAudit.getCompleted().getPhysicalStockQty());
    assertEquals(49500.0, completedAudit.getCompleted().getPhysicalStockValue());
  }

  @Test
  void testImportAuditsMandatorySohAndStockValueForPerPieceBrand() throws Exception {
    // Create a client and a per-piece brand
    Client client = new Client();
    client.setName("Import Client " + System.currentTimeMillis());
    client = clientRepository.save(client);

    Brand brand = new Brand();
    brand.setName("Import PerPiece Brand " + System.currentTimeMillis());
    brand.setCommercialType("per-piece");
    brand.setClient(client);
    brand = brandRepository.save(brand);

    Workbook workbook = new XSSFWorkbook();
    Sheet sheet = workbook.createSheet("Audits");
    Row headerRow = sheet.createRow(0);
    String[] headers = {
        "PI No.*", "Audit Mode*", "Location*", "Auditor Name*", "Auditor Contact*",
        "Supervisor Name*", "Supervisor Contact*", "From Date*", "To Date*",
        "From Time*", "To Time*", "Shift*", "Brand*", "City*", "Store Code*",
        "Store Name*", "Address*", "Type (Warehouse, Store, ...)*", "State*",
        "Store Contact Name*", "Store Contact Number*", "Store Contact Designation*",
        "SOH*", "Stock Value*", "Vendor", "Vendor Phone No.s", "Vendor Day Fee",
        "Vendor Night Fee", "Vendor Agents", "Vendor Agent Phone No.s",
        "Freelancers", "Freelancers Phone No.s", "Freelancers Fee", "Note"
    };
    for (int i = 0; i < headers.length; i++) {
      headerRow.createCell(i).setCellValue(headers[i]);
    }

    Row row = sheet.createRow(1);
    row.createCell(0).setCellValue("PI-TEST-001");
    row.createCell(1).setCellValue("Stock Audit");
    row.createCell(2).setCellValue("Delhi");
    row.createCell(3).setCellValue("Deepak Auditor");
    row.createCell(4).setCellValue("9999999999");
    row.createCell(5).setCellValue("Supervisor");
    row.createCell(6).setCellValue("8888888888");
    row.createCell(7).setCellValue("2026-12-01");
    row.createCell(8).setCellValue("2026-12-01");
    row.createCell(9).setCellValue("10:00");
    row.createCell(10).setCellValue("18:00");
    row.createCell(11).setCellValue("Day shift");
    row.createCell(12).setCellValue(brand.getName());
    row.createCell(13).setCellValue("Delhi");
    row.createCell(14).setCellValue("STR-001");
    row.createCell(15).setCellValue("Store 001");
    row.createCell(16).setCellValue("Connaught Place");
    row.createCell(17).setCellValue("Store");
    row.createCell(18).setCellValue("Delhi");
    row.createCell(19).setCellValue("Manager");
    row.createCell(20).setCellValue("7777777777");
    row.createCell(21).setCellValue("Store Manager");
    // Leave SOH (col 22) and Stock Value (col 23) blank!

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    workbook.write(baos);

    MockMultipartFile missingSohFile =
        new MockMultipartFile(
            "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

    AuditsValidationResponse validation =
        proformaService.validateAuditsFile(missingSohFile, client.getId(), client.getName(), "RBM", "9999999999");

    assertFalse(validation.valid(), "Validation should fail because SOH & Stock Value are missing for per-piece brand");
    assertThat(validation.errors()).anyMatch(err -> err.message().contains("SOH is mandatory"));
    assertThat(validation.errors()).anyMatch(err -> err.message().contains("Stock value is mandatory"));

    // Now fill SOH and Stock Value
    row.createCell(22).setCellValue("500");
    row.createCell(23).setCellValue("25000");

    ByteArrayOutputStream baos2 = new ByteArrayOutputStream();
    workbook.write(baos2);

    MockMultipartFile validFile =
        new MockMultipartFile(
            "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos2.toByteArray());

    AuditsValidationResponse validationValid =
        proformaService.validateAuditsFile(validFile, client.getId(), client.getName(), "RBM", "9999999999");

    // Errors should not complain about SOH or Stock Value
    assertThat(validationValid.errors()).noneMatch(err -> err.message().contains("SOH is mandatory") || err.message().contains("Stock Value is mandatory"));
  }
}
