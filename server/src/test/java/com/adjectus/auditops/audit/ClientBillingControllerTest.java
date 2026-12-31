package com.adjectus.auditops.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.brand.CommercialRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.Map;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class ClientBillingControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepo;
  @Autowired private BrandRepository brandRepo;
  @Autowired private CommercialRepository commercialRepo;
  @Autowired private CityRepository cityRepo;
  @Autowired private StoreRepository storeRepo;
  @Autowired private ProformaRepository proformaRepo;
  @Autowired private AuditRepository auditRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private InternalAuditorRepository internalAuditorRepo;
  @Autowired private ProjectMgrRepository pmRepo;

  private void assignDefaultAuditor(Audit audit) {
    InternalAuditor ia =
        internalAuditorRepo.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();
    AssignedEmployee ae = new AssignedEmployee();
    ae.setAudit(audit);
    ae.setEmployee(ia);
    assignedEmpRepo.save(ae);
  }

  private static Completed makeApprovedCompleted(LocalDate date) {
    Completed c = new Completed();
    c.setStatus("APPROVED");
    c.setSubmittedAt(date.atTime(17, 0));
    c.setApprovedAt(date.atTime(18, 0));
    return c;
  }

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String login(String email) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("email", email, "password", "password"))))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  void clientBillingEndpointsCalculateAndExportWorksheet() throws Exception {
    ProjectManager retailPm =
        pmRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    City metroCity = new City();
    metroCity.setName("BillingMetro_" + System.currentTimeMillis());
    metroCity.setState("Maharashtra");
    metroCity.setZone("West");
    metroCity = cityRepo.save(metroCity);

    City nonMetroCity = new City();
    nonMetroCity.setName("BillingNonMetro_" + System.currentTimeMillis());
    nonMetroCity.setState("Rajasthan");
    nonMetroCity.setZone("North");
    nonMetroCity = cityRepo.save(nonMetroCity);

    Client client = new Client();
    client.setName("ClientBillingTestCo_" + System.currentTimeMillis());
    client.setRegionalBizMgr("RBM Test");
    client.setRbmNum("9999999999");
    client.setCreatedByPm(retailPm);
    client = clientRepo.save(client);

    Brand fixedBrand = new Brand();
    fixedBrand.setName("BrandFixed");
    fixedBrand.setClient(client);
    fixedBrand = brandRepo.save(fixedBrand);

    Commercial fixedComm =
        Commercial.builder()
            .brand(fixedBrand)
            .commercialNo("COMM-FIX-1")
            .commercialType("fixed")
            .fixedPrice(10000.0)
            .build();
    fixedComm = commercialRepo.save(fixedComm);
    fixedBrand.setCurrentCommercial(fixedComm);
    fixedBrand = brandRepo.save(fixedBrand);

    Brand perPieceBrand = new Brand();
    perPieceBrand.setName("BrandPerPiece");
    perPieceBrand.setClient(client);
    perPieceBrand = brandRepo.save(perPieceBrand);

    Commercial ppComm =
        Commercial.builder()
            .brand(perPieceBrand)
            .commercialNo("COMM-PP-1")
            .commercialType("per-piece")
            .perPieceMetro(2.5)
            .perPieceNonMetro(2.0)
            .build();
    ppComm = commercialRepo.save(ppComm);
    perPieceBrand.setCurrentCommercial(ppComm);
    perPieceBrand = brandRepo.save(perPieceBrand);

    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-CB-001");
    pi.setCreationDate(LocalDate.of(2026, 3, 1));
    pi.setProjectManager(retailPm);
    pi = proformaRepo.save(pi);

    // 1 fixed audit on 2026-03-10 -> 10,000
    Store s1 = new Store();
    s1.setName("Fixed Store 1");
    s1.setCode("FX1");
    s1.setBrand(fixedBrand);
    s1.setCity(metroCity);
    s1.setStoreType(StoreType.STORE);
    s1 = storeRepo.save(s1);

    Audit a1 = new Audit();
    a1.setStore(s1);
    a1.setIsMetro(true);
    a1.setCommercial(fixedComm);
    a1.setProforma(pi);
    a1.setScheduledDate(LocalDate.of(2026, 3, 10));
    a1.setStockQty(500);
    a1.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 3, 10)));
    a1 = auditRepo.save(a1);
    assignDefaultAuditor(a1);

    // 1 IN_REVIEW (not completed) fixed audit -> must be excluded since only completed audits may be billed
    Store s1Pending = new Store();
    s1Pending.setName("InReview Fixed Store");
    s1Pending.setCode("FXP");
    s1Pending.setBrand(fixedBrand);
    s1Pending.setCity(metroCity);
    s1Pending.setStoreType(StoreType.STORE);
    s1Pending = storeRepo.save(s1Pending);

    Audit a1Pending = new Audit();
    a1Pending.setStore(s1Pending);
    a1Pending.setIsMetro(true);
    a1Pending.setProforma(pi);
    a1Pending.setScheduledDate(LocalDate.of(2026, 3, 11));
    a1Pending.setStockQty(500);
    Completed inReview = new Completed();
    inReview.setSubmittedAt(LocalDate.of(2026, 3, 11).atTime(17, 0));
    inReview.setStatus("IN_REVIEW");
    a1Pending.setCompleted(inReview);
    auditRepo.save(a1Pending);

    // 1 cancelled fixed audit -> must be excluded from billing count and amount
    Store s1c = new Store();
    s1c.setName("Cancelled Store");
    s1c.setCode("FXC");
    s1c.setBrand(fixedBrand);
    s1c.setCity(metroCity);
    s1c.setStoreType(StoreType.STORE);
    s1c = storeRepo.save(s1c);

    Audit a1c = new Audit();
    a1c.setStore(s1c);
    a1c.setIsMetro(true);
    a1c.setProforma(pi);
    a1c.setScheduledDate(LocalDate.of(2026, 3, 12));
    Cancelled cancelled = new Cancelled();
    cancelled.setDate(LocalDate.of(2026, 3, 11));
    cancelled.setReason("Store closed");
    a1c.setCancelled(cancelled);
    auditRepo.save(a1c);

    // 1 per-piece metro audit on 2026-03-15 with physicalStockQty 1000 -> 2,500
    Store s2 = new Store();
    s2.setName("PP Metro Store");
    s2.setCode("PPM");
    s2.setBrand(perPieceBrand);
    s2.setCity(metroCity);
    s2.setStoreType(StoreType.WAREHOUSE);
    s2 = storeRepo.save(s2);

    Audit a2 = new Audit();
    a2.setStore(s2);
    a2.setIsMetro(true);
    a2.setCommercial(ppComm);
    a2.setProforma(pi);
    a2.setScheduledDate(LocalDate.of(2026, 3, 15));
    a2.setStockQty(900);
    a2.setPhysicalStockQty(1000);
    a2.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 3, 15)));
    a2 = auditRepo.save(a2);
    assignDefaultAuditor(a2);

    // 1 per-piece non-metro audit outside March duration (2026-04-05) with physicalStockQty 500 -> 1,000
    Store s3 = new Store();
    s3.setName("PP NonMetro April");
    s3.setCode("PPNM");
    s3.setBrand(perPieceBrand);
    s3.setCity(nonMetroCity);
    s3.setStoreType(StoreType.STORE);
    s3 = storeRepo.save(s3);

    Audit a3 = new Audit();
    a3.setStore(s3);
    a3.setIsMetro(false);
    a3.setCommercial(ppComm);
    a3.setProforma(pi);
    a3.setScheduledDate(LocalDate.of(2026, 4, 5));
    a3.setStockQty(500);
    a3.setPhysicalStockQty(500);
    a3.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 4, 5)));
    a3 = auditRepo.save(a3);
    assignDefaultAuditor(a3);

    String bhToken = login("deepak.bh@adjectus.com");
    String pmToken = login("deepak.pm@adjectus.com");

    // 1. List table rows filtered by clientId (All time -> 1 fixed + 2 per-piece)
    MvcResult listRes =
        mockMvc
            .perform(
                get("/api/client-billing")
                    .param("clientId", String.valueOf(client.getId()))
                    .header("Authorization", "Bearer " + bhToken))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();

    JsonNode listJson = objectMapper.readTree(listRes.getResponse().getContentAsString());
    assertThat(listJson.size()).isEqualTo(2);

    // 2. Calculation endpoint (All time): 10,000 + 2,500 + 1,000 = 13,500
    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientId").value(client.getId()))
        .andExpect(jsonPath("$.durationLabel").value("All Time"))
        .andExpect(jsonPath("$.totalAudits").value(3))
        .andExpect(jsonPath("$.totalBillableAmount").value(13500.0))
        .andExpect(jsonPath("$.brands.length()").value(2));

    // 3. Calculation endpoint with March duration filter: 10,000 + 2,500 = 12,500
    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .param("from", "2026-03-01")
                .param("to", "2026-03-31")
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAudits").value(2))
        .andExpect(jsonPath("$.totalBillableAmount").value(12500.0));

    // 4. Billing worksheet Excel download verification
    MvcResult wsRes =
        mockMvc
            .perform(
                get("/api/client-billing/worksheet")
                    .param("clientId", String.valueOf(client.getId()))
                    .param("from", "2026-03-01")
                    .param("to", "2026-03-31")
                    .header("Authorization", "Bearer " + bhToken))
            .andExpect(status().isOk())
            .andExpect(
                header()
                    .string(
                        "Content-Disposition",
                        org.hamcrest.Matchers.containsString(".xlsx")))
            .andReturn();

    byte[] xlsx = wsRes.getResponse().getContentAsByteArray();
    assertThat(xlsx.length).isGreaterThan(1000);

    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsx))) {
      assertThat(wb.getNumberOfSheets()).isEqualTo(1);
      Sheet sheet = wb.getSheet("Billing Worksheet");
      assertThat(sheet).isNotNull();

      // Verify first table header is bold and yellow
      Row headerRow = sheet.getRow(0);
      assertThat(headerRow.getCell(0).getStringCellValue()).isEqualTo("Description");
      assertThat(wb.getFontAt(headerRow.getCell(0).getCellStyle().getFontIndex()).getBold()).isTrue();

      // Verify tables contain Total, GST 18%, and Grand Total rows
      boolean foundTotal = false;
      boolean foundGst = false;
      boolean foundGrandTotal = false;
      for (Row r : sheet) {
        if (r.getCell(0) == null) continue;
        String desc = r.getCell(0).getStringCellValue();
        if ("Total".equals(desc)) foundTotal = true;
        if ("GST 18%".equals(desc)) foundGst = true;
        if ("Grand Total".equals(desc)) {
          foundGrandTotal = true;
          assertThat(wb.getFontAt(r.getCell(0).getCellStyle().getFontIndex()).getBold()).isTrue();
          int amountCol = r.getLastCellNum() == 6 ? 3 : 1;
          assertThat(r.getCell(amountCol).getCellFormula()).contains("+");
        }
      }
      assertThat(foundTotal).isTrue();
      assertThat(foundGst).isTrue();
      assertThat(foundGrandTotal).isTrue();
    }
  }

  @Test
  void slabAndMandaysAndAuthorizationScoping() throws Exception {
    ProjectManager retailPm =
        pmRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    City metroCity = new City();
    metroCity.setName("SlabMetro_" + System.currentTimeMillis());
    metroCity.setState("Karnataka");
    metroCity.setZone("South");
    metroCity = cityRepo.save(metroCity);

    Client client = new Client();
    client.setName("SlabMandaysClient_" + System.currentTimeMillis());
    client.setCreatedByPm(retailPm);
    client = clientRepo.save(client);

    Brand slabBrand = new Brand();
    slabBrand.setName("BrandSlab");
    slabBrand.setClient(client);
    slabBrand = brandRepo.save(slabBrand);

    Commercial slabComm =
        Commercial.builder()
            .brand(slabBrand)
            .commercialNo("COMM-SLAB-1")
            .commercialType("slab")
            .commercialSlabs(
                "[{\"minQty\":0,\"maxQty\":1000,\"slabType\":\"fixed\",\"fixedPrice\":5000},"
                    + "{\"minQty\":1001,\"maxQty\":null,\"slabType\":\"per-piece\",\"perPieceMetro\":3.0,\"perPieceNonMetro\":2.0}]")
            .build();
    slabComm = commercialRepo.save(slabComm);
    slabBrand.setCurrentCommercial(slabComm);
    slabBrand = brandRepo.save(slabBrand);

    Brand mandayBrand = new Brand();
    mandayBrand.setName("BrandManday");
    mandayBrand.setClient(client);
    mandayBrand = brandRepo.save(mandayBrand);

    Commercial mandayComm =
        Commercial.builder()
            .brand(mandayBrand)
            .commercialNo("COMM-MD-1")
            .commercialType("mandays")
            .perAuditorPrice(1500.0)
            .build();
    mandayComm = commercialRepo.save(mandayComm);
    mandayBrand.setCurrentCommercial(mandayComm);
    mandayBrand = brandRepo.save(mandayBrand);

    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-SLAB-001");
    pi.setCreationDate(LocalDate.of(2026, 4, 1));
    pi.setProjectManager(retailPm);
    pi = proformaRepo.save(pi);

    // Slab audit 1: 800 pcs -> Fixed 5,000
    Store s1 = new Store();
    s1.setName("Slab Store Low");
    s1.setCode("SL1");
    s1.setBrand(slabBrand);
    s1.setCity(metroCity);
    s1.setStoreType(StoreType.STORE);
    s1 = storeRepo.save(s1);

    Audit a1 = new Audit();
    a1.setStore(s1);
    a1.setIsMetro(true);
    a1.setCommercial(slabComm);
    a1.setProforma(pi);
    a1.setScheduledDate(LocalDate.of(2026, 4, 10));
    a1.setPhysicalStockQty(800);
    a1.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 4, 10)));
    a1 = auditRepo.save(a1);
    assignDefaultAuditor(a1);

    // Slab audit 2: 2000 pcs metro -> 2000 * 3.0 = 6,000
    Store s2 = new Store();
    s2.setName("Slab Store High");
    s2.setCode("SL2");
    s2.setBrand(slabBrand);
    s2.setCity(metroCity);
    s2.setStoreType(StoreType.STORE);
    s2 = storeRepo.save(s2);

    Audit a2 = new Audit();
    a2.setStore(s2);
    a2.setIsMetro(true);
    a2.setCommercial(slabComm);
    a2.setProforma(pi);
    a2.setScheduledDate(LocalDate.of(2026, 4, 11));
    a2.setPhysicalStockQty(2000);
    a2.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 4, 11)));
    a2 = auditRepo.save(a2);
    assignDefaultAuditor(a2);

    // Mandays audit with 1 assigned auditor -> 1,500
    Store s3 = new Store();
    s3.setName("Manday Store");
    s3.setCode("MD1");
    s3.setBrand(mandayBrand);
    s3.setCity(metroCity);
    s3.setStoreType(StoreType.DISTRIBUTOR);
    s3 = storeRepo.save(s3);

    Audit a3 = new Audit();
    a3.setStore(s3);
    a3.setIsMetro(true);
    a3.setCommercial(mandayComm);
    a3.setProforma(pi);
    a3.setScheduledDate(LocalDate.of(2026, 4, 12));
    a3.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 4, 12)));
    a3 = auditRepo.save(a3);
    assignDefaultAuditor(a3);

    String bhToken = login("deepak.bh@adjectus.com");
    String auditorToken = login("deepak.emp@adjectus.com");
    String oyoPmToken = login("deepak.oyo@adjectus.com");

    // 5000 + 6000 + 1500 = 12,500
    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAudits").value(3))
        .andExpect(jsonPath("$.totalBillableAmount").value(12500.0))
        .andExpect(jsonPath("$.brands[?(@.brandName=='BrandSlab')].slabs.length()").value(2));

    // Auditor & Oyo PM cannot access client billing calculation
    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + auditorToken))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + oyoPmToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void missingPhysicalQtyZeroAuditorsAndCommercialRenewalLock() throws Exception {
    ProjectManager retailPm =
        pmRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    City metroCity = new City();
    metroCity.setName("BlockMetro_" + System.currentTimeMillis());
    metroCity.setState("Delhi");
    metroCity.setZone("North");
    metroCity = cityRepo.save(metroCity);

    Client client = new Client();
    client.setName("GuardAndRenewalClient_" + System.currentTimeMillis());
    client.setCreatedByPm(retailPm);
    client = clientRepo.save(client);

    Brand brand = new Brand();
    brand.setName("RenewBrand");
    brand.setClient(client);
    brand = brandRepo.save(brand);

    // Initial commercial: Fixed 10,000
    Commercial oldComm =
        Commercial.builder()
            .brand(brand)
            .commercialNo("COMM-OLD")
            .commercialType("fixed")
            .fixedPrice(10000.0)
            .build();
    oldComm = commercialRepo.save(oldComm);
    brand.setCurrentCommercial(oldComm);
    brand = brandRepo.save(brand);

    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-REN-001");
    pi.setCreationDate(LocalDate.of(2026, 5, 1));
    pi.setProjectManager(retailPm);
    pi = proformaRepo.save(pi);

    // Audit 1 imported under oldComm (Fixed 10,000) with 0 auditors initially
    Store s1 = new Store();
    s1.setName("Renew Store 1");
    s1.setCode("RN1");
    s1.setBrand(brand);
    s1.setCity(metroCity);
    s1.setStoreType(StoreType.STORE);
    s1 = storeRepo.save(s1);

    Audit a1 = new Audit();
    a1.setStore(s1);
    a1.setIsMetro(true);
    a1.setCommercial(oldComm);
    a1.setProforma(pi);
    a1.setScheduledDate(LocalDate.of(2026, 5, 5));
    a1.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 5, 5)));
    a1 = auditRepo.save(a1);

    // Renew commercial to Per-Piece (₹4/pc Metro)
    Commercial newComm =
        Commercial.builder()
            .brand(brand)
            .commercialNo("COMM-NEW")
            .commercialType("per-piece")
            .perPieceMetro(4.0)
            .perPieceNonMetro(3.0)
            .build();
    newComm = commercialRepo.save(newComm);
    brand.setCurrentCommercial(newComm);
    brand = brandRepo.save(brand);

    // Audit 2 imported AFTER renewal -> locked to newComm, missing physicalStockQty (only stockQty set!)
    Store s2 = new Store();
    s2.setName("Renew Store 2");
    s2.setCode("RN2");
    s2.setBrand(brand);
    s2.setCity(metroCity);
    s2.setStoreType(StoreType.STORE);
    s2 = storeRepo.save(s2);

    Audit a2 = new Audit();
    a2.setStore(s2);
    a2.setIsMetro(true);
    a2.setCommercial(newComm);
    a2.setProforma(pi);
    a2.setScheduledDate(LocalDate.of(2026, 5, 10));
    a2.setStockQty(1000); // SOH present, but physicalStockQty is null -> NO SOH fallback!
    a2.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 5, 10)));
    a2 = auditRepo.save(a2);
    assignDefaultAuditor(a2);

    String bhToken = login("deepak.bh@adjectus.com");

    // 1. Both blockers present: a1 has 0 auditors, a2 is missing physicalStockQty
    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.zeroAuditorAudits").value(1))
        .andExpect(jsonPath("$.missingPhysicalQtyAudits").value(1));

    // Worksheet blocked with 400
    mockMvc
        .perform(
            get("/api/client-billing/worksheet")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isBadRequest());

    // 2. Fix a1's auditor AND a2's physicalStockQty = 500 -> a1 stays at old Fixed 10,000, a2 uses new Per-Piece 500 * 4 = 2,000 => 12,000!
    assignDefaultAuditor(a1);
    a2.setPhysicalStockQty(500);
    auditRepo.save(a2);

    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.zeroAuditorAudits").value(0))
        .andExpect(jsonPath("$.missingPhysicalQtyAudits").value(0))
        .andExpect(jsonPath("$.totalBillableAmount").value(12000.0))
        .andExpect(jsonPath("$.brands[0].hasMultipleCommercials").value(true));

    // Audits endpoint reflects each audit's locked commercial type (fixed vs per-piece)
    mockMvc
        .perform(
            get("/api/audits")
                .param("filter", "{\"clientId\":" + client.getId() + "}")
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.id==" + a1.getId() + ")].commercial").value("fixed"))
        .andExpect(jsonPath("$[?(@.id==" + a2.getId() + ")].commercial").value("per-piece"));

    // Worksheet now succeeds cleanly
    mockMvc
        .perform(
            get("/api/client-billing/worksheet")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk());
  }

  @Test
  void minFixedPerPieceBrandValidationAndPerAuditMaxBilling() throws Exception {
    ProjectManager retailPm =
        pmRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    City metroCity = new City();
    metroCity.setName("MinMaxMetro_" + System.currentTimeMillis());
    metroCity.setState("Maharashtra");
    metroCity.setZone("West");
    metroCity = cityRepo.save(metroCity);

    City nonMetroCity = new City();
    nonMetroCity.setName("MinMaxNonMetro_" + System.currentTimeMillis());
    nonMetroCity.setState("Rajasthan");
    nonMetroCity.setZone("North");
    nonMetroCity = cityRepo.save(nonMetroCity);

    Client client = new Client();
    client.setName("MinFixedBillingCo_" + System.currentTimeMillis());
    client.setRegionalBizMgr("RBM Test");
    client.setRbmNum("9999999999");
    client.setCreatedByPm(retailPm);
    client = clientRepo.save(client);

    String bhToken = login("deepak.bh@adjectus.com");

    // Validation rejects missing fixedPrice for min-fixed-per-piece
    mockMvc
        .perform(
            post("/api/brands")
                .header("Authorization", "Bearer " + bhToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "name", "InvalidMinFixedBrand",
                            "clientId", client.getId(),
                            "commercialAgreementUrl", "https://example.com/comm.pdf",
                            "commercialNo", "COMM-ERR-1",
                            "commercialType", "min-fixed-per-piece",
                            "perPieceMetro", 0.8,
                            "perPieceNonMetro", 1.1))))
        .andExpect(status().isBadRequest());

    // Create valid min-fixed-per-piece brand via API
    String brandJson =
        mockMvc
            .perform(
                post("/api/brands")
                    .header("Authorization", "Bearer " + bhToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "ValidMinFixedBrand",
                                "clientId", client.getId(),
                                "commercialAgreementUrl", "https://example.com/comm.pdf",
                                "commercialNo", "COMM-MINMAX-1",
                                "commercialType", "min-fixed-per-piece",
                                "fixedPrice", 5000.0,
                                "perPieceMetro", 0.8,
                                "perPieceNonMetro", 1.1))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.currentCommercial.commercialType").value("min-fixed-per-piece"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    long brandId = objectMapper.readTree(brandJson).get("id").asLong();
    Brand brand = brandRepo.findById(brandId).orElseThrow();
    Commercial comm = brand.getCurrentCommercial();

    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-MM-001");
    pi.setCreationDate(LocalDate.of(2026, 6, 1));
    pi.setProjectManager(retailPm);
    pi = proformaRepo.save(pi);

    // Metro store: 4000 pcs * 0.8 = 3200 < 5000 -> billed 5000.0
    Store metroStore = new Store();
    metroStore.setName("MinMax Metro Store");
    metroStore.setCode("MMM1");
    metroStore.setBrand(brand);
    metroStore.setCity(metroCity);
    metroStore.setStoreType(StoreType.STORE);
    metroStore = storeRepo.save(metroStore);

    Audit a1 = new Audit();
    a1.setStore(metroStore);
    a1.setIsMetro(true);
    a1.setCommercial(comm);
    a1.setProforma(pi);
    a1.setScheduledDate(LocalDate.of(2026, 6, 2));
    a1.setStockQty(4200);
    a1.setStockValue(84000);
    a1.setPhysicalStockQty(4000);
    a1.setPhysicalStockValue(80500.5);
    a1.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 6, 2)));
    a1 = auditRepo.save(a1);
    assignDefaultAuditor(a1);

    // Non-Metro store: 5000 pcs * 1.1 = 5500 > 5000 -> billed 5500.0
    Store nonMetroStore = new Store();
    nonMetroStore.setName("MinMax NonMetro Store");
    nonMetroStore.setCode("MMN1");
    nonMetroStore.setBrand(brand);
    nonMetroStore.setCity(nonMetroCity);
    nonMetroStore.setStoreType(StoreType.STORE);
    nonMetroStore = storeRepo.save(nonMetroStore);

    Audit a2 = new Audit();
    a2.setStore(nonMetroStore);
    a2.setIsMetro(false);
    a2.setCommercial(comm);
    a2.setProforma(pi);
    a2.setScheduledDate(LocalDate.of(2026, 6, 3));
    a2.setPhysicalStockQty(5000);
    a2.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 6, 3)));
    a2 = auditRepo.save(a2);
    assignDefaultAuditor(a2);

    // Total across the 2 audits = 5000 + 5500 = 10500.0
    mockMvc
        .perform(
            get("/api/client-billing/calculation")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalBillableAmount").value(10500.0))
        .andExpect(jsonPath("$.brands[0].commercialType").value("min-fixed-per-piece"))
        .andExpect(jsonPath("$.brands[0].metroAmount").value(5000.0))
        .andExpect(jsonPath("$.brands[0].nonMetroAmount").value(5500.0));

    // Finance worksheet download is disabled/rejected for unsupported commercial types like min-fixed-per-piece
    mockMvc
        .perform(
            get("/api/client-billing/worksheet")
                .param("clientId", String.valueOf(client.getId()))
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isBadRequest());

    // Client approval worksheet (type=client) supports min-fixed-per-piece and omits UI-only columns
    MvcResult clientWsRes =
        mockMvc
            .perform(
                get("/api/client-billing/worksheet")
                    .param("clientId", String.valueOf(client.getId()))
                    .param("type", "client")
                    .header("Authorization", "Bearer " + bhToken))
            .andExpect(status().isOk())
            .andReturn();

    try (Workbook wb =
        WorkbookFactory.create(new ByteArrayInputStream(clientWsRes.getResponse().getContentAsByteArray()))) {
      assertThat(wb.getNumberOfSheets()).isEqualTo(1);
      Sheet sheet = wb.getSheet("Billing for client");
      assertThat(sheet).isNotNull();
      Row headerRow = sheet.getRow(0);
      java.util.List<String> headers = new java.util.ArrayList<>();
      for (int c = 0; c < headerRow.getLastCellNum(); c++) {
        headers.add(headerRow.getCell(c).getStringCellValue());
      }
      assertThat(headers)
          .containsExactly(
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Metro",
              "Minimum fixed",
              "Per-piece rate",
              "Base amount",
              "GST",
              "Amount after GST");
      Row firstDataRow = sheet.getRow(1);
      assertThat(firstDataRow.getCell(4).getNumericCellValue()).isEqualTo(4200.0);
      assertThat(firstDataRow.getCell(5).getNumericCellValue()).isEqualTo(84000.0);
      assertThat(firstDataRow.getCell(6).getNumericCellValue()).isEqualTo(4000.0);
      assertThat(firstDataRow.getCell(7).getNumericCellValue()).isEqualTo(80500.5);
      assertThat(firstDataRow.getCell(8).getCellFormula()).isEqualTo("G2-E2");
      assertThat(firstDataRow.getCell(9).getCellFormula()).isEqualTo("H2-F2");
      assertThat(sheet.getNumMergedRegions()).isEqualTo(1);
      var region = sheet.getMergedRegion(0);
      assertThat(region.getFirstColumn()).isEqualTo(12);
      assertThat(region.getLastColumn()).isEqualTo(14);
      assertThat(sheet.getRow(region.getFirstRow()).getCell(12).getStringCellValue())
          .isEqualTo("Total");
    }
  }

  @Test
  void mandaysClientWorksheetIncludesStockColumnsWithoutUsingMandaysAsPhysicalQty()
      throws Exception {
    ProjectManager retailPm =
        pmRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    City city = new City();
    city.setName("MandaysCity_" + System.currentTimeMillis());
    city.setState("Maharashtra");
    city.setZone("West");
    city = cityRepo.save(city);

    Client client = new Client();
    client.setName("MandaysStockCo_" + System.currentTimeMillis());
    client.setRegionalBizMgr("RBM Test");
    client.setRbmNum("9999999999");
    client.setCreatedByPm(retailPm);
    client = clientRepo.save(client);

    Brand brand = new Brand();
    brand.setName("MandaysBrand");
    brand.setClient(client);
    brand = brandRepo.save(brand);

    Commercial comm = new Commercial();
    comm.setBrand(brand);
    comm.setCommercialNo("COMM-MD-" + System.currentTimeMillis());
    comm.setCommercialType("mandays");
    comm.setPerAuditorPrice(2000.0);
    comm = commercialRepo.save(comm);
    brand.setCurrentCommercial(comm);
    brand = brandRepo.save(brand);

    Store store = new Store();
    store.setName("Mandays Store");
    store.setCode("MD1");
    store.setBrand(brand);
    store.setCity(city);
    store.setStoreType(StoreType.STORE);
    store = storeRepo.save(store);

    ProformaInvoice pi = new ProformaInvoice();
    pi.setNumber("PI-MD-001");
    pi.setCreationDate(LocalDate.of(2026, 7, 1));
    pi.setProjectManager(retailPm);
    pi = proformaRepo.save(pi);

    Audit a1 = new Audit();
    a1.setStore(store);
    a1.setIsMetro(true);
    a1.setCommercial(comm);
    a1.setProforma(pi);
    a1.setScheduledDate(LocalDate.of(2026, 7, 2));
    a1.setStockQty(100);
    a1.setStockValue(5000);
    a1.setCompleted(makeApprovedCompleted(LocalDate.of(2026, 7, 2)));
    a1 = auditRepo.save(a1);
    assignDefaultAuditor(a1);

    String bhToken = login("deepak.bh@adjectus.com");
    MvcResult res =
        mockMvc
            .perform(
                get("/api/client-billing/worksheet")
                    .param("clientId", String.valueOf(client.getId()))
                    .param("type", "client")
                    .header("Authorization", "Bearer " + bhToken))
            .andExpect(status().isOk())
            .andReturn();

    try (Workbook wb =
        WorkbookFactory.create(new ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
      Sheet sheet = wb.getSheet("Billing for client");
      Row headerRow = sheet.getRow(0);
      java.util.List<String> headers = new java.util.ArrayList<>();
      for (int c = 0; c < headerRow.getLastCellNum(); c++) {
        headers.add(headerRow.getCell(c).getStringCellValue());
      }
      assertThat(headers)
          .containsExactly(
              "Party code",
              "Party name",
              "State",
              "City",
              "Book qty",
              "Book value",
              "Physical qty",
              "Physical value",
              "Diff. in qty",
              "Diff. in value",
              "Audit date",
              "Status",
              "Fixed rate",
              "Mandays",
              "Base amount",
              "GST",
              "Amount after GST");
      Row dataRow = sheet.getRow(1);
      assertThat(dataRow.getCell(4).getNumericCellValue()).isEqualTo(100.0);
      assertThat(dataRow.getCell(5).getNumericCellValue()).isEqualTo(5000.0);
      assertThat(dataRow.getCell(6).getStringCellValue()).isEmpty();
      assertThat(dataRow.getCell(7).getStringCellValue()).isEmpty();
      assertThat(dataRow.getCell(8).getStringCellValue()).isEmpty();
      assertThat(dataRow.getCell(9).getStringCellValue()).isEmpty();
      assertThat(dataRow.getCell(13).getNumericCellValue()).isEqualTo(1.0);
    }
  }
}
