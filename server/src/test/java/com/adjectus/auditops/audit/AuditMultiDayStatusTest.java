package com.adjectus.auditops.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalTime;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
public class AuditMultiDayStatusTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepository;
  @Autowired private BrandRepository brandRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private ProjectMgrRepository projectMgrRepository;
  @Autowired private InternalAuditorRepository internalAuditorRepository;
  @Autowired private AuditRepository auditRepository;
  @Autowired private AuditService auditService;
  @Autowired private AuditImportService auditImportService;
  @Autowired private AuditUpdateService auditUpdateService;
  @Autowired private AuditorService auditorService;

  private InternalAuditor createTestAuditor(String prefix) {
    String suffix = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    InternalAuditor ia = new InternalAuditor();
    ia.setName(prefix + " " + suffix);
    ia.setEmployeeCode("MD" + suffix);
    ia.setEmail("md." + suffix + "@adjectus.com");
    ia.setPhoneNum("9888" + suffix.substring(0, 6));
    ia.setLocation("Delhi");
    return internalAuditorRepository.save(ia);
  }

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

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
  void testMultiDayRunningAndMissedStatusLogic() {
    LocalDate fromDate = LocalDate.of(2026, 12, 8);
    LocalDate midDate = LocalDate.of(2026, 12, 9);
    LocalDate toDate = LocalDate.of(2026, 12, 10);

    Audit audit = new Audit();
    audit.setScheduledDate(fromDate);
    audit.setEndDate(toDate);
    audit.setTimeFrom(LocalTime.of(9, 0));
    audit.setTimeTo(LocalTime.of(18, 0));

    // Assigned multi-day audit: timeFrom applies on fromDate, all intermediate days run, timeTo applies on toDate
    assertThat(audit.resolveStatus(fromDate.minusDays(1), LocalTime.of(12, 0), true))
        .isEqualTo("pending");
    assertThat(audit.resolveStatus(fromDate, LocalTime.of(8, 59), true))
        .isEqualTo("pending");
    assertThat(audit.resolveStatus(fromDate, LocalTime.of(9, 0), true))
        .isEqualTo("running");
    assertThat(audit.resolveStatus(fromDate, LocalTime.of(22, 0), true))
        .isEqualTo("running");
    assertThat(audit.resolveStatus(midDate, LocalTime.of(1, 0), true))
        .isEqualTo("running");
    assertThat(audit.resolveStatus(midDate, LocalTime.of(23, 30), true))
        .isEqualTo("running");
    assertThat(audit.resolveStatus(toDate, LocalTime.of(17, 59), true))
        .isEqualTo("running");
    assertThat(audit.resolveStatus(toDate, LocalTime.of(18, 0), true))
        .isEqualTo("pending");
    assertThat(audit.resolveStatus(toDate.plusDays(1), LocalTime.of(10, 0), true))
        .isEqualTo("pending");

    // Unassigned multi-day audit: stays unassigned until toDate + timeTo, then missed
    assertThat(audit.resolveStatus(fromDate, LocalTime.of(20, 0), false))
        .isEqualTo("unassigned");
    assertThat(audit.resolveStatus(midDate, LocalTime.of(12, 0), false))
        .isEqualTo("unassigned");
    assertThat(audit.resolveStatus(toDate, LocalTime.of(17, 59), false))
        .isEqualTo("unassigned");
    assertThat(audit.resolveStatus(toDate, LocalTime.of(18, 0), false))
        .isEqualTo("missed");
    assertThat(audit.resolveStatus(toDate.plusDays(1), LocalTime.of(9, 0), false))
        .isEqualTo("missed");
  }

  @Test
  void testSingleDayNightShiftRemainsCompatibleWhenEndDateEqualsFromDate() {
    LocalDate fromDate = LocalDate.of(2026, 12, 8);
    Store store = new Store();
    store.setShift(Shift.NIGHT_SHIFT);

    Audit audit = new Audit();
    audit.setStore(store);
    audit.setScheduledDate(fromDate);
    audit.setEndDate(fromDate);
    audit.setTimeFrom(LocalTime.of(22, 0));
    audit.setTimeTo(LocalTime.of(6, 0));

    assertThat(audit.resolveStatus(fromDate, LocalTime.of(23, 0), true)).isEqualTo("running");
    assertThat(audit.resolveStatus(fromDate.plusDays(1), LocalTime.of(5, 30), true))
        .isEqualTo("running");
    assertThat(audit.resolveStatus(fromDate.plusDays(1), LocalTime.of(6, 0), true))
        .isEqualTo("pending");
    assertThat(audit.resolveStatus(fromDate.plusDays(1), LocalTime.of(6, 0), false))
        .isEqualTo("missed");
  }

  @Test
  void testImportPersistsEndDateAndReturnsRunningMidSpan() throws Exception {
    String pmToken = getPmToken();
    ProjectManager pm =
        projectMgrRepository.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    Client client = new Client();
    client.setName("MultiDay Client " + System.nanoTime());
    client.setCreatedByPm(pm);
    client = clientRepository.save(client);

    Brand brand = new Brand();
    brand.setName("MultiDay Brand " + System.nanoTime());
    brand.setClient(client);
    brand.setCurrentCommercial(Commercial.builder().commercialType("fixed").fixedPrice(5000.0).build());
    brand = brandRepository.save(brand);

    InternalAuditor auditor = createTestAuditor("MultiDay Auditor");

    LocalDate today = LocalDate.now();
    LocalDate fromDate = today.minusDays(1);
    LocalDate toDate = today.plusDays(1);
    String piNumber = "PIMD" + System.nanoTime();
    String partyCode = "MD-PARTY-" + System.nanoTime();

    byte[] xlsxBytes;
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Party Code",
        "Party Name",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Metro/Non-Metro*",
        "GSTIN*",
        "Type (Warehouse, Store, ...)*",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue(piNumber);
      row.createCell(1).setCellValue("5000");
      row.createCell(2).setCellValue(partyCode);
      row.createCell(3).setCellValue("MultiDay Store");
      row.createCell(4).setCellValue(fromDate.toString());
      row.createCell(5).setCellValue(toDate.toString());
      row.createCell(6).setCellValue("09:00");
      row.createCell(7).setCellValue("18:00");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue(brand.getName());
      row.createCell(10).setCellValue("Delhi");
      row.createCell(11).setCellValue("Metro");
      row.createCell(12).setCellValue("27AABCU9603R1ZM");
      row.createCell(13).setCellValue("Store");
      row.createCell(14).setCellValue(auditor.getName());

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      xlsxBytes = baos.toByteArray();
    }

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "multiday.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes);
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + piNumber, "pi.pdf", "application/pdf", "%PDF-1.4 pi".getBytes());

    MvcResult importRes =
        mockMvc
            .perform(
                multipart("/api/audits/import")
                    .file(file)
                    .file(piDoc)
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode importJson = objectMapper.readTree(importRes.getResponse().getContentAsString());
    assertThat(importJson.get("importedAuditsCount").asInt()).isEqualTo(1);

    Audit imported =
        auditRepository.findAll().stream()
            .filter(a -> a.getStore() != null && partyCode.equals(a.getStore().getCode()))
            .findFirst()
            .orElseThrow();

    assertThat(imported.getScheduledDate()).isEqualTo(fromDate);
    assertThat(imported.getEndDate()).isEqualTo(toDate);
    assertThat(imported.getStatus()).isEqualTo("running");

    // Verify detail endpoint also reports running & endDate
    mockMvc
        .perform(
            get("/api/audits/" + imported.getId())
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("running"))
        .andExpect(jsonPath("$.scheduledDate").value(fromDate.toString()))
        .andExpect(jsonPath("$.endDate").value(toDate.toString()));

    // Verify status=running includes the mid-span audit, while status=today remains reserved for audits starting today
    MvcResult runningRes =
        mockMvc
            .perform(
                get("/api/audits")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,199]")
                    .param("filter", "{\"status\":\"running\"}"))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode runningJson = objectMapper.readTree(runningRes.getResponse().getContentAsString());
    boolean foundInRunning = false;
    for (JsonNode n : runningJson) {
      if (n.get("id").asLong() == imported.getId()) {
        foundInRunning = true;
        assertThat(n.get("status").asText()).isEqualTo("running");
        assertThat(n.get("endDate").asText()).isEqualTo(toDate.toString());
      }
    }
    assertThat(foundInRunning).isTrue();

    MvcResult todayRes =
        mockMvc
            .perform(
                get("/api/audits")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,199]")
                    .param("filter", "{\"status\":\"today\"}"))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode todayJson = objectMapper.readTree(todayRes.getResponse().getContentAsString());
    boolean foundInToday = false;
    for (JsonNode n : todayJson) {
      if (n.get("id").asLong() == imported.getId()) {
        foundInToday = true;
      }
    }
    assertThat(foundInToday).isFalse();

    // Verify generateAuditsUpdateTemplate writes saved endDate in To Date column (index 6)
    byte[] updateExport = auditUpdateService.generateAuditsUpdateTemplate(List.of(imported.getId()));
    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(updateExport))) {
      Row exportedRow = wb.getSheetAt(0).getRow(1);
      assertThat(exportedRow.getCell(5).getStringCellValue()).isEqualTo(fromDate.toString());
      assertThat(exportedRow.getCell(6).getStringCellValue()).isEqualTo(toDate.toString());
    }

    // Verify single-audit update rejects endDate < auditDate and persists valid endDate
    mockMvc
        .perform(
            put("/api/audits/" + imported.getId() + "/update-details")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "auditDate", fromDate.toString(),
                            "endDate", fromDate.minusDays(1).toString()))))
        .andExpect(status().isBadRequest());

    LocalDate extendedToDate = toDate.plusDays(2);
    mockMvc
        .perform(
            put("/api/audits/" + imported.getId() + "/update-details")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "auditDate", fromDate.toString(),
                            "endDate", extendedToDate.toString()))))
        .andExpect(status().isOk());

    Audit updated = auditRepository.findById(imported.getId()).orElseThrow();
    assertThat(updated.getEndDate()).isEqualTo(extendedToDate);
  }

  @Test
  void testNightShiftStartingYesterdayExcludedFromToday() throws Exception {
    String pmToken = getPmToken();
    ProjectManager pm =
        projectMgrRepository.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    Client client = new Client();
    client.setName("NightShift Today Client " + System.nanoTime());
    client.setCreatedByPm(pm);
    client = clientRepository.save(client);

    Brand brand = new Brand();
    brand.setName("NightShift Today Brand " + System.nanoTime());
    brand.setClient(client);
    brand.setCurrentCommercial(Commercial.builder().commercialType("fixed").fixedPrice(5000.0).build());
    brand = brandRepository.save(brand);

    InternalAuditor auditor = createTestAuditor("MultiDay Auditor");
    LocalDate today = LocalDate.now();
    LocalDate yesterday = today.minusDays(1);
    String piNumber = "PINIGHT" + System.nanoTime();
    String partyCode = "NS-PARTY-" + System.nanoTime();

    byte[] xlsxBytes;
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Party Code",
        "Party Name",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Metro/Non-Metro*",
        "GSTIN*",
        "Type (Warehouse, Store, ...)*",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }

      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue(piNumber);
      row.createCell(1).setCellValue("5000");
      row.createCell(2).setCellValue(partyCode);
      row.createCell(3).setCellValue("NightShift Store");
      row.createCell(4).setCellValue(yesterday.toString());
      row.createCell(5).setCellValue(yesterday.toString());
      row.createCell(6).setCellValue("22:00");
      row.createCell(7).setCellValue("23:59");
      row.createCell(8).setCellValue("Night shift");
      row.createCell(9).setCellValue(brand.getName());
      row.createCell(10).setCellValue("Delhi");
      row.createCell(11).setCellValue("Metro");
      row.createCell(12).setCellValue("27AABCU9603R1ZM");
      row.createCell(13).setCellValue("Store");
      row.createCell(14).setCellValue(auditor.getName());

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      xlsxBytes = baos.toByteArray();
    }

    MockMultipartFile file =
        new MockMultipartFile(
            "auditsFile",
            "nightshift.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes);
    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + piNumber, "pi.pdf", "application/pdf", "%PDF-1.4 pi".getBytes());

    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(file)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    Audit imported =
        auditRepository.findAll().stream()
            .filter(a -> a.getStore() != null && partyCode.equals(a.getStore().getCode()))
            .findFirst()
            .orElseThrow();

    // Even when a night shift audit started yesterday and may run into today's morning,
    // it must NOT be included in status=today (PM API or Auditor API/DTO)
    MvcResult todayRes =
        mockMvc
            .perform(
                get("/api/audits")
                    .header("Authorization", "Bearer " + pmToken)
                    .param("range", "[0,199]")
                    .param("filter", "{\"status\":\"today\"}"))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode todayJson = objectMapper.readTree(todayRes.getResponse().getContentAsString());
    for (JsonNode n : todayJson) {
      assertThat(n.get("id").asLong()).isNotEqualTo(imported.getId());
    }

    var auditorTodayPage =
        auditorService.getAudits(
            auditor.getEmail(),
            "today",
            null,
            org.springframework.data.domain.PageRequest.of(0, 100));
    assertThat(auditorTodayPage.getContent())
        .noneMatch(item -> item.id().equals(imported.getId()));

    var auditorDuePage =
        auditorService.getAudits(
            auditor.getEmail(),
            "due",
            null,
            org.springframework.data.domain.PageRequest.of(0, 100));
    assertThat(auditorDuePage.getContent())
        .filteredOn(item -> item.id().equals(imported.getId()))
        .allSatisfy(item -> assertThat(item.status()).isNotEqualTo("TODAY"));
  }

  @Test
  void testMultiDayOverlapBlockedAcrossAssignUpdateAndImport() throws Exception {
    String pmToken = getPmToken();
    ProjectManager pm =
        projectMgrRepository.findByEmailIgnoreCase("deepak.pm@adjectus.com").orElseThrow();

    Client client = new Client();
    client.setName("Overlap Client " + System.nanoTime());
    client.setCreatedByPm(pm);
    client = clientRepository.save(client);

    Brand brand = new Brand();
    brand.setName("Overlap Brand " + System.nanoTime());
    brand.setClient(client);
    brand.setCurrentCommercial(Commercial.builder().commercialType("fixed").fixedPrice(5000.0).build());
    brand = brandRepository.save(brand);

    Store sampleStore =
        auditRepository.findAll().stream()
            .map(Audit::getStore)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .orElseThrow();

    final Brand savedBrand = brand;
    java.util.function.Function<String, Store> makeStore =
        prefix -> {
          Store s = new Store();
          s.setName(prefix + " " + System.nanoTime());
          s.setCode(prefix + "-" + System.nanoTime());
          s.setBrand(savedBrand);
          s.setCity(sampleStore.getCity());
          s.setStoreType(sampleStore.getStoreType());
          return storeRepository.saveAndFlush(s);
        };

    Store store = makeStore.apply("OVL1");

    InternalAuditor emp = createTestAuditor("Overlap Emp");

    LocalDate day1 = LocalDate.now().plusDays(60);
    LocalDate day2 = day1.plusDays(1);
    LocalDate day3 = day1.plusDays(2);

    // 1. Multi-day audit: day1 09:00 -> day3 18:00 assigned to emp
    Audit multiDayAudit = new Audit();
    multiDayAudit.setStore(store);
    multiDayAudit.setScheduledDate(day1);
    multiDayAudit.setEndDate(day3);
    multiDayAudit = auditRepository.save(multiDayAudit);

    auditService.assignAuditors(
        multiDayAudit.getId(),
        List.of(emp.getId()),
        List.of(),
        List.of(),
        List.of(),
        LocalTime.of(9, 0),
        LocalTime.of(18, 0));

    // 2. Direct assign on intermediate day (day2 10:00-12:00) must fail
    Audit midDayAudit = new Audit();
    midDayAudit.setStore(makeStore.apply("OVL2"));
    midDayAudit.setScheduledDate(day2);
    midDayAudit = auditRepository.save(midDayAudit);

    mockMvc
        .perform(
            put("/api/audits/" + midDayAudit.getId() + "/assign")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "employeeIds", List.of(emp.getId()),
                            "vendorIds", List.of(),
                            "variableIds", List.of(),
                            "freelancerIds", List.of(),
                            "timeFrom", "10:00",
                            "timeTo", "12:00"))))
        .andExpect(status().isBadRequest());

    // Boundary check on day3: 17:00-19:00 overlaps (end is 18:00), whereas 18:00-20:00 succeeds
    Audit day3Audit = new Audit();
    day3Audit.setStore(makeStore.apply("OVL3"));
    day3Audit.setScheduledDate(day3);
    day3Audit = auditRepository.save(day3Audit);

    mockMvc
        .perform(
            put("/api/audits/" + day3Audit.getId() + "/assign")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "employeeIds", List.of(emp.getId()),
                            "vendorIds", List.of(),
                            "variableIds", List.of(),
                            "freelancerIds", List.of(),
                            "timeFrom", "17:00",
                            "timeTo", "19:00"))))
        .andExpect(status().isBadRequest());

    // Single audit inline update assigning emp on day2 must fail with 400
    mockMvc
        .perform(
            put("/api/audits/" + midDayAudit.getId() + "/update-details")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "updateNote", "Attempting overlapping assignment",
                            "auditDate", day2.toString(),
                            "endDate", day2.toString(),
                            "fromTime", "10:00",
                            "toTime", "12:00",
                            "internalTeam", emp.getName()))))
        .andExpect(status().isBadRequest());

    // Assigning on day3 AFTER end time (18:00 - 20:00) must succeed
    mockMvc
        .perform(
            put("/api/audits/" + day3Audit.getId() + "/assign")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "employeeIds", List.of(emp.getId()),
                            "vendorIds", List.of(),
                            "variableIds", List.of(),
                            "freelancerIds", List.of(),
                            "timeFrom", "18:00",
                            "timeTo", "20:00"))))
        .andExpect(status().isOk());

    // Extending an already-assigned audit's endDate so it collides with day3 18:00-20:00 must fail
    mockMvc
        .perform(
            put("/api/audits/" + multiDayAudit.getId() + "/update-details")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "updateNote", "Extending window into day3 19:00",
                            "auditDate", day1.toString(),
                            "endDate", day3.toString(),
                            "fromTime", "09:00",
                            "toTime", "19:00"))))
        .andExpect(status().isBadRequest());

    // 3. Import validation & execution must reject overlapping assignment on day2
    String cityName = store.getCity().getName();
    String piNumber = "PIOVL" + System.nanoTime();
    byte[] conflictImportBytes;
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Party Code",
        "Party Name",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Metro/Non-Metro*",
        "GSTIN*",
        "Type (Warehouse, Store, ...)*",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue(piNumber);
      row.createCell(1).setCellValue("5000");
      row.createCell(2).setCellValue("OVL-IMP-" + System.nanoTime());
      row.createCell(3).setCellValue("Overlap Import Store");
      row.createCell(4).setCellValue(day2.toString());
      row.createCell(5).setCellValue(day2.toString());
      row.createCell(6).setCellValue("11:00");
      row.createCell(7).setCellValue("14:00");
      row.createCell(8).setCellValue("Day shift");
      row.createCell(9).setCellValue(brand.getName());
      row.createCell(10).setCellValue(cityName);
      row.createCell(11).setCellValue("Metro");
      row.createCell(12).setCellValue("27AABCU9603R1ZM");
      row.createCell(13).setCellValue("Store");
      row.createCell(14).setCellValue(emp.getName());

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      conflictImportBytes = baos.toByteArray();
    }

    MockMultipartFile conflictImportFile =
        new MockMultipartFile(
            "auditsFile",
            "overlap-import.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            conflictImportBytes);
    var previewRes =
        auditImportService.validateAuditsFile(
            conflictImportFile, null, null, null, null, Map.of(), Map.of());
    assertThat(previewRes.valid()).isFalse();
    assertThat(previewRes.errors()).anyMatch(err -> "internalTeam".equals(err.field()));

    MockMultipartFile piDoc =
        new MockMultipartFile(
            "piDoc_" + piNumber, "pi.pdf", "application/pdf", "%PDF-1.4 pi".getBytes());
    mockMvc
        .perform(
            multipart("/api/audits/import")
                .file(conflictImportFile)
                .file(piDoc)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 4. Same-file import conflict (two new rows for a brand-new auditor on non-conflicting future days)
    InternalAuditor emp2 = createTestAuditor("SameFile Emp");
    LocalDate freeDay = day3.plusDays(10);
    String piNumber2 = "PIOVL2" + System.nanoTime();
    byte[] sameFileBytes;
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Party Code",
        "Party Name",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Metro/Non-Metro*",
        "GSTIN*",
        "Type (Warehouse, Store, ...)*",
        "Internal Team"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row1 = sheet.createRow(1);
      row1.createCell(0).setCellValue(piNumber2);
      row1.createCell(1).setCellValue("5000");
      row1.createCell(2).setCellValue("OVL-SF1-" + System.nanoTime());
      row1.createCell(3).setCellValue("SameFile Store 1");
      row1.createCell(4).setCellValue(freeDay.toString());
      row1.createCell(5).setCellValue(freeDay.plusDays(1).toString());
      row1.createCell(6).setCellValue("09:00");
      row1.createCell(7).setCellValue("18:00");
      row1.createCell(8).setCellValue("Day shift");
      row1.createCell(9).setCellValue(brand.getName());
      row1.createCell(10).setCellValue(cityName);
      row1.createCell(11).setCellValue("Metro");
      row1.createCell(12).setCellValue("27AABCU9603R1ZM");
      row1.createCell(13).setCellValue("Store");
      row1.createCell(14).setCellValue(emp2.getName());

      Row row2 = sheet.createRow(2);
      row2.createCell(0).setCellValue(piNumber2);
      row2.createCell(1).setCellValue("5000");
      row2.createCell(2).setCellValue("OVL-SF2-" + System.nanoTime());
      row2.createCell(3).setCellValue("SameFile Store 2");
      row2.createCell(4).setCellValue(freeDay.plusDays(1).toString());
      row2.createCell(5).setCellValue(freeDay.plusDays(1).toString());
      row2.createCell(6).setCellValue("10:00");
      row2.createCell(7).setCellValue("12:00");
      row2.createCell(8).setCellValue("Day shift");
      row2.createCell(9).setCellValue(brand.getName());
      row2.createCell(10).setCellValue(cityName);
      row2.createCell(11).setCellValue("Metro");
      row2.createCell(12).setCellValue("27AABCU9603R1ZM");
      row2.createCell(13).setCellValue("Store");
      row2.createCell(14).setCellValue(emp2.getName());

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      sameFileBytes = baos.toByteArray();
    }
    MockMultipartFile sameFileImport =
        new MockMultipartFile(
            "auditsFile",
            "samefile-overlap.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            sameFileBytes);
    var sameFilePreview =
        auditImportService.validateAuditsFile(
            sameFileImport, null, null, null, null, Map.of(), Map.of());
    assertThat(sameFilePreview.valid()).isFalse();
    assertThat(sameFilePreview.errors()).anyMatch(err -> "internalTeam".equals(err.field()));

    // 5. Excel update validation must reject extending midDayAudit into multiDayAudit's window
    byte[] updateBytes;
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row header = sheet.createRow(0);
      String[] headers = {
        "Audit ID",
        "From Date*",
        "To Date*",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Metro/Non-Metro*",
        "GSTIN*",
        "Internal Team",
        "Update note*"
      };
      for (int i = 0; i < headers.length; i++) {
        header.createCell(i).setCellValue(headers[i]);
      }
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue(String.valueOf(midDayAudit.getId()));
      row.createCell(1).setCellValue(day2.toString());
      row.createCell(2).setCellValue(day2.toString());
      row.createCell(3).setCellValue("10:00");
      row.createCell(4).setCellValue("12:00");
      row.createCell(5).setCellValue("Day shift");
      row.createCell(6).setCellValue(brand.getName());
      row.createCell(7).setCellValue(cityName);
      row.createCell(8).setCellValue("Metro");
      row.createCell(9).setCellValue("27AABCU9603R1ZM");
      row.createCell(10).setCellValue(emp.getName());
      row.createCell(11).setCellValue("Trying excel overlap update");

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      updateBytes = baos.toByteArray();
    }
    MockMultipartFile updateExcel =
        new MockMultipartFile(
            "file",
            "overlap-update.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            updateBytes);
    var updateValidation = auditUpdateService.validateAuditsUpdateFile(updateExcel, Map.of(), Map.of());
    assertThat(updateValidation.valid()).isFalse();
    assertThat(updateValidation.errors()).anyMatch(err -> "internalTeam".equals(err.field()));
  }
}
