package com.adjectus.auditops.audit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import me.xdrop.fuzzywuzzy.FuzzySearch;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.adjectus.auditops.audit.dto.*;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityFuzzySearchService;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.oyo.address.Address;
import com.adjectus.auditops.oyo.address.AddressRepository;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.oyo.hotel.HotelRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.proforma.dto.AuditCellError;
import com.adjectus.auditops.proforma.dto.AuditModification;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.StockistType;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreService;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;

@Slf4j
@Service
public class AuditImportService {
  private final ProformaRepository repo;
  private final AuditRepository auditRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final DataFormatter ssDataFormatter = new DataFormatter();
  private final CityRepository cityRepo;
  private final ClientRepository clientRepo;
  private final StoreRepository storeRepo;
  private final HotelRepository hotelRepo;
  private final AddressRepository addressRepo;
  private final BrandRepository brandRepo;
  private final StorageService storageService;
  private final ProjectMgrRepository projectMgrRepo;
  private final CityFuzzySearchService cityFuzzySearchService;
  private final InternalAuditorRepository internalAuditorRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final FreelancerRepository freelancerRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final BusinessHeadRepository businessHeadRepo;

  public AuditImportService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      ProformaRepository proformaRepository,
      CityRepository cityRepository,
      ClientRepository clientRepository,
      StoreRepository storeRepository,
      HotelRepository hotelRepository,
      AddressRepository addressRepository,
      BrandRepository brandRepository,
      StorageService storageService,
      ProjectMgrRepository projectMgrRepository,
      CityFuzzySearchService cityFuzzySearchService,
      InternalAuditorRepository internalAuditorRepository,
      VendorRepository vendorRepository,
      VariableRepository variableRepository,
      FreelancerRepository freelancerRepository,
      AssignedAgentRepository assignedAgentRepository,
      AssignedFreelancerRepository assignedFreelancerRepository,
      BusinessHeadRepository businessHeadRepository) {
    this.repo = proformaRepository;
    this.auditRepo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.cityRepo = cityRepository;
    this.clientRepo = clientRepository;
    this.storeRepo = storeRepository;
    this.hotelRepo = hotelRepository;
    this.addressRepo = addressRepository;
    this.brandRepo = brandRepository;
    this.storageService = storageService;
    this.projectMgrRepo = projectMgrRepository;
    this.cityFuzzySearchService = cityFuzzySearchService;
    this.internalAuditorRepo = internalAuditorRepository;
    this.vendorRepo = vendorRepository;
    this.variableRepo = variableRepository;
    this.freelancerRepo = freelancerRepository;
    this.assignedAgentRepo = assignedAgentRepository;
    this.assignedFreelancerRepo = assignedFreelancerRepository;
    this.businessHeadRepo = businessHeadRepository;
  }

  public Optional<ProjectManager> findOyoPm() {
    return projectMgrRepo.findAll().stream()
        .filter(pm -> Boolean.TRUE.equals(pm.getIsOyo()))
        .findFirst();
  }

  public boolean isOyoProforma(ProformaInvoice pi) {
    if (pi == null) {
      return false;
    }
    if (pi.getProjectManager() != null && Boolean.TRUE.equals(pi.getProjectManager().getIsOyo())) {
      return true;
    }
    if (auditRepo.existsByProformaAndHotelIsNotNull(pi)) {
      return true;
    }
    List<Client> clients = auditRepo.findClientsByProforma(pi);
    if (!clients.isEmpty()) {
      return clients.stream()
          .anyMatch(c -> c.getName() != null && c.getName().trim().equalsIgnoreCase("OYO"));
    }
    return false;
  }

  private static String normalizeAuditorName(String name) {
    if (name == null) {
      return "";
    }
    return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
  }

  private static String extractFirstName(String fullName) {
    if (fullName == null || fullName.isBlank()) {
      return "";
    }
    String trimmed = fullName.trim();
    String[] parts = trimmed.split("\\s+");
    return parts[0].toLowerCase(Locale.ROOT);
  }

  private List<String> suggestAuditors(String query, Collection<String> candidateNames) {
    if (query == null || query.isBlank() || candidateNames == null || candidateNames.isEmpty()) {
      return Collections.emptyList();
    }
    String normalizedQuery = query.toLowerCase(Locale.ROOT).trim();
    String queryFirst = extractFirstName(query);
    record ScoredAuditor(String name, int score) {}

    return candidateNames.stream()
        .filter(Objects::nonNull)
        .map(String::trim)
        .filter(s -> !s.isBlank())
        .distinct()
        .map(candidate -> {
          String candLower = candidate.toLowerCase(Locale.ROOT);
          String candFirst = extractFirstName(candidate);
          int fullRatio = FuzzySearch.ratio(normalizedQuery, candLower);
          int tokenRatio = FuzzySearch.tokenSetRatio(normalizedQuery, candLower);
          int firstRatio = (!queryFirst.isEmpty() && !candFirst.isEmpty()) ? FuzzySearch.ratio(queryFirst, candFirst) : 0;
          int maxScore = Math.max(Math.max(fullRatio, tokenRatio), firstRatio);
          return new ScoredAuditor(candidate, maxScore);
        })
        .filter(entry -> entry.score() >= 65)
        .sorted((a, b) -> Integer.compare(b.score(), a.score()))
        .map(ScoredAuditor::name)
        .limit(3)
        .toList();
  }

  private List<InternalAuditor> findCloseAuditorMatches(String query, Collection<InternalAuditor> candidateAuditors) {
    if (query == null || query.isBlank() || candidateAuditors == null || candidateAuditors.isEmpty()) {
      return Collections.emptyList();
    }
    String qTrim = query.trim().toLowerCase(Locale.ROOT);
    String qFirst = extractFirstName(query);

    int bestScore = 0;
    List<InternalAuditor> matches = new ArrayList<>();

    for (InternalAuditor auditor : candidateAuditors) {
      if (auditor == null || auditor.getName() == null || auditor.getName().isBlank()) {
        continue;
      }
      String aName = auditor.getName().trim().toLowerCase(Locale.ROOT);
      String aFirst = extractFirstName(auditor.getName());

      int fullRatio = FuzzySearch.ratio(qTrim, aName);
      int tokenSet = FuzzySearch.tokenSetRatio(qTrim, aName);
      int firstRatio = (!qFirst.isEmpty() && !aFirst.isEmpty()) ? FuzzySearch.ratio(qFirst, aFirst) : 0;

      int score = Math.max(Math.max(fullRatio, tokenSet), firstRatio);

      boolean isClose = false;
      if (fullRatio >= 85 || tokenSet >= 88) {
        isClose = true;
      } else if (qTrim.split("\\s+").length == 1 && firstRatio >= 85) {
        isClose = true;
      }

      if (isClose) {
        if (score > bestScore) {
          bestScore = score;
          matches.clear();
          matches.add(auditor);
        } else if (score == bestScore) {
          if (matches.stream().noneMatch(m -> m.getName().equalsIgnoreCase(auditor.getName()))) {
            matches.add(auditor);
          }
        }
      }
    }

    return matches;
  }

  public byte[] generateOyoAuditsTemplate() throws IOException {
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row headerRow = sheet.createRow(0);

      CellStyle headerStyle = workbook.createCellStyle();
      Font font = workbook.createFont();
      font.setBold(true);
      headerStyle.setFont(font);

      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Code*",
        "Oyo Name*",
        "Hotel Name",
        "Operator",
        "Total Rooms",
        "City*",
        "Metro/Non-Metro*",
        "Cluster",
        "Hub*",
        "Landmark",
        "Address*",
        "PIN",
        "Map Link",
        "Phone",
        "Internal Auditor(s)",
        "Vendor(s)",
        "Vendor Phone(s)",
        "Vendor day fee",
        "Vendor night fee",
        "Vendor agent(s)",
        "Vendor agent phones",
        "Freelancer(s)",
        "Freelancer phones",
        "Freelancers fee",
        "Note"
      };

      for (int i = 0; i < headers.length; i++) {
        Cell cell = headerRow.createCell(i);
        cell.setCellValue(headers[i]);
        cell.setCellStyle(headerStyle);
      }

      for (int i = 0; i < headers.length; i++) {
        sheet.autoSizeColumn(i);
        sheet.setColumnWidth(i, Math.max(sheet.getColumnWidth(i) + 1200, 3500));
      }

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      return baos.toByteArray();
    }
  }

  public byte[] generateAuditsTemplate() throws IOException {
    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audits");
      Row headerRow = sheet.createRow(0);

      CellStyle headerStyle = workbook.createCellStyle();
      Font font = workbook.createFont();
      font.setBold(true);
      headerStyle.setFont(font);

      String[] headers = {
        "PI No.*",
        "PI Amount",
        "Party Code",
        "Party Name",
        "From Date*",
        "To Date",
        "From Time*",
        "To Time*",
        "Shift*",
        "Brand*",
        "City*",
        "Metro/Non-Metro*",
        "GSTIN*",
        "Phone",
        "Email",
        "Address",
        "Type (Store, Distributor, Warehouse)*",
        "SOH",
        "Stock Value",
        "Sub/Super-stockist (Distributor)",
        "Internal Team",
        "Vendor",
        "Vendor Phone No.s",
        "Vendor Day Fee",
        "Vendor Night Fee",
        "Vendor Agents",
        "Vendor Agent Phone No.s",
        "Freelancers",
        "Freelancers Phone No.s",
        "Freelancers Fee",
        "Note"
      };

      for (int i = 0; i < headers.length; i++) {
        Cell cell = headerRow.createCell(i);
        cell.setCellValue(headers[i]);
        cell.setCellStyle(headerStyle);
      }

      for (int i = 0; i < headers.length; i++) {
        sheet.autoSizeColumn(i);
        sheet.setColumnWidth(i, Math.max(sheet.getColumnWidth(i) + 1200, 3500));
      }

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      return baos.toByteArray();
    }
  }

  public AuditsValidationResponse validateAuditsFile(
      MultipartFile auditsFile,
      Long clientId,
      String clientName,
      String regionalBizMgr,
      String rbmNum) {
    return validateAuditsFile(auditsFile, clientId, clientName, regionalBizMgr, rbmNum, Collections.emptyMap());
  }

  public AuditsValidationResponse validateAuditsFile(
      MultipartFile auditsFile,
      Long clientId,
      String clientName,
      String regionalBizMgr,
      String rbmNum,
      Map<Integer, String> cityOverrides) {
    return validateAuditsFile(
        auditsFile, clientId, clientName, regionalBizMgr, rbmNum, cityOverrides, Collections.emptyMap());
  }

  public AuditsValidationResponse validateAuditsFile(
      MultipartFile auditsFile,
      Long clientId,
      String clientName,
      String regionalBizMgr,
      String rbmNum,
      Map<Integer, String> cityOverrides,
      Map<Integer, String> auditorOverrides) {
    if (auditsFile == null || auditsFile.isEmpty()) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Audits file must be provided"), List.of(), List.of(), List.of());
    }

    Workbook workbook;
    try {
      workbook = WorkbookFactory.create(auditsFile.getInputStream());
    } catch (Exception e) {
      log.error("Failed to parse audits Excel file", e);
      return new AuditsValidationResponse(
          false,
          0,
          1,
          List.of("Failed to parse Excel file: " + (e.getMessage() != null ? e.getMessage() : "Invalid file format")),
          List.of(),
          List.of(),
          List.of());
    }

    if (workbook.getNumberOfSheets() == 0) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Excel file contains no worksheets"), List.of(), List.of(), List.of());
    }

    Sheet sheet = workbook.getSheetAt(0);
    if (sheet == null || sheet.getLastRowNum() < 1) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Excel sheet contains no data rows"), List.of(), List.of(), List.of());
    }

    Row headerRow = sheet.getRow(0);
    if (headerRow == null) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Header row is missing in the audits file"), List.of(), List.of(), List.of());
    }

    ColumnMapping mapping = ColumnMapping.fromHeaderRow(headerRow, ssDataFormatter);
    List<String> fileErrors = new ArrayList<>();
    boolean hasImportHeaders = mapping.clientCol != -1 || mapping.proformaNumCol != -1;

    if (mapping.isOyo) {
      List<String> missingCols = new ArrayList<>();
      if (mapping.proformaNumCol == -1) missingCols.add("PI No.*");
      if (mapping.storeCodeCol == -1) missingCols.add("Code*");
      if (mapping.storeCol == -1) missingCols.add("Oyo Name*");
      if (mapping.cityCol == -1) missingCols.add("City*");
      if (mapping.metroCol == -1) missingCols.add("Metro/Non-Metro*");
      if (mapping.hubCol == -1) missingCols.add("Hub*");
      if (mapping.addressCol == -1) missingCols.add("Address*");

      if (!missingCols.isEmpty()) {
        fileErrors.add("Missing required column(s): " + String.join(", ", missingCols));
      }
    } else if (!mapping.isLegacy) {
      List<String> missingCols = new ArrayList<>();
      if (hasImportHeaders) {
        if (mapping.proformaNumCol == -1) missingCols.add("PI No.*");
        if (mapping.shiftCol == -1) missingCols.add("Shift*");
      } else {
        if (mapping.shiftCol == -1) missingCols.add("Shift*");
      }
      if (mapping.storeTypeCol == -1) missingCols.add("Type (Store, Distributor, Warehouse)*");
      if (mapping.brandCol == -1) missingCols.add("Brand*");
      if (mapping.cityCol == -1) missingCols.add("City*");
      if (mapping.metroCol == -1) missingCols.add("Metro/Non-Metro*");
      if (mapping.gstinCol == -1) missingCols.add("GSTIN*");

      if (!missingCols.isEmpty()) {
        fileErrors.add("Missing required column(s): " + String.join(", ", missingCols));
      }
    }

    List<String> columns =
        mapping.isOyo
            ? List.of(
                "proformaNum",
                "proformaAmount",
                "code",
                "oyoName",
                "hotelName",
                "operator",
                "totalRooms",
                "city",
                "isMetro",
                "cluster",
                "hub",
                "landmark",
                "address",
                "pin",
                "mapLink",
                "phone",
                "internalAuditors",
                "vendors",
                "vendorPhone",
                "vendorFee",
                "vendorAgents",
                "vendorAgentPhone",
                "freelancers",
                "freelancersPhone",
                "freelancersFee")
            : mapping.isLegacy
            ? List.of(
                "store",
                "storeCode",
                "phone",
                "email",
                "stockistType",
                "city",
                "clientRbm",
                "clientRbmNum",
                "clientName",
                "address")
            : hasImportHeaders
                ? List.of(
                    "client",
                    "rbm",
                    "rbmNum",
                    "proformaNum",
                    "proformaAmount",
                    "piDocument",
                    "storeCode",
                    "store",
                    "fromDate",
                    "toDate",
                    "fromTime",
                    "toTime",
                    "shift",
                    "brand",
                    "city",
                    "isMetro",
                    "gstin",
                    "phone",
                    "email",
                    "address",
                    "storeType",
                    "soh",
                    "stockValue",
                    "stockistType",
                    "internalTeam",
                    "vendor",
                    "vendorPhone",
                    "vendorFee",
                    "vendorAgents",
                    "vendorAgentPhone",
                    "freelancers",
                    "freelancersPhone",
                    "freelancersFee")
                : List.of(
                    "storeCode",
                    "store",
                    "fromDate",
                    "toDate",
                    "fromTime",
                    "toTime",
                    "shift",
                    "brand",
                    "city",
                    "isMetro",
                    "gstin",
                    "phone",
                    "email",
                    "address",
                    "storeType",
                    "soh",
                    "stockValue",
                    "stockistType",
                    "internalTeam",
                    "vendor",
                    "vendorPhone",
                    "vendorFee",
                    "vendorAgents",
                    "vendorAgentPhone",
                    "freelancers",
                    "freelancersPhone",
                    "freelancersFee");

    List<City> allCities = cityRepo.findAll();
    Set<String> validCityNames =
        allCities.stream()
            .map(c -> c.getName().trim().toLowerCase(Locale.ROOT))
            .collect(Collectors.toSet());
    List<String> distinctCityNames =
        allCities.stream()
            .map(City::getName)
            .filter(Objects::nonNull)
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .distinct()
            .toList();
    Map<String, List<String>> citySuggestionsCache = new HashMap<>();

    List<InternalAuditor> allAuditors = internalAuditorRepo.findAll();
    Map<String, InternalAuditor> auditorByName = new HashMap<>();
    Map<String, List<InternalAuditor>> auditorsByFirstName = new HashMap<>();
    for (InternalAuditor auditor : allAuditors) {
      if (auditor.getName() != null && !auditor.getName().isBlank()) {
        auditorByName.putIfAbsent(normalizeAuditorName(auditor.getName()), auditor);
        String fName = extractFirstName(auditor.getName());
        if (!fName.isEmpty()) {
          List<InternalAuditor> list = auditorsByFirstName.computeIfAbsent(fName, k -> new ArrayList<>());
          if (list.stream().noneMatch(a -> a.getName().equalsIgnoreCase(auditor.getName()))) {
            list.add(auditor);
          }
        }
      }
    }
    List<String> distinctAuditorNames =
        allAuditors.stream()
            .map(InternalAuditor::getName)
            .filter(Objects::nonNull)
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .distinct()
            .toList();
    Map<String, List<String>> auditorSuggestionsCache = new HashMap<>();
    Map<String, Optional<ProformaInvoice>> piCache = new HashMap<>();
    Map<String, String> piToClientInFile = new HashMap<>();
    Map<String, String> piToClientDisplayInFile = new HashMap<>();
    Map<Long, List<Client>> existingPiClientsCache = new HashMap<>();

    boolean isPmUser = SecurityUtils.isCurrentUserPm();
    ProjectManager currentPm = null;
    if (isPmUser) {
      currentPm =
          SecurityUtils.getCurrentUserEmail()
              .flatMap(projectMgrRepo::findByEmailIgnoreCase)
              .orElse(null);
    }
    boolean isCurrentPmRetail = currentPm != null && !Boolean.TRUE.equals(currentPm.getIsOyo());
    if (!mapping.isOyo && isPmUser && currentPm != null && Boolean.TRUE.equals(currentPm.getIsOyo())) {
      fileErrors.add("Oyo Project Managers cannot import retail audits.");
    }
    Map<Long, Boolean> managedByCurrentPmCache = new HashMap<>();
    Map<Long, List<ProjectManager>> otherManagingPmsCache = new HashMap<>();
    Set<String> seenPiWithAmountInFile = new HashSet<>();
    List<Vendor> existingVendorsForValidation = new ArrayList<>(vendorRepo.findAll());
    List<Variable> existingVariablesForValidation = new ArrayList<>(variableRepo.findAll());
    List<Freelancer> existingFreelancersForValidation = new ArrayList<>(freelancerRepo.findAll());
    AuditScheduleOverlapHelper.AssignmentIndex overlapIndex =
        AuditScheduleOverlapHelper.AssignmentIndex.load(
            assignedEmpRepo, assignedAgentRepo, assignedFreelancerRepo, Set.of());

    Map<String, Integer> storeCodeSeenRow = new HashMap<>();
    List<Map<String, Object>> rows = new ArrayList<>();
    List<AuditCellError> cellErrors = new ArrayList<>();
    List<AuditModification> modifications = new ArrayList<>();

    int dataRowIndex = 0;
    for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
      Row row = sheet.getRow(rowNum);
      if (row == null || isRowEmpty(row)) {
        continue;
      }
      int displayRowNum = rowNum + 1;
      Map<String, Object> rowData = new LinkedHashMap<>();
      Map<String, String> rowErrors = new LinkedHashMap<>();
      Map<String, Map<String, String>> rowModifications = new LinkedHashMap<>();

      rowData.put("_rowIndex", dataRowIndex);
      rowData.put("_rowNumber", displayRowNum);

      if (mapping.isOyo) {
        Cell proformaNumCell = mapping.proformaNumCol != -1 ? row.getCell(mapping.proformaNumCol) : null;
        Cell proformaAmountCell = mapping.proformaAmountCol != -1 ? row.getCell(mapping.proformaAmountCol) : null;
        String proformaNumVal = proformaNumCell != null ? ssDataFormatter.formatCellValue(proformaNumCell).trim() : null;
        String proformaAmountRaw = proformaAmountCell != null ? ssDataFormatter.formatCellValue(proformaAmountCell).trim() : "";

        String storeCode = mapping.storeCodeCol != -1 ? getString(row.getCell(mapping.storeCodeCol)) : null;
        String oyoName = mapping.storeCol != -1 ? getString(row.getCell(mapping.storeCol)) : null;
        String hotelName = mapping.hotelNameCol != -1 ? getString(row.getCell(mapping.hotelNameCol)) : "";
        String operator = mapping.operatorCol != -1 ? getString(row.getCell(mapping.operatorCol)) : "";
        Cell roomsCell = mapping.totalRoomsCol != -1 ? row.getCell(mapping.totalRoomsCol) : null;
        String totalRoomsRaw = roomsCell != null ? ssDataFormatter.formatCellValue(roomsCell).trim() : "";
        String originalExcelCity = mapping.cityCol != -1 ? getString(row.getCell(mapping.cityCol)) : null;
        String cityName = originalExcelCity;
        boolean isCityOverridden = false;
        if (cityOverrides != null && cityOverrides.containsKey(displayRowNum)) {
          cityName = cityOverrides.get(displayRowNum);
          isCityOverridden = true;
        }
        String metroRaw = mapping.metroCol != -1 ? getString(row.getCell(mapping.metroCol)) : null;
        String cluster = mapping.clusterCol != -1 ? getString(row.getCell(mapping.clusterCol)) : "";
        String hub = mapping.hubCol != -1 ? getString(row.getCell(mapping.hubCol)) : "";
        String landmark = mapping.landmarkCol != -1 ? getString(row.getCell(mapping.landmarkCol)) : "";
        String address = mapping.addressCol != -1 ? getString(row.getCell(mapping.addressCol)) : null;
        String pin = mapping.pinCol != -1 ? getString(row.getCell(mapping.pinCol)) : "";
        String mapLink = mapping.mapLinkCol != -1 ? getString(row.getCell(mapping.mapLinkCol)) : "";
        String phone = mapping.phoneCol != -1 ? getString(row.getCell(mapping.phoneCol)) : "";

        Cell internalTeamCell = mapping.internalTeamCol != -1 ? row.getCell(mapping.internalTeamCol) : null;
        Cell vendorCell = mapping.vendorCol != -1 ? row.getCell(mapping.vendorCol) : null;
        Cell vendorPhoneCell = mapping.vendorPhoneCol != -1 ? row.getCell(mapping.vendorPhoneCol) : null;
        Cell vendorFeeCell = mapping.vendorFeeCol != -1 ? row.getCell(mapping.vendorFeeCol) : null;
        Cell vendorDayFeeCell = mapping.vendorDayFeeCol != -1 ? row.getCell(mapping.vendorDayFeeCol) : null;
        Cell vendorNightFeeCell = mapping.vendorNightFeeCol != -1 ? row.getCell(mapping.vendorNightFeeCol) : null;
        Cell agentCell = mapping.vendorAgentCol != -1 ? row.getCell(mapping.vendorAgentCol) : null;
        Cell agentPhoneCell = mapping.vendorAgentPhoneCol != -1 ? row.getCell(mapping.vendorAgentPhoneCol) : null;
        Cell flCell = mapping.freelancerCol != -1 ? row.getCell(mapping.freelancerCol) : null;
        Cell flPhoneCell = mapping.freelancerPhoneCol != -1 ? row.getCell(mapping.freelancerPhoneCol) : null;
        Cell flFeeCell = mapping.freelancerFeeCol != -1 ? row.getCell(mapping.freelancerFeeCol) : null;
        Cell noteCell = mapping.noteCol != -1 ? row.getCell(mapping.noteCol) : null;

        String internalTeamRaw = internalTeamCell != null ? ssDataFormatter.formatCellValue(internalTeamCell).trim() : "";
        String vendorRaw = vendorCell != null ? ssDataFormatter.formatCellValue(vendorCell).trim() : "";
        String vendorPhoneRaw = vendorPhoneCell != null ? ssDataFormatter.formatCellValue(vendorPhoneCell).trim() : "";
        String vendorFeeRaw = vendorFeeCell != null ? ssDataFormatter.formatCellValue(vendorFeeCell).trim() : "";
        String vendorDayFeeRaw = vendorDayFeeCell != null ? ssDataFormatter.formatCellValue(vendorDayFeeCell).trim() : vendorFeeRaw;
        String vendorNightFeeRaw = vendorNightFeeCell != null ? ssDataFormatter.formatCellValue(vendorNightFeeCell).trim() : "";
        String agentRaw = agentCell != null ? ssDataFormatter.formatCellValue(agentCell).trim() : "";
        String agentPhoneRaw = agentPhoneCell != null ? ssDataFormatter.formatCellValue(agentPhoneCell).trim() : "";
        String flRaw = flCell != null ? ssDataFormatter.formatCellValue(flCell).trim() : "";
        String flPhoneRaw = flPhoneCell != null ? ssDataFormatter.formatCellValue(flPhoneCell).trim() : "";
        String flFeeRaw = flFeeCell != null ? ssDataFormatter.formatCellValue(flFeeCell).trim() : "";
        String noteRaw = noteCell != null ? ssDataFormatter.formatCellValue(noteCell).trim() : "";

        rowData.put("proformaNum", proformaNumVal != null ? proformaNumVal : "");
        rowData.put("proformaAmount", proformaAmountRaw);
        rowData.put("code", storeCode != null ? storeCode : "");
        rowData.put("oyoName", oyoName != null ? oyoName : "");
        rowData.put("hotelName", hotelName != null ? hotelName : "");
        rowData.put("operator", operator != null ? operator : "");
        rowData.put("totalRooms", totalRoomsRaw);
        rowData.put("city", cityName != null ? cityName : "");
        validateMetroField(metroRaw, dataRowIndex, displayRowNum, rowData, rowErrors, cellErrors);
        rowData.put("cluster", cluster != null ? cluster : "");
        rowData.put("hub", hub != null ? hub : "");
        rowData.put("landmark", landmark != null ? landmark : "");
        rowData.put("address", address != null ? address : "");
        rowData.put("pin", pin != null ? pin : "");
        rowData.put("mapLink", mapLink != null ? mapLink : "");
        rowData.put("phone", phone != null ? phone : "");
        rowData.put("internalAuditors", internalTeamRaw);
        rowData.put("vendors", vendorRaw);
        rowData.put("vendorPhone", vendorPhoneRaw);
        rowData.put("vendorFee", !vendorDayFeeRaw.isBlank() ? vendorDayFeeRaw : vendorNightFeeRaw);
        rowData.put("vendorDayFee", vendorDayFeeRaw);
        rowData.put("vendorNightFee", vendorNightFeeRaw);
        rowData.put("vendorAgents", agentRaw);
        rowData.put("vendorAgentPhone", agentPhoneRaw);
        rowData.put("freelancers", flRaw);
        rowData.put("freelancersPhone", flPhoneRaw);
        rowData.put("freelancersFee", flFeeRaw);
        rowData.put("note", noteRaw);

        if (proformaNumVal == null || proformaNumVal.isBlank()) {
          String msg = "PI number is required";
          rowErrors.put("proformaNum", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, ""));
        } else {
          String normalized = normalizeInvoiceNumber(proformaNumVal);
          if (normalized.isEmpty()) {
            String msg = "Proforma invoice number must contain alphanumeric characters";
            rowErrors.put("proformaNum", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumVal));
          }
        }

        boolean isExistingPi = false;
        if (proformaNumVal != null && !proformaNumVal.isBlank()) {
          String norm = normalizeInvoiceNumber(proformaNumVal);
          if (!norm.isEmpty()) {
            Optional<ProformaInvoice> optPi = piCache.computeIfAbsent(norm, repo::findByNumber);
            isExistingPi = optPi.isPresent() || seenPiWithAmountInFile.contains(norm);
            if (optPi.isPresent()) {
              ProformaInvoice existingPi = optPi.get();
              if (!isOyoProforma(existingPi)) {
                String msg =
                    "PI number '"
                        + proformaNumVal
                        + "' is already used by a retail project manager/client. Oyo PI numbers cannot be the same as retail PI numbers.";
                rowErrors.put("proformaNum", msg);
                cellErrors.add(
                    new AuditCellError(
                        dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumVal));
              }
            }
          }
        }

        if (proformaAmountRaw.isBlank()) {
          if (!isExistingPi) {
            String msg = "PI amount is required for new PI";
            rowErrors.put("proformaAmount", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, ""));
          }
        } else {
          try {
            double parsedAmt = Double.parseDouble(proformaAmountRaw.replaceAll("[^0-9.]", ""));
            if (parsedAmt <= 0) {
              String msg = "PI amount must be greater than 0";
              rowErrors.put("proformaAmount", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, proformaAmountRaw));
            } else if (proformaNumVal != null && !proformaNumVal.isBlank()) {
              seenPiWithAmountInFile.add(normalizeInvoiceNumber(proformaNumVal));
            }
          } catch (Exception e) {
            String msg = "PI amount must be a valid number";
            rowErrors.put("proformaAmount", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, proformaAmountRaw));
          }
        }

        boolean hasPiDoc = false;
        String piDocUrl = null;
        if (proformaNumVal != null && !proformaNumVal.isBlank()) {
          String normalizedPi = normalizeInvoiceNumber(proformaNumVal);
          if (!normalizedPi.isEmpty()) {
            Optional<ProformaInvoice> optPi = piCache.computeIfAbsent(normalizedPi, repo::findByNumber);
            if (optPi.isPresent() && optPi.get().getInvoiceDocumentUrl() != null && !optPi.get().getInvoiceDocumentUrl().isBlank()) {
              hasPiDoc = true;
              String presigned = storageService.generatePresignedUrl(optPi.get().getInvoiceDocumentUrl(), Duration.ofHours(2));
              piDocUrl = (presigned != null && !presigned.isBlank())
                  ? presigned
                  : ("/api/proformas/" + optPi.get().getId() + "/invoice-document");
            }
          }
        }
        rowData.put("hasPiDocument", hasPiDoc);
        rowData.put("piDocumentUrl", piDocUrl);

        if (storeCode == null || storeCode.isBlank()) {
          String msg = "Code is required";
          rowErrors.put("code", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "code", "Code*", msg, ""));
        } else {
          String normalizedCode = storeCode.trim().toLowerCase(Locale.ROOT);
          if (storeCodeSeenRow.containsKey(normalizedCode)) {
            int prevRow = storeCodeSeenRow.get(normalizedCode);
            String msg = "Duplicate code in file (first seen at row " + prevRow + ")";
            rowErrors.put("code", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "code", "Code*", msg, storeCode));
          } else {
            storeCodeSeenRow.put(normalizedCode, displayRowNum);
          }
        }

        if (oyoName == null || oyoName.isBlank()) {
          String msg = "Oyo Name is required";
          rowErrors.put("oyoName", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "oyoName", "Oyo Name*", msg, ""));
        }

        if (hub == null || hub.isBlank()) {
          String msg = "Hub is required";
          rowErrors.put("hub", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "hub", "Hub*", msg, ""));
        }

        if (address == null || address.isBlank()) {
          String msg = "Address is required";
          rowErrors.put("address", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "address", "Address*", msg, ""));
        }

        if (pin != null && !pin.isBlank()) {
          String cleanPin = pin.replaceAll("[^0-9]", "");
          if (cleanPin.length() != 6) {
            String msg = "PIN must be a 6-digit postal code";
            rowErrors.put("pin", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "pin", "PIN", msg, pin));
          }
        }

        if (!totalRoomsRaw.isBlank() && !totalRoomsRaw.equalsIgnoreCase("null") && !totalRoomsRaw.equalsIgnoreCase("n/a") && !totalRoomsRaw.equalsIgnoreCase("-")) {
          try {
            int parsed = Integer.parseInt(totalRoomsRaw.replaceAll("[^0-9]", ""));
            if (parsed < 0) {
              String msg = "Total Rooms must be positive";
              rowErrors.put("totalRooms", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "totalRooms", "Total Rooms", msg, totalRoomsRaw));
            }
          } catch (Exception e) {
            String msg = "Total Rooms must be a valid number";
            rowErrors.put("totalRooms", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "totalRooms", "Total Rooms", msg, totalRoomsRaw));
          }
        }

        if (phone != null && !phone.isBlank() && !phone.equalsIgnoreCase("null") && !phone.equalsIgnoreCase("n/a") && !phone.equalsIgnoreCase("-")) {
          String cleanPhone = phone.replaceAll("[^0-9]", "");
          if (cleanPhone.length() < 10) {
            String msg = "Phone number must be at least 10 digits";
            rowErrors.put("phone", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "phone", "Phone", msg, phone));
          }
        }

        if (cityName == null || cityName.isBlank()) {
          String msg = "City is required";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, ""));
        } else {
          String trimmedCity = cityName.trim();
          if (isCityOverridden) {
            rowData.put("city", trimmedCity);
            AuditModification mod =
                new AuditModification(
                    dataRowIndex,
                    displayRowNum,
                    "city",
                    "City*",
                    originalExcelCity != null ? originalExcelCity : "",
                    trimmedCity,
                    "Selected correction (" + trimmedCity + ")");
            modifications.add(mod);
            rowModifications.put(
                "city",
                Map.of(
                    "originalValue", originalExcelCity != null ? originalExcelCity : "",
                    "modifiedValue", trimmedCity,
                    "reason", "Selected correction (" + trimmedCity + ")"));
          } else {
            String historicalSub = CityFuzzySearchService.resolveHistoricalName(trimmedCity);
            if (historicalSub != null && validCityNames.contains(historicalSub.toLowerCase(Locale.ROOT))) {
              rowData.put("city", historicalSub);
              boolean isState = CityFuzzySearchService.isStateName(trimmedCity);
              String reason = isState
                  ? "Recognized Indian State name (" + historicalSub + ")"
                  : "Substituted historical name with current name (" + historicalSub + ")";
              AuditModification mod =
                  new AuditModification(
                      dataRowIndex,
                      displayRowNum,
                      "city",
                      "City*",
                      trimmedCity,
                      historicalSub,
                      reason);
              modifications.add(mod);
              rowModifications.put(
                  "city",
                  Map.of(
                      "originalValue", trimmedCity,
                      "modifiedValue", historicalSub,
                      "reason", reason));
            } else if (!validCityNames.contains(trimmedCity.toLowerCase(Locale.ROOT))) {
              Optional<City> closeMatch = cityFuzzySearchService.findCloseCityMatch(trimmedCity, allCities);
              if (closeMatch.isPresent()) {
                String canonicalName = closeMatch.get().getName().trim();
                boolean isHistorical = CityFuzzySearchService.isHistoricalName(trimmedCity);
                String reason =
                    isHistorical
                        ? "Substituted historical name with current name (" + canonicalName + ")"
                        : "Corrected minor spelling of city to " + canonicalName;
                rowData.put("city", canonicalName);
                AuditModification mod =
                    new AuditModification(
                        dataRowIndex,
                        displayRowNum,
                        "city",
                        "City*",
                        trimmedCity,
                        canonicalName,
                        reason);
                modifications.add(mod);
                rowModifications.put(
                    "city",
                    Map.of(
                        "originalValue", trimmedCity,
                        "modifiedValue", canonicalName,
                        "reason", reason));
              } else {
                List<String> suggestions =
                    citySuggestionsCache.computeIfAbsent(
                        trimmedCity.toLowerCase(Locale.ROOT),
                        k -> cityFuzzySearchService.suggestCities(trimmedCity, distinctCityNames));
                String msg = cityFuzzySearchService.formatInvalidCityMessage(trimmedCity, suggestions);
                rowErrors.put("city", msg);
                cellErrors.add(
                    new AuditCellError(
                        dataRowIndex, displayRowNum, "city", "City*", msg, trimmedCity, suggestions));
              }
            }
          }
        }

        validateWorkforceForOyo(
            dataRowIndex,
            displayRowNum,
            internalTeamCell,
            internalTeamRaw,
            vendorCell,
            vendorRaw,
            vendorPhoneCell,
            vendorPhoneRaw,
            vendorFeeCell,
            vendorFeeRaw,
            agentCell,
            agentRaw,
            agentPhoneCell,
            agentPhoneRaw,
            flCell,
            flRaw,
            flPhoneCell,
            flPhoneRaw,
            flFeeCell,
            flFeeRaw,
            allAuditors,
            auditorByName,
            auditorsByFirstName,
            distinctAuditorNames,
            auditorSuggestionsCache,
            auditorOverrides,
            existingVendorsForValidation,
            existingVariablesForValidation,
            existingFreelancersForValidation,
            rowData,
            rowErrors,
            cellErrors,
            rowModifications,
            modifications);

      } else if (mapping.isLegacy) {
        String storeName = getString(row.getCell(0));
        String storeCode = getString(row.getCell(1));
        String phone = getString(row.getCell(2));
        String email = getString(row.getCell(3));
        String stockistTypeStr = getString(row.getCell(4));
        String cityName = getString(row.getCell(5));
        String rbm = getString(row.getCell(8));
        String rbmN = getString(row.getCell(9));
        String clientN = getString(row.getCell(12));
        String address = getString(row.getCell(13));

        rowData.put("store", storeName != null ? storeName : "");
        rowData.put("storeCode", storeCode != null ? storeCode : "");
        rowData.put("phone", phone != null ? phone : "");
        rowData.put("email", email != null ? email : "");
        rowData.put("stockistType", stockistTypeStr != null ? stockistTypeStr : "");
        rowData.put("city", cityName != null ? cityName : "");
        rowData.put("clientRbm", rbm != null ? rbm : "");
        rowData.put("clientRbmNum", rbmN != null ? rbmN : "");
        rowData.put("clientName", clientN != null ? clientN : "");
        rowData.put("address", address != null ? address : "");
        rowData.put("note", "");

        if (storeCode == null || storeCode.isBlank()) {
          String msg = "Store code is required";
          rowErrors.put("storeCode", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "storeCode", "Store Code", msg, ""));
        }
        if (cityName == null || cityName.isBlank()) {
          String msg = "City is required";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City", msg, ""));
        } else {
          String trimmedCity = cityName.trim();
          String historicalSub = CityFuzzySearchService.resolveHistoricalName(trimmedCity);
          if (historicalSub != null && validCityNames.contains(historicalSub.toLowerCase(Locale.ROOT))) {
            rowData.put("city", historicalSub);
            boolean isState = CityFuzzySearchService.isStateName(trimmedCity);
            String reason = isState
                ? "Recognized Indian State name (" + historicalSub + ")"
                : "Substituted historical name with current name (" + historicalSub + ")";
            AuditModification mod =
                new AuditModification(
                    dataRowIndex,
                    displayRowNum,
                    "city",
                    "City",
                    trimmedCity,
                    historicalSub,
                    reason);
            modifications.add(mod);
            rowModifications.put(
                "city",
                Map.of(
                    "originalValue", trimmedCity,
                    "modifiedValue", historicalSub,
                    "reason", reason));
          } else if (!validCityNames.contains(trimmedCity.toLowerCase(Locale.ROOT))) {
            Optional<City> closeMatch = cityFuzzySearchService.findCloseCityMatch(trimmedCity, allCities);
            if (closeMatch.isPresent()) {
              String canonicalName = closeMatch.get().getName().trim();
              boolean isHistorical = CityFuzzySearchService.isHistoricalName(trimmedCity);
              String reason =
                  isHistorical
                      ? "Substituted historical name with current name (" + canonicalName + ")"
                      : "Auto-corrected close typo (Levenshtein match)";
              rowData.put("city", canonicalName);
              AuditModification mod =
                  new AuditModification(
                      dataRowIndex,
                      displayRowNum,
                      "city",
                      "City",
                      trimmedCity,
                      canonicalName,
                      reason);
              modifications.add(mod);
              rowModifications.put(
                  "city",
                  Map.of(
                      "originalValue", trimmedCity,
                      "modifiedValue", canonicalName,
                      "reason", reason));
            } else {
              List<String> suggestions =
                  citySuggestionsCache.computeIfAbsent(
                      trimmedCity.toLowerCase(Locale.ROOT),
                      k -> cityFuzzySearchService.suggestCities(trimmedCity, distinctCityNames));
              String msg = cityFuzzySearchService.formatInvalidCityMessage(trimmedCity, suggestions);
              rowErrors.put("city", msg);
              cellErrors.add(
                  new AuditCellError(
                      dataRowIndex, displayRowNum, "city", "City", msg, trimmedCity, suggestions));
            }
          }
        }
      } else {
        String storeTypeStr = mapping.storeTypeCol != -1 ? getString(row.getCell(mapping.storeTypeCol)) : null;
        String brandName = mapping.brandCol != -1 ? getString(row.getCell(mapping.brandCol)) : null;
        String originalExcelCity = mapping.cityCol != -1 ? getString(row.getCell(mapping.cityCol)) : null;
        String cityName = originalExcelCity;
        boolean isCityOverridden = false;
        if (cityOverrides != null && cityOverrides.containsKey(displayRowNum)) {
          cityName = cityOverrides.get(displayRowNum);
          isCityOverridden = true;
        }
        String shiftStr = mapping.shiftCol != -1 ? getString(row.getCell(mapping.shiftCol)) : null;
        String metroRaw = mapping.metroCol != -1 ? getString(row.getCell(mapping.metroCol)) : null;
        String gstinRaw = mapping.gstinCol != -1 ? getString(row.getCell(mapping.gstinCol)) : null;
        String storeName = mapping.storeCol != -1 ? getString(row.getCell(mapping.storeCol)) : "";
        String storeCode = mapping.storeCodeCol != -1 ? getString(row.getCell(mapping.storeCodeCol)) : null;
        String phone = mapping.phoneCol != -1 ? getString(row.getCell(mapping.phoneCol)) : "";
        String email = mapping.emailCol != -1 ? getString(row.getCell(mapping.emailCol)) : "";
        String stockistTypeStr = mapping.stockistTypeCol != -1 ? getString(row.getCell(mapping.stockistTypeCol)) : "";
        String commercialStr = mapping.commercialCol != -1 ? getString(row.getCell(mapping.commercialCol)) : "";
        String address = mapping.addressCol != -1 ? getString(row.getCell(mapping.addressCol)) : null;
        Cell sohCell = mapping.sohCol != -1 ? row.getCell(mapping.sohCol) : null;
        Cell stockValueCell = mapping.stockValueCol != -1 ? row.getCell(mapping.stockValueCol) : null;
        Cell fromDateCell = mapping.fromDateCol != -1 ? row.getCell(mapping.fromDateCol) : (mapping.scheduledDateCol != -1 ? row.getCell(mapping.scheduledDateCol) : null);
        Cell toDateCell = mapping.toDateCol != -1 ? row.getCell(mapping.toDateCol) : null;
        Cell scheduledDateCell = fromDateCell;
        Cell fromTimeCell = mapping.fromTimeCol != -1 ? row.getCell(mapping.fromTimeCol) : null;
        Cell toTimeCell = mapping.toTimeCol != -1 ? row.getCell(mapping.toTimeCol) : null;
        Cell internalTeamCell = mapping.internalTeamCol != -1 ? row.getCell(mapping.internalTeamCol) : null;
        Cell vendorCell = mapping.vendorCol != -1 ? row.getCell(mapping.vendorCol) : null;
        Cell vendorPhoneCell = mapping.vendorPhoneCol != -1 ? row.getCell(mapping.vendorPhoneCol) : null;
        Cell vendorFeeCell = mapping.vendorFeeCol != -1 ? row.getCell(mapping.vendorFeeCol) : null;
        Cell vendorDayFeeCell = mapping.vendorDayFeeCol != -1 ? row.getCell(mapping.vendorDayFeeCol) : null;
        Cell vendorNightFeeCell = mapping.vendorNightFeeCol != -1 ? row.getCell(mapping.vendorNightFeeCol) : null;
        Cell agentCell = mapping.vendorAgentCol != -1 ? row.getCell(mapping.vendorAgentCol) : null;
        Cell agentPhoneCell = mapping.vendorAgentPhoneCol != -1 ? row.getCell(mapping.vendorAgentPhoneCol) : null;
        Cell flCell = mapping.freelancerCol != -1 ? row.getCell(mapping.freelancerCol) : null;
        Cell flPhoneCell = mapping.freelancerPhoneCol != -1 ? row.getCell(mapping.freelancerPhoneCol) : null;
        Cell flFeeCell = mapping.freelancerFeeCol != -1 ? row.getCell(mapping.freelancerFeeCol) : null;
        Cell noteCell = mapping.noteCol != -1 ? row.getCell(mapping.noteCol) : null;

        String excelClientName =
            mapping.clientCol != -1 ? getString(row.getCell(mapping.clientCol)) : null;
        BrandResolutionResult brandRes =
            resolveRetailBrandForImport(
                brandName,
                excelClientName,
                currentPm,
                isPmUser,
                managedByCurrentPmCache,
                otherManagingPmsCache);
        Brand matchedBrand = brandRes.brand();
        String brandErrorMsg = brandRes.errorMessage();

        if (hasImportHeaders) {
          String clientVal = excelClientName;
          if ((clientVal == null || clientVal.isBlank()) && matchedBrand != null && matchedBrand.getClient() != null) {
            clientVal = matchedBrand.getClient().getName();
          }
          if (clientVal == null || clientVal.isBlank()) {
            clientVal = clientName;
          }
          String rbmVal = mapping.rbmCol != -1 ? getString(row.getCell(mapping.rbmCol)) : null;
          if ((rbmVal == null || rbmVal.isBlank()) && matchedBrand != null && matchedBrand.getClient() != null) {
            rbmVal = matchedBrand.getClient().getRegionalBizMgr();
          }
          if (rbmVal == null || rbmVal.isBlank()) {
            rbmVal = regionalBizMgr;
          }
          String rbmNumVal = mapping.rbmNumCol != -1 ? getString(row.getCell(mapping.rbmNumCol)) : null;
          if ((rbmNumVal == null || rbmNumVal.isBlank()) && matchedBrand != null && matchedBrand.getClient() != null) {
            rbmNumVal = matchedBrand.getClient().getRbmNum();
          }
          if (rbmNumVal == null || rbmNumVal.isBlank()) {
            rbmNumVal = rbmNum;
          }
          if ((commercialStr == null || commercialStr.isBlank()) && matchedBrand != null && matchedBrand.getCurrentCommercial() != null && matchedBrand.getCurrentCommercial().getCommercialType() != null) {
            commercialStr = matchedBrand.getCurrentCommercial().getCommercialType();
          }
          String proformaNumVal = mapping.proformaNumCol != -1 ? getString(row.getCell(mapping.proformaNumCol)) : null;
          Cell proformaAmountCell = mapping.proformaAmountCol != -1 ? row.getCell(mapping.proformaAmountCol) : null;
          String proformaAmountRaw = proformaAmountCell != null ? ssDataFormatter.formatCellValue(proformaAmountCell).trim() : "";

          rowData.put("client", clientVal != null ? clientVal : "");
          rowData.put("rbm", rbmVal != null ? rbmVal : "");
          rowData.put("rbmNum", rbmNumVal != null ? rbmNumVal : "");
          rowData.put("proformaNum", proformaNumVal != null ? proformaNumVal : "");
          rowData.put("proformaAmount", proformaAmountRaw);

          if ((clientVal == null || clientVal.isBlank()) && brandErrorMsg == null) {
            String msg = "Client is required";
            rowErrors.put("client", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "client", "Client*", msg, ""));
          } else if (clientVal != null && clientVal.trim().equalsIgnoreCase("OYO")) {
            String msg = "Client 'OYO' cannot be used in retail audit imports. Please use the Oyo audits import.";
            rowErrors.put("client", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "client", "Client*", msg, clientVal));
          }

          if (mapping.rbmNumCol != -1) {
            String cellVal = getString(row.getCell(mapping.rbmNumCol));
            if (cellVal != null && !cellVal.isBlank()) {
              String cleanPhone = cellVal.replaceAll("[^0-9]", "");
              if (cleanPhone.length() == 12 && cleanPhone.startsWith("91")) {
                cleanPhone = cleanPhone.substring(2);
              }
              if (cleanPhone.length() != 10) {
                String msg = "RBM phone number must be 10 digits";
                rowErrors.put("rbmNum", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "rbmNum", "RBM No.", msg, cellVal));
              }
            }
          }

          if (proformaNumVal == null || proformaNumVal.isBlank()) {
            String msg = "PI number is required";
            rowErrors.put("proformaNum", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, ""));
          }

          boolean isExistingPi = false;
          if (proformaNumVal != null && !proformaNumVal.isBlank()) {
            String norm = normalizeInvoiceNumber(proformaNumVal);
            if (!norm.isEmpty()) {
              Optional<ProformaInvoice> optPi = piCache.computeIfAbsent(norm, repo::findByNumber);
              isExistingPi = optPi.isPresent() || seenPiWithAmountInFile.contains(norm);

              if (optPi.isPresent()) {
                ProformaInvoice existingPi = optPi.get();
                if (isOyoProforma(existingPi)) {
                  String msg =
                      "PI number '"
                          + proformaNumVal
                          + "' is an Oyo PI number. Retail PI numbers cannot be the same as Oyo PI numbers.";
                  rowErrors.put("proformaNum", msg);
                  cellErrors.add(
                      new AuditCellError(
                          dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumVal));
                } else if (isCurrentPmRetail && existingPi.getProjectManager() != null) {
                  if (!existingPi.getProjectManager().getId().equals(currentPm.getId())) {
                    String msg =
                        "PI number '"
                            + proformaNumVal
                            + "' belongs to another project manager ("
                            + existingPi.getProjectManager().getName()
                            + "). Retail project managers cannot share a PI.";
                    rowErrors.put("proformaNum", msg);
                    cellErrors.add(
                        new AuditCellError(
                            dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumVal));
                  }
                }

                if (clientVal != null && !clientVal.isBlank()) {
                  List<Client> piClients =
                      existingPiClientsCache.computeIfAbsent(
                          existingPi.getId(), id -> auditRepo.findClientsByProforma(existingPi));
                  if (!piClients.isEmpty()) {
                    Client existingClient = piClients.get(0);
                    if (existingClient.getName() != null
                        && !existingClient.getName().trim().equalsIgnoreCase(clientVal.trim())) {
                      String msg =
                          "PI number '"
                              + proformaNumVal
                              + "' is already associated with client '"
                              + existingClient.getName()
                              + "'. A PI can only belong to a single client.";
                      rowErrors.put("proformaNum", msg);
                      cellErrors.add(
                          new AuditCellError(
                              dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumVal));
                    }
                  }
                }
                if (brandErrorMsg == null
                    && !isPmUser
                    && existingPi.getProjectManager() != null
                    && matchedBrand != null
                    && matchedBrand.getClient() != null
                    && matchedBrand.getClient().getId() != null) {
                  List<ProjectManager> otherPms =
                      clientRepo.findOtherManagingPmsForClient(
                          matchedBrand.getClient().getId(), existingPi.getProjectManager().getId());
                  if (!otherPms.isEmpty()) {
                    ProjectManager otherPm = otherPms.get(0);
                    String otherName =
                        otherPm.getName() != null && !otherPm.getName().isBlank()
                            ? otherPm.getName()
                            : otherPm.getEmail();
                    brandErrorMsg =
                        "Client '"
                            + matchedBrand.getClient().getName()
                            + "' is already managed by another project manager ("
                            + otherName
                            + "). Two PMs cannot manage retail audits for the same client.";
                  }
                }
              }

              if (clientVal != null && !clientVal.isBlank()) {
                String clientKey = clientVal.trim().toLowerCase(Locale.ROOT);
                if (piToClientInFile.containsKey(norm)) {
                  String existingClientKey = piToClientInFile.get(norm);
                  if (!existingClientKey.equals(clientKey)) {
                    String msg =
                        "PI number '"
                            + proformaNumVal
                            + "' cannot be associated with multiple clients (found '"
                            + piToClientDisplayInFile.get(norm)
                            + "' and '"
                            + clientVal.trim()
                            + "'). A PI can only belong to a single client.";
                    rowErrors.put("proformaNum", msg);
                    cellErrors.add(
                        new AuditCellError(
                            dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumVal));
                  }
                } else {
                  piToClientInFile.put(norm, clientKey);
                  piToClientDisplayInFile.put(norm, clientVal.trim());
                }
              }
            }
          }

          if (proformaAmountRaw.isBlank()) {
            if (!isExistingPi) {
              String msg = "PI amount is required for new PI";
              rowErrors.put("proformaAmount", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, ""));
            }
          } else {
            try {
              double parsedAmt = Double.parseDouble(proformaAmountRaw.replaceAll("[^0-9.]", ""));
              if (parsedAmt <= 0) {
                String msg = "PI amount must be greater than 0";
                rowErrors.put("proformaAmount", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, proformaAmountRaw));
              } else if (proformaNumVal != null && !proformaNumVal.isBlank()) {
                seenPiWithAmountInFile.add(normalizeInvoiceNumber(proformaNumVal));
              }
            } catch (Exception e) {
              String msg = "PI amount must be a valid number";
              rowErrors.put("proformaAmount", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, proformaAmountRaw));
            }
          }

          boolean hasPiDoc = false;
          String piDocUrl = null;
          if (proformaNumVal != null && !proformaNumVal.isBlank()) {
            String normalizedPi = normalizeInvoiceNumber(proformaNumVal);
            if (!normalizedPi.isEmpty()) {
              Optional<ProformaInvoice> optPi = piCache.computeIfAbsent(normalizedPi, repo::findByNumber);
              if (optPi.isPresent() && optPi.get().getInvoiceDocumentUrl() != null && !optPi.get().getInvoiceDocumentUrl().isBlank()) {
                hasPiDoc = true;
                String presigned = storageService.generatePresignedUrl(optPi.get().getInvoiceDocumentUrl(), Duration.ofHours(2));
                piDocUrl = (presigned != null && !presigned.isBlank())
                    ? presigned
                    : ("/api/proformas/" + optPi.get().getId() + "/invoice-document");
              }
            }
          }
          rowData.put("hasPiDocument", hasPiDoc);
          rowData.put("piDocumentUrl", piDocUrl);
        }

        rowData.put("storeType", storeTypeStr != null ? storeTypeStr : "");
        rowData.put("brand", brandName != null ? brandName : "");
        rowData.put("city", cityName != null ? cityName : "");
        validateMetroField(metroRaw, dataRowIndex, displayRowNum, rowData, rowErrors, cellErrors);
        String trimmedGstin = gstinRaw != null ? gstinRaw.trim().toUpperCase(Locale.ROOT) : "";
        rowData.put("gstin", trimmedGstin);
        if (trimmedGstin.isBlank()) {
          String msg = "GSTIN is required";
          rowErrors.put("gstin", msg);
          cellErrors.add(
              new AuditCellError(dataRowIndex, displayRowNum, "gstin", "GSTIN*", msg, ""));
        }
        rowData.put("shift", shiftStr != null ? shiftStr : "");
        rowData.put("store", storeName != null ? storeName : "");
        rowData.put("storeCode", storeCode != null ? storeCode : "");
        rowData.put("phone", phone != null ? phone : "");
        rowData.put("email", email != null ? email : "");
        rowData.put("stockistType", stockistTypeStr != null ? stockistTypeStr : "");
        rowData.put("commercial", commercialStr != null ? commercialStr : "");
        rowData.put("address", address != null ? address : "");

        String sohRaw = sohCell != null ? ssDataFormatter.formatCellValue(sohCell).trim() : "";
        rowData.put("soh", sohRaw);

        String stockValueRaw = stockValueCell != null ? ssDataFormatter.formatCellValue(stockValueCell).trim() : "";
        rowData.put("stockValue", stockValueRaw);

        String fromDateRaw = fromDateCell != null ? ssDataFormatter.formatCellValue(fromDateCell).trim() : "";
        rowData.put("fromDate", fromDateRaw);
        rowData.put("scheduledDate", fromDateRaw);
        String scheduledDateRaw = fromDateRaw;

        String toDateRaw = toDateCell != null ? ssDataFormatter.formatCellValue(toDateCell).trim() : "";
        rowData.put("toDate", toDateRaw);

        String fromTimeRaw = fromTimeCell != null ? ssDataFormatter.formatCellValue(fromTimeCell).trim() : "";
        rowData.put("fromTime", fromTimeRaw);

        String toTimeRaw = toTimeCell != null ? ssDataFormatter.formatCellValue(toTimeCell).trim() : "";
        rowData.put("toTime", toTimeRaw);

        String internalTeamRaw = internalTeamCell != null ? ssDataFormatter.formatCellValue(internalTeamCell).trim() : "";
        rowData.put("internalTeam", internalTeamRaw);

        String vendorRaw = vendorCell != null ? ssDataFormatter.formatCellValue(vendorCell).trim() : "";
        rowData.put("vendor", vendorRaw);

        String vendorPhoneRaw = vendorPhoneCell != null ? ssDataFormatter.formatCellValue(vendorPhoneCell).trim() : "";
        rowData.put("vendorPhone", vendorPhoneRaw);

        String vendorFeeRaw = vendorFeeCell != null ? ssDataFormatter.formatCellValue(vendorFeeCell).trim() : "";
        String vendorDayFeeRaw = vendorDayFeeCell != null ? ssDataFormatter.formatCellValue(vendorDayFeeCell).trim() : vendorFeeRaw;
        String vendorNightFeeRaw = vendorNightFeeCell != null ? ssDataFormatter.formatCellValue(vendorNightFeeCell).trim() : "";
        rowData.put("vendorFee", !vendorDayFeeRaw.isBlank() ? vendorDayFeeRaw : vendorNightFeeRaw);
        rowData.put("vendorDayFee", vendorDayFeeRaw);
        rowData.put("vendorNightFee", vendorNightFeeRaw);

        String agentRaw = agentCell != null ? ssDataFormatter.formatCellValue(agentCell).trim() : "";
        rowData.put("vendorAgents", agentRaw);

        String agentPhoneRaw = agentPhoneCell != null ? ssDataFormatter.formatCellValue(agentPhoneCell).trim() : "";
        rowData.put("vendorAgentPhone", agentPhoneRaw);

        String flRaw = flCell != null ? ssDataFormatter.formatCellValue(flCell).trim() : "";
        rowData.put("freelancers", flRaw);

        String flPhoneRaw = flPhoneCell != null ? ssDataFormatter.formatCellValue(flPhoneCell).trim() : "";
        rowData.put("freelancersPhone", flPhoneRaw);

        String flFeeRaw = flFeeCell != null ? ssDataFormatter.formatCellValue(flFeeCell).trim() : "";
        rowData.put("freelancersFee", flFeeRaw);

        String noteRaw = noteCell != null ? ssDataFormatter.formatCellValue(noteCell).trim() : "";
        rowData.put("note", noteRaw);

        // 1. Store Type
        StoreType parsedStoreType = null;
        if (storeTypeStr == null || storeTypeStr.isBlank()) {
          String msg = "Store type is required (Store, Distributor, or Warehouse)";
          rowErrors.put("storeType", msg);
          cellErrors.add(
              new AuditCellError(
                  dataRowIndex,
                  displayRowNum,
                  "storeType",
                  "Type (Store, Distributor, Warehouse)*",
                  msg,
                  ""));
        } else {
          parsedStoreType = StoreService.parseStoreType(storeTypeStr);
          if (parsedStoreType == null) {
            String msg =
                "Store type '"
                    + storeTypeStr.trim()
                    + "' is invalid. Must be one of: Store, Distributor, or Warehouse";
            rowErrors.put("storeType", msg);
            cellErrors.add(
                new AuditCellError(
                    dataRowIndex,
                    displayRowNum,
                    "storeType",
                    "Type (Store, Distributor, Warehouse)*",
                    msg,
                    storeTypeStr.trim()));
          } else {
            String formattedStoreType = StoreService.formatStoreType(parsedStoreType);
            rowData.put("storeType", formattedStoreType);
            if (StoreService.isStoreTypeAlias(storeTypeStr)) {
              String trimmedType = storeTypeStr.trim();
              String reason =
                  "Guessed '" + trimmedType + "' as '" + formattedStoreType + "'";
              modifications.add(
                  new AuditModification(
                      dataRowIndex,
                      displayRowNum,
                      "storeType",
                      "Type (Store, Distributor, Warehouse)*",
                      trimmedType,
                      formattedStoreType,
                      reason));
              rowModifications.put(
                  "storeType",
                  Map.of(
                      "originalValue", trimmedType,
                      "modifiedValue", formattedStoreType,
                      "reason", reason));
            }
          }
        }

        // 2. Brand
        Brand resolvedBrand = matchedBrand;
        if (brandErrorMsg != null) {
          rowErrors.put("brand", brandErrorMsg);
          cellErrors.add(
              new AuditCellError(
                  dataRowIndex,
                  displayRowNum,
                  "brand",
                  "Brand*",
                  brandErrorMsg,
                  brandName != null ? brandName : ""));
        }

        // 3. City
        if (cityName == null || cityName.isBlank()) {
          String msg = "City is required";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, ""));
        } else {
          String trimmedCity = cityName.trim();
          if (isCityOverridden) {
            rowData.put("city", trimmedCity);
            AuditModification mod =
                new AuditModification(
                    dataRowIndex,
                    displayRowNum,
                    "city",
                    "City*",
                    originalExcelCity != null ? originalExcelCity : "",
                    trimmedCity,
                    "Selected correction (" + trimmedCity + ")");
            modifications.add(mod);
            rowModifications.put(
                "city",
                Map.of(
                    "originalValue", originalExcelCity != null ? originalExcelCity : "",
                    "modifiedValue", trimmedCity,
                    "reason", "Selected correction (" + trimmedCity + ")"));
          } else {
            String historicalSub = CityFuzzySearchService.resolveHistoricalName(trimmedCity);
            if (historicalSub != null && validCityNames.contains(historicalSub.toLowerCase(Locale.ROOT))) {
              rowData.put("city", historicalSub);
              boolean isState = CityFuzzySearchService.isStateName(trimmedCity);
              String reason = isState
                  ? "Recognized Indian State name (" + historicalSub + ")"
                  : "Substituted historical name with current name (" + historicalSub + ")";
              AuditModification mod =
                  new AuditModification(
                      dataRowIndex,
                      displayRowNum,
                      "city",
                      "City*",
                      trimmedCity,
                      historicalSub,
                      reason);
              modifications.add(mod);
              rowModifications.put(
                  "city",
                  Map.of(
                      "originalValue", trimmedCity,
                      "modifiedValue", historicalSub,
                      "reason", reason));
            } else if (!validCityNames.contains(trimmedCity.toLowerCase(Locale.ROOT))) {
              Optional<City> closeMatch = cityFuzzySearchService.findCloseCityMatch(trimmedCity, allCities);
              if (closeMatch.isPresent()) {
                String canonicalName = closeMatch.get().getName().trim();
                boolean isHistorical = CityFuzzySearchService.isHistoricalName(trimmedCity);
                String reason =
                    isHistorical
                        ? "Substituted historical name with current name (" + canonicalName + ")"
                        : "Auto-corrected close typo (Levenshtein match)";
                rowData.put("city", canonicalName);
                AuditModification mod =
                    new AuditModification(
                        dataRowIndex,
                        displayRowNum,
                        "city",
                        "City*",
                        trimmedCity,
                        canonicalName,
                        reason);
                modifications.add(mod);
                rowModifications.put(
                    "city",
                    Map.of(
                        "originalValue", trimmedCity,
                        "modifiedValue", canonicalName,
                        "reason", reason));
              } else {
                // Far off levenshtein distance: keep invalid value and show suggestions
                rowData.put("city", trimmedCity);
                List<String> suggestions =
                    citySuggestionsCache.computeIfAbsent(
                        trimmedCity.toLowerCase(Locale.ROOT),
                        k -> cityFuzzySearchService.suggestCities(trimmedCity, distinctCityNames));
                String msg = cityFuzzySearchService.formatInvalidCityMessage(trimmedCity, suggestions);
                rowErrors.put("city", msg);
                cellErrors.add(
                    new AuditCellError(
                        dataRowIndex, displayRowNum, "city", "City*", msg, trimmedCity, suggestions));
              }
            }
          }
        }

        // 4. Shift
        if (shiftStr == null || shiftStr.isBlank()) {
          String msg = "Shift is required ('Day shift' or 'Night shift')";
          rowErrors.put("shift", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "shift", "Shift*", msg, ""));
        } else {
          boolean isDay = "Day shift".equalsIgnoreCase(shiftStr) || "DAY_SHIFT".equalsIgnoreCase(shiftStr) || "Day".equalsIgnoreCase(shiftStr);
          boolean isNight = "Night shift".equalsIgnoreCase(shiftStr) || "NIGHT_SHIFT".equalsIgnoreCase(shiftStr) || "Night".equalsIgnoreCase(shiftStr);
          if (!isDay && !isNight) {
            String msg = "Shift should be one of 'Day shift' or 'Night shift'";
            rowErrors.put("shift", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "shift", "Shift*", msg, shiftStr));
          }
        }

        // 5. Party name, Store Code, Address - At least one required
        boolean hasPartyName = storeName != null && !storeName.isBlank();
        boolean hasStoreCode = storeCode != null && !storeCode.isBlank();
        boolean hasAddress = address != null && !address.isBlank();

        if (!hasPartyName && !hasStoreCode && !hasAddress) {
          String msg = "At least one of party name, store code, or address must be provided";
          rowErrors.put("store", msg);
          rowErrors.put("storeCode", msg);
          rowErrors.put("address", msg);
          cellErrors.add(
              new AuditCellError(
                  dataRowIndex,
                  displayRowNum,
                  "storeCode",
                  "Store Code / Address / Party name",
                  msg,
                  ""));
        }

        if (hasStoreCode) {
          String trimmedCode = storeCode.trim();
          String upperCode = trimmedCode.toUpperCase(Locale.ROOT);
          if (storeCodeSeenRow.containsKey(upperCode)) {
            int prevRow = storeCodeSeenRow.get(upperCode);
            String msg = "Duplicate store code '" + trimmedCode + "' (also at row " + prevRow + ")";
            rowErrors.put("storeCode", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "storeCode", "Store Code", msg, trimmedCode));
          } else {
            storeCodeSeenRow.put(upperCode, displayRowNum);
          }
        }

        // 6. Stockist Type (only allowed when StoreType is Distributor)
        if (stockistTypeStr != null && !stockistTypeStr.isBlank()) {
          if (parsedStoreType != StoreType.DISTRIBUTOR) {
            String msg = "Sub/Super-stockist can only be provided when Type is Distributor";
            rowErrors.put("stockistType", msg);
            cellErrors.add(
                new AuditCellError(
                    dataRowIndex,
                    displayRowNum,
                    "stockistType",
                    "Sub/Super-stockist (Distributor)",
                    msg,
                    stockistTypeStr.trim()));
          } else {
            String norm = stockistTypeStr.trim().toUpperCase(Locale.ROOT).replace("-", "_").replace(" ", "_");
            if (!"SUPER_STOCKIST".equals(norm) && !"SUB_STOCKIST".equals(norm)) {
              String msg = "Stockist type should be one of 'Super stockist' or 'Sub stockist'";
              rowErrors.put("stockistType", msg);
              cellErrors.add(
                  new AuditCellError(
                      dataRowIndex,
                      displayRowNum,
                      "stockistType",
                      "Sub/Super-stockist (Distributor)",
                      msg,
                      stockistTypeStr));
            }
          }
        }

        // 6b. Commercial (Stock-based / Fixed / Fixed+Stock / Mandays)
        if (mapping.commercialCol != -1) {
          if (commercialStr == null || commercialStr.isBlank()) {
            String msg = "Commercial is required and must be one of: Stock-based, Fixed, Fixed+Stock, Mandays";
            rowErrors.put("commercial", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "commercial", "Commercial*", msg, ""));
          } else {
            String norm = commercialStr.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
            String canonical = null;
            if ("stockbased".equals(norm) || "stock".equals(norm)) {
              canonical = "Stock-based";
            } else if ("fixed".equals(norm)) {
              canonical = "Fixed";
            } else if ("fixedstock".equals(norm) || "fixed+stock".equals(norm) || "fixedandstock".equals(norm)) {
              canonical = "Fixed+Stock";
            } else if ("mandays".equals(norm) || "manday".equals(norm)) {
              canonical = "Mandays";
            }
            if (canonical == null) {
              String msg = "Commercial must be one of: Stock-based, Fixed, Fixed+Stock, Mandays";
              rowErrors.put("commercial", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "commercial", "Commercial*", msg, commercialStr));
            } else {
              rowData.put("commercial", canonical);
            }
          }
        }

        // 7. SOH (optional unless brand is per-piece / slab with per-piece)
        boolean isPerPieceOrSlabBrand = ClientBillingService.isBrandPerPieceOrSlabWithPerPiece(resolvedBrand);

        boolean hasSoh = sohCell != null
            && !sohRaw.isBlank()
            && !sohRaw.equalsIgnoreCase("null")
            && !sohRaw.equalsIgnoreCase("n/a")
            && !sohRaw.equalsIgnoreCase("-");

        if (isPerPieceOrSlabBrand && !hasSoh) {
          String msg = "SOH is mandatory for brand '" + (resolvedBrand != null ? resolvedBrand.getName() : brandName) + "' because its commercial pricing is per-piece / slab with per-piece";
          rowErrors.put("soh", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "soh", "SOH", msg, sohRaw));
        } else if (hasSoh) {
          try {
            if (sohCell.getCellType() == CellType.NUMERIC) {
              double val = sohCell.getNumericCellValue();
              rowData.put("soh", (int) Math.round(val));
            } else {
              String s = sohRaw.replace(",", "");
              double val = Double.parseDouble(s);
              rowData.put("soh", (int) Math.round(val));
            }
          } catch (Exception e) {
            String msg = "SOH must be a valid number";
            rowErrors.put("soh", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "soh", "SOH", msg, sohRaw));
          }
        }

        // 9. Stock Value (optional unless brand is per-piece / slab with per-piece)
        boolean hasStockValue = stockValueCell != null
            && !stockValueRaw.isBlank()
            && !stockValueRaw.equalsIgnoreCase("null")
            && !stockValueRaw.equalsIgnoreCase("n/a")
            && !stockValueRaw.equalsIgnoreCase("-");

        if (isPerPieceOrSlabBrand && !hasStockValue) {
          String msg = "Stock value is mandatory for brand '" + (resolvedBrand != null ? resolvedBrand.getName() : brandName) + "' because its commercial pricing is per-piece / slab with per-piece";
          rowErrors.put("stockValue", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "stockValue", "Stock Value", msg, stockValueRaw));
        } else if (hasStockValue) {
          try {
            if (stockValueCell.getCellType() == CellType.NUMERIC) {
              double val = stockValueCell.getNumericCellValue();
              rowData.put("stockValue", (int) Math.round(val));
            } else {
              String s = stockValueRaw.replace(",", "");
              double val = Double.parseDouble(s);
              rowData.put("stockValue", (int) Math.round(val));
            }
          } catch (Exception e) {
            String msg = "Stock value must be a valid number";
            rowErrors.put("stockValue", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "stockValue", "Stock Value", msg, stockValueRaw));
          }
        }

        // 10. From Date and To Date (Optional for import)
        // If From Date is provided, From Time and To Time are mandatory.
        // To Date cannot be provided without From Date.
        // If From Date is provided without To Date, it's considered a one-day audit (To Date = From Date).
        LocalDate parsedFromDate = null;
        LocalDate parsedToDate = null;
        boolean hasFromDate = !fromDateRaw.isBlank() && !fromDateRaw.equalsIgnoreCase("null") && !fromDateRaw.equalsIgnoreCase("n/a") && !fromDateRaw.equalsIgnoreCase("-");
        boolean hasToDate = !toDateRaw.isBlank() && !toDateRaw.equalsIgnoreCase("null") && !toDateRaw.equalsIgnoreCase("n/a") && !toDateRaw.equalsIgnoreCase("-");
        boolean hasFromTime = !fromTimeRaw.isBlank() && !fromTimeRaw.equalsIgnoreCase("null") && !fromTimeRaw.equalsIgnoreCase("n/a") && !fromTimeRaw.equalsIgnoreCase("-");
        boolean hasToTime = !toTimeRaw.isBlank() && !toTimeRaw.equalsIgnoreCase("null") && !toTimeRaw.equalsIgnoreCase("n/a") && !toTimeRaw.equalsIgnoreCase("-");

        if (!hasFromDate) {
          String msg = "From date is required";
          rowErrors.put("fromDate", msg);
          rowErrors.put("scheduledDate", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromDate", "From Date*", msg, fromDateRaw));
          if (hasToDate) {
            String toMsg = "To date cannot be provided without From date";
            rowErrors.put("toDate", toMsg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toDate", "To Date", toMsg, toDateRaw));
          }
          rowData.put("fromDate", "");
          rowData.put("toDate", "");
          rowData.put("scheduledDate", "");
        } else {
          if (fromDateCell != null && fromDateCell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(fromDateCell)) {
            parsedFromDate = fromDateCell.getLocalDateTimeCellValue().toLocalDate();
          } else {
            for (DateTimeFormatter fmt : DATE_FORMATTERS) {
              try {
                parsedFromDate = LocalDate.parse(fromDateRaw, fmt);
                break;
              } catch (Exception ignored) {}
            }
            if (parsedFromDate == null) {
              try {
                parsedFromDate = LocalDateTime.parse(fromDateRaw, DateTimeFormatter.ISO_DATE_TIME).toLocalDate();
              } catch (Exception ignored) {}
            }
          }

          if (parsedFromDate == null) {
            String msg = "Invalid from date '" + fromDateRaw + "'. Expected format: YYYY-MM-DD or DD/MM/YYYY.";
            rowErrors.put("fromDate", msg);
            rowErrors.put("scheduledDate", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromDate", "From Date", msg, fromDateRaw));
          } else {
            rowData.put("fromDate", parsedFromDate.toString());
            rowData.put("scheduledDate", parsedFromDate.toString());
          }

          if (!hasToDate) {
            parsedToDate = parsedFromDate;
            if (parsedToDate != null) {
              rowData.put("toDate", parsedToDate.toString());
            }
          } else {
            if (toDateCell != null && toDateCell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(toDateCell)) {
              parsedToDate = toDateCell.getLocalDateTimeCellValue().toLocalDate();
            } else {
              for (DateTimeFormatter fmt : DATE_FORMATTERS) {
                try {
                  parsedToDate = LocalDate.parse(toDateRaw, fmt);
                  break;
                } catch (Exception ignored) {}
              }
              if (parsedToDate == null) {
                try {
                  parsedToDate = LocalDateTime.parse(toDateRaw, DateTimeFormatter.ISO_DATE_TIME).toLocalDate();
                } catch (Exception ignored) {}
              }
            }

            if (parsedToDate == null) {
              String msg = "Invalid to date '" + toDateRaw + "'. Expected format: YYYY-MM-DD or DD/MM/YYYY.";
              rowErrors.put("toDate", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toDate", "To Date", msg, toDateRaw));
            } else {
              rowData.put("toDate", parsedToDate.toString());
              if (parsedFromDate != null && parsedToDate.isBefore(parsedFromDate)) {
                String msg = "To date cannot be earlier than From date";
                rowErrors.put("toDate", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toDate", "To Date", msg, toDateRaw));
              }
            }
          }
        }
        LocalDate parsedDate = parsedFromDate;

        // 10c. From Time and To Time
        LocalTime parsedFrom = null;
        LocalTime parsedTo = null;

        if (!hasFromTime) {
          String msg = "From time is required";
          rowErrors.put("fromTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromTime", "From Time*", msg, fromTimeRaw));
        } else {
          parsedFrom = parseLocalTime(fromTimeCell, fromTimeRaw);
          if (parsedFrom == null) {
            String msg = "Invalid time format for from time '" + fromTimeRaw + "'. Expected format: HH:mm (e.g. 09:00).";
            rowErrors.put("fromTime", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromTime", "From Time*", msg, fromTimeRaw));
          } else {
            rowData.put("fromTime", parsedFrom.format(DateTimeFormatter.ofPattern("HH:mm")));
          }
        }

        if (!hasToTime) {
          String msg = "To time is required";
          rowErrors.put("toTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time*", msg, toTimeRaw));
        } else {
          parsedTo = parseLocalTime(toTimeCell, toTimeRaw);
          if (parsedTo == null) {
            String msg = "Invalid time format for to time '" + toTimeRaw + "'. Expected format: HH:mm (e.g. 18:00).";
            rowErrors.put("toTime", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time*", msg, toTimeRaw));
          } else {
            rowData.put("toTime", parsedTo.format(DateTimeFormatter.ofPattern("HH:mm")));
          }
        }

        if (parsedFromDate != null && parsedToDate != null && parsedFromDate.isEqual(parsedToDate) && parsedFrom != null && parsedTo != null) {
          if (parsedTo.equals(parsedFrom)) {
            String msg = "Departure time cannot be the same as arrival time";
            rowErrors.put("toTime", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time", msg, toTimeRaw));
          }
        }

        // 11. Internal Team (optional, comma-separated names of auditors validated against DB)
        if (internalTeamCell != null
            && !internalTeamRaw.isBlank()
            && !internalTeamRaw.equalsIgnoreCase("null")
            && !internalTeamRaw.equalsIgnoreCase("n/a")
            && !internalTeamRaw.equalsIgnoreCase("-")) {
          // Business rule: only audits with a scheduled date provided can have assigned internal auditors
          boolean isScheduledDateMissing =
              scheduledDateCell == null
                  || scheduledDateRaw.isBlank()
                  || scheduledDateRaw.equalsIgnoreCase("null")
                  || scheduledDateRaw.equalsIgnoreCase("n/a")
                  || scheduledDateRaw.equalsIgnoreCase("-");

          if (isScheduledDateMissing) {
            String msg = "Scheduled date is required when internal team auditors are assigned.";
            rowErrors.put("internalTeam", msg);
            rowErrors.put("scheduledDate", msg);
            cellErrors.add(
                new AuditCellError(
                    dataRowIndex,
                    displayRowNum,
                    "internalTeam",
                    "Internal Team",
                    msg,
                    internalTeamRaw));
          }

          String[] rawAuditorNames = internalTeamRaw.split(",");
          List<String> resolvedAuditorNames = new ArrayList<>();
          List<String> invalidAuditors = new ArrayList<>();
          List<String> firstAuditorSuggestions = List.of();
          boolean anyNameModified = false;

          for (String rawAuditorName : rawAuditorNames) {
            String trimmed = rawAuditorName.trim();
            if (trimmed.isEmpty()) {
              continue;
            }

            // Check if user manually overrode this auditor
            if (auditorOverrides != null && auditorOverrides.containsKey(displayRowNum)) {
              String overrideName = auditorOverrides.get(displayRowNum);
              if (overrideName != null && !overrideName.isBlank()) {
                String overrideNorm = normalizeAuditorName(overrideName);
                if (auditorByName.containsKey(overrideNorm)) {
                  resolvedAuditorNames.add(auditorByName.get(overrideNorm).getName());
                  anyNameModified = true;
                  continue;
                }
              }
            }

            String normalized = normalizeAuditorName(trimmed);

            // 1. Exact match against full name in database
            if (auditorByName.containsKey(normalized)) {
              resolvedAuditorNames.add(auditorByName.get(normalized).getName());
              continue;
            }

            // 2. Check if a first name was provided
            String fName = extractFirstName(trimmed);
            List<InternalAuditor> firstNameMatches = auditorsByFirstName.get(fName);

            if (firstNameMatches != null && firstNameMatches.size() == 1) {
              // Exactly one auditor with this first name -> modify to full name
              String fullName = firstNameMatches.get(0).getName();
              resolvedAuditorNames.add(fullName);
              anyNameModified = true;
              continue;
            } else if (firstNameMatches != null && firstNameMatches.size() > 1) {
              // Multiple auditors with the same first name -> don't modify! Keep invalid
              String msg = "Multiple internal auditors found with first name '" + trimmed + "': "
                  + firstNameMatches.stream().map(InternalAuditor::getName).collect(Collectors.joining(", "))
                  + ". Please specify the full name.";
              rowErrors.put("internalTeam", msg);
              List<String> matchNames = firstNameMatches.stream().map(InternalAuditor::getName).toList();
              cellErrors.add(
                  new AuditCellError(
                      dataRowIndex,
                      displayRowNum,
                      "internalTeam",
                      "Internal Team",
                      msg,
                      internalTeamRaw,
                      matchNames));
              invalidAuditors.add(trimmed);
              continue;
            }

            // 3. Fuzzy check against full and first names
            List<InternalAuditor> fuzzyMatches = findCloseAuditorMatches(trimmed, allAuditors);
            if (fuzzyMatches.size() == 1) {
              String fullName = fuzzyMatches.get(0).getName();
              resolvedAuditorNames.add(fullName);
              anyNameModified = true;
              continue;
            }

            // Not found in database or ambiguous
            invalidAuditors.add(trimmed);
            if (firstAuditorSuggestions.isEmpty()) {
              if (fuzzyMatches.size() > 1) {
                firstAuditorSuggestions = fuzzyMatches.stream().map(InternalAuditor::getName).toList();
              } else {
                firstAuditorSuggestions =
                    auditorSuggestionsCache.computeIfAbsent(
                        normalized,
                        k -> suggestAuditors(trimmed, distinctAuditorNames));
              }
            }
          }

          if (!invalidAuditors.isEmpty() && !rowErrors.containsKey("internalTeam")) {
            String msg;
            if (invalidAuditors.size() == 1) {
              String name = invalidAuditors.get(0);
              msg = "Internal auditor '" + name + "' does not exist in the database."
                  + (!firstAuditorSuggestions.isEmpty() ? " Did you mean: " + String.join(", ", firstAuditorSuggestions) + "?" : "");
            } else {
              msg = "Internal auditor(s) not found in the database: " + String.join(", ", invalidAuditors);
            }
            rowErrors.put("internalTeam", msg);
            cellErrors.add(
                new AuditCellError(
                    dataRowIndex,
                    displayRowNum,
                    "internalTeam",
                    "Internal Team",
                    msg,
                    internalTeamRaw,
                    firstAuditorSuggestions));
          }

          if (invalidAuditors.isEmpty() && anyNameModified) {
            String modifiedInternalTeam = String.join(", ", resolvedAuditorNames);
            rowData.put("internalTeam", modifiedInternalTeam);
            AuditModification mod =
                new AuditModification(
                    dataRowIndex,
                    displayRowNum,
                    "internalTeam",
                    "Internal Team",
                    internalTeamRaw,
                    modifiedInternalTeam,
                    "Expanded unique first name(s) to full name(s)");
            modifications.add(mod);
            rowModifications.put(
                "internalTeam",
                Map.of(
                    "originalValue", internalTeamRaw,
                    "modifiedValue", modifiedInternalTeam,
                    "reason", "Expanded unique first name(s) to full name(s)"));
          }
        }

        // 12. Vendors
        List<String> vendorNames = splitCommaSeparated(vendorRaw);
        List<String> vendorPhones = splitCommaSeparated(vendorPhoneRaw);
        List<String> vendorDayFees = splitCommaSeparated(vendorDayFeeRaw);
        List<String> vendorNightFees = splitCommaSeparated(vendorNightFeeRaw);
        List<String> vendorFees = splitCommaSeparated(vendorFeeRaw);

        if (vendorDayFees.isEmpty() && !vendorFees.isEmpty()) {
          vendorDayFees = vendorFees;
        }
        if (vendorNightFees.isEmpty() && !vendorFees.isEmpty()) {
          vendorNightFees = vendorFees;
        }

        boolean hasVendorInfo = !vendorNames.isEmpty() || !vendorPhones.isEmpty() || !vendorDayFees.isEmpty() || !vendorNightFees.isEmpty() || !vendorFees.isEmpty();
        if (hasVendorInfo) {
          if (vendorNames.size() != vendorPhones.size()
              || (!vendorDayFees.isEmpty() && vendorNames.size() != vendorDayFees.size())
              || (!vendorNightFees.isEmpty() && vendorNames.size() != vendorNightFees.size())) {
            String msg = "Mismatch in vendor count: " + vendorNames.size() + " vendor(s) and "
                + vendorPhones.size() + " phone number(s). Counts must be equal.";
            rowErrors.put("vendor", msg);
            rowErrors.put("vendorPhone", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendor", "Vendor", msg, vendorRaw));
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorPhone", "Vendor Phone No.s", msg, vendorPhoneRaw));
          } else {
            for (int vi = 0; vi < vendorPhones.size(); vi++) {
              String vp = vendorPhones.get(vi);
              String cleanVp = vp.replaceAll("[^0-9]", "");
              if (cleanVp.length() < 10) {
                String msg = "Vendor phone number '" + vp + "' must be at least 10 digits";
                rowErrors.put("vendorPhone", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorPhone", "Vendor Phone No.s", msg, vendorPhoneRaw));
                break;
              }
            }
            for (int vi = 0; vi < vendorDayFees.size(); vi++) {
              String vf = vendorDayFees.get(vi).replace(",", "").trim();
              if (vf.isBlank()) continue;
              try {
                int parsedFee = Integer.parseInt(vf);
                if (parsedFee < 0) {
                  throw new NumberFormatException();
                }
              } catch (Exception e) {
                String msg = "Vendor day fee '" + vendorDayFees.get(vi) + "' must be a valid non-negative number";
                rowErrors.put("vendorDayFee", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorDayFee", "Vendor Day Fee", msg, vendorDayFeeRaw));
                break;
              }
            }
            for (int vi = 0; vi < vendorNightFees.size(); vi++) {
              String vf = vendorNightFees.get(vi).replace(",", "").trim();
              if (vf.isBlank()) continue;
              try {
                int parsedFee = Integer.parseInt(vf);
                if (parsedFee < 0) {
                  throw new NumberFormatException();
                }
              } catch (Exception e) {
                String msg = "Vendor night fee '" + vendorNightFees.get(vi) + "' must be a valid non-negative number";
                rowErrors.put("vendorNightFee", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorNightFee", "Vendor Night Fee", msg, vendorNightFeeRaw));
                break;
              }
            }
            if (!rowErrors.containsKey("vendor") && !rowErrors.containsKey("vendorPhone") && !rowErrors.containsKey("vendorDayFee") && !rowErrors.containsKey("vendorNightFee")) {
              for (int vi = 0; vi < vendorNames.size(); vi++) {
                String vn = vendorNames.get(vi);
                String vp = vendorPhones.get(vi);
                Vendor matched = findMatchingVendor(vn, vp, existingVendorsForValidation);
                if (matched == null) {
                  Vendor dummy = new Vendor();
                  dummy.setName(vn);
                  dummy.setPhoneNum(normalizePhone(vp));
                  existingVendorsForValidation.add(dummy);
                }
              }
            }
          }
        }

        // 13. Vendor Agents
        List<String> agentNames = splitCommaSeparated(agentRaw);
        List<String> agentPhones = splitCommaSeparated(agentPhoneRaw);

        boolean hasAgentInfo = !agentNames.isEmpty() || !agentPhones.isEmpty();
        if (hasAgentInfo) {
          if (agentNames.size() != agentPhones.size()) {
            String msg = "Mismatch in vendor agent count: " + agentNames.size() + " agent(s) and "
                + agentPhones.size() + " phone number(s). Counts must be equal.";
            rowErrors.put("vendorAgents", msg);
            rowErrors.put("vendorAgentPhone", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgents", "Vendor Agents", msg, agentRaw));
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgentPhone", "Vendor Agent Phone No.s", msg, agentPhoneRaw));
          } else {
            for (int ai = 0; ai < agentPhones.size(); ai++) {
              String ap = agentPhones.get(ai);
              String cleanAp = ap.replaceAll("[^0-9]", "");
              if (cleanAp.length() < 10) {
                String msg = "Vendor agent phone number '" + ap + "' must be at least 10 digits";
                rowErrors.put("vendorAgentPhone", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgentPhone", "Vendor Agent Phone No.s", msg, agentPhoneRaw));
                break;
              }
            }
            if (!rowErrors.containsKey("vendorAgents") && !rowErrors.containsKey("vendorAgentPhone")) {
              if (vendorNames.isEmpty()) {
                for (int ai = 0; ai < agentNames.size(); ai++) {
                  String an = agentNames.get(ai);
                  String ap = agentPhones.get(ai);
                  Variable matched = findMatchingVariable(an, ap, existingVariablesForValidation);
                  if (matched == null) {
                    String msg = "Vendor is required for new vendor agent '" + an + "'";
                    rowErrors.put("vendorAgents", msg);
                    cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgents", "Vendor Agents", msg, agentRaw));
                    break;
                  }
                }
              } else if (vendorNames.size() > 1) {
                for (int ai = 0; ai < agentNames.size(); ai++) {
                  String an = agentNames.get(ai);
                  String ap = agentPhones.get(ai);
                  Variable matched = findMatchingVariable(an, ap, existingVariablesForValidation);
                  if (matched == null) {
                    String msg = "Cannot add new vendor agent '" + an + "' because multiple vendors are provided. Vendor agents can only be added when only one vendor is provided.";
                    rowErrors.put("vendorAgents", msg);
                    cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgents", "Vendor Agents", msg, agentRaw));
                    break;
                  }
                }
              }
            }
            if (!rowErrors.containsKey("vendorAgents") && !rowErrors.containsKey("vendorAgentPhone")) {
              for (int ai = 0; ai < agentNames.size(); ai++) {
                String an = agentNames.get(ai);
                String ap = agentPhones.get(ai);
                Variable matched = findMatchingVariable(an, ap, existingVariablesForValidation);
                if (matched == null) {
                  Vendor singleVendor = !existingVendorsForValidation.isEmpty() && vendorNames.size() == 1
                      ? findMatchingVendor(vendorNames.get(0), vendorPhones.get(0), existingVendorsForValidation)
                      : null;
                  Variable dummy = new Variable(null, an, normalizePhone(ap), singleVendor);
                  existingVariablesForValidation.add(dummy);
                }
              }
            }
          }
        }

        // 14. Freelancers
        List<String> flNames = splitCommaSeparated(flRaw);
        List<String> flPhones = splitCommaSeparated(flPhoneRaw);
        List<String> flFees = splitCommaSeparated(flFeeRaw);

        boolean hasFlInfo = !flNames.isEmpty() || !flPhones.isEmpty() || !flFees.isEmpty();
        if (hasFlInfo) {
          if (flNames.size() != flPhones.size() || flNames.size() != flFees.size()) {
            String msg = "Mismatch in freelancer count: " + flNames.size() + " freelancer(s), "
                + flPhones.size() + " phone number(s), and " + flFees.size() + " fee(s). Counts must be equal.";
            rowErrors.put("freelancers", msg);
            rowErrors.put("freelancersPhone", msg);
            rowErrors.put("freelancersFee", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancers", "Freelancers", msg, flRaw));
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersPhone", "Freelancers Phone No.s", msg, flPhoneRaw));
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersFee", "Freelancers Fee", msg, flFeeRaw));
          } else {
            for (int fi = 0; fi < flPhones.size(); fi++) {
              String fp = flPhones.get(fi);
              String cleanFp = fp.replaceAll("[^0-9]", "");
              if (cleanFp.length() < 10) {
                String msg = "Freelancer phone number '" + fp + "' must be at least 10 digits";
                rowErrors.put("freelancersPhone", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersPhone", "Freelancers Phone No.s", msg, flPhoneRaw));
                break;
              }
            }
            for (int fi = 0; fi < flFees.size(); fi++) {
              String ff = flFees.get(fi).replace(",", "").trim();
              try {
                int parsedFee = Integer.parseInt(ff);
                if (parsedFee < 0) {
                  throw new NumberFormatException();
                }
              } catch (Exception e) {
                String msg = "Freelancer fee '" + flFees.get(fi) + "' must be a valid non-negative number";
                rowErrors.put("freelancersFee", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersFee", "Freelancers Fee", msg, flFeeRaw));
                break;
              }
            }
            if (!rowErrors.containsKey("freelancers") && !rowErrors.containsKey("freelancersPhone") && !rowErrors.containsKey("freelancersFee")) {
              for (int fi = 0; fi < flNames.size(); fi++) {
                String fn = flNames.get(fi);
                String fp = flPhones.get(fi);
                Freelancer matched = findMatchingFreelancer(fn, fp, existingFreelancersForValidation);
                if (matched == null) {
                  Freelancer dummy = new Freelancer();
                  dummy.setName(fn);
                  dummy.setPhoneNum(normalizePhone(fp));
                  existingFreelancersForValidation.add(dummy);
                }
              }
            }
          }
        }

        // 15. Check Scheduled Date requirement when any auditor/vendor/freelancer is assigned
        boolean isScheduledDateMissing =
            scheduledDateCell == null
                || scheduledDateRaw.isBlank()
                || scheduledDateRaw.equalsIgnoreCase("null")
                || scheduledDateRaw.equalsIgnoreCase("n/a")
                || scheduledDateRaw.equalsIgnoreCase("-");

        boolean hasAnyAssignees = !vendorNames.isEmpty() || !agentNames.isEmpty() || !flNames.isEmpty();
        if (hasAnyAssignees && isScheduledDateMissing && !rowErrors.containsKey("scheduledDate")) {
          String msg = "Scheduled date is required when auditors (vendors, agents, or freelancers) are assigned.";
          rowErrors.put("scheduledDate", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "scheduledDate", "Scheduled Date", msg, scheduledDateRaw));
        }

        if (parsedFromDate != null && parsedFrom != null && parsedTo != null) {
          Optional<AuditScheduleOverlapHelper.ScheduleWindow> targetWindowOpt =
              AuditScheduleOverlapHelper.computeWindow(
                  parsedFromDate, parsedToDate, parsedFrom, parsedTo);
          if (targetWindowOpt.isPresent()) {
            AuditScheduleOverlapHelper.ScheduleWindow targetWindow = targetWindowOpt.get();
            List<InternalAuditor> rowEmps = new ArrayList<>();
            Object resolvedInternalTeamObj = rowData.get("internalTeam");
            if (resolvedInternalTeamObj != null) {
              for (String an : splitCommaSeparated(resolvedInternalTeamObj.toString())) {
                InternalAuditor matched = auditorByName.get(normalizeAuditorName(an));
                if (matched != null && matched.getId() != null) {
                  rowEmps.add(matched);
                }
              }
            }

            List<Variable> rowVars = new ArrayList<>();
            if (agentNames.size() == agentPhones.size()) {
              for (int ai = 0; ai < agentNames.size(); ai++) {
                Variable matched =
                    findMatchingVariable(
                        agentNames.get(ai),
                        agentPhones.get(ai),
                        existingVariablesForValidation);
                if (matched != null && matched.getId() != null) {
                  rowVars.add(matched);
                }
              }
            }

            List<Freelancer> rowFls = new ArrayList<>();
            if (flNames.size() == flPhones.size()) {
              for (int fi = 0; fi < flNames.size(); fi++) {
                Freelancer matched =
                    findMatchingFreelancer(
                        flNames.get(fi),
                        flPhones.get(fi),
                        existingFreelancersForValidation);
                if (matched != null && matched.getId() != null) {
                  rowFls.add(matched);
                }
              }
            }

            Long syntheticAuditId = -1L - dataRowIndex;
            AuditScheduleOverlapHelper.recordCellConflictErrors(
                overlapIndex,
                null,
                targetWindow,
                rowEmps,
                rowVars,
                rowFls,
                dataRowIndex,
                displayRowNum,
                rowErrors,
                cellErrors);
            overlapIndex.addAll(syntheticAuditId, targetWindow, rowEmps, rowVars, rowFls);
          }
        }
      }

      rowData.put("_hasError", !rowErrors.isEmpty());
      rowData.put("_errors", rowErrors);
      rowData.put("_modifications", rowModifications);
      rows.add(rowData);
      dataRowIndex++;
    }

    int totalErrors = fileErrors.size() + cellErrors.size();
    boolean isValid = totalErrors == 0;

    return new AuditsValidationResponse(
        isValid,
        rows.size(),
        totalErrors,
        fileErrors,
        cellErrors,
        modifications,
        rows,
        columns);
  }

  @Transactional(rollbackFor = Exception.class)
  public Map<String, Object> importAudits(
      MultipartFile auditsFile, Map<String, MultipartFile> piDocFiles) throws IOException {
    return importAudits(auditsFile, piDocFiles, Collections.emptyMap(), Collections.emptyMap(), null);
  }

  @Transactional(rollbackFor = Exception.class)
  public Map<String, Object> importAudits(
      MultipartFile auditsFile,
      Map<String, MultipartFile> piDocFiles,
      Map<Integer, String> cityOverrides)
      throws IOException {
    return importAudits(auditsFile, piDocFiles, cityOverrides, Collections.emptyMap(), null);
  }

  @Transactional(rollbackFor = Exception.class)
  public Map<String, Object> importAudits(
      MultipartFile auditsFile,
      Map<String, MultipartFile> piDocFiles,
      Map<Integer, String> cityOverrides,
      Map<Integer, String> auditorOverrides,
      MultipartFile commonPiDoc)
      throws IOException {
    if (auditsFile == null || auditsFile.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audits file is required");
    }

    AuditsValidationResponse validation =
        validateAuditsFile(auditsFile, null, null, null, null, cityOverrides, auditorOverrides);
    if (!validation.valid()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot import audits file because it contains "
              + validation.errorCount()
              + " error(s). Please review and correct the file.");
    }

    String commonPiDocUrl = null;
    if (commonPiDoc != null && !commonPiDoc.isEmpty()) {
      commonPiDocUrl = storageService.upload(commonPiDoc, "invoices");
    }

    String currentUserEmail = SecurityUtils.getCurrentUserEmail().orElse(null);
    ProjectManager currentPm =
        currentUserEmail != null
            ? projectMgrRepo.findByEmailIgnoreCase(currentUserEmail).orElse(null)
            : null;
    boolean isCurrentPmRetail = currentPm != null && !Boolean.TRUE.equals(currentPm.getIsOyo());

    if (SecurityUtils.isCurrentUserPm() && validation.rows() != null) {
      Set<String> missingPiDocs = new LinkedHashSet<>();
      for (Map<String, Object> rowMap : validation.rows()) {
        Object piNumObj = rowMap.get("proformaNum");
        if (piNumObj == null) continue;
        String rawPiNum = String.valueOf(piNumObj).trim();
        String normalized = normalizeInvoiceNumber(rawPiNum);
        if (normalized.isEmpty()) continue;

        boolean hasExisting = Boolean.TRUE.equals(rowMap.get("hasPiDocument"));
        if (!hasExisting) {
          boolean provided =
              (commonPiDocUrl != null)
                  || (piDocFiles != null
                      && piDocFiles.containsKey(normalized)
                      && piDocFiles.get(normalized) != null
                      && !piDocFiles.get(normalized).isEmpty());
          if (!provided) {
            missingPiDocs.add(rawPiNum);
          }
        }
      }
      if (!missingPiDocs.isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Uploading PI documents is mandatory for proforma invoices without existing documents in storage: "
                + String.join(", ", missingPiDocs));
      }
    }

    Workbook workbook = WorkbookFactory.create(auditsFile.getInputStream());
    Sheet sheet = workbook.getSheetAt(0);
    Row headerRow = sheet.getRow(0);
    ColumnMapping mapping = ColumnMapping.fromHeaderRow(headerRow, ssDataFormatter);

    List<InternalAuditor> allAuditors = internalAuditorRepo.findAll();
    Map<String, InternalAuditor> auditorByName = new HashMap<>();
    Map<String, List<InternalAuditor>> auditorsByFirstName = new HashMap<>();
    for (InternalAuditor auditor : allAuditors) {
      if (auditor.getName() != null && !auditor.getName().isBlank()) {
        auditorByName.putIfAbsent(normalizeAuditorName(auditor.getName()), auditor);
        String fName = extractFirstName(auditor.getName());
        if (!fName.isEmpty()) {
          List<InternalAuditor> list = auditorsByFirstName.computeIfAbsent(fName, k -> new ArrayList<>());
          if (list.stream().noneMatch(a -> a.getName().equalsIgnoreCase(auditor.getName()))) {
            list.add(auditor);
          }
        }
      }
    }
    List<City> allCities = cityRepo.findAll();
    List<Vendor> existingVendors = new ArrayList<>(vendorRepo.findAll());
    List<Variable> existingVariables = new ArrayList<>(variableRepo.findAll());
    List<Freelancer> existingFreelancers = new ArrayList<>(freelancerRepo.findAll());

    Map<String, ProformaInvoice> proformaMap = new HashMap<>();
    Map<String, Client> clientMap = new HashMap<>();

    List<Store> storesToSave = new ArrayList<>();
    List<Address> addressesToSave = new ArrayList<>();
    List<Hotel> hotelsToSave = new ArrayList<>();
    List<Audit> auditsToSave = new ArrayList<>();
    List<List<InternalAuditor>> auditorsPerRow = new ArrayList<>();
    List<List<ResolvedVendorAssignment>> vendorsPerRow = new ArrayList<>();
    List<List<Variable>> variablesPerRow = new ArrayList<>();
    List<List<ResolvedFreelancerAssignment>> freelancersPerRow = new ArrayList<>();

    if (mapping.isOyo) {
      for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
        Row row = sheet.getRow(rowNum);
        if (row == null || isRowEmpty(row)) {
          continue;
        }

        String proformaNum =
            mapping.proformaNumCol != -1 ? getString(row.getCell(mapping.proformaNumCol)) : null;
        if (proformaNum == null || proformaNum.isBlank()) {
          proformaNum = "OYO-AUDITS-" + LocalDate.now().toString().replace("-", "");
        }
        String normalizedPiNum = normalizeInvoiceNumber(proformaNum);

        Cell amtCell =
            mapping.proformaAmountCol != -1 ? row.getCell(mapping.proformaAmountCol) : null;
        Integer proformaAmount = null;
        if (amtCell != null) {
          try {
            String amtStr =
                ssDataFormatter.formatCellValue(amtCell).trim().replaceAll("[^0-9]", "");
            if (!amtStr.isEmpty()) {
              proformaAmount = Integer.parseInt(amtStr);
            }
          } catch (Exception ignored) {
          }
        }

        ProformaInvoice proforma = proformaMap.get(normalizedPiNum);
        if (proforma == null) {
          Optional<ProformaInvoice> existing = repo.findByNumber(normalizedPiNum);
          if (existing.isPresent()) {
            proforma = existing.get();
            if (!isOyoProforma(proforma)) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "PI number '"
                      + proformaNum
                      + "' is already used by a retail project manager/client. Oyo PI numbers cannot be the same as retail PI numbers.");
            }
            if (proforma.getInvoiceDocumentUrl() == null || proforma.getInvoiceDocumentUrl().isBlank()) {
              if (piDocFiles != null && piDocFiles.containsKey(normalizedPiNum) && piDocFiles.get(normalizedPiNum) != null && !piDocFiles.get(normalizedPiNum).isEmpty()) {
                String url = storageService.upload(piDocFiles.get(normalizedPiNum), "invoices");
                proforma.setInvoiceDocumentUrl(url);
                proforma = repo.save(proforma);
              } else if (commonPiDocUrl != null) {
                proforma.setInvoiceDocumentUrl(commonPiDocUrl);
                proforma = repo.save(proforma);
              }
            }
          } else {
            ProformaInvoice newPi = new ProformaInvoice();
            newPi.setNumber(normalizedPiNum);
            newPi.setAmount(proformaAmount != null ? proformaAmount : 0);
            newPi.setGst(
                proformaAmount != null ? (int) Math.round(proformaAmount * 0.18) : 0);
            newPi.setCreationDate(LocalDate.now());
            if (SecurityUtils.isCurrentUserPm()) {
              SecurityUtils.getCurrentUserEmail()
                  .flatMap(projectMgrRepo::findByEmailIgnoreCase)
                  .ifPresent(newPi::setProjectManager);
            } else {
              findOyoPm().ifPresent(newPi::setProjectManager);
            }
            if (piDocFiles != null && piDocFiles.containsKey(normalizedPiNum) && piDocFiles.get(normalizedPiNum) != null && !piDocFiles.get(normalizedPiNum).isEmpty()) {
              String url = storageService.upload(piDocFiles.get(normalizedPiNum), "invoices");
              newPi.setInvoiceDocumentUrl(url);
            } else if (commonPiDocUrl != null) {
              newPi.setInvoiceDocumentUrl(commonPiDocUrl);
            }
            proforma = repo.save(newPi);
          }
          proformaMap.put(normalizedPiNum, proforma);
        }

        ParsedAuditRow parsedRow =
            processOyoRow(
                row,
                mapping,
                allAuditors,
                auditorByName,
                auditorsByFirstName,
                allCities,
                existingVendors,
                existingVariables,
                existingFreelancers,
                cityOverrides,
                auditorOverrides);
        Hotel hotel = parsedRow.hotel();
        if (hotel != null && hotel.getAddress() != null) {
          addressesToSave.add(hotel.getAddress());
        }
        if (hotel != null) {
          hotelsToSave.add(hotel);
        }

        Audit audit = new Audit();
        audit.setHotel(hotel);
        audit.setProforma(proforma);
        audit.setCreatedAt(LocalDate.now());
        audit.setStockQty(parsedRow.stockQty());
        audit.setStockValue(null);
        audit.setIsMetro(parsedRow.isMetro());
        audit.setNote(parsedRow.note());
        boolean hasAnyAssigned =
            (parsedRow.internalAuditors() != null && !parsedRow.internalAuditors().isEmpty())
                || (parsedRow.vendors() != null && !parsedRow.vendors().isEmpty())
                || (parsedRow.variables() != null && !parsedRow.variables().isEmpty())
                || (parsedRow.freelancers() != null && !parsedRow.freelancers().isEmpty());
        if (hasAnyAssigned) {
          audit.setAssignedAt(LocalDateTime.now());
        }
        auditsToSave.add(audit);
        auditorsPerRow.add(
            parsedRow.internalAuditors() != null ? parsedRow.internalAuditors() : List.of());
        vendorsPerRow.add(parsedRow.vendors() != null ? parsedRow.vendors() : List.of());
        variablesPerRow.add(parsedRow.variables() != null ? parsedRow.variables() : List.of());
        freelancersPerRow.add(
            parsedRow.freelancers() != null ? parsedRow.freelancers() : List.of());
      }
    } else {
      boolean isPmUser = SecurityUtils.isCurrentUserPm();
      Map<Long, Boolean> managedByCurrentPmCache = new HashMap<>();
      Map<Long, List<ProjectManager>> otherManagingPmsCache = new HashMap<>();
      Map<String, Long> piClientIdInImport = new HashMap<>();
      for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
        Row row = sheet.getRow(rowNum);
        if (row == null || isRowEmpty(row)) {
          continue;
        }

        String brandName =
            mapping.brandCol != -1 ? getString(row.getCell(mapping.brandCol)) : null;
        String excelClientName =
            mapping.clientCol != -1 ? getString(row.getCell(mapping.clientCol)) : null;
        BrandResolutionResult brandRes =
            resolveRetailBrandForImport(
                brandName,
                excelClientName,
                currentPm,
                isPmUser,
                managedByCurrentPmCache,
                otherManagingPmsCache);
        if (brandRes.errorMessage() != null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, brandRes.errorMessage() + " (row " + (rowNum + 1) + ")");
        }
        Brand resolvedBrand = brandRes.brand();

        Client client = resolvedBrand.getClient();
        if (client == null) {
          if (excelClientName != null && !excelClientName.isBlank()) {
            client = clientRepo.findByNameIgnoreCase(excelClientName.trim()).orElse(null);
          }
        }
        if (client == null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Brand '"
                  + (brandName != null ? brandName.trim() : "")
                  + "' is not associated with any client (row "
                  + (rowNum + 1)
                  + ").");
        }

        String proformaNum =
            mapping.proformaNumCol != -1 ? getString(row.getCell(mapping.proformaNumCol)) : null;
        if (proformaNum == null || proformaNum.isBlank()) {
          proformaNum = "PI-" + System.currentTimeMillis();
        }
        String normalizedPiNum = normalizeInvoiceNumber(proformaNum);

        Cell amtCell =
            mapping.proformaAmountCol != -1 ? row.getCell(mapping.proformaAmountCol) : null;
        Integer proformaAmount = null;
        if (amtCell != null) {
          try {
            String amtStr =
                ssDataFormatter.formatCellValue(amtCell).trim().replaceAll("[^0-9]", "");
            if (!amtStr.isEmpty()) {
              proformaAmount = Integer.parseInt(amtStr);
            }
          } catch (Exception ignored) {
          }
        }

        Long existingClientIdForPi = piClientIdInImport.get(normalizedPiNum);
        if (existingClientIdForPi != null && !existingClientIdForPi.equals(client.getId())) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "PI number '"
                  + proformaNum
                  + "' cannot be associated with multiple clients. A PI can only belong to a single client.");
        }
        piClientIdInImport.put(normalizedPiNum, client.getId());

        ProformaInvoice proforma = proformaMap.get(normalizedPiNum);
        if (proforma == null) {
          Optional<ProformaInvoice> existing = repo.findByNumber(normalizedPiNum);
          if (existing.isPresent()) {
            proforma = existing.get();
            if (isOyoProforma(proforma)) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "PI number '"
                      + proformaNum
                      + "' is an Oyo PI number. Retail PI numbers cannot be the same as Oyo PI numbers.");
            }
            if (SecurityUtils.isCurrentUserPm()) {
              if (currentPm != null
                  && !Boolean.TRUE.equals(currentPm.getIsOyo())
                  && proforma.getProjectManager() != null
                  && !proforma.getProjectManager().getId().equals(currentPm.getId())) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "PI number '"
                        + proformaNum
                        + "' belongs to another project manager ("
                        + proforma.getProjectManager().getName()
                        + "). Retail project managers cannot share a PI.");
              }
            }
            List<Client> piClients = auditRepo.findClientsByProforma(proforma);
            if (!piClients.isEmpty() && !piClients.get(0).getId().equals(client.getId())) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "PI number '"
                      + proformaNum
                      + "' is already associated with client '"
                      + piClients.get(0).getName()
                      + "'. A PI can only belong to a single client.");
            }
            if (proforma.getProjectManager() != null && client.getId() != null) {
              List<ProjectManager> otherPms =
                  clientRepo.findOtherManagingPmsForClient(
                      client.getId(), proforma.getProjectManager().getId());
              if (!otherPms.isEmpty()) {
                ProjectManager otherPm = otherPms.get(0);
                String otherName =
                    otherPm.getName() != null && !otherPm.getName().isBlank()
                        ? otherPm.getName()
                        : otherPm.getEmail();
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Client '"
                        + client.getName()
                        + "' is already managed by another project manager ("
                        + otherName
                        + "). Two PMs cannot manage retail audits for the same client.");
              }
            }
            if (proforma.getInvoiceDocumentUrl() == null || proforma.getInvoiceDocumentUrl().isBlank()) {
              if (piDocFiles != null && piDocFiles.containsKey(normalizedPiNum) && piDocFiles.get(normalizedPiNum) != null && !piDocFiles.get(normalizedPiNum).isEmpty()) {
                String url = storageService.upload(piDocFiles.get(normalizedPiNum), "invoices");
                proforma.setInvoiceDocumentUrl(url);
                proforma = repo.save(proforma);
              } else if (commonPiDocUrl != null) {
                proforma.setInvoiceDocumentUrl(commonPiDocUrl);
                proforma = repo.save(proforma);
              }
            }
          } else {
            ProformaInvoice newPi = new ProformaInvoice();
            newPi.setNumber(normalizedPiNum);
            newPi.setAmount(proformaAmount != null ? proformaAmount : 0);
            newPi.setGst(
                proformaAmount != null ? (int) Math.round(proformaAmount * 0.18) : 0);
            newPi.setCreationDate(LocalDate.now());
            if (SecurityUtils.isCurrentUserPm()) {
              SecurityUtils.getCurrentUserEmail()
                  .flatMap(projectMgrRepo::findByEmailIgnoreCase)
                  .ifPresent(newPi::setProjectManager);
            }
            if (piDocFiles != null && piDocFiles.containsKey(normalizedPiNum) && piDocFiles.get(normalizedPiNum) != null && !piDocFiles.get(normalizedPiNum).isEmpty()) {
              String url = storageService.upload(piDocFiles.get(normalizedPiNum), "invoices");
              newPi.setInvoiceDocumentUrl(url);
            } else if (commonPiDocUrl != null) {
              newPi.setInvoiceDocumentUrl(commonPiDocUrl);
            }
            proforma = repo.save(newPi);
          }
          proformaMap.put(normalizedPiNum, proforma);
        }

        ParsedAuditRow parsedRow =
            processStandardRow(
                row,
                mapping,
                client,
                allAuditors,
                auditorByName,
                auditorsByFirstName,
                allCities,
                existingVendors,
                existingVariables,
                existingFreelancers,
                cityOverrides,
                auditorOverrides);
        Store store = parsedRow.store();
        storesToSave.add(store);

        Audit audit = new Audit();
        audit.setStore(store);
        audit.setCommercial(
            store != null && store.getBrand() != null
                ? store.getBrand().getCurrentCommercial()
                : null);
        audit.setProforma(proforma);
        audit.setCreatedAt(LocalDate.now());
        audit.setStockQty(parsedRow.stockQty());
        audit.setStockValue(parsedRow.stockValue());
        audit.setIsMetro(parsedRow.isMetro());
        audit.setNote(parsedRow.note());
        audit.setTimeFrom(parsedRow.timeFrom());
        audit.setTimeTo(parsedRow.timeTo());
        if (parsedRow.scheduledDate() != null) {
          audit.setScheduledDate(parsedRow.scheduledDate());
        }
        if (parsedRow.endDate() != null) {
          audit.setEndDate(parsedRow.endDate());
        }
        boolean hasAnyAssigned =
            (parsedRow.internalAuditors() != null && !parsedRow.internalAuditors().isEmpty())
                || (parsedRow.vendors() != null && !parsedRow.vendors().isEmpty())
                || (parsedRow.variables() != null && !parsedRow.variables().isEmpty())
                || (parsedRow.freelancers() != null && !parsedRow.freelancers().isEmpty());
        if (hasAnyAssigned) {
          audit.setAssignedAt(LocalDateTime.now());
        }
        auditsToSave.add(audit);
        auditorsPerRow.add(
            parsedRow.internalAuditors() != null ? parsedRow.internalAuditors() : List.of());
        vendorsPerRow.add(parsedRow.vendors() != null ? parsedRow.vendors() : List.of());
        variablesPerRow.add(parsedRow.variables() != null ? parsedRow.variables() : List.of());
        freelancersPerRow.add(
            parsedRow.freelancers() != null ? parsedRow.freelancers() : List.of());
      }
    }

    AuditScheduleOverlapHelper.AssignmentIndex importOverlapIndex =
        AuditScheduleOverlapHelper.AssignmentIndex.load(
            assignedEmpRepo, assignedAgentRepo, assignedFreelancerRepo, Set.of());
    for (int i = 0; i < auditsToSave.size(); i++) {
      Audit audit = auditsToSave.get(i);
      List<InternalAuditor> rowEmps = auditorsPerRow.get(i);
      List<Variable> rowVars = variablesPerRow.get(i);
      List<Freelancer> rowFls =
          freelancersPerRow.get(i).stream()
              .map(ResolvedFreelancerAssignment::freelancer)
              .filter(Objects::nonNull)
              .toList();
      final int rowIdx = i;
      AuditScheduleOverlapHelper.fromAudit(audit)
          .ifPresent(
              targetWindow -> {
                AuditScheduleOverlapHelper.findFirstConflict(
                        importOverlapIndex, targetWindow, Set.of(), rowEmps, rowVars, rowFls)
                    .ifPresent(
                        msg -> {
                          throw new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
                        });
                importOverlapIndex.addAll(-1L - rowIdx, targetWindow, rowEmps, rowVars, rowFls);
              });
    }

    if (!storesToSave.isEmpty()) {
      storeRepo.saveAll(storesToSave);
    }
    if (!addressesToSave.isEmpty()) {
      addressRepo.saveAll(addressesToSave);
    }
    if (!hotelsToSave.isEmpty()) {
      hotelRepo.saveAll(hotelsToSave);
    }
    List<Audit> savedAudits = auditRepo.saveAll(auditsToSave);

    List<AssignedEmployee> assignedEmployeesToSave = new ArrayList<>();
    List<AssignedAgent> assignedVariablesToSave = new ArrayList<>();
    List<AssignedFreelancer> assignedFreelancersToSave = new ArrayList<>();

    for (int i = 0; i < savedAudits.size(); i++) {
      Audit audit = savedAudits.get(i);
      List<InternalAuditor> auditors = auditorsPerRow.get(i);
      Set<Long> seenAuditorIds = new HashSet<>();
      for (InternalAuditor auditor : auditors) {
        if (auditor != null && (auditor.getId() == null || seenAuditorIds.add(auditor.getId()))) {
          AssignedEmployee ae = new AssignedEmployee();
          ae.setAudit(audit);
          ae.setEmployee(auditor);
          assignedEmployeesToSave.add(ae);
        }
      }
      for (Variable variable : variablesPerRow.get(i)) {
        AssignedAgent av = new AssignedAgent();
        av.setAudit(audit);
        av.setVariable(variable);
        assignedVariablesToSave.add(av);
      }
      for (ResolvedFreelancerAssignment rfa : freelancersPerRow.get(i)) {
        AssignedFreelancer af = new AssignedFreelancer();
        af.setAudit(audit);
        af.setFreelancer(rfa.freelancer());
        af.setFee(rfa.fee());
        assignedFreelancersToSave.add(af);
      }
    }
    if (!assignedEmployeesToSave.isEmpty()) {
      assignedEmpRepo.saveAll(assignedEmployeesToSave);
    }
    if (!assignedVariablesToSave.isEmpty()) {
      assignedAgentRepo.saveAll(assignedVariablesToSave);
    }
    if (!assignedFreelancersToSave.isEmpty()) {
      assignedFreelancerRepo.saveAll(assignedFreelancersToSave);
    }

    log.info(
        "Imported {} audits across {} proforma invoice(s)",
        savedAudits.size(),
        proformaMap.size());

    return Map.of(
        "importedAuditsCount", savedAudits.size(),
        "proformasCount", proformaMap.size(),
        "message",
        "Successfully imported "
            + savedAudits.size()
            + " audit(s) across "
            + proformaMap.size()
            + " proforma invoice(s)");
  }

  private record BrandResolutionResult(Brand brand, String errorMessage) {}

  private BrandResolutionResult resolveRetailBrandForImport(
      String brandName,
      String excelClientName,
      ProjectManager currentPm,
      boolean isPmUser,
      Map<Long, Boolean> managedByCurrentPmCache,
      Map<Long, List<ProjectManager>> otherManagingPmsCache) {
    if (brandName == null || brandName.isBlank()) {
      return new BrandResolutionResult(null, "Brand is required");
    }
    String trimmedBrand = brandName.trim();
    List<Brand> matchedBrands = brandRepo.findByNameIgnoreCase(trimmedBrand);
    if (matchedBrands.isEmpty()) {
      return new BrandResolutionResult(
          null,
          "Brand '"
              + trimmedBrand
              + "' does not exist. Please create it under your client in the Client Directory first.");
    }

    List<Brand> candidates = matchedBrands;
    if (isPmUser) {
      String pmEmail = currentPm != null ? currentPm.getEmail() : "";
      if (pmEmail == null || pmEmail.isBlank()) {
        candidates = List.of();
      } else {
        candidates =
            matchedBrands.stream()
                .filter(
                    b ->
                        b.getClient() != null
                            && b.getClient().getId() != null
                            && managedByCurrentPmCache.computeIfAbsent(
                                b.getClient().getId(),
                                cid -> clientRepo.isClientManagedOrCreatedByPm(cid, pmEmail)))
                .toList();
      }
      if (candidates.isEmpty()) {
        return new BrandResolutionResult(
            null,
            "Brand '"
                + trimmedBrand
                + "' does not belong to any client managed by you. You can only mention brands of clients managed by you.");
      }
    }

    Brand resolved = null;
    if (excelClientName != null && !excelClientName.isBlank()) {
      String trimmedExcelClient = excelClientName.trim();
      resolved =
          candidates.stream()
              .filter(
                  b ->
                      b.getClient() != null
                          && b.getClient().getName() != null
                          && b.getClient().getName().trim().equalsIgnoreCase(trimmedExcelClient))
              .findFirst()
              .orElse(null);
      if (resolved == null) {
        if (isPmUser) {
          return new BrandResolutionResult(
              null,
              "Brand '"
                  + trimmedBrand
                  + "' does not belong to client '"
                  + trimmedExcelClient
                  + "' managed by you.");
        }
        resolved = candidates.get(0);
      }
    } else {
      resolved = candidates.get(0);
    }

    if (isPmUser
        && currentPm != null
        && resolved.getClient() != null
        && resolved.getClient().getId() != null) {
      Long clientId = resolved.getClient().getId();
      List<ProjectManager> otherPms =
          otherManagingPmsCache.computeIfAbsent(
              clientId, cid -> clientRepo.findOtherManagingPmsForClient(cid, currentPm.getId()));
      if (!otherPms.isEmpty()) {
        ProjectManager otherPm = otherPms.get(0);
        String otherName =
            otherPm.getName() != null && !otherPm.getName().isBlank()
                ? otherPm.getName()
                : otherPm.getEmail();
        return new BrandResolutionResult(
            null,
            "Client '"
                + resolved.getClient().getName()
                + "' is already managed by another project manager ("
                + otherName
                + "). Two PMs cannot manage retail audits for the same client.");
      }
    }

    return new BrandResolutionResult(resolved, null);
  }

  public static String normalizeInvoiceNumber(String raw) {
    if (raw == null) {
      return null;
    }
    return raw.toUpperCase().replaceAll("[^A-Z0-9]", "");
  }

  private void validateRequiredHeaders(ColumnMapping mapping) {
    if (mapping.isOyo) {
      List<String> missingCols = new ArrayList<>();
      if (mapping.proformaNumCol == -1) missingCols.add("PI No.*");
      if (mapping.storeCodeCol == -1) missingCols.add("Code*");
      if (mapping.storeCol == -1) missingCols.add("Oyo Name*");
      if (mapping.cityCol == -1) missingCols.add("City*");
      if (mapping.metroCol == -1) missingCols.add("Metro/Non-Metro*");
      if (mapping.hubCol == -1) missingCols.add("Hub*");
      if (mapping.addressCol == -1) missingCols.add("Address*");

      if (!missingCols.isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Missing required column(s) in audits file: " + String.join(", ", missingCols));
      }
      return;
    }
    List<String> missingCols = new ArrayList<>();
    if (mapping.storeTypeCol == -1) missingCols.add("Type (Store, Distributor, Warehouse)*");
    if (mapping.brandCol == -1) missingCols.add("Brand*");
    if (mapping.cityCol == -1) missingCols.add("City*");
    if (mapping.metroCol == -1) missingCols.add("Metro/Non-Metro*");
    if (mapping.gstinCol == -1) missingCols.add("GSTIN*");
    if (mapping.shiftCol == -1) missingCols.add("Shift*");

    if (!missingCols.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Missing required column(s) in audits file: " + String.join(", ", missingCols));
    }
  }

  private ParsedAuditRow processStandardRow(
      Row row,
      ColumnMapping mapping,
      Client client,
      List<InternalAuditor> allAuditors,
      Map<String, InternalAuditor> auditorByName,
      Map<String, List<InternalAuditor>> auditorsByFirstName,
      List<City> allCities,
      List<Vendor> existingVendors,
      List<Variable> existingVariables,
      List<Freelancer> existingFreelancers,
      Map<Integer, String> cityOverrides,
      Map<Integer, String> auditorOverrides) {
    int rowNum = row.getRowNum();

    String storeName = mapping.storeCol != -1 ? getString(row.getCell(mapping.storeCol)) : null;
    String storeCode = mapping.storeCodeCol != -1 ? getString(row.getCell(mapping.storeCodeCol)) : null;
    String address = mapping.addressCol != -1 ? getString(row.getCell(mapping.addressCol)) : null;

    boolean hasParty = storeName != null && !storeName.isBlank();
    boolean hasCode = storeCode != null && !storeCode.isBlank();
    boolean hasAddr = address != null && !address.isBlank();
    if (!hasParty && !hasCode && !hasAddr) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "At least one of party name, store code, or address must be provided at row "
              + (rowNum + 1)
              + ".");
    }

    String phone = mapping.phoneCol != -1 ? getString(row.getCell(mapping.phoneCol)) : null;

    String email = mapping.emailCol != -1 ? getString(row.getCell(mapping.emailCol)) : null;

    String storeTypeStr = getString(row.getCell(mapping.storeTypeCol));
    if (storeTypeStr == null || storeTypeStr.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Store type is required at row " + (rowNum + 1));
    }
    StoreType storeType = StoreService.parseStoreType(storeTypeStr);
    if (storeType == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Invalid store type '"
              + storeTypeStr.trim()
              + "' at row "
              + (rowNum + 1)
              + ". Must be one of: Store, Distributor, or Warehouse.");
    }

    String stockistTypeStr =
        mapping.stockistTypeCol != -1 ? getString(row.getCell(mapping.stockistTypeCol)) : null;
    StockistType stockistType = null;
    if (stockistTypeStr != null && !stockistTypeStr.isBlank()) {
      if (storeType != StoreType.DISTRIBUTOR) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Sub/Super-stockist can only be provided when Type is Distributor at row "
                + (rowNum + 1));
      }
      String normalizedStockist =
          stockistTypeStr.trim().toUpperCase().replace("-", "_").replace(" ", "_");
      if ("SUPER_STOCKIST".equals(normalizedStockist)) {
        stockistType = StockistType.SUPER_STOCKIST;
      } else if ("SUB_STOCKIST".equals(normalizedStockist)) {
        stockistType = StockistType.SUB_STOCKIST;
      } else {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Stockist type should be one of super stockist or sub stockist at row " + (rowNum + 1));
      }
    }

    String shiftStr = getString(row.getCell(mapping.shiftCol));
    if (shiftStr == null || shiftStr.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Shift is required at row " + (rowNum + 1));
    }
    Shift shift;
    if ("Day shift".equalsIgnoreCase(shiftStr)
        || "DAY_SHIFT".equalsIgnoreCase(shiftStr)
        || "Day".equalsIgnoreCase(shiftStr)) {
      shift = Shift.DAY_SHIFT;
    } else if ("Night shift".equalsIgnoreCase(shiftStr)
        || "NIGHT_SHIFT".equalsIgnoreCase(shiftStr)
        || "Night".equalsIgnoreCase(shiftStr)) {
      shift = Shift.NIGHT_SHIFT;
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Shift should be one of day shift or night shift at row " + (rowNum + 1));
    }

    String cityName = getString(row.getCell(mapping.cityCol));
    int displayRowNum = rowNum + 1;
    if (cityOverrides != null && cityOverrides.containsKey(displayRowNum)) {
      cityName = cityOverrides.get(displayRowNum);
    }
    if (cityName == null || cityName.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "City is required at row " + displayRowNum);
    }
    String trimmedCity = cityName.trim();
    String historicalSub = CityFuzzySearchService.resolveHistoricalName(trimmedCity);
    String lookupCity = historicalSub != null ? historicalSub : trimmedCity;

    City city =
        cityRepo
            .findFirstByNameIgnoreCase(lookupCity)
            .or(
                () ->
                    allCities.stream()
                        .filter(c -> c.getName().equalsIgnoreCase(lookupCity))
                        .findFirst())
            .or(() -> cityFuzzySearchService.findCloseCityMatch(lookupCity, allCities))
            .orElseThrow(
                () -> {
                  List<String> suggestions = cityFuzzySearchService.suggestCities(lookupCity);
                  String msg = cityFuzzySearchService.formatInvalidCityMessage(lookupCity, suggestions);
                  return new ResponseStatusException(
                      HttpStatus.BAD_REQUEST,
                      msg + " at row " + (rowNum + 1) + ".");
                });

    String brandName = getString(row.getCell(mapping.brandCol));
    if (brandName == null || brandName.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Brand is required at row " + (rowNum + 1));
    }
    String trimmedBrand = brandName.trim();
    List<Brand> matchedBrands = brandRepo.findByNameIgnoreCase(trimmedBrand);
    if (matchedBrands.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Brand '"
              + trimmedBrand
              + "' does not exist. Please create it under your client in the Client Directory first (row "
              + (rowNum + 1)
              + ").");
    }
    Brand brand =
        matchedBrands.stream()
            .filter(b -> b.getClient() != null && b.getClient().getId().equals(client.getId()))
            .findFirst()
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Brand '"
                            + trimmedBrand
                            + "' does not belong to client '"
                            + client.getName()
                            + "' (row "
                            + (rowNum + 1)
                            + ")."));

    Integer soh =
        mapping.sohCol != -1
            ? parseOptionalInteger(row.getCell(mapping.sohCol), "SOH", rowNum)
            : null;
    Integer stockValue =
        mapping.stockValueCol != -1
            ? parseOptionalInteger(row.getCell(mapping.stockValueCol), "Stock value", rowNum)
            : null;

    if (ClientBillingService.isBrandPerPieceOrSlabWithPerPiece(brand)) {
      if (soh == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "SOH is mandatory at row " + (rowNum + 1) + " for brand '" + brand.getName() + "' because its commercial pricing is per-piece / slab with per-piece.");
      }
      if (stockValue == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Stock value is mandatory at row " + (rowNum + 1) + " for brand '" + brand.getName() + "' because its commercial pricing is per-piece / slab with per-piece.");
      }
    }

    String gstinRaw = mapping.gstinCol != -1 ? getString(row.getCell(mapping.gstinCol)) : null;
    if (gstinRaw == null || gstinRaw.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "GSTIN is required at row " + (rowNum + 1));
    }

    Store store = new Store();
    store.setName(storeName != null && !storeName.isBlank() ? storeName.trim() : null);
    store.setCode(storeCode != null && !storeCode.isBlank() ? storeCode.trim() : null);
    store.setPhoneNum(phone != null && !phone.isBlank() ? phone.trim() : null);
    store.setEmail(email != null && !email.isBlank() ? email.trim() : null);
    store.setGstin(gstinRaw.trim().toUpperCase(Locale.ROOT));
    store.setStockistType(stockistType);
    store.setStoreType(storeType);
    store.setShift(shift);
    store.setAddress(address != null && !address.isBlank() ? address.trim() : null);
    store.setCity(city);
    store.setBrand(brand);
    LocalDate fromDate =
        mapping.fromDateCol != -1
            ? parseLocalDate(row.getCell(mapping.fromDateCol), "From date", rowNum)
            : mapping.scheduledDateCol != -1
                ? parseLocalDate(row.getCell(mapping.scheduledDateCol), "From date", rowNum)
                : null;
    LocalDate toDate =
        mapping.toDateCol != -1
            ? parseLocalDate(row.getCell(mapping.toDateCol), "To date", rowNum)
            : null;

    if (mapping.proformaNumCol != -1) {
      if (fromDate == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "From date is required at row " + (rowNum + 1) + ".");
      }
    } else {
      if (fromDate == null && toDate != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "To date cannot be provided without From date at row " + (rowNum + 1) + ".");
      }
    }
    if (toDate == null) {
      toDate = fromDate;
    }
    if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "To date cannot be earlier than From date at row " + (rowNum + 1) + ".");
    }

    LocalDate scheduledDate = fromDate;

    LocalTime fromTime =
        mapping.fromTimeCol != -1
            ? parseOptionalLocalTime(row.getCell(mapping.fromTimeCol), "From time", rowNum)
            : null;
    LocalTime toTime =
        mapping.toTimeCol != -1
            ? parseOptionalLocalTime(row.getCell(mapping.toTimeCol), "To time", rowNum)
            : null;

    if (mapping.proformaNumCol != -1) {
      if (fromTime == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "From time is required at row " + (rowNum + 1) + ".");
      }
      if (toTime == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "To time is required at row " + (rowNum + 1) + ".");
      }
    } else {
      if (fromTime != null && toTime == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "To time is required when from time is provided at row " + (rowNum + 1) + ".");
      }
      if (fromTime == null && toTime != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "From time is required when to time is provided at row " + (rowNum + 1) + ".");
      }
    }

    if (fromDate != null && toDate != null && fromDate.isEqual(toDate) && fromTime != null && toTime != null && toTime.equals(fromTime)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Departure time cannot be the same as arrival time at row " + (rowNum + 1) + ".");
    }

    List<InternalAuditor> internalAuditors =
        resolveAuditors(
            mapping.internalTeamCol != -1 ? row.getCell(mapping.internalTeamCol) : null,
            allAuditors,
            auditorByName,
            auditorsByFirstName,
            auditorOverrides,
            rowNum);

    List<ResolvedVendorAssignment> resolvedVendors =
        resolveVendors(
            mapping.vendorCol != -1 ? row.getCell(mapping.vendorCol) : null,
            mapping.vendorPhoneCol != -1 ? row.getCell(mapping.vendorPhoneCol) : null,
            mapping.vendorDayFeeCol != -1 ? row.getCell(mapping.vendorDayFeeCol) : null,
            mapping.vendorNightFeeCol != -1 ? row.getCell(mapping.vendorNightFeeCol) : null,
            mapping.vendorFeeCol != -1 ? row.getCell(mapping.vendorFeeCol) : null,
            store.getShift() != null ? store.getShift() : Shift.DAY_SHIFT,
            existingVendors,
            rowNum);

    List<Variable> resolvedVariables =
        resolveVariables(
            mapping.vendorAgentCol != -1 ? row.getCell(mapping.vendorAgentCol) : null,
            mapping.vendorAgentPhoneCol != -1 ? row.getCell(mapping.vendorAgentPhoneCol) : null,
            resolvedVendors,
            existingVariables,
            rowNum);

    List<ResolvedFreelancerAssignment> resolvedFreelancers =
        resolveFreelancers(
            mapping.freelancerCol != -1 ? row.getCell(mapping.freelancerCol) : null,
            mapping.freelancerPhoneCol != -1 ? row.getCell(mapping.freelancerPhoneCol) : null,
            mapping.freelancerFeeCol != -1 ? row.getCell(mapping.freelancerFeeCol) : null,
            store.getCity(),
            existingFreelancers,
            rowNum);

    if (!internalAuditors.isEmpty() && scheduledDate == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Scheduled date is required when internal team auditors are assigned at row " + (rowNum + 1) + ".");
    }
    if ((!resolvedVendors.isEmpty() || !resolvedVariables.isEmpty() || !resolvedFreelancers.isEmpty())
        && scheduledDate == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Scheduled date is required when auditors (vendors, agents, or freelancers) are assigned at row " + (rowNum + 1) + ".");
    }

    String commercial = null;
    if (mapping.commercialCol != -1) {
      String rawComm = getString(row.getCell(mapping.commercialCol));
      if (rawComm != null && !rawComm.isBlank()) {
        String norm = rawComm.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        if ("stockbased".equals(norm) || "stock".equals(norm)) {
          commercial = "Stock-based";
        } else if ("fixed".equals(norm)) {
          commercial = "Fixed";
        } else if ("fixedstock".equals(norm) || "fixed+stock".equals(norm) || "fixedandstock".equals(norm)) {
          commercial = "Fixed+Stock";
        } else if ("mandays".equals(norm) || "manday".equals(norm)) {
          commercial = "Mandays";
        } else {
          commercial = rawComm.trim();
        }
      }
    }
    if ((commercial == null || commercial.isBlank()) && brand.getCurrentCommercial() != null && brand.getCurrentCommercial().getCommercialType() != null) {
      commercial = brand.getCurrentCommercial().getCommercialType();
    }

    String note = null;
    if (mapping.noteCol != -1) {
      String rawNote = getString(row.getCell(mapping.noteCol));
      if (rawNote != null && !rawNote.isBlank()) {
        note = rawNote.trim();
      }
    }

    boolean isMetro = resolveRequiredMetroFlag(row, mapping, rowNum);

    return new ParsedAuditRow(
        store,
        null,
        soh,
        stockValue,
        scheduledDate,
        toDate,
        fromTime,
        toTime,
        internalAuditors,
        resolvedVendors,
        resolvedVariables,
        resolvedFreelancers,
        commercial,
        note,
        isMetro);
  }

  private ParsedAuditRow processOyoRow(
      Row row,
      ColumnMapping mapping,
      List<InternalAuditor> allAuditors,
      Map<String, InternalAuditor> auditorByName,
      Map<String, List<InternalAuditor>> auditorsByFirstName,
      List<City> allCities,
      List<Vendor> existingVendors,
      List<Variable> existingVariables,
      List<Freelancer> existingFreelancers,
      Map<Integer, String> cityOverrides,
      Map<Integer, String> auditorOverrides) {
    int rowNum = row.getRowNum();

    String storeCode = mapping.storeCodeCol != -1 ? getString(row.getCell(mapping.storeCodeCol)) : null;
    String oyoName = mapping.storeCol != -1 ? getString(row.getCell(mapping.storeCol)) : null;
    String hotelName = mapping.hotelNameCol != -1 ? getString(row.getCell(mapping.hotelNameCol)) : null;
    String operator = mapping.operatorCol != -1 ? getString(row.getCell(mapping.operatorCol)) : null;
    Integer totalRooms = mapping.totalRoomsCol != -1 ? parseOptionalInteger(row.getCell(mapping.totalRoomsCol), "Total Rooms", rowNum) : null;
    String cityName = mapping.cityCol != -1 ? getString(row.getCell(mapping.cityCol)) : null;
    int displayRowNum = rowNum + 1;
    if (cityOverrides != null && cityOverrides.containsKey(displayRowNum)) {
      cityName = cityOverrides.get(displayRowNum);
    }
    String cluster = mapping.clusterCol != -1 ? getString(row.getCell(mapping.clusterCol)) : null;
    String hub = mapping.hubCol != -1 ? getString(row.getCell(mapping.hubCol)) : null;
    String landmark = mapping.landmarkCol != -1 ? getString(row.getCell(mapping.landmarkCol)) : null;
    String address = mapping.addressCol != -1 ? getString(row.getCell(mapping.addressCol)) : null;
    String pin = mapping.pinCol != -1 ? getString(row.getCell(mapping.pinCol)) : null;
    String mapLink = mapping.mapLinkCol != -1 ? getString(row.getCell(mapping.mapLinkCol)) : null;
    String phone = mapping.phoneCol != -1 ? getString(row.getCell(mapping.phoneCol)) : null;

    if (cityName == null || cityName.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "City is required at row " + displayRowNum);
    }
    String trimmedCity = cityName.trim();
    String historicalSub = CityFuzzySearchService.resolveHistoricalName(trimmedCity);
    String lookupCity = historicalSub != null ? historicalSub : trimmedCity;

    City city =
        cityRepo
            .findFirstByNameIgnoreCase(lookupCity)
            .or(
                () ->
                    allCities.stream()
                        .filter(c -> c.getName().equalsIgnoreCase(lookupCity))
                        .findFirst())
            .or(() -> cityFuzzySearchService.findCloseCityMatch(lookupCity, allCities))
            .orElseThrow(
                () -> {
                  List<String> suggestions = cityFuzzySearchService.suggestCities(lookupCity);
                  String msg = cityFuzzySearchService.formatInvalidCityMessage(lookupCity, suggestions);
                  return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg + " at row " + (rowNum + 1) + ".");
                });

    Address hotelAddress = new Address();
    hotelAddress.setCity(city);
    hotelAddress.setCluster(cluster != null && !cluster.isBlank() ? cluster.trim() : null);
    hotelAddress.setHub(hub != null && !hub.isBlank() ? hub.trim() : null);
    hotelAddress.setLandmark(landmark != null && !landmark.isBlank() ? landmark.trim() : null);
    hotelAddress.setFullAddress(address != null && !address.isBlank() ? address.trim() : null);
    hotelAddress.setPin(pin != null && !pin.isBlank() ? pin.trim() : null);
    hotelAddress.setMapLink(mapLink != null && !mapLink.isBlank() ? mapLink.trim() : null);

    Hotel hotel = new Hotel();
    hotel.setCode(storeCode != null && !storeCode.isBlank() ? storeCode.trim() : null);
    hotel.setOyoName(oyoName != null && !oyoName.isBlank() ? oyoName.trim() : null);
    hotel.setName(hotelName != null && !hotelName.isBlank() ? hotelName.trim() : null);
    hotel.setOperator(operator != null && !operator.isBlank() ? operator.trim() : null);
    hotel.setRoomCnt(totalRooms);
    hotel.setPhone(phone != null && !phone.isBlank() ? phone.trim() : null);
    hotel.setAddress(hotelAddress);

    List<InternalAuditor> internalAuditors =
        resolveAuditors(
            mapping.internalTeamCol != -1 ? row.getCell(mapping.internalTeamCol) : null,
            allAuditors,
            auditorByName,
            auditorsByFirstName,
            auditorOverrides,
            rowNum);

    List<ResolvedVendorAssignment> resolvedVendors =
        resolveVendors(
            mapping.vendorCol != -1 ? row.getCell(mapping.vendorCol) : null,
            mapping.vendorPhoneCol != -1 ? row.getCell(mapping.vendorPhoneCol) : null,
            mapping.vendorDayFeeCol != -1 ? row.getCell(mapping.vendorDayFeeCol) : null,
            mapping.vendorNightFeeCol != -1 ? row.getCell(mapping.vendorNightFeeCol) : null,
            mapping.vendorFeeCol != -1 ? row.getCell(mapping.vendorFeeCol) : null,
            Shift.DAY_SHIFT,
            existingVendors,
            rowNum);

    List<Variable> resolvedVariables =
        resolveVariables(
            mapping.vendorAgentCol != -1 ? row.getCell(mapping.vendorAgentCol) : null,
            mapping.vendorAgentPhoneCol != -1 ? row.getCell(mapping.vendorAgentPhoneCol) : null,
            resolvedVendors,
            existingVariables,
            rowNum);

    List<ResolvedFreelancerAssignment> resolvedFreelancers =
        resolveFreelancers(
            mapping.freelancerCol != -1 ? row.getCell(mapping.freelancerCol) : null,
            mapping.freelancerPhoneCol != -1 ? row.getCell(mapping.freelancerPhoneCol) : null,
            mapping.freelancerFeeCol != -1 ? row.getCell(mapping.freelancerFeeCol) : null,
            city,
            existingFreelancers,
            rowNum);

    String commercial = null;
    if (mapping.commercialCol != -1) {
      String rawComm = getString(row.getCell(mapping.commercialCol));
      if (rawComm != null && !rawComm.isBlank()) {
        String norm = rawComm.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        if ("stockbased".equals(norm) || "stock".equals(norm)) {
          commercial = "Stock-based";
        } else if ("fixed".equals(norm)) {
          commercial = "Fixed";
        } else if ("fixedstock".equals(norm) || "fixed+stock".equals(norm) || "fixedandstock".equals(norm)) {
          commercial = "Fixed+Stock";
        } else if ("mandays".equals(norm) || "manday".equals(norm)) {
          commercial = "Mandays";
        } else {
          commercial = rawComm.trim();
        }
      }
    }

    String note = null;
    if (mapping.noteCol != -1) {
      String rawNote = getString(row.getCell(mapping.noteCol));
      if (rawNote != null && !rawNote.isBlank()) {
        note = rawNote.trim();
      }
    }

    boolean isMetro = resolveRequiredMetroFlag(row, mapping, rowNum);

    return new ParsedAuditRow(
        null,
        hotel,
        totalRooms,
        null,
        null,
        null,
        null,
        null,
        internalAuditors,
        resolvedVendors,
        resolvedVariables,
        resolvedFreelancers,
        commercial,
        note,
        isMetro);
  }

  private List<InternalAuditor> resolveAuditors(
      Cell cell,
      List<InternalAuditor> allAuditors,
      Map<String, InternalAuditor> auditorByName,
      Map<String, List<InternalAuditor>> auditorsByFirstName,
      Map<Integer, String> auditorOverrides,
      int rowNum) {
    List<InternalAuditor> internalAuditors = new ArrayList<>();
    int displayRowNum = rowNum + 1;
    if (cell != null) {
      String internalTeamStr = getString(cell);
      if (internalTeamStr != null
          && !internalTeamStr.isBlank()
          && !internalTeamStr.equalsIgnoreCase("null")
          && !internalTeamStr.equalsIgnoreCase("n/a")
          && !internalTeamStr.equalsIgnoreCase("-")) {
        String[] parts = internalTeamStr.split(",");
        Set<Long> seenIds = new HashSet<>();
        for (String part : parts) {
          String trimmed = part.trim();
          if (trimmed.isEmpty()) {
            continue;
          }

          // Check if overridden
          if (auditorOverrides != null && auditorOverrides.containsKey(displayRowNum)) {
            String overrideName = auditorOverrides.get(displayRowNum);
            if (overrideName != null && !overrideName.isBlank()) {
              String overrideNorm = normalizeAuditorName(overrideName);
              if (auditorByName.containsKey(overrideNorm)) {
                InternalAuditor auditor = auditorByName.get(overrideNorm);
                if (seenIds.add(auditor.getId())) {
                  internalAuditors.add(auditor);
                }
                continue;
              }
            }
          }

          String normalized = normalizeAuditorName(trimmed);
          InternalAuditor auditor = auditorByName.get(normalized);
          if (auditor == null) {
            String fName = extractFirstName(trimmed);
            List<InternalAuditor> firstNameMatches = auditorsByFirstName.get(fName);
            if (firstNameMatches != null && firstNameMatches.size() == 1) {
              auditor = firstNameMatches.get(0);
            } else if (firstNameMatches != null && firstNameMatches.size() > 1) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "Multiple internal auditors found with first name '" + trimmed + "' at row "
                      + displayRowNum + ": "
                      + firstNameMatches.stream().map(InternalAuditor::getName).collect(Collectors.joining(", "))
                      + ". Please specify the full name.");
            } else {
              List<InternalAuditor> fuzzyMatches = findCloseAuditorMatches(trimmed, allAuditors);
              if (fuzzyMatches.size() == 1) {
                auditor = fuzzyMatches.get(0);
              } else {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Internal auditor '" + trimmed + "' at row " + displayRowNum + " does not exist in the database.");
              }
            }
          }
          if (seenIds.add(auditor.getId())) {
            internalAuditors.add(auditor);
          }
        }
      }
    }
    return internalAuditors;
  }

  private List<ResolvedVendorAssignment> resolveVendors(
      Cell vendorCell,
      Cell vendorPhoneCell,
      Cell vendorFeeCell,
      List<Vendor> existingVendors,
      int rowNum) {
    return resolveVendors(
        vendorCell, vendorPhoneCell, null, null, vendorFeeCell, Shift.DAY_SHIFT, existingVendors, rowNum);
  }

  private List<ResolvedVendorAssignment> resolveVendors(
      Cell vendorCell,
      Cell vendorPhoneCell,
      Cell vendorDayFeeCell,
      Cell vendorNightFeeCell,
      Cell vendorFeeCell,
      Shift shift,
      List<Vendor> existingVendors,
      int rowNum) {
    List<ResolvedVendorAssignment> resolvedVendors = new ArrayList<>();
    if (vendorCell != null) {
      String vendorRaw = getString(vendorCell);
      String vendorPhoneRaw = vendorPhoneCell != null ? getString(vendorPhoneCell) : "";
      String vendorDayFeeRaw = vendorDayFeeCell != null ? getString(vendorDayFeeCell) : "";
      String vendorNightFeeRaw = vendorNightFeeCell != null ? getString(vendorNightFeeCell) : "";
      String vendorFeeRaw = vendorFeeCell != null ? getString(vendorFeeCell) : "";

      List<String> vendorNames = splitCommaSeparated(vendorRaw);
      List<String> vendorPhones = splitCommaSeparated(vendorPhoneRaw);
      List<String> vendorDayFees = splitCommaSeparated(vendorDayFeeRaw);
      List<String> vendorNightFees = splitCommaSeparated(vendorNightFeeRaw);
      List<String> vendorFees = splitCommaSeparated(vendorFeeRaw);

      if (vendorDayFees.isEmpty() && !vendorFees.isEmpty()) {
        vendorDayFees = vendorFees;
      }
      if (vendorNightFees.isEmpty() && !vendorFees.isEmpty()) {
        vendorNightFees = vendorFees;
      }

      if (!vendorNames.isEmpty()) {
        if (vendorNames.size() != vendorPhones.size()
            || (!vendorDayFees.isEmpty() && vendorNames.size() != vendorDayFees.size())
            || (!vendorNightFees.isEmpty() && vendorNames.size() != vendorNightFees.size())) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Mismatch in vendor columns count at row " + (rowNum + 1) + ": " + vendorNames.size()
                  + " vendor(s), " + vendorPhones.size() + " phone(s). Counts must match.");
        }
        for (int i = 0; i < vendorNames.size(); i++) {
          String vName = vendorNames.get(i);
          String vPhone = vendorPhones.get(i);
          Integer dFee = null;
          if (i < vendorDayFees.size() && !vendorDayFees.get(i).isBlank()) {
            try {
              dFee = Integer.parseInt(vendorDayFees.get(i).replace(",", "").trim());
              if (dFee < 0) throw new NumberFormatException();
            } catch (Exception e) {
              throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid vendor day fee '" + vendorDayFees.get(i) + "' at row " + (rowNum + 1));
            }
          }
          Integer nFee = null;
          if (i < vendorNightFees.size() && !vendorNightFees.get(i).isBlank()) {
            try {
              nFee = Integer.parseInt(vendorNightFees.get(i).replace(",", "").trim());
              if (nFee < 0) throw new NumberFormatException();
            } catch (Exception e) {
              throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid vendor night fee '" + vendorNightFees.get(i) + "' at row " + (rowNum + 1));
            }
          }

          Integer assignedFee = (shift == Shift.NIGHT_SHIFT)
              ? (nFee != null ? nFee : dFee)
              : (dFee != null ? dFee : nFee);

          Vendor matchedVendor = findMatchingVendor(vName, vPhone, existingVendors);
          if (matchedVendor != null) {
            boolean changed = false;
            if (dFee != null && matchedVendor.getDayFee() == null) {
              matchedVendor.setDayFee(dFee);
              changed = true;
            }
            if (nFee != null && matchedVendor.getNightFee() == null) {
              matchedVendor.setNightFee(nFee);
              changed = true;
            }
            if (assignedFee != null && matchedVendor.getFee() == null) {
              matchedVendor.setFee(assignedFee);
              changed = true;
            }
            if (changed) {
              vendorRepo.save(matchedVendor);
            }
            resolvedVendors.add(new ResolvedVendorAssignment(matchedVendor, assignedFee, dFee, nFee));
          } else {
            Vendor newVendor = new Vendor();
            newVendor.setName(vName);
            newVendor.setPhoneNum(normalizePhone(vPhone));
            newVendor.setDayFee(dFee);
            newVendor.setNightFee(nFee);
            newVendor.setFee(assignedFee);
            newVendor.setActive(true);
            newVendor.setCreatedAt(LocalDateTime.now());
            populateVendorCreator(newVendor);
            Vendor savedVendor = vendorRepo.save(newVendor);
            existingVendors.add(savedVendor);
            resolvedVendors.add(new ResolvedVendorAssignment(savedVendor, assignedFee, dFee, nFee));
          }
        }
      }
    }
    return resolvedVendors;
  }

  private List<Variable> resolveVariables(
      Cell agentCell,
      Cell agentPhoneCell,
      List<ResolvedVendorAssignment> resolvedVendors,
      List<Variable> existingVariables,
      int rowNum) {
    List<Variable> resolvedVariables = new ArrayList<>();
    if (agentCell != null) {
      String agentRaw = getString(agentCell);
      String agentPhoneRaw = agentPhoneCell != null ? getString(agentPhoneCell) : "";

      List<String> agentNames = splitCommaSeparated(agentRaw);
      List<String> agentPhones = splitCommaSeparated(agentPhoneRaw);

      if (!agentNames.isEmpty()) {
        if (agentNames.size() != agentPhones.size()) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Mismatch in vendor agent count at row " + (rowNum + 1) + ": " + agentNames.size()
                  + " agent(s), " + agentPhones.size() + " phone(s). Counts must match.");
        }
        for (int i = 0; i < agentNames.size(); i++) {
          String aName = agentNames.get(i);
          String aPhone = agentPhones.get(i);

          Variable matchedVar = findMatchingVariable(aName, aPhone, existingVariables);
          if (matchedVar != null) {
            resolvedVariables.add(matchedVar);
          } else {
            if (resolvedVendors.isEmpty()) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST, "Vendor is required for new vendor agent '" + aName + "' at row " + (rowNum + 1));
            }
            if (resolvedVendors.size() > 1) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "Cannot add new vendor agent '" + aName + "' at row " + (rowNum + 1)
                      + " because multiple vendors are provided. Vendor agents can only be added when only one vendor is provided.");
            }
            Vendor parentVendor = resolvedVendors.get(0).vendor();
            Variable newVar = new Variable(null, aName, normalizePhone(aPhone), parentVendor);
            Variable savedVar = variableRepo.save(newVar);
            existingVariables.add(savedVar);
            resolvedVariables.add(savedVar);
          }
        }
      }
    }

    return resolvedVariables;
  }

  private List<ResolvedFreelancerAssignment> resolveFreelancers(
      Cell flCell,
      Cell flPhoneCell,
      Cell flFeeCell,
      City city,
      List<Freelancer> existingFreelancers,
      int rowNum) {
    List<ResolvedFreelancerAssignment> resolvedFreelancers = new ArrayList<>();
    if (flCell != null) {
      String flRaw = getString(flCell);
      String flPhoneRaw = flPhoneCell != null ? getString(flPhoneCell) : "";
      String flFeeRaw = flFeeCell != null ? getString(flFeeCell) : "";

      List<String> flNames = splitCommaSeparated(flRaw);
      List<String> flPhones = splitCommaSeparated(flPhoneRaw);
      List<String> flFees = splitCommaSeparated(flFeeRaw);

      if (!flNames.isEmpty()) {
        if (flNames.size() != flPhones.size() || flNames.size() != flFees.size()) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Mismatch in freelancer count at row " + (rowNum + 1) + ": " + flNames.size()
                  + " freelancer(s), " + flPhones.size() + " phone(s), " + flFees.size() + " fee(s). Counts must match.");
        }
        for (int i = 0; i < flNames.size(); i++) {
          String fName = flNames.get(i);
          String fPhone = flPhones.get(i);
          int fFee;
          try {
            fFee = Integer.parseInt(flFees.get(i).replace(",", "").trim());
            if (fFee < 0) throw new NumberFormatException();
          } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid freelancer fee '" + flFees.get(i) + "' at row " + (rowNum + 1));
          }

          Freelancer matchedFl = findMatchingFreelancer(fName, fPhone, existingFreelancers);
          if (matchedFl != null) {
            if (matchedFl.getFee() == null) {
              matchedFl.setFee(fFee);
              freelancerRepo.save(matchedFl);
            }
            resolvedFreelancers.add(new ResolvedFreelancerAssignment(matchedFl, fFee));
          } else {
            Freelancer newFl = new Freelancer();
            newFl.setName(fName);
            newFl.setPhoneNum(normalizePhone(fPhone));
            newFl.setFee(fFee);
            newFl.setActive(true);
            newFl.setCreatedAt(LocalDateTime.now());
            if (city != null) {
              newFl.setLocation(city.getName());
            }
            populateFreelancerCreator(newFl);
            Freelancer savedFl = freelancerRepo.save(newFl);
            existingFreelancers.add(savedFl);
            resolvedFreelancers.add(new ResolvedFreelancerAssignment(savedFl, fFee));
          }
        }
      }
    }
    return resolvedFreelancers;
  }

  private void validateWorkforceForOyo(
      int dataRowIndex,
      int displayRowNum,
      Cell internalTeamCell,
      String internalTeamRaw,
      Cell vendorCell,
      String vendorRaw,
      Cell vendorPhoneCell,
      String vendorPhoneRaw,
      Cell vendorFeeCell,
      String vendorFeeRaw,
      Cell agentCell,
      String agentRaw,
      Cell agentPhoneCell,
      String agentPhoneRaw,
      Cell flCell,
      String flRaw,
      Cell flPhoneCell,
      String flPhoneRaw,
      Cell flFeeCell,
      String flFeeRaw,
      List<InternalAuditor> allAuditors,
      Map<String, InternalAuditor> auditorByName,
      Map<String, List<InternalAuditor>> auditorsByFirstName,
      List<String> distinctAuditorNames,
      Map<String, List<String>> auditorSuggestionsCache,
      Map<Integer, String> auditorOverrides,
      List<Vendor> existingVendorsForValidation,
      List<Variable> existingVariablesForValidation,
      List<Freelancer> existingFreelancersForValidation,
      Map<String, Object> rowData,
      Map<String, String> rowErrors,
      List<AuditCellError> cellErrors,
      Map<String, Map<String, String>> rowModifications,
      List<AuditModification> modifications) {

    // 1. Internal Team
    if (internalTeamCell != null
        && !internalTeamRaw.isBlank()
        && !internalTeamRaw.equalsIgnoreCase("null")
        && !internalTeamRaw.equalsIgnoreCase("n/a")
        && !internalTeamRaw.equalsIgnoreCase("-")) {

      String[] rawAuditorNames = internalTeamRaw.split(",");
      List<String> resolvedAuditorNames = new ArrayList<>();
      List<String> invalidAuditors = new ArrayList<>();
      List<String> firstAuditorSuggestions = List.of();
      boolean anyNameModified = false;

      for (String rawAuditorName : rawAuditorNames) {
        String trimmed = rawAuditorName.trim();
        if (trimmed.isEmpty()) {
          continue;
        }

        // Check if user manually overrode this auditor
        if (auditorOverrides != null && auditorOverrides.containsKey(displayRowNum)) {
          String overrideName = auditorOverrides.get(displayRowNum);
          if (overrideName != null && !overrideName.isBlank()) {
            String overrideNorm = normalizeAuditorName(overrideName);
            if (auditorByName.containsKey(overrideNorm)) {
              resolvedAuditorNames.add(auditorByName.get(overrideNorm).getName());
              anyNameModified = true;
              continue;
            }
          }
        }

        String normalized = normalizeAuditorName(trimmed);

        if (auditorByName.containsKey(normalized)) {
          resolvedAuditorNames.add(auditorByName.get(normalized).getName());
          continue;
        }

        String fName = extractFirstName(trimmed);
        List<InternalAuditor> firstNameMatches = auditorsByFirstName.get(fName);

        if (firstNameMatches != null && firstNameMatches.size() == 1) {
          String fullName = firstNameMatches.get(0).getName();
          resolvedAuditorNames.add(fullName);
          anyNameModified = true;
          continue;
        } else if (firstNameMatches != null && firstNameMatches.size() > 1) {
          String msg =
              "Multiple internal auditors found with first name '"
                  + trimmed
                  + "': "
                  + firstNameMatches.stream().map(InternalAuditor::getName).collect(Collectors.joining(", "))
                  + ". Please specify the full name.";
          rowErrors.put("internalTeam", msg);
          List<String> matchNames = firstNameMatches.stream().map(InternalAuditor::getName).toList();
          cellErrors.add(
              new AuditCellError(
                  dataRowIndex,
                  displayRowNum,
                  "internalTeam",
                  "Internal Auditor(s)",
                  msg,
                  internalTeamRaw,
                  matchNames));
          invalidAuditors.add(trimmed);
          continue;
        }

        // Fuzzy check
        List<InternalAuditor> fuzzyMatches = findCloseAuditorMatches(trimmed, allAuditors);
        if (fuzzyMatches.size() == 1) {
          String fullName = fuzzyMatches.get(0).getName();
          resolvedAuditorNames.add(fullName);
          anyNameModified = true;
          continue;
        }

        invalidAuditors.add(trimmed);
        if (firstAuditorSuggestions.isEmpty()) {
          if (fuzzyMatches.size() > 1) {
            firstAuditorSuggestions = fuzzyMatches.stream().map(InternalAuditor::getName).toList();
          } else {
            firstAuditorSuggestions =
                auditorSuggestionsCache.computeIfAbsent(
                    normalized,
                    k -> suggestAuditors(trimmed, distinctAuditorNames));
          }
        }
      }

      if (!invalidAuditors.isEmpty() && !rowErrors.containsKey("internalTeam")) {
        String msg;
        if (invalidAuditors.size() == 1) {
          String name = invalidAuditors.get(0);
          msg =
              "Internal auditor '"
                  + name
                  + "' does not exist in the database."
                  + (!firstAuditorSuggestions.isEmpty()
                      ? " Did you mean: " + String.join(", ", firstAuditorSuggestions) + "?"
                      : "");
        } else {
          msg = "Internal auditor(s) not found in the database: " + String.join(", ", invalidAuditors);
        }
        rowErrors.put("internalTeam", msg);
        cellErrors.add(
            new AuditCellError(
                dataRowIndex,
                displayRowNum,
                "internalTeam",
                "Internal Auditor(s)",
                msg,
                internalTeamRaw,
                firstAuditorSuggestions));
      }

      if (invalidAuditors.isEmpty() && anyNameModified) {
        String modifiedInternalTeam = String.join(", ", resolvedAuditorNames);
        rowData.put("internalTeam", modifiedInternalTeam);
        AuditModification mod =
            new AuditModification(
                dataRowIndex,
                displayRowNum,
                "internalTeam",
                "Internal Auditor(s)",
                internalTeamRaw,
                modifiedInternalTeam,
                "Expanded unique first name(s) to full name(s)");
        modifications.add(mod);
        rowModifications.put(
            "internalTeam",
            Map.of(
                "originalValue", internalTeamRaw,
                "modifiedValue", modifiedInternalTeam,
                "reason", "Expanded unique first name(s) to full name(s)"));
      }
    }

    // 2. Vendors
    List<String> vendorNames = splitCommaSeparated(vendorRaw);
    List<String> vendorPhones = splitCommaSeparated(vendorPhoneRaw);
    List<String> vendorFees = splitCommaSeparated(vendorFeeRaw);
    String vendorDayFeeRaw = rowData.get("vendorDayFee") != null ? String.valueOf(rowData.get("vendorDayFee")) : vendorFeeRaw;
    String vendorNightFeeRaw = rowData.get("vendorNightFee") != null ? String.valueOf(rowData.get("vendorNightFee")) : "";
    List<String> vendorDayFees = splitCommaSeparated(vendorDayFeeRaw);
    List<String> vendorNightFees = splitCommaSeparated(vendorNightFeeRaw);
    if (vendorDayFees.isEmpty() && !vendorFees.isEmpty()) {
      vendorDayFees = vendorFees;
    }
    if (vendorNightFees.isEmpty() && !vendorFees.isEmpty()) {
      vendorNightFees = vendorFees;
    }

    boolean hasVendorInfo = !vendorNames.isEmpty() || !vendorPhones.isEmpty() || !vendorDayFees.isEmpty() || !vendorNightFees.isEmpty() || !vendorFees.isEmpty();
    if (hasVendorInfo) {
      if (vendorNames.size() != vendorPhones.size()
          || (!vendorDayFees.isEmpty() && vendorNames.size() != vendorDayFees.size())
          || (!vendorNightFees.isEmpty() && vendorNames.size() != vendorNightFees.size())) {
        String msg =
            "Mismatch in vendor count: "
                + vendorNames.size()
                + " vendor(s) and "
                + vendorPhones.size()
                + " phone number(s). Counts must be equal.";
        rowErrors.put("vendor", msg);
        rowErrors.put("vendorPhone", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendor", "Vendor(s)", msg, vendorRaw));
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorPhone", "Vendor Phone(s)", msg, vendorPhoneRaw));
      } else {
        for (int vi = 0; vi < vendorPhones.size(); vi++) {
          String vp = vendorPhones.get(vi);
          String cleanVp = vp.replaceAll("[^0-9]", "");
          if (cleanVp.length() < 10) {
            String msg = "Vendor phone number '" + vp + "' must be at least 10 digits";
            rowErrors.put("vendorPhone", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorPhone", "Vendor Phone(s)", msg, vendorPhoneRaw));
            break;
          }
        }
        for (int vi = 0; vi < vendorDayFees.size(); vi++) {
          String vf = vendorDayFees.get(vi).replace(",", "").trim();
          if (vf.isBlank()) continue;
          try {
            int parsedFee = Integer.parseInt(vf);
            if (parsedFee < 0) {
              throw new NumberFormatException();
            }
          } catch (Exception e) {
            String msg = "Vendor day fee '" + vendorDayFees.get(vi) + "' must be a valid non-negative number";
            rowErrors.put("vendorDayFee", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorDayFee", "Vendor day fee", msg, vendorDayFeeRaw));
            break;
          }
        }
        for (int vi = 0; vi < vendorNightFees.size(); vi++) {
          String vf = vendorNightFees.get(vi).replace(",", "").trim();
          if (vf.isBlank()) continue;
          try {
            int parsedFee = Integer.parseInt(vf);
            if (parsedFee < 0) {
              throw new NumberFormatException();
            }
          } catch (Exception e) {
            String msg = "Vendor night fee '" + vendorNightFees.get(vi) + "' must be a valid non-negative number";
            rowErrors.put("vendorNightFee", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorNightFee", "Vendor night fee", msg, vendorNightFeeRaw));
            break;
          }
        }
        if (!rowErrors.containsKey("vendor") && !rowErrors.containsKey("vendorPhone") && !rowErrors.containsKey("vendorDayFee") && !rowErrors.containsKey("vendorNightFee")) {
          for (int vi = 0; vi < vendorNames.size(); vi++) {
            String vn = vendorNames.get(vi);
            String vp = vendorPhones.get(vi);
            Vendor matched = findMatchingVendor(vn, vp, existingVendorsForValidation);
            if (matched == null) {
              Vendor dummy = new Vendor();
              dummy.setName(vn);
              dummy.setPhoneNum(normalizePhone(vp));
              existingVendorsForValidation.add(dummy);
            }
          }
        }
      }
    }

    // 3. Vendor Agents
    List<String> agentNames = splitCommaSeparated(agentRaw);
    List<String> agentPhones = splitCommaSeparated(agentPhoneRaw);

    boolean hasAgentInfo = !agentNames.isEmpty() || !agentPhones.isEmpty();
    if (hasAgentInfo) {
      if (agentNames.size() != agentPhones.size()) {
        String msg =
            "Mismatch in vendor agent count: "
                + agentNames.size()
                + " agent(s) and "
                + agentPhones.size()
                + " phone number(s). Counts must be equal.";
        rowErrors.put("vendorAgents", msg);
        rowErrors.put("vendorAgentPhone", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgents", "Vendor agent(s)", msg, agentRaw));
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgentPhone", "Vendor agent phones", msg, agentPhoneRaw));
      } else {
        for (int ai = 0; ai < agentPhones.size(); ai++) {
          String ap = agentPhones.get(ai);
          String cleanAp = ap.replaceAll("[^0-9]", "");
          if (cleanAp.length() < 10) {
            String msg = "Vendor agent phone number '" + ap + "' must be at least 10 digits";
            rowErrors.put("vendorAgentPhone", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgentPhone", "Vendor agent phones", msg, agentPhoneRaw));
            break;
          }
        }
        if (!rowErrors.containsKey("vendorAgents") && !rowErrors.containsKey("vendorAgentPhone")) {
          if (vendorNames.isEmpty()) {
            for (int ai = 0; ai < agentNames.size(); ai++) {
              String an = agentNames.get(ai);
              String ap = agentPhones.get(ai);
              Variable matched = findMatchingVariable(an, ap, existingVariablesForValidation);
              if (matched == null) {
                String msg = "Vendor is required for new vendor agent '" + an + "'";
                rowErrors.put("vendorAgents", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgents", "Vendor agent(s)", msg, agentRaw));
                break;
              }
            }
          } else if (vendorNames.size() > 1) {
            for (int ai = 0; ai < agentNames.size(); ai++) {
              String an = agentNames.get(ai);
              String ap = agentPhones.get(ai);
              Variable matched = findMatchingVariable(an, ap, existingVariablesForValidation);
              if (matched == null) {
                String msg =
                    "Cannot add new vendor agent '"
                        + an
                        + "' because multiple vendors are provided. Vendor agents can only be added when only one vendor is provided.";
                rowErrors.put("vendorAgents", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "vendorAgents", "Vendor agent(s)", msg, agentRaw));
                break;
              }
            }
          }
        }
        if (!rowErrors.containsKey("vendorAgents") && !rowErrors.containsKey("vendorAgentPhone")) {
          for (int ai = 0; ai < agentNames.size(); ai++) {
            String an = agentNames.get(ai);
            String ap = agentPhones.get(ai);
            Variable matched = findMatchingVariable(an, ap, existingVariablesForValidation);
            if (matched == null) {
              Vendor singleVendor =
                  !existingVendorsForValidation.isEmpty() && vendorNames.size() == 1
                      ? findMatchingVendor(vendorNames.get(0), vendorPhones.get(0), existingVendorsForValidation)
                      : null;
              Variable dummy = new Variable(null, an, normalizePhone(ap), singleVendor);
              existingVariablesForValidation.add(dummy);
            }
          }
        }
      }
    }

    // 4. Freelancers
    List<String> flNames = splitCommaSeparated(flRaw);
    List<String> flPhones = splitCommaSeparated(flPhoneRaw);
    List<String> flFees = splitCommaSeparated(flFeeRaw);

    boolean hasFlInfo = !flNames.isEmpty() || !flPhones.isEmpty() || !flFees.isEmpty();
    if (hasFlInfo) {
      if (flNames.size() != flPhones.size() || flNames.size() != flFees.size()) {
        String msg =
            "Mismatch in freelancer count: "
                + flNames.size()
                + " freelancer(s), "
                + flPhones.size()
                + " phone number(s), and "
                + flFees.size()
                + " fee(s). Counts must be equal.";
        rowErrors.put("freelancers", msg);
        rowErrors.put("freelancersPhone", msg);
        rowErrors.put("freelancersFee", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancers", "Freelancer(s)", msg, flRaw));
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersPhone", "Freelancer phones", msg, flPhoneRaw));
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersFee", "Freelancers fee", msg, flFeeRaw));
      } else {
        for (int fi = 0; fi < flPhones.size(); fi++) {
          String fp = flPhones.get(fi);
          String cleanFp = fp.replaceAll("[^0-9]", "");
          if (cleanFp.length() < 10) {
            String msg = "Freelancer phone number '" + fp + "' must be at least 10 digits";
            rowErrors.put("freelancersPhone", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersPhone", "Freelancer phones", msg, flPhoneRaw));
            break;
          }
        }
        for (int fi = 0; fi < flFees.size(); fi++) {
          String ff = flFees.get(fi).replace(",", "").trim();
          try {
            int parsedFee = Integer.parseInt(ff);
            if (parsedFee < 0) {
              throw new NumberFormatException();
            }
          } catch (Exception e) {
            String msg = "Freelancer fee '" + flFees.get(fi) + "' must be a valid non-negative number";
            rowErrors.put("freelancersFee", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "freelancersFee", "Freelancers fee", msg, flFeeRaw));
            break;
          }
        }
        if (!rowErrors.containsKey("freelancers") && !rowErrors.containsKey("freelancersPhone") && !rowErrors.containsKey("freelancersFee")) {
          for (int fi = 0; fi < flNames.size(); fi++) {
            String fn = flNames.get(fi);
            String fp = flPhones.get(fi);
            Freelancer matched = findMatchingFreelancer(fn, fp, existingFreelancersForValidation);
            if (matched == null) {
              Freelancer dummy = new Freelancer();
              dummy.setName(fn);
              dummy.setPhoneNum(normalizePhone(fp));
              existingFreelancersForValidation.add(dummy);
            }
          }
        }
      }
    }
  }

  private static final List<DateTimeFormatter> DATE_FORMATTERS =
      List.of(
          DateTimeFormatter.ISO_LOCAL_DATE,
          DateTimeFormatter.ofPattern("d-M-yyyy"),
          DateTimeFormatter.ofPattern("d/M/yyyy"),
          DateTimeFormatter.ofPattern("yyyy/M/d"),
          DateTimeFormatter.ofPattern("d-MMM-yyyy", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH));

  private LocalDate parseLocalDate(Cell cell, String fieldName, int rowNum) {
    if (cell == null) {
      return null;
    }
    if (cell.getCellType() == CellType.BLANK) {
      return null;
    }
    if (cell.getCellType() == CellType.NUMERIC) {
      if (DateUtil.isCellDateFormatted(cell)) {
        return cell.getLocalDateTimeCellValue().toLocalDate();
      }
    }
    String str = ssDataFormatter.formatCellValue(cell).trim();
    if (str.isEmpty()
        || str.equalsIgnoreCase("null")
        || str.equalsIgnoreCase("n/a")
        || str.equalsIgnoreCase("-")) {
      return null;
    }
    for (DateTimeFormatter formatter : DATE_FORMATTERS) {
      try {
        return LocalDate.parse(str, formatter);
      } catch (DateTimeParseException ignored) {
      }
    }
    try {
      return LocalDateTime.parse(str, DateTimeFormatter.ISO_DATE_TIME).toLocalDate();
    } catch (Exception ignored) {
    }

    throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Invalid scheduled date '"
            + str
            + "' at row "
            + (rowNum + 1)
            + ". Expected format: YYYY-MM-DD or DD/MM/YYYY.");
  }

  private static final List<DateTimeFormatter> TIME_FORMATTERS =
      List.of(
          DateTimeFormatter.ofPattern("H:m:s"),
          DateTimeFormatter.ofPattern("H:m"),
          DateTimeFormatter.ofPattern("h:m:s a", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("h:m a", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("h:ma", Locale.ENGLISH),
          DateTimeFormatter.ofPattern("h:m:sa", Locale.ENGLISH),
          DateTimeFormatter.ISO_LOCAL_TIME);

  private boolean isValuePresent(Cell cell, String raw) {
    if (cell == null || raw == null || raw.isBlank()) {
      return false;
    }
    return !raw.equalsIgnoreCase("null")
        && !raw.equalsIgnoreCase("n/a")
        && !raw.equalsIgnoreCase("-");
  }

  private LocalTime parseLocalTime(Cell cell, String raw) {
    if (!isValuePresent(cell, raw)) {
      return null;
    }
    if (cell != null && cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
      try {
        return cell.getLocalDateTimeCellValue().toLocalTime();
      } catch (Exception ignored) {
      }
    }
    String s = raw.trim();
    for (DateTimeFormatter fmt : TIME_FORMATTERS) {
      try {
        return LocalTime.parse(s, fmt);
      } catch (DateTimeParseException ignored) {
      }
    }
    if (cell != null && cell.getCellType() == CellType.NUMERIC) {
      try {
        double d = cell.getNumericCellValue();
        if (d >= 0 && d <= 1.0) {
          long sec = Math.round(d * 86400);
          return LocalTime.ofSecondOfDay(sec % 86400);
        }
      } catch (Exception ignored) {
      }
    }
    return null;
  }

  private LocalTime parseOptionalLocalTime(Cell cell, String fieldName, int rowNum) {
    if (cell == null || cell.getCellType() == CellType.BLANK) {
      return null;
    }
    String str = ssDataFormatter.formatCellValue(cell).trim();
    if (!isValuePresent(cell, str)) {
      return null;
    }
    LocalTime parsed = parseLocalTime(cell, str);
    if (parsed == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Invalid time format for "
              + fieldName.toLowerCase()
              + " '"
              + str
              + "' at row "
              + (rowNum + 1)
              + ". Expected format: HH:mm (e.g. 09:00).");
    }
    return parsed;
  }

  private Integer parseInteger(Cell cell, String fieldName, int rowNum) {
    if (cell == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, fieldName + " is required at row " + (rowNum + 1));
    }
    if (cell.getCellType() == CellType.NUMERIC) {
      return (int) Math.round(cell.getNumericCellValue());
    }
    String str = ssDataFormatter.formatCellValue(cell).trim();
    if (str.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, fieldName + " is required at row " + (rowNum + 1));
    }
    try {
      str = str.replace(",", "");
      double val = Double.parseDouble(str);
      return (int) Math.round(val);
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, fieldName + " must be a valid number at row " + (rowNum + 1));
    }
  }

  private Integer parseOptionalInteger(Cell cell, String fieldName, int rowNum) {
    if (cell == null || cell.getCellType() == CellType.BLANK) {
      return null;
    }
    if (cell.getCellType() == CellType.NUMERIC) {
      return (int) Math.round(cell.getNumericCellValue());
    }
    String str = ssDataFormatter.formatCellValue(cell).trim();
    if (str.isBlank()
        || str.equalsIgnoreCase("null")
        || str.equalsIgnoreCase("n/a")
        || str.equalsIgnoreCase("-")) {
      return null;
    }
    try {
      str = str.replace(",", "");
      double val = Double.parseDouble(str);
      return (int) Math.round(val);
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, fieldName + " must be a valid number at row " + (rowNum + 1));
    }
  }

  private boolean isRowEmpty(Row row) {
    if (row == null) return true;
    for (int i = 0; i < row.getLastCellNum(); i++) {
      Cell cell = row.getCell(i);
      if (cell != null && cell.getCellType() != CellType.BLANK) {
        String val = ssDataFormatter.formatCellValue(cell).trim();
        if (!val.isEmpty()) {
          return false;
        }
      }
    }
    return true;
  }








  private void processLegacyRow(
      Row row, List<Store> stores, StoreType defaultStoreType, Brand defaultBrand) {
    if (row.getCell(0) == null && row.getCell(1) == null && row.getCell(5) == null) {
      return;
    }
    String name = getString(row.getCell(0));
    if (name == null || name.isBlank()) {
      return;
    }

    String city = ssDataFormatter.formatCellValue(row.getCell(5));
    String trimmedCity = city != null ? city.trim() : "";
    String historicalSub = CityFuzzySearchService.resolveHistoricalName(trimmedCity);
    String lookupCity = historicalSub != null ? historicalSub : trimmedCity;

    Optional<City> optCity =
        cityRepo
            .findFirstByNameIgnoreCase(lookupCity)
            .or(
                () ->
                    cityRepo.findAll().stream()
                        .filter(c -> c.getName().equalsIgnoreCase(lookupCity))
                        .findFirst())
            .or(() -> cityFuzzySearchService.findCloseCityMatch(lookupCity, cityRepo.findAll()));
    if (optCity.isEmpty()) {
      List<String> suggestions = cityFuzzySearchService.suggestCities(lookupCity);
      String msg = cityFuzzySearchService.formatInvalidCityMessage(lookupCity, suggestions);
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          msg + " at row " + (row.getRowNum() + 1) + " column 6.");
    }

    Store store = new Store();

    store.setName(name);
    String code = getString(row.getCell(1));
    store.setCode(
        code != null && !code.isBlank()
            ? code
            : "STORE-" + System.currentTimeMillis() + "-" + row.getRowNum());
    store.setPhoneNum(getString(row.getCell(2)));
    store.setEmail(getString(row.getCell(3)));
    String stockistTypeStr = getString(row.getCell(4));
    StockistType stockistType = null;
    if (stockistTypeStr != null && !stockistTypeStr.isBlank()) {
      String normalizedStockist =
          stockistTypeStr.trim().toUpperCase().replace("-", "_").replace(" ", "_");
      if ("SUPER_STOCKIST".equals(normalizedStockist)) {
        stockistType = StockistType.SUPER_STOCKIST;
      } else if ("SUB_STOCKIST".equals(normalizedStockist)) {
        stockistType = StockistType.SUB_STOCKIST;
      } else {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Stockist type should be one of super stockist or sub stockist.");
      }
    }
    store.setStockistType(stockistType);
    store.setShift(Shift.DAY_SHIFT);
    store.setAddress(getString(row.getCell(13)));

    store.setCity(optCity.get());
    store.setStoreType(defaultStoreType);
    store.setBrand(defaultBrand);

    stores.add(store);
  }



  private String getString(Cell cell) {
    if (cell == null) {
      return null;
    }
    String val = ssDataFormatter.formatCellValue(cell);
    return val != null ? val.trim() : null;
  }

  public record ResolvedVendorAssignment(Vendor vendor, Integer fee, Integer dayFee, Integer nightFee) {
    public ResolvedVendorAssignment(Vendor vendor, Integer fee) {
      this(vendor, fee, fee, null);
    }
  }
  public record ResolvedFreelancerAssignment(Freelancer freelancer, Integer fee) {}

  private record ParsedAuditRow(
      Store store,
      Hotel hotel,
      Integer stockQty,
      Integer stockValue,
      LocalDate scheduledDate,
      LocalDate endDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      List<InternalAuditor> internalAuditors,
      List<ResolvedVendorAssignment> vendors,
      List<Variable> variables,
      List<ResolvedFreelancerAssignment> freelancers,
      String commercial,
      String note,
      boolean isMetro) {}

  /**
   * Validates and normalizes the Metro/Non-Metro cell value for preview responses.
   */
  private void validateMetroField(
      String metroRaw,
      int dataRowIndex,
      int displayRowNum,
      Map<String, Object> rowData,
      Map<String, String> rowErrors,
      List<AuditCellError> cellErrors) {
    String trimmed = metroRaw != null ? metroRaw.trim() : "";
    if (trimmed.isBlank()) {
      rowData.put("isMetro", "");
      String msg = "Metro/Non-Metro classification is required ('Metro' or 'Non-Metro')";
      rowErrors.put("isMetro", msg);
      cellErrors.add(
          new AuditCellError(
              dataRowIndex, displayRowNum, "isMetro", "Metro/Non-Metro*", msg, ""));
      return;
    }
    try {
      Boolean parsed = Audit.parseMetroLabel(trimmed);
      rowData.put("isMetro", Audit.formatMetroLabel(parsed));
    } catch (IllegalArgumentException ex) {
      rowData.put("isMetro", trimmed);
      rowErrors.put("isMetro", ex.getMessage());
      cellErrors.add(
          new AuditCellError(
              dataRowIndex,
              displayRowNum,
              "isMetro",
              "Metro/Non-Metro*",
              ex.getMessage(),
              trimmed));
    }
  }

  /**
   * Reads and parses the required Metro/Non-Metro cell value during audit import.
   */
  private boolean resolveRequiredMetroFlag(Row row, ColumnMapping mapping, int rowNum) {
    int displayRowNum = rowNum + 1;
    if (mapping.metroCol == -1) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Metro/Non-Metro column is missing at row " + displayRowNum);
    }
    String raw = getString(row.getCell(mapping.metroCol));
    if (raw == null || raw.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Metro/Non-Metro classification is required at row " + displayRowNum);
    }
    try {
      return Boolean.TRUE.equals(Audit.parseMetroLabel(raw));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, ex.getMessage() + " at row " + displayRowNum);
    }
  }

  private static List<String> splitCommaSeparated(String raw) {
    if (raw == null || raw.isBlank() || "-".equals(raw.trim()) || "n/a".equalsIgnoreCase(raw.trim()) || "null".equalsIgnoreCase(raw.trim())) {
      return List.of();
    }
    return Arrays.stream(raw.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .toList();
  }

  private static String normalizePhone(String raw) {
    if (raw == null) return "";
    String digits = raw.replaceAll("[^0-9]", "");
    if (digits.length() >= 10) {
      return digits.substring(digits.length() - 10);
    }
    return digits;
  }

  private static Set<String> extractWords(String s) {
    if (s == null || s.isBlank()) {
      return Collections.emptySet();
    }
    return Arrays.stream(s.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
        .map(String::trim)
        .filter(w -> !w.isEmpty())
        .collect(Collectors.toSet());
  }

  private static Vendor findMatchingVendor(String name, String phone, List<Vendor> existingVendors) {
    String normPhone = normalizePhone(phone);
    if (normPhone.length() < 10) {
      return null;
    }
    Set<String> inputWords = extractWords(name);
    if (inputWords.isEmpty()) {
      return null;
    }

    Vendor bestMatch = null;
    int bestScore = -1;

    for (Vendor v : existingVendors) {
      String candNormPhone = normalizePhone(v.getPhoneNum());
      if (!normPhone.equals(candNormPhone)) {
        continue;
      }
      Set<String> candWords = extractWords(v.getName());
      int overlap = (int) inputWords.stream().filter(candWords::contains).count();
      if (overlap > 0) {
        int score = overlap;
        if (name.trim().equalsIgnoreCase(v.getName() != null ? v.getName().trim() : "")) {
          score += 1000;
        }
        if (score > bestScore) {
          bestScore = score;
          bestMatch = v;
        }
      }
    }
    return bestMatch;
  }

  private static Variable findMatchingVariable(String name, String phone, List<Variable> existingVariables) {
    String normPhone = normalizePhone(phone);
    if (normPhone.length() < 10) {
      return null;
    }
    Set<String> inputWords = extractWords(name);
    if (inputWords.isEmpty()) {
      return null;
    }

    Variable bestMatch = null;
    int bestScore = -1;

    for (Variable v : existingVariables) {
      String candNormPhone = normalizePhone(v.getPhoneNum());
      if (!normPhone.equals(candNormPhone)) {
        continue;
      }
      Set<String> candWords = extractWords(v.getName());
      int overlap = (int) inputWords.stream().filter(candWords::contains).count();
      if (overlap > 0) {
        int score = overlap;
        if (name.trim().equalsIgnoreCase(v.getName() != null ? v.getName().trim() : "")) {
          score += 1000;
        }
        if (score > bestScore) {
          bestScore = score;
          bestMatch = v;
        }
      }
    }
    return bestMatch;
  }

  private static Freelancer findMatchingFreelancer(String name, String phone, List<Freelancer> existingFreelancers) {
    String normPhone = normalizePhone(phone);
    if (normPhone.length() < 10) {
      return null;
    }
    Set<String> inputWords = extractWords(name);
    if (inputWords.isEmpty()) {
      return null;
    }

    Freelancer bestMatch = null;
    int bestScore = -1;

    for (Freelancer f : existingFreelancers) {
      String candNormPhone = normalizePhone(f.getPhoneNum());
      if (!normPhone.equals(candNormPhone)) {
        continue;
      }
      Set<String> candWords = extractWords(f.getName());
      int overlap = (int) inputWords.stream().filter(candWords::contains).count();
      if (overlap > 0) {
        int score = overlap;
        if (name.trim().equalsIgnoreCase(f.getName() != null ? f.getName().trim() : "")) {
          score += 1000;
        }
        if (score > bestScore) {
          bestScore = score;
          bestMatch = f;
        }
      }
    }
    return bestMatch;
  }

  private void populateVendorCreator(Vendor vendor) {
    if (vendor.getCreatedAt() == null) {
      vendor.setCreatedAt(LocalDateTime.now());
    }
    SecurityUtils.getCurrentUserEmail().ifPresent(email -> {
      vendor.setCreatedByEmail(email);
      if (projectMgrRepo != null) {
        projectMgrRepo.findByEmailIgnoreCase(email).ifPresent(pm -> vendor.setCreatedByName(pm.getName()));
      }
    });
  }

  private void populateFreelancerCreator(Freelancer freelancer) {
    if (freelancer.getCreatedAt() == null) {
      freelancer.setCreatedAt(LocalDateTime.now());
    }
    SecurityUtils.getCurrentUserEmail().ifPresent(email -> {
      freelancer.setCreatedByEmail(email);
      if (projectMgrRepo != null) {
        projectMgrRepo.findByEmailIgnoreCase(email).ifPresent(pm -> freelancer.setCreatedByName(pm.getName()));
      }
    });
  }

  private static class ColumnMapping {
    boolean isLegacy = false;
    boolean isOyo = false;
    int clientCol = -1;
    int rbmCol = -1;
    int rbmNumCol = -1;
    int proformaNumCol = -1;
    int proformaAmountCol = -1;
    int storeCol = -1;
    int storeCodeCol = -1;
    int hotelNameCol = -1;
    int operatorCol = -1;
    int totalRoomsCol = -1;
    int clusterCol = -1;
    int hubCol = -1;
    int landmarkCol = -1;
    int pinCol = -1;
    int mapLinkCol = -1;
    int phoneCol = -1;
    int emailCol = -1;
    int stockistTypeCol = -1;
    int commercialCol = -1;
    int storeTypeCol = -1;
    int shiftCol = -1;
    int addressCol = -1;
    int cityCol = -1;
    int metroCol = -1;
    int gstinCol = -1;
    int brandCol = -1;
    int sohCol = -1;
    int stockValueCol = -1;
    int fromDateCol = -1;
    int toDateCol = -1;
    int scheduledDateCol = -1;
    int fromTimeCol = -1;
    int toTimeCol = -1;
    int internalTeamCol = -1;
    int vendorCol = -1;
    int vendorPhoneCol = -1;
    int vendorFeeCol = -1;
    int vendorDayFeeCol = -1;
    int vendorNightFeeCol = -1;
    int vendorAgentCol = -1;
    int vendorAgentPhoneCol = -1;
    int freelancerCol = -1;
    int freelancerPhoneCol = -1;
    int freelancerFeeCol = -1;
    int noteCol = -1;

    static ColumnMapping fromHeaderRow(Row headerRow, DataFormatter formatter) {
      ColumnMapping mapping = new ColumnMapping();
      if (headerRow == null) {
        mapping.isLegacy = true;
        return mapping;
      }

      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell cell = headerRow.getCell(i);
        if (cell == null) continue;
        String val =
            formatter
                .formatCellValue(cell)
                .trim()
                .toLowerCase()
                .replace("*", "")
                .replaceAll("[^a-z0-9]", "");

        switch (val) {
          case "client":
          case "clientname":
            if (mapping.clientCol == -1) mapping.clientCol = i;
            break;
          case "rbm":
          case "regionalbizmgr":
          case "regionalbusinessmanager":
            if (mapping.rbmCol == -1) mapping.rbmCol = i;
            break;
          case "rmbno":
          case "rbmno":
          case "rmbnum":
          case "rbmnum":
          case "rbmphoneno":
          case "rbmphonenum":
          case "rmbphoneno":
          case "rmbphonenum":
          case "rmbnumber":
          case "rbmnumber":
            if (mapping.rbmNumCol == -1) mapping.rbmNumCol = i;
            break;
          case "proformano":
          case "proformanum":
          case "proformanumber":
          case "pino":
          case "pinum":
          case "pinumber":
          case "proforma":
            if (mapping.proformaNumCol == -1) mapping.proformaNumCol = i;
            break;
          case "proformaamount":
          case "piamount":
          case "proformaamt":
          case "amount":
            if (mapping.proformaAmountCol == -1) mapping.proformaAmountCol = i;
            break;
          case "partyname":
          case "party":
          case "store":
          case "storename":
            if (mapping.storeCol == -1) mapping.storeCol = i;
            break;
          case "oyoname":
          case "oyopropertyname":
            if (mapping.storeCol == -1) mapping.storeCol = i;
            mapping.isOyo = true;
            break;
          case "hotelname":
          case "hotel":
            if (mapping.hotelNameCol == -1) mapping.hotelNameCol = i;
            mapping.isOyo = true;
            break;
          case "operator":
          case "hoteloperator":
            if (mapping.operatorCol == -1) mapping.operatorCol = i;
            mapping.isOyo = true;
            break;
          case "totalrooms":
          case "rooms":
          case "roomcount":
            if (mapping.totalRoomsCol == -1) mapping.totalRoomsCol = i;
            mapping.isOyo = true;
            break;
          case "cluster":
            if (mapping.clusterCol == -1) mapping.clusterCol = i;
            mapping.isOyo = true;
            break;
          case "hub":
            if (mapping.hubCol == -1) mapping.hubCol = i;
            mapping.isOyo = true;
            break;
          case "landmark":
            if (mapping.landmarkCol == -1) mapping.landmarkCol = i;
            break;
          case "pin":
          case "pincode":
          case "postalcode":
            if (mapping.pinCol == -1) mapping.pinCol = i;
            mapping.isOyo = true;
            break;
          case "maplink":
          case "map":
          case "maps":
          case "googlemaps":
          case "mapslink":
            if (mapping.mapLinkCol == -1) mapping.mapLinkCol = i;
            mapping.isOyo = true;
            break;
          case "storecode":
          case "partycode":
          case "code":
            if (mapping.storeCodeCol == -1) mapping.storeCodeCol = i;
            break;
          case "phone":
          case "phonenum":
          case "phonenumber":
            if (mapping.phoneCol == -1) mapping.phoneCol = i;
            break;
          case "email":
            if (mapping.emailCol == -1) mapping.emailCol = i;
            break;
          case "typestoredistributorwarehouse":
          case "storedistributorwarehouse":
          case "typewarehousestore":
          case "storetype":
          case "type":
          case "warehousestore":
            if (mapping.storeTypeCol == -1) mapping.storeTypeCol = i;
            break;
          case "supersubstockistwarehouse":
          case "supersubstockistdistributor":
          case "subsuperstockistdistributor":
          case "subsuperstockistwarehouse":
          case "supersubstockist":
          case "subsuperstockist":
          case "stockisttype":
          case "stockist":
            if (mapping.stockistTypeCol == -1) mapping.stockistTypeCol = i;
            break;
          case "commercial":
          case "commercialtype":
          case "commercialterms":
          case "commercialstockbasedfixedfixedstockmandays":
            if (mapping.commercialCol == -1) mapping.commercialCol = i;
            break;
          case "shift":
            if (mapping.shiftCol == -1) mapping.shiftCol = i;
            break;
          case "address":
            if (mapping.addressCol == -1) mapping.addressCol = i;
            break;
          case "city":
            if (mapping.cityCol == -1) mapping.cityCol = i;
            break;
          case "metrononmetro":
          case "ismetro":
          case "metro":
          case "metroclassification":
          case "metrostatus":
            if (mapping.metroCol == -1) mapping.metroCol = i;
            break;
          case "gstin":
          case "gstno":
          case "gstnumber":
          case "gst":
            if (mapping.gstinCol == -1) mapping.gstinCol = i;
            break;
          case "brand":
            if (mapping.brandCol == -1) mapping.brandCol = i;
            break;
          case "soh":
          case "stockqty":
          case "stockonhand":
            if (mapping.sohCol == -1) mapping.sohCol = i;
            break;
          case "stockvalue":
          case "value":
            if (mapping.stockValueCol == -1) mapping.stockValueCol = i;
            break;
          case "scheduleddate":
          case "scheduleddateoptional":
          case "scheduledauditdate":
          case "auditdate":
          case "scheduledon":
          case "fromdate":
          case "fromauditdate":
          case "startdate":
            if (mapping.fromDateCol == -1) {
              mapping.fromDateCol = i;
              mapping.scheduledDateCol = i;
            }
            break;
          case "todate":
          case "toauditdate":
          case "enddate":
            if (mapping.toDateCol == -1) mapping.toDateCol = i;
            break;
          case "fromtime":
          case "timefrom":
          case "from":
          case "arrivaltime":
          case "auditfrom":
          case "starttime":
            if (mapping.fromTimeCol == -1) mapping.fromTimeCol = i;
            break;
          case "totime":
          case "timeto":
          case "to":
          case "departuretime":
          case "auditto":
          case "endtime":
            if (mapping.toTimeCol == -1) mapping.toTimeCol = i;
            break;
          case "internalteam":
          case "internalteams":
          case "internalteamauditors":
          case "auditors":
          case "internalauditors":
          case "internalauditor":
            if (mapping.internalTeamCol == -1) mapping.internalTeamCol = i;
            break;
          case "vendor":
          case "vendors":
            if (mapping.vendorCol == -1) mapping.vendorCol = i;
            break;
          case "vendorphonenos":
          case "vendorphoneno":
          case "vendorphonenum":
          case "vendorphonenumbers":
          case "vendorphonenumber":
          case "vendorphones":
          case "vendorphone":
            if (mapping.vendorPhoneCol == -1) mapping.vendorPhoneCol = i;
            break;
          case "vendorfee":
          case "vendorfees":
            if (mapping.vendorFeeCol == -1) mapping.vendorFeeCol = i;
            break;
          case "vendordayfee":
          case "vendordayfees":
            if (mapping.vendorDayFeeCol == -1) mapping.vendorDayFeeCol = i;
            break;
          case "vendornightfee":
          case "vendornightfees":
            if (mapping.vendorNightFeeCol == -1) mapping.vendorNightFeeCol = i;
            break;
          case "vendoragents":
          case "vendoragent":
          case "variables":
          case "variable":
            if (mapping.vendorAgentCol == -1) mapping.vendorAgentCol = i;
            break;
          case "vendoragentphonenos":
          case "vendoragentphoneno":
          case "vendoragentphonenum":
          case "vendoragentphonenumbers":
          case "vendoragentphonenumber":
          case "vendoragentphones":
          case "vendoragentphone":
          case "variablephonenos":
          case "variablephone":
            if (mapping.vendorAgentPhoneCol == -1) mapping.vendorAgentPhoneCol = i;
            break;
          case "freelancers":
          case "freelancer":
            if (mapping.freelancerCol == -1) mapping.freelancerCol = i;
            break;
          case "freelancersphonenos":
          case "freelancersphoneno":
          case "freelancerphonenos":
          case "freelancerphoneno":
          case "freelancersphonenum":
          case "freelancerphonenum":
          case "freelancersphonenumbers":
          case "freelancerphonenumber":
          case "freelancersphones":
          case "freelancersphone":
          case "freelancerphone":
            if (mapping.freelancerPhoneCol == -1) mapping.freelancerPhoneCol = i;
            break;
          case "freelancersfee":
          case "freelancerfee":
          case "freelancersfees":
          case "freelancerfees":
            if (mapping.freelancerFeeCol == -1) mapping.freelancerFeeCol = i;
            break;
          case "note":
          case "notes":
          case "remark":
          case "remarks":
          case "auditnote":
          case "auditnotes":
            if (mapping.noteCol == -1) mapping.noteCol = i;
            break;
          default:
            if (mapping.storeTypeCol == -1 && (val.startsWith("typewarehouse") || val.startsWith("typestore") || val.contains("warehousestore") || val.contains("storedistributorwarehouse"))) {
              mapping.storeTypeCol = i;
            } else if (mapping.commercialCol == -1 && val.contains("commercial")) {
              mapping.commercialCol = i;
            } else if (mapping.stockistTypeCol == -1 && (val.contains("stockist") || val.contains("substockist") || val.contains("superstockist") || val.contains("distributor"))) {
              mapping.stockistTypeCol = i;
            } else if (mapping.proformaNumCol == -1 && (val.contains("proforma") && (val.contains("no") || val.contains("num")))) {
              mapping.proformaNumCol = i;
            } else if (mapping.proformaAmountCol == -1 && (val.contains("proforma") && (val.contains("amt") || val.contains("amount")))) {
              mapping.proformaAmountCol = i;
            } else if (mapping.rbmNumCol == -1 && ((val.contains("rbm") || val.contains("rmb")) && (val.contains("no") || val.contains("num") || val.contains("phone")))) {
              mapping.rbmNumCol = i;
            } else if (mapping.clientCol == -1 && val.contains("client")) {
              mapping.clientCol = i;
            } else if (mapping.storeCodeCol == -1 && (val.contains("partycode") || val.contains("storecode"))) {
              mapping.storeCodeCol = i;
            } else if (mapping.vendorAgentPhoneCol == -1 && val.contains("vendor") && val.contains("agent") && (val.contains("phone") || val.contains("no") || val.contains("num"))) {
              mapping.vendorAgentPhoneCol = i;
            } else if (mapping.vendorAgentCol == -1 && val.contains("vendor") && val.contains("agent")) {
              mapping.vendorAgentCol = i;
            } else if (mapping.vendorPhoneCol == -1 && val.contains("vendor") && (val.contains("phone") || val.contains("no") || val.contains("num"))) {
              mapping.vendorPhoneCol = i;
            } else if (mapping.vendorDayFeeCol == -1 && val.contains("vendor") && val.contains("day") && val.contains("fee")) {
              mapping.vendorDayFeeCol = i;
            } else if (mapping.vendorNightFeeCol == -1 && val.contains("vendor") && val.contains("night") && val.contains("fee")) {
              mapping.vendorNightFeeCol = i;
            } else if (mapping.vendorFeeCol == -1 && val.contains("vendor") && val.contains("fee")) {
              mapping.vendorFeeCol = i;
            } else if (mapping.vendorCol == -1 && (val.equals("vendor") || val.equals("vendors"))) {
              mapping.vendorCol = i;
            } else if (mapping.freelancerPhoneCol == -1 && val.contains("freelancer") && (val.contains("phone") || val.contains("no") || val.contains("num"))) {
              mapping.freelancerPhoneCol = i;
            } else if (mapping.freelancerFeeCol == -1 && val.contains("freelancer") && val.contains("fee")) {
              mapping.freelancerFeeCol = i;
            } else if (mapping.freelancerCol == -1 && val.contains("freelancer")) {
              mapping.freelancerCol = i;
            } else if (mapping.noteCol == -1 && (val.contains("note") || val.contains("remark"))) {
              mapping.noteCol = i;
            }
            break;
        }
      }

      if (mapping.isOyo) {
        mapping.isLegacy = false;
      } else if (mapping.storeTypeCol == -1 && mapping.brandCol == -1 && mapping.shiftCol == -1) {
        mapping.isLegacy = true;
      }

      return mapping;
    }
  }

}
