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
import com.adjectus.auditops.brand.Commercial;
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
  @Autowired private AuditService auditService;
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
  void testClientBillingAndPhysicalStockCalculations() throws Exception {
    // 1. Direct billing calculation checks
    Brand fixedBrand = new Brand();
    Commercial fixedCommercial = Commercial.builder().commercialType("fixed").fixedPrice(15000.0).build();
    fixedBrand.setCurrentCommercial(fixedCommercial);

    Audit audit = new Audit();
    audit.setStockQty(500);
    audit.setPhysicalStockQty(480);

    ClientBillingService.BillingCalculationResult resFixed =
        clientBillingService.calculateBilling(fixedBrand, null, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resFixed.amount()).isEqualTo(15000.0);

    Brand perPieceBrand = new Brand();
    Commercial perPieceCommercial = Commercial.builder()
        .commercialType("per-piece")
        .perPieceMetro(2.50)
        .perPieceNonMetro(2.00)
        .stockThreshold(1000)
        .fixedPrice(2000.0)
        .build();
    perPieceBrand.setCurrentCommercial(perPieceCommercial);

    City metroCity = new City();
    metroCity.setIsMetro(true);

    audit.setPhysicalStockQty(1200);
    ClientBillingService.BillingCalculationResult resMetro =
        clientBillingService.calculateBilling(perPieceBrand, metroCity, audit.getPhysicalStockQty(), audit.getStockQty(), audit.getMandays());
    assertThat(resMetro.amount()).isEqualTo(2500.0);

    assertTrue(clientBillingService.isBrandPerPieceOrSlabWithPerPiece(perPieceBrand));
    assertFalse(clientBillingService.isBrandPerPieceOrSlabWithPerPiece(fixedBrand));

    // Min fixed / per-piece commercial checks (higher of minimum fixed or per-piece per audit)
    Brand minFixedBrand = new Brand();
    Commercial minFixedCommercial = Commercial.builder()
        .commercialType("min-fixed-per-piece")
        .fixedPrice(5000.0)
        .perPieceMetro(0.8)
        .perPieceNonMetro(1.1)
        .build();
    minFixedBrand.setCurrentCommercial(minFixedCommercial);

    City nonMetroCity = new City();
    nonMetroCity.setIsMetro(false);

    // Metro 4000 * 0.8 = 3200 < 5000 => 5000
    assertThat(clientBillingService.calculateBilling(minFixedBrand, metroCity, 4000, 4000, 1).amount()).isEqualTo(5000.0);
    // Metro 7000 * 0.8 = 5600 > 5000 => 5600
    assertThat(clientBillingService.calculateBilling(minFixedBrand, metroCity, 7000, 7000, 1).amount()).isEqualTo(5600.0);
    // Non-Metro 4000 * 1.1 = 4400 < 5000 => 5000
    assertThat(clientBillingService.calculateBilling(minFixedBrand, nonMetroCity, 4000, 4000, 1).amount()).isEqualTo(5000.0);
    // Non-Metro 5000 * 1.1 = 5500 > 5000 => 5500
    assertThat(clientBillingService.calculateBilling(minFixedBrand, nonMetroCity, 5000, 5000, 1).amount()).isEqualTo(5500.0);
    // Missing physical stock => null amount
    assertNull(clientBillingService.calculateBilling(minFixedBrand, metroCity, null, 5000, 1).amount());

    assertTrue(ClientBillingService.isBrandPerPieceOrSlabWithPerPiece(minFixedBrand));
    assertTrue(ClientBillingService.doesCommercialInvolveQuantity(minFixedCommercial));

    // 2. Physical stock endpoints & permissions
    String pmToken = getPmToken();
    String auditorToken = getAuditorToken();

    Audit dbAudit = auditRepository.findAll().stream()
        .filter(a -> a.getProforma() != null && a.getProforma().getProjectManager() != null
            && "deepak.pm@adjectus.com".equalsIgnoreCase(a.getProforma().getProjectManager().getEmail())
            && a.getCancelled() == null)
        .findFirst()
        .orElseThrow();

    Long auditId = dbAudit.getId();
    dbAudit.setCompleted(null);
    if (dbAudit.getExternalAccessToken() == null) {
      dbAudit.setExternalAccessToken(java.util.UUID.randomUUID().toString());
    }
    dbAudit = auditRepository.save(dbAudit);

    mockMvc
        .perform(
            put("/api/audits/" + auditId + "/physical-stock")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("physicalStockQty", 1250, "physicalStockValue", 250000.50))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(1250))
        .andExpect(jsonPath("$.physicalStockValue").value(250000.50));

    mockMvc
        .perform(
            put("/api/auditor/audits/" + auditId + "/physical-stock")
                .header("Authorization", "Bearer " + auditorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("physicalStockQty", 1300, "physicalStockValue", 260000.0))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.physicalStockQty").value(1300))
        .andExpect(jsonPath("$.physicalStockValue").value(260000.0));

    // Reset field activity clears physical stock
    mockMvc
        .perform(
            post("/api/audits/" + auditId + "/reset-activity")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    Audit afterReset = auditRepository.findById(auditId).orElseThrow();
    assertNull(afterReset.getPhysicalStockQty());
  }

  @Test
  void testPerPieceBrandStockRequirements() throws Exception {
    String auditorToken = getAuditorToken();

    // 1. Final submission requires physical stock for per-piece brand
    Brand brand = new Brand();
    brand.setName("PerPieceTestBrand_" + System.currentTimeMillis());
    Commercial comm = Commercial.builder()
        .commercialType("per-piece")
        .perPieceMetro(3.0)
        .perPieceNonMetro(2.5)
        .build();
    brand.setCurrentCommercial(comm);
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

    var auditor = employeeRepository.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    AssignedEmployee ae = new AssignedEmployee();
    ae.setAudit(audit);
    ae.setEmployee(auditor);
    assignedEmpRepository.save(ae);

    auditSelfieRepository.save(new AuditSelfie(audit, "CHECKIN", "http://example.com/checkin.jpg", "EMPLOYEE", auditor.getId(), auditor.getName(), auditor.getEmail()));
    auditSelfieRepository.save(new AuditSelfie(audit, "CHECKOUT", "http://example.com/checkout.jpg", "EMPLOYEE", auditor.getId(), auditor.getName(), auditor.getEmail()));
    auditQcMediaRepository.save(new AuditQcMedia(audit, "IMAGE", "http://example.com/qc.jpg", "qc.jpg", 1024L, null, "EMPLOYEE", auditor.getId(), auditor.getName(), auditor.getEmail()));

    MockMultipartFile varianceFile =
        new MockMultipartFile("varianceReport", "v.xlsx", "application/vnd.ms-excel", "v".getBytes());
    MockMultipartFile signOffFile =
        new MockMultipartFile("signOffCopy", "s.pdf", "application/pdf", "s".getBytes());

    // Submit without physicalStockQty & physicalStockValue fails
    mockMvc
        .perform(
            multipart("/api/auditor/audits/" + audit.getId() + "/complete")
                .file(varianceFile)
                .file(signOffFile)
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isBadRequest());

    // Submit with physicalStockQty & physicalStockValue succeeds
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

    // 2. Excel template import validation for per-piece brand
    Client client = new Client();
    client.setName("Import Client " + System.currentTimeMillis());
    client = clientRepository.save(client);
    brand.setClient(client);
    brandRepository.save(brand);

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
    // Leave SOH and Stock Value blank -> fails
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    workbook.write(baos);

    MockMultipartFile missingSohFile =
        new MockMultipartFile(
            "auditsFile", "audits.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", baos.toByteArray());

    AuditsValidationResponse validation =
        auditService.validateAuditsFile(missingSohFile, client.getId(), client.getName(), "RBM", "9999999999");
    assertFalse(validation.valid());
    assertThat(validation.errors()).anyMatch(err -> err.message().contains("SOH is mandatory"));
  }
}
