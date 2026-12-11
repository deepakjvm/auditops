package com.adjectus.auditops.audit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.billing.BillingRequest;
import com.adjectus.auditops.billing.BillingRequestRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.brand.CommercialRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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
public class AgGridServerFilteringIntegrationTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepo;
  @Autowired private BrandRepository brandRepo;
  @Autowired private CommercialRepository commercialRepo;
  @Autowired private CityRepository cityRepo;
  @Autowired private StoreRepository storeRepo;
  @Autowired private ProformaRepository proformaRepo;
  @Autowired private AuditRepository auditRepo;
  @Autowired private AssignedEmpRepository assignedEmpRepo;
  @Autowired private AssignedAgentRepository assignedAgentRepo;
  @Autowired private AssignedFreelancerRepository assignedFreelancerRepo;
  @Autowired private InternalAuditorRepository internalAuditorRepo;
  @Autowired private VendorRepository vendorRepo;
  @Autowired private VariableRepository variableRepo;
  @Autowired private FreelancerRepository freelancerRepo;
  @Autowired private ProjectMgrRepository pmRepo;
  @Autowired private BillingRequestRepository billingRequestRepo;
  @Autowired private AuditReschedulingRepository reschedulingRepo;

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
  void allPaginatedNavitemsFilterAcrossEntireDatasetOnBackend() throws Exception {
    String bhToken = login("deepak.bh@adjectus.com");
    ProjectManager retailPm =
        pmRepo.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();
    InternalAuditor ia =
        internalAuditorRepo.findByEmailIgnoreCase("deepak.emp@adjectus.com").orElseThrow();

    String tag = String.valueOf(System.currentTimeMillis());

    City metroCity = cityRepo.save(new City(null, "GridMetro_" + tag, "Gujarat", "West", true));
    City nonMetroCity =
        cityRepo.save(new City(null, "GridNonMetro_" + tag, "Assam", "East", false));

    Client clientAlpha = new Client();
    clientAlpha.setName("ClientAlpha_" + tag);
    clientAlpha = clientRepo.save(clientAlpha);

    Client clientBeta = new Client();
    clientBeta.setName("ClientBeta_" + tag);
    clientBeta = clientRepo.save(clientBeta);

    Brand brandAlpha = new Brand();
    brandAlpha.setName("BrandAlpha_" + tag);
    brandAlpha.setClient(clientAlpha);
    brandAlpha = brandRepo.save(brandAlpha);

    Commercial commPiece = new Commercial();
    commPiece.setBrand(brandAlpha);
    commPiece.setCommercialNo("COMM-" + tag);
    commPiece.setCommercialType("PER_PIECE");
    commPiece = commercialRepo.save(commPiece);
    brandAlpha.setCurrentCommercial(commPiece);
    brandAlpha = brandRepo.save(brandAlpha);

    Brand brandBeta = new Brand();
    brandBeta.setName("BrandBeta_" + tag);
    brandBeta.setClient(clientBeta);
    brandBeta = brandRepo.save(brandBeta);

    Store storeAlpha = new Store();
    storeAlpha.setName("StoreAlpha_" + tag);
    storeAlpha.setCode("CODE-A-" + tag);
    storeAlpha.setBrand(brandAlpha);
    storeAlpha.setCity(metroCity);
    storeAlpha.setStoreType(StoreType.STORE);
    storeAlpha = storeRepo.save(storeAlpha);

    Store storeBeta = new Store();
    storeBeta.setName("StoreBeta_" + tag);
    storeBeta.setCode("CODE-B-" + tag);
    storeBeta.setBrand(brandBeta);
    storeBeta.setCity(nonMetroCity);
    storeBeta.setStoreType(StoreType.WAREHOUSE);
    storeBeta = storeRepo.save(storeBeta);

    ProformaInvoice piOlder = new ProformaInvoice();
    piOlder.setNumber("PI-OLD-" + tag);
    piOlder.setAmount(10000);
    piOlder.setGst(1800);
    piOlder.setCreationDate(LocalDate.now());
    piOlder.setProjectManager(retailPm);
    piOlder = proformaRepo.save(piOlder);

    ProformaInvoice piNewer = new ProformaInvoice();
    piNewer.setNumber("PI-NEW-" + tag);
    piNewer.setAmount(25000);
    piNewer.setGst(4500);
    piNewer.setCreationDate(LocalDate.now().minusDays(10));
    piNewer.setProjectManager(retailPm);
    piNewer = proformaRepo.save(piNewer);

    Vendor vendor = new Vendor();
    vendor.setName("VendorX_" + tag);
    vendor.setPhoneNum("9999900001");
    vendor.setActive(true);
    vendor.setIsOyo(false);
    vendor = vendorRepo.save(vendor);

    Variable variable = new Variable();
    variable.setName("AgentX_" + tag);
    variable.setPhoneNum("9999900002");
    variable.setVendor(vendor);
    variable = variableRepo.save(variable);

    Freelancer freelancer = new Freelancer();
    freelancer.setName("FreelancerX_" + tag);
    freelancer.setPhoneNum("9999900003");
    freelancer.setActive(true);
    freelancer.setIsOyo(false);
    freelancer = freelancerRepo.save(freelancer);

    // Completed older audit attached to piOlder (date way in past so DESC page 1 [0,0] would normally return auditNewer)
    Completed comp = new Completed();
    comp.setStatus("APPROVED");
    comp.setSubmittedAt(LocalDateTime.now().minusDays(2));
    comp.setApprovedAt(LocalDateTime.now().minusDays(1));

    Audit auditOlder = new Audit();
    auditOlder.setStore(storeAlpha);
    auditOlder.setProforma(piOlder);
    auditOlder.setCommercial(commPiece);
    auditOlder.setCreatedAt(LocalDate.of(2019, 5, 1));
    auditOlder.setScheduledDate(LocalDate.of(2020, 1, 15));
    auditOlder.setStockQty(150);
    auditOlder.setStockValue(50000);
    auditOlder.setCompleted(comp);
    auditOlder = auditRepo.save(auditOlder);

    AssignedEmployee ae = new AssignedEmployee();
    ae.setAudit(auditOlder);
    ae.setInternalAuditor(ia);
    assignedEmpRepo.save(ae);

    BillingRequest br = new BillingRequest();
    br.setAudit(auditOlder);
    br.setInternalAuditor(ia);
    br.setStatus("PENDING_APPROVAL");
    br.setTotalAmount(4200);
    br.setSubmittedAt(LocalDateTime.now().minusDays(1));
    billingRequestRepo.save(br);
    auditOlder.setBillingRequest(br);
    auditOlder = auditRepo.save(auditOlder);

    AuditRescheduling resch = new AuditRescheduling();
    resch.setAudit(auditOlder);
    resch.setPreviousDate(LocalDate.of(2020, 1, 10));
    resch.setNewDate(LocalDate.of(2020, 1, 15));
    resch.setReason("StoreClosedReason_" + tag);
    resch.setRescheduledByName("Scheduler_" + tag);
    reschedulingRepo.save(resch);

    // Newer unscheduled/pending audit on piNewer -> takes page 1 slot when sorted DESC
    Audit auditNewer = new Audit();
    auditNewer.setStore(storeBeta);
    auditNewer.setProforma(piNewer);
    auditNewer.setScheduledDate(LocalDate.now().plusDays(15));
    auditNewer.setStockQty(20);
    auditNewer = auditRepo.save(auditNewer);

    AssignedAgent aa = new AssignedAgent();
    aa.setAudit(auditNewer);
    aa.setVariable(variable);
    assignedAgentRepo.save(aa);

    AssignedFreelancer af = new AssignedFreelancer();
    af.setAudit(auditNewer);
    af.setFreelancer(freelancer);
    assignedFreelancerRepo.save(af);

    // 1. /api/audits with page size 1 ([0,0]) + gridFilters matching ONLY auditOlder (beyond page 1)
    String auditGridFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "store.code",
                    Map.of("filterType", "text", "type", "contains", "filter", "CODE-A-" + tag),
                    "commercial",
                    Map.of("filterType", "text", "type", "equals", "filter", "PER_PIECE"),
                    "auditor",
                    Map.of("filterType", "text", "type", "contains", "filter", ia.getName()),
                    "status",
                    Map.of("filterType", "text", "type", "equals", "filter", "Completed"))));
    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"scheduledDate\",\"DESC\"]")
                .param("filter", auditGridFilter))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Range", containsString("/1")))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditOlder.getId()));

    // Verify vendor, agent, and freelancer gridFilters find auditNewer across full DB
    String vendorFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "vendor",
                    Map.of("filterType", "text", "type", "equals", "filter", "VendorX_" + tag),
                    "agent",
                    Map.of("filterType", "text", "type", "startsWith", "filter", "AgentX_" + tag),
                    "freelancer",
                    Map.of(
                        "filterType", "text", "type", "endsWith", "filter", "FreelancerX_" + tag),
                    "mandays",
                    Map.of("filterType", "number", "type", "equals", "filter", 2))));
    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("filter", vendorFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditNewer.getId()));

    // Verify /api/audits/kpis respects gridFilters
    String cityAlphaFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "store.city.name",
                    Map.of("filterType", "text", "type", "equals", "filter", "GridMetro_" + tag))));
    mockMvc
        .perform(
            get("/api/audits/kpis")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", cityAlphaFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedCount").value(1))
        .andExpect(jsonPath("$.pendingCount").value(0));

    // 2. /api/proformas with quickFilter=completed + gridFilters on totalAmount, brands, auditTypes, auditsCnt
    String piFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "quickFilter",
                "completed",
                "gridFilters",
                Map.of(
                    "clientName",
                    Map.of("filterType", "text", "type", "contains", "filter", "ClientAlpha_" + tag),
                    "totalAmount",
                    Map.of(
                        "filterType",
                        "number",
                        "type",
                        "inRange",
                        "filter",
                        11000,
                        "filterTo",
                        12000),
                    "brands",
                    Map.of("filterType", "text", "type", "contains", "filter", "BrandAlpha_" + tag),
                    "auditTypes",
                    Map.of("filterType", "text", "type", "equals", "filter", "Store"),
                    "auditsCnt",
                    Map.of("filterType", "number", "type", "equals", "filter", 1))));
    mockMvc
        .perform(
            get("/api/proformas")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("filter", piFilter))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Range", containsString("/1")))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].proformaNum").value("PI-OLD-" + tag));

    // 3. /api/audits/billing with gridFilters
    String billingFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "store.name",
                    Map.of("filterType", "text", "type", "equals", "filter", "StoreAlpha_" + tag),
                    "billing.status",
                    Map.of("filterType", "text", "type", "contains", "filter", "Pending"),
                    "billing.totalAmount",
                    Map.of("filterType", "number", "type", "greaterThanOrEqual", "filter", 4000))));
    mockMvc
        .perform(
            get("/api/audits/billing")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("filter", billingFilter))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Range", containsString("/1")))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditOlder.getId()));

    // 4. /api/audits/reschedulings with gridFilters
    String reschFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "reason",
                    Map.of(
                        "filterType",
                        "text",
                        "type",
                        "contains",
                        "filter",
                        "StoreClosedReason_" + tag),
                    "previousDate",
                    Map.of("filterType", "date", "type", "equals", "dateFrom", "2020-01-10"),
                    "currentStatus",
                    Map.of("filterType", "text", "type", "equals", "filter", "Completed"))));
    mockMvc
        .perform(
            get("/api/audits/reschedulings")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("filter", reschFilter))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Range", containsString("/1")))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].auditId").value(auditOlder.getId()));

    // 5. /api/cities with gridFilters (including OR + isMetro text match)
    String cityFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "name",
                    Map.of("filterType", "text", "type", "contains", "filter", tag),
                    "isMetro",
                    Map.of("filterType", "text", "type", "equals", "filter", "Metro"))));
    mockMvc
        .perform(
            get("/api/cities")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("filter", cityFilter))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Range", containsString("/1")))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].name").value("GridMetro_" + tag));

    // 6. Dashboard endpoints: /api/audits/byCity, /api/vendors/workload, /api/freelancers/workload
    mockMvc
        .perform(
            get("/api/audits/byCity")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,9]")
                .param(
                    "filter",
                    objectMapper.writeValueAsString(
                        Map.of(
                            "gridFilters",
                            Map.of(
                                "city",
                                Map.of(
                                    "filterType",
                                    "text",
                                    "type",
                                    "equals",
                                    "filter",
                                    "GridMetro_" + tag))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].city", hasItem("GridMetro_" + tag)))
        .andExpect(jsonPath("$", hasSize(1)));

    mockMvc
        .perform(
            get("/api/vendors/workload")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,9]")
                .param(
                    "filter",
                    objectMapper.writeValueAsString(
                        Map.of(
                            "gridFilters",
                            Map.of(
                                "name",
                                Map.of(
                                    "filterType",
                                    "text",
                                    "type",
                                    "equals",
                                    "filter",
                                    "VendorX_" + tag))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].name").value("VendorX_" + tag));

    mockMvc
        .perform(
            get("/api/freelancers/workload")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,9]")
                .param(
                    "filter",
                    objectMapper.writeValueAsString(
                        Map.of(
                            "gridFilters",
                            Map.of(
                                "name",
                                Map.of(
                                    "filterType",
                                    "text",
                                    "type",
                                    "equals",
                                    "filter",
                                    "FreelancerX_" + tag))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].name").value("FreelancerX_" + tag));

    // 7. Server-side sorting across entire dataset (e.g., createdAt / Date added, computed & joined cols)
    String tagFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "store.name",
                    Map.of("filterType", "text", "type", "contains", "filter", tag))));
    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"createdAt\",\"ASC\"]")
                .param("filter", tagFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditOlder.getId()));

    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"createdAt\",\"DESC\"]")
                .param("filter", tagFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditNewer.getId()));

    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"store.brand.client.name\",\"DESC\"]")
                .param("filter", tagFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditNewer.getId()));

    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"auditor\",\"ASC\"]")
                .param("filter", tagFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditOlder.getId()));

    String proformaTagFilter =
        objectMapper.writeValueAsString(
            Map.of(
                "gridFilters",
                Map.of(
                    "proformaNum",
                    Map.of("filterType", "text", "type", "contains", "filter", tag))));
    mockMvc
        .perform(
            get("/api/proformas")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"totalAmount\",\"DESC\"]")
                .param("filter", proformaTagFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].proformaNum").value("PI-NEW-" + tag));

    mockMvc
        .perform(
            get("/api/audits/reschedulings")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"auditId\",\"DESC\"]")
                .param(
                    "filter",
                    objectMapper.writeValueAsString(
                        Map.of(
                            "gridFilters",
                            Map.of(
                                "reason",
                                Map.of(
                                    "filterType",
                                    "text",
                                    "type",
                                    "contains",
                                    "filter",
                                    "StoreClosedReason_" + tag))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].auditId").value(auditOlder.getId()));

    mockMvc
        .perform(
            get("/api/audits/billing")
                .header("Authorization", "Bearer " + bhToken)
                .param("range", "[0,0]")
                .param("sort", "[\"billing.totalAmount\",\"DESC\"]")
                .param(
                    "filter",
                    objectMapper.writeValueAsString(
                        Map.of(
                            "gridFilters",
                            Map.of(
                                "store.name",
                                Map.of(
                                    "filterType",
                                    "text",
                                    "type",
                                    "equals",
                                    "filter",
                                    "StoreAlpha_" + tag))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(auditOlder.getId()));
  }
}
