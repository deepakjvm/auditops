package com.adjectus.auditops.proforma;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import com.adjectus.auditops.proforma.dto.AuditCellError;
import com.adjectus.auditops.proforma.dto.AuditModification;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import lombok.extern.slf4j.Slf4j;
import me.xdrop.fuzzywuzzy.FuzzySearch;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditService;
import com.adjectus.auditops.audit.AuditSpecifications;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityFuzzySearchService;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.proforma.dto.PiAuditFilters;
import com.adjectus.auditops.proforma.dto.PiAuditResponse;
import com.adjectus.auditops.proforma.dto.PiShow;
import com.adjectus.auditops.proforma.dto.ProformaClientLi;
import com.adjectus.auditops.proforma.dto.ProformaCreateResponse;
import com.adjectus.auditops.proforma.dto.ProformaFilters;
import com.adjectus.auditops.proforma.dto.ProformaShow;
import com.adjectus.auditops.proforma.dto.ProformaSummaryResponse;
import com.adjectus.auditops.storage.StorageService;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.StockistType;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.store.StoreTypeRepository;

@Slf4j
@Service
public class ProformaService {
  private final ProformaRepository repo;
  private final AuditRepository auditRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final DataFormatter ssDataFormatter = new DataFormatter();
  private final CityRepository cityRepo;
  private final ClientRepository clientRepo;
  private final StoreRepository storeRepo;
  private final BrandRepository brandRepo;
  private final StoreTypeRepository storeTypeRepo;
  private final StorageService storageService;
  private final AuditService auditService;
  private final ProjectMgrRepository projectMgrRepo;
  private final CityFuzzySearchService cityFuzzySearchService;
  private final InternalAuditorRepository internalAuditorRepo;

  public ProformaService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      ProformaRepository proformaRepository,
      CityRepository cityRepository,
      ClientRepository clientRepository,
      StoreRepository storeRepository,
      BrandRepository brandRepository,
      StoreTypeRepository storeTypeRepository,
      StorageService storageService,
      AuditService auditService,
      ProjectMgrRepository projectMgrRepository,
      CityFuzzySearchService cityFuzzySearchService,
      InternalAuditorRepository internalAuditorRepository) {
    this.repo = proformaRepository;
    this.auditRepo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.cityRepo = cityRepository;
    this.clientRepo = clientRepository;
    this.storeRepo = storeRepository;
    this.brandRepo = brandRepository;
    this.storeTypeRepo = storeTypeRepository;
    this.storageService = storageService;
    this.auditService = auditService;
    this.projectMgrRepo = projectMgrRepository;
    this.cityFuzzySearchService = cityFuzzySearchService;
    this.internalAuditorRepo = internalAuditorRepository;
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
    return candidateNames.stream()
        .filter(Objects::nonNull)
        .map(String::trim)
        .filter(s -> !s.isBlank())
        .distinct()
        .filter(candidate -> FuzzySearch.tokenSetRatio(normalizedQuery, candidate.toLowerCase(Locale.ROOT)) >= 70)
        .sorted(Comparator.comparingInt(candidate -> -FuzzySearch.tokenSetRatio(normalizedQuery, candidate.toLowerCase(Locale.ROOT))))
        .limit(3)
        .toList();
  }

  public Page<ProformaClientLi> getProformaLis(String clientQry, Pageable pageable) {
    return auditRepo.getProformaLis(
        clientQry != null ? clientQry : "",
        auditService.getCurrentPmEmailOrNull(),
        pageable);
  }

  public ProformaSummaryResponse getAggregates(String clientQry) {
    String q = clientQry != null ? clientQry.trim() : "";
    String pmEmail = auditService.getCurrentPmEmailOrNull();
    long clientsCount = auditRepo.countProformaClients(q, pmEmail);
    long proformasCount = auditRepo.countProformas(q, pmEmail);
    long auditsCount = auditRepo.countProformaAudits(q, pmEmail);
    long totalAmount = auditRepo.sumProformaAmount(q, pmEmail);
    return new ProformaSummaryResponse(clientsCount, proformasCount, auditsCount, totalAmount);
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
        "Client*",
        "RBM",
        "RMB No.",
        "Proforma No.*",
        "Proforma Amount*",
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

    if (!mapping.isLegacy) {
      List<String> missingCols = new ArrayList<>();
      if (hasImportHeaders) {
        if (mapping.clientCol == -1) missingCols.add("Client*");
        if (mapping.proformaNumCol == -1) missingCols.add("Proforma No.*");
        if (mapping.proformaAmountCol == -1) missingCols.add("Proforma Amount*");
      }
      if (mapping.storeTypeCol == -1) missingCols.add("Type (Warehouse, Store, ...)*");
      if (mapping.brandCol == -1) missingCols.add("Brand*");
      if (mapping.cityCol == -1) missingCols.add("City*");
      if (mapping.shiftCol == -1) missingCols.add("Shift*");

      if (!missingCols.isEmpty()) {
        fileErrors.add("Missing required column(s): " + String.join(", ", missingCols));
      }
    }

    List<String> columns =
        mapping.isLegacy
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
                    "storeType",
                    "brand",
                    "city",
                    "shift",
                    "store",
                    "storeCode",
                    "phone",
                    "email",
                    "stockistType",
                    "address",
                    "soh",
                    "stockValue",
                    "scheduledDate",
                    "fromTime",
                    "toTime",
                    "internalTeam")
                : List.of(
                    "storeType",
                    "brand",
                    "city",
                    "shift",
                    "store",
                    "storeCode",
                    "phone",
                    "email",
                    "stockistType",
                    "address",
                    "soh",
                    "stockValue",
                    "scheduledDate",
                    "fromTime",
                    "toTime",
                    "internalTeam");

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
          auditorsByFirstName.computeIfAbsent(fName, k -> new ArrayList<>()).add(auditor);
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

      if (mapping.isLegacy) {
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

        if (storeCode == null || storeCode.isBlank()) {
          String msg = "Store code is required";
          rowErrors.put("storeCode", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "storeCode", "Store Code", msg, ""));
        }
        if (cityName == null || cityName.isBlank()) {
          String msg = "City is required";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City", msg, ""));
        } else if (!validCityNames.contains(cityName.trim().toLowerCase(Locale.ROOT))) {
          String trimmedCity = cityName.trim();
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
      } else {
        String storeTypeStr = mapping.storeTypeCol != -1 ? getString(row.getCell(mapping.storeTypeCol)) : null;
        String brandName = mapping.brandCol != -1 ? getString(row.getCell(mapping.brandCol)) : null;
        String cityName = mapping.cityCol != -1 ? getString(row.getCell(mapping.cityCol)) : null;
        String shiftStr = mapping.shiftCol != -1 ? getString(row.getCell(mapping.shiftCol)) : null;
        String storeName = mapping.storeCol != -1 ? getString(row.getCell(mapping.storeCol)) : "";
        String storeCode = mapping.storeCodeCol != -1 ? getString(row.getCell(mapping.storeCodeCol)) : null;
        String phone = mapping.phoneCol != -1 ? getString(row.getCell(mapping.phoneCol)) : "";
        String email = mapping.emailCol != -1 ? getString(row.getCell(mapping.emailCol)) : "";
        String stockistTypeStr = mapping.stockistTypeCol != -1 ? getString(row.getCell(mapping.stockistTypeCol)) : "";
        String address = mapping.addressCol != -1 ? getString(row.getCell(mapping.addressCol)) : null;
        Cell sohCell = mapping.sohCol != -1 ? row.getCell(mapping.sohCol) : null;
        Cell stockValueCell = mapping.stockValueCol != -1 ? row.getCell(mapping.stockValueCol) : null;
        Cell scheduledDateCell = mapping.scheduledDateCol != -1 ? row.getCell(mapping.scheduledDateCol) : null;
        Cell fromTimeCell = mapping.fromTimeCol != -1 ? row.getCell(mapping.fromTimeCol) : null;
        Cell toTimeCell = mapping.toTimeCol != -1 ? row.getCell(mapping.toTimeCol) : null;
        Cell internalTeamCell = mapping.internalTeamCol != -1 ? row.getCell(mapping.internalTeamCol) : null;

        if (hasImportHeaders) {
          String clientVal = mapping.clientCol != -1 ? getString(row.getCell(mapping.clientCol)) : null;
          if (clientVal == null || clientVal.isBlank()) {
            clientVal = clientName;
          }
          String rbmVal = mapping.rbmCol != -1 ? getString(row.getCell(mapping.rbmCol)) : null;
          if (rbmVal == null || rbmVal.isBlank()) {
            rbmVal = regionalBizMgr;
          }
          String rbmNumVal = mapping.rbmNumCol != -1 ? getString(row.getCell(mapping.rbmNumCol)) : null;
          if (rbmNumVal == null || rbmNumVal.isBlank()) {
            rbmNumVal = rbmNum;
          }
          String proformaNumVal = mapping.proformaNumCol != -1 ? getString(row.getCell(mapping.proformaNumCol)) : null;
          Cell proformaAmountCell = mapping.proformaAmountCol != -1 ? row.getCell(mapping.proformaAmountCol) : null;
          String proformaAmountRaw = proformaAmountCell != null ? ssDataFormatter.formatCellValue(proformaAmountCell).trim() : "";

          rowData.put("client", clientVal != null ? clientVal : "");
          rowData.put("rbm", rbmVal != null ? rbmVal : "");
          rowData.put("rbmNum", rbmNumVal != null ? rbmNumVal : "");
          rowData.put("proformaNum", proformaNumVal != null ? proformaNumVal : "");
          rowData.put("proformaAmount", proformaAmountRaw);

          if (clientVal == null || clientVal.isBlank()) {
            String msg = "Client is required";
            rowErrors.put("client", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "client", "Client*", msg, ""));
          }

          if (rbmNumVal != null && !rbmNumVal.isBlank()) {
            String cleanPhone = rbmNumVal.replaceAll("[^0-9]", "");
            if (cleanPhone.length() != 10) {
              String msg = "RMB phone number must be 10 digits";
              rowErrors.put("rbmNum", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "rbmNum", "RMB No.", msg, rbmNumVal));
            }
          }

          if (proformaNumVal == null || proformaNumVal.isBlank()) {
            String msg = "Proforma number is required";
            rowErrors.put("proformaNum", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaNum", "Proforma No.*", msg, ""));
          }

          if (proformaAmountRaw.isBlank()) {
            String msg = "Proforma amount is required";
            rowErrors.put("proformaAmount", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "Proforma Amount*", msg, ""));
          } else {
            try {
              double parsedAmt = Double.parseDouble(proformaAmountRaw.replaceAll("[^0-9.]", ""));
              if (parsedAmt <= 0) {
                String msg = "Proforma amount must be greater than 0";
                rowErrors.put("proformaAmount", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "Proforma Amount*", msg, proformaAmountRaw));
              }
            } catch (Exception e) {
              String msg = "Proforma amount must be a valid number";
              rowErrors.put("proformaAmount", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "Proforma Amount*", msg, proformaAmountRaw));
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
                piDocUrl = "/api/proformas/" + optPi.get().getId() + "/invoice-document";
              }
            }
          }
          rowData.put("hasPiDocument", hasPiDoc);
          rowData.put("piDocumentUrl", piDocUrl);
        }

        rowData.put("storeType", storeTypeStr != null ? storeTypeStr : "");
        rowData.put("brand", brandName != null ? brandName : "");
        rowData.put("city", cityName != null ? cityName : "");
        rowData.put("shift", shiftStr != null ? shiftStr : "");
        rowData.put("store", storeName != null ? storeName : "");
        rowData.put("storeCode", storeCode != null ? storeCode : "");
        rowData.put("phone", phone != null ? phone : "");
        rowData.put("email", email != null ? email : "");
        rowData.put("stockistType", stockistTypeStr != null ? stockistTypeStr : "");
        rowData.put("address", address != null ? address : "");

        String sohRaw = sohCell != null ? ssDataFormatter.formatCellValue(sohCell).trim() : "";
        rowData.put("soh", sohRaw);

        String stockValueRaw = stockValueCell != null ? ssDataFormatter.formatCellValue(stockValueCell).trim() : "";
        rowData.put("stockValue", stockValueRaw);

        String scheduledDateRaw = scheduledDateCell != null ? ssDataFormatter.formatCellValue(scheduledDateCell).trim() : "";
        rowData.put("scheduledDate", scheduledDateRaw);

        String fromTimeRaw = fromTimeCell != null ? ssDataFormatter.formatCellValue(fromTimeCell).trim() : "";
        rowData.put("fromTime", fromTimeRaw);

        String toTimeRaw = toTimeCell != null ? ssDataFormatter.formatCellValue(toTimeCell).trim() : "";
        rowData.put("toTime", toTimeRaw);

        String internalTeamRaw = internalTeamCell != null ? ssDataFormatter.formatCellValue(internalTeamCell).trim() : "";
        rowData.put("internalTeam", internalTeamRaw);

        // 1. Store Type
        if (storeTypeStr == null || storeTypeStr.isBlank()) {
          String msg = "Store type is required (e.g. Warehouse, Store, Retail)";
          rowErrors.put("storeType", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "storeType", "Type*", msg, ""));
        }

        // 2. Brand
        if (brandName == null || brandName.isBlank()) {
          String msg = "Brand is required";
          rowErrors.put("brand", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "brand", "Brand*", msg, ""));
        }

        // 3. City
        if (cityName == null || cityName.isBlank()) {
          String msg = "City is required";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, ""));
        } else {
          String trimmedCity = cityName.trim();
          if (!validCityNames.contains(trimmedCity.toLowerCase(Locale.ROOT))) {
            Optional<City> closeMatch = cityFuzzySearchService.findCloseCityMatch(trimmedCity, allCities);
            if (closeMatch.isPresent()) {
              String canonicalName = closeMatch.get().getName().trim();
              rowData.put("city", canonicalName);
              AuditModification mod =
                  new AuditModification(
                      dataRowIndex,
                      displayRowNum,
                      "city",
                      "City*",
                      trimmedCity,
                      canonicalName,
                      "Auto-corrected close typo (Levenshtein match)");
              modifications.add(mod);
              rowModifications.put(
                  "city",
                  Map.of(
                      "originalValue", trimmedCity,
                      "modifiedValue", canonicalName,
                      "reason", "Auto-corrected close typo (Levenshtein match)"));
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

        // 6. Stockist Type
        if (stockistTypeStr != null && !stockistTypeStr.isBlank()) {
          String norm = stockistTypeStr.trim().toUpperCase(Locale.ROOT).replace("-", "_").replace(" ", "_");
          if (!"SUPER_STOCKIST".equals(norm) && !"SUB_STOCKIST".equals(norm)) {
            String msg = "Stockist type should be one of 'Super stockist' or 'Sub stockist'";
            rowErrors.put("stockistType", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "stockistType", "Super/Sub-stockist", msg, stockistTypeStr));
          }
        }

        // 7. SOH (optional)
        if (sohCell != null
            && !sohRaw.isBlank()
            && !sohRaw.equalsIgnoreCase("null")
            && !sohRaw.equalsIgnoreCase("n/a")
            && !sohRaw.equalsIgnoreCase("-")) {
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

        // 9. Stock Value (optional)
        if (stockValueCell != null && !stockValueRaw.isBlank() && !stockValueRaw.equalsIgnoreCase("null") && !stockValueRaw.equalsIgnoreCase("n/a") && !stockValueRaw.equalsIgnoreCase("-")) {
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

        // 10. Scheduled Date (optional)
        if (scheduledDateCell != null && !scheduledDateRaw.isBlank() && !scheduledDateRaw.equalsIgnoreCase("null") && !scheduledDateRaw.equalsIgnoreCase("n/a") && !scheduledDateRaw.equalsIgnoreCase("-")) {
          LocalDate parsedDate = null;
          if (scheduledDateCell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(scheduledDateCell)) {
            parsedDate = scheduledDateCell.getLocalDateTimeCellValue().toLocalDate();
          } else {
            for (DateTimeFormatter fmt : DATE_FORMATTERS) {
              try {
                parsedDate = LocalDate.parse(scheduledDateRaw, fmt);
                break;
              } catch (Exception ignored) {}
            }
            if (parsedDate == null) {
              try {
                parsedDate = LocalDateTime.parse(scheduledDateRaw, DateTimeFormatter.ISO_DATE_TIME).toLocalDate();
              } catch (Exception ignored) {}
            }
          }

          if (parsedDate == null) {
            String msg = "Invalid scheduled date '" + scheduledDateRaw + "'. Expected format: YYYY-MM-DD or DD/MM/YYYY.";
            rowErrors.put("scheduledDate", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "scheduledDate", "Scheduled Date", msg, scheduledDateRaw));
          } else {
            rowData.put("scheduledDate", parsedDate.toString());
            if (!parsedDate.isAfter(LocalDate.now())) {
              String msg = "Scheduled date must be after the current date (" + LocalDate.now() + ").";
              rowErrors.put("scheduledDate", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "scheduledDate", "Scheduled Date", msg, scheduledDateRaw));
            }
          }
        }

        // 10. From Time and To Time (optional, but only providing from or only providing to is invalid)
        boolean hasFrom = isValuePresent(fromTimeCell, fromTimeRaw);
        boolean hasTo = isValuePresent(toTimeCell, toTimeRaw);

        if (hasFrom && !hasTo) {
          String msg = "To time is required when from time is provided";
          rowErrors.put("toTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time", msg, ""));
        } else if (!hasFrom && hasTo) {
          String msg = "From time is required when to time is provided";
          rowErrors.put("fromTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromTime", "From Time", msg, ""));
        } else if (hasFrom && hasTo) {
          LocalTime parsedFrom = parseLocalTime(fromTimeCell, fromTimeRaw);
          LocalTime parsedTo = parseLocalTime(toTimeCell, toTimeRaw);

          if (parsedFrom == null) {
            String msg = "Invalid time format for from time '" + fromTimeRaw + "'. Expected format: HH:mm (e.g. 09:00).";
            rowErrors.put("fromTime", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromTime", "From Time", msg, fromTimeRaw));
          } else {
            rowData.put("fromTime", parsedFrom.format(DateTimeFormatter.ofPattern("HH:mm")));
          }

          if (parsedTo == null) {
            String msg = "Invalid time format for to time '" + toTimeRaw + "'. Expected format: HH:mm (e.g. 18:00).";
            rowErrors.put("toTime", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time", msg, toTimeRaw));
          } else {
            rowData.put("toTime", parsedTo.format(DateTimeFormatter.ofPattern("HH:mm")));
          }

          if (parsedFrom != null && parsedTo != null && parsedTo.equals(parsedFrom)) {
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
            } else {
              // Not found in database
              invalidAuditors.add(trimmed);
              if (firstAuditorSuggestions.isEmpty()) {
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
    if (auditsFile == null || auditsFile.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audits file is required");
    }

    AuditsValidationResponse validation = validateAuditsFile(auditsFile, null, null, null, null);
    if (!validation.valid()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Cannot import audits file because it contains "
              + validation.errorCount()
              + " error(s). Please review and correct the file.");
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
          auditorsByFirstName.computeIfAbsent(fName, k -> new ArrayList<>()).add(auditor);
        }
      }
    }
    List<City> allCities = cityRepo.findAll();

    Map<String, ProformaInvoice> proformaMap = new HashMap<>();
    Map<String, Client> clientMap = new HashMap<>();

    List<Store> storesToSave = new ArrayList<>();
    List<Audit> auditsToSave = new ArrayList<>();
    List<List<InternalAuditor>> auditorsPerRow = new ArrayList<>();

    for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
      Row row = sheet.getRow(rowNum);
      if (row == null || isRowEmpty(row)) {
        continue;
      }

      String clientName =
          mapping.clientCol != -1 ? getString(row.getCell(mapping.clientCol)) : null;
      if (clientName == null || clientName.isBlank()) {
        clientName = "Default Client";
      }
      String rbm = mapping.rbmCol != -1 ? getString(row.getCell(mapping.rbmCol)) : null;
      String rbmNum = mapping.rbmNumCol != -1 ? getString(row.getCell(mapping.rbmNumCol)) : null;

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

      final String trimmedClient = clientName.trim();
      final String finalRbm = rbm != null && !rbm.isBlank() ? rbm.trim() : null;
      final String finalRbmNum = rbmNum != null && !rbmNum.isBlank() ? rbmNum.trim() : null;

      Client client =
          clientMap.computeIfAbsent(
              trimmedClient.toLowerCase(Locale.ROOT),
              k -> {
                return clientRepo
                    .findByNameIgnoreCase(trimmedClient)
                    .orElseGet(
                        () -> {
                          Client newC = new Client();
                          newC.setName(trimmedClient);
                          newC.setRegionalBizMgr(finalRbm);
                          newC.setRbmNum(finalRbmNum);
                          return clientRepo.save(newC);
                        });
              });

      if (finalRbm != null && client.getRegionalBizMgr() == null) {
        client.setRegionalBizMgr(finalRbm);
        client = clientRepo.save(client);
      }
      if (finalRbmNum != null && client.getRbmNum() == null) {
        client.setRbmNum(finalRbmNum);
        client = clientRepo.save(client);
      }

      ProformaInvoice proforma = proformaMap.get(normalizedPiNum);
      if (proforma == null) {
        Optional<ProformaInvoice> existing = repo.findByNumber(normalizedPiNum);
        if (existing.isPresent()) {
          proforma = existing.get();
          if ((proforma.getInvoiceDocumentUrl() == null || proforma.getInvoiceDocumentUrl().isBlank())
              && piDocFiles != null
              && piDocFiles.containsKey(normalizedPiNum)) {
            MultipartFile piDoc = piDocFiles.get(normalizedPiNum);
            if (piDoc != null && !piDoc.isEmpty()) {
              String url = storageService.upload(piDoc, "invoices");
              proforma.setInvoiceDocumentUrl(url);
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
          if (piDocFiles != null && piDocFiles.containsKey(normalizedPiNum)) {
            MultipartFile piDoc = piDocFiles.get(normalizedPiNum);
            if (piDoc != null && !piDoc.isEmpty()) {
              String url = storageService.upload(piDoc, "invoices");
              newPi.setInvoiceDocumentUrl(url);
            }
          }
          proforma = repo.save(newPi);
        }
        proformaMap.put(normalizedPiNum, proforma);
      }

      ParsedAuditRow parsedRow =
          processStandardRow(
              row, mapping, client, auditorByName, auditorsByFirstName, allCities);
      Store store = parsedRow.store();
      storesToSave.add(store);

      Audit audit = new Audit();
      audit.setStore(store);
      audit.setProforma(proforma);
      audit.setStockQty(parsedRow.stockQty());
      audit.setStockValue(parsedRow.stockValue());
      audit.setTimeFrom(parsedRow.timeFrom());
      audit.setTimeTo(parsedRow.timeTo());
      if (parsedRow.scheduledDate() != null) {
        audit.setScheduledDate(parsedRow.scheduledDate());
        audit.setScheduledAt(LocalDateTime.now());
      }
      if (parsedRow.internalAuditors() != null && !parsedRow.internalAuditors().isEmpty()) {
        audit.setAssignedAt(LocalDateTime.now());
      }
      auditsToSave.add(audit);
      auditorsPerRow.add(
          parsedRow.internalAuditors() != null ? parsedRow.internalAuditors() : List.of());
    }

    storeRepo.saveAll(storesToSave);
    List<Audit> savedAudits = auditRepo.saveAll(auditsToSave);

    List<AssignedEmployee> assignedEmployeesToSave = new ArrayList<>();
    for (int i = 0; i < savedAudits.size(); i++) {
      Audit audit = savedAudits.get(i);
      List<InternalAuditor> auditors = auditorsPerRow.get(i);
      for (InternalAuditor auditor : auditors) {
        AssignedEmployee ae = new AssignedEmployee();
        ae.setAudit(audit);
        ae.setEmployee(auditor);
        assignedEmployeesToSave.add(ae);
      }
    }
    if (!assignedEmployeesToSave.isEmpty()) {
      assignedEmpRepo.saveAll(assignedEmployeesToSave);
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

  @Transactional(rollbackFor = Exception.class)
  public ProformaCreateResponse createProforma(
      String number, Integer amount, MultipartFile auditsFile) throws IOException {
    return createProforma(number, amount, auditsFile, null, null, null, null, null, null);
  }

  @Transactional(rollbackFor = Exception.class)
  public ProformaCreateResponse createProforma(
      String number, Integer amount, MultipartFile auditsFile, MultipartFile invoiceDocument)
      throws IOException {
    return createProforma(
        number, amount, auditsFile, invoiceDocument, null, null, null, null, null);
  }

  @Transactional(rollbackFor = Exception.class)
  public ProformaCreateResponse createProforma(
      String number,
      Integer amount,
      MultipartFile auditsFile,
      MultipartFile invoiceDocument,
      MultipartFile purchaseOrderDocument)
      throws IOException {
    return createProforma(
        number, amount, auditsFile, invoiceDocument, purchaseOrderDocument, null, null, null, null);
  }

  public static String normalizeInvoiceNumber(String raw) {
    if (raw == null) {
      return null;
    }
    return raw.toUpperCase().replaceAll("[^A-Z0-9]", "");
  }

  @Transactional(rollbackFor = Exception.class)
  public ProformaCreateResponse createProforma(
      String number,
      Integer amount,
      MultipartFile auditsFile,
      MultipartFile invoiceDocument,
      MultipartFile purchaseOrderDocument,
      Long clientId,
      String clientName,
      String regionalBizMgr,
      String rbmNum)
      throws IOException {
    if (number == null || number.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Proforma invoice number is required");
    }
    String normalizedNumber = normalizeInvoiceNumber(number);
    if (normalizedNumber.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Proforma invoice number must contain alphanumeric characters");
    }
    if (repo.existsByNumber(normalizedNumber)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Proforma invoice number '"
              + number
              + "' is already in use (duplicates existing invoice '"
              + normalizedNumber
              + "')");
    }

    Workbook workbook = WorkbookFactory.create(auditsFile.getInputStream());
    Sheet sheet = workbook.getSheetAt(0);

    Client client = resolveClient(sheet, clientId, clientName, regionalBizMgr, rbmNum);
    log.info(
        "Creating proforma invoice '{}' for client '{}' (amount: {}) from file '{}'",
        number,
        client.getName(),
        amount,
        auditsFile != null ? auditsFile.getOriginalFilename() : "unknown");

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
          auditorsByFirstName.computeIfAbsent(fName, k -> new ArrayList<>()).add(auditor);
        }
      }
    }
    List<City> allCities = cityRepo.findAll();

    List<ParsedAuditRow> parsedRows = new ArrayList<>();

    if (mapping.isLegacy) {
      StoreType defaultStoreType =
          storeTypeRepo
              .findByName("Distributor")
              .or(() -> storeTypeRepo.findAll().stream().findFirst())
              .orElse(null);

      Brand defaultBrand =
          brandRepo
              .findByNameAndClient("Not specified", client)
              .or(() -> brandRepo.findFirstByClient(client))
              .orElseGet(
                  () -> {
                    Brand brand = new Brand();
                    brand.setName("Not specified");
                    brand.setClient(client);
                    return brandRepo.save(brand);
                  });

      List<Store> legacyStores = new ArrayList<>();
      for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
        Row row = sheet.getRow(rowNum);
        if (row == null || isRowEmpty(row)) {
          continue;
        }
        processLegacyRow(row, legacyStores, defaultStoreType, defaultBrand);
      }
      for (Store s : legacyStores) {
        parsedRows.add(new ParsedAuditRow(s, null, null, null, null, null, List.of()));
      }
    } else {
      validateRequiredHeaders(mapping);

      for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
        Row row = sheet.getRow(rowNum);
        if (row == null || isRowEmpty(row)) {
          continue;
        }
        ParsedAuditRow parsedRow =
            processStandardRow(row, mapping, client, auditorByName, auditorsByFirstName, allCities);
        parsedRows.add(parsedRow);
      }
    }

    List<Store> storesToSave = parsedRows.stream().map(ParsedAuditRow::store).toList();
    storeRepo.saveAll(storesToSave);

    final ProformaInvoice proforma =
        saveProforma(number, amount, invoiceDocument, purchaseOrderDocument);

    List<Audit> audits = new ArrayList<>();
    List<List<InternalAuditor>> auditorsPerRow = new ArrayList<>();

    for (ParsedAuditRow p : parsedRows) {
      Audit audit = new Audit();
      audit.setStore(p.store());
      audit.setProforma(proforma);
      audit.setStockQty(p.stockQty());
      audit.setStockValue(p.stockValue());
      audit.setTimeFrom(p.timeFrom());
      audit.setTimeTo(p.timeTo());
      if (p.scheduledDate() != null) {
        audit.setScheduledDate(p.scheduledDate());
        audit.setScheduledAt(LocalDateTime.now());
      }
      if (p.internalAuditors() != null && !p.internalAuditors().isEmpty()) {
        audit.setAssignedAt(LocalDateTime.now());
      }
      audits.add(audit);
      auditorsPerRow.add(p.internalAuditors() != null ? p.internalAuditors() : List.of());
    }

    List<Audit> savedAudits = auditRepo.saveAll(audits);

    List<AssignedEmployee> assignedEmployeesToSave = new ArrayList<>();
    for (int i = 0; i < savedAudits.size(); i++) {
      Audit audit = savedAudits.get(i);
      List<InternalAuditor> auditors = auditorsPerRow.get(i);
      for (InternalAuditor auditor : auditors) {
        AssignedEmployee ae = new AssignedEmployee();
        ae.setAudit(audit);
        ae.setEmployee(auditor);
        assignedEmployeesToSave.add(ae);
      }
    }
    if (!assignedEmployeesToSave.isEmpty()) {
      assignedEmpRepo.saveAll(assignedEmployeesToSave);
      log.info(
          "Assigned {} internal auditor assignment(s) across {} audit(s) for proforma '{}'",
          assignedEmployeesToSave.size(),
          savedAudits.size(),
          proforma.getNumber());
    }
    log.info(
        "Proforma invoice '{}' created successfully (ID: {}) with {} audit(s) (Invoice doc: {}, PO doc: {})",
        proforma.getNumber(),
        proforma.getId(),
        savedAudits.size(),
        proforma.getInvoiceDocumentUrl() != null,
        proforma.getPurchaseOrderDocumentUrl() != null);

    return new ProformaCreateResponse(
        proforma.getId(),
        proforma.getNumber(),
        proforma.getAmount(),
        proforma.getGst(),
        proforma.getCreationDate(),
        savedAudits,
        proforma.getInvoiceDocumentUrl(),
        proforma.getPurchaseOrderDocumentUrl());
  }

  private void validateRequiredHeaders(ColumnMapping mapping) {
    List<String> missingCols = new ArrayList<>();
    if (mapping.storeTypeCol == -1) missingCols.add("Type (Warehouse, Store, ...)*");
    if (mapping.brandCol == -1) missingCols.add("Brand*");
    if (mapping.cityCol == -1) missingCols.add("City*");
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
      Map<String, InternalAuditor> auditorByName,
      Map<String, List<InternalAuditor>> auditorsByFirstName,
      List<City> allCities) {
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

    String stockistTypeStr =
        mapping.stockistTypeCol != -1 ? getString(row.getCell(mapping.stockistTypeCol)) : null;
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
            HttpStatus.BAD_REQUEST,
            "Stockist type should be one of super stockist or sub stockist at row " + (rowNum + 1));
      }
    }

    String storeTypeStr = getString(row.getCell(mapping.storeTypeCol));
    if (storeTypeStr == null || storeTypeStr.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Store type is required at row " + (rowNum + 1));
    }
    String trimmedStoreType = storeTypeStr.trim();
    StoreType storeType =
        storeTypeRepo
            .findByName(trimmedStoreType)
            .orElseGet(
                () -> {
                  StoreType st = new StoreType();
                  st.setName(trimmedStoreType);
                  return storeTypeRepo.save(st);
                });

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
    if (cityName == null || cityName.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "City is required at row " + (rowNum + 1));
    }
    String trimmedCity = cityName.trim();
    City city =
        cityRepo
            .findByName(trimmedCity)
            .or(
                () ->
                    allCities.stream()
                        .filter(c -> c.getName().equalsIgnoreCase(trimmedCity))
                        .findFirst())
            .or(() -> cityFuzzySearchService.findCloseCityMatch(trimmedCity, allCities))
            .orElseThrow(
                () -> {
                  List<String> suggestions = cityFuzzySearchService.suggestCities(trimmedCity);
                  String msg = cityFuzzySearchService.formatInvalidCityMessage(trimmedCity, suggestions);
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
    Brand brand =
        brandRepo
            .findByNameAndClient(trimmedBrand, client)
            .orElseGet(
                () -> {
                  Brand b = new Brand();
                  b.setName(trimmedBrand);
                  b.setClient(client);
                  return brandRepo.save(b);
                });

    Integer soh =
        mapping.sohCol != -1
            ? parseOptionalInteger(row.getCell(mapping.sohCol), "SOH", rowNum)
            : null;
    Integer stockValue =
        mapping.stockValueCol != -1
            ? parseOptionalInteger(row.getCell(mapping.stockValueCol), "Stock value", rowNum)
            : null;

    Store store = new Store();
    store.setName(storeName != null && !storeName.isBlank() ? storeName.trim() : null);
    store.setCode(storeCode != null && !storeCode.isBlank() ? storeCode.trim() : null);
    store.setPhoneNum(phone != null && !phone.isBlank() ? phone.trim() : null);
    store.setEmail(email != null && !email.isBlank() ? email.trim() : null);
    store.setStockistType(stockistType);
    store.setStoreType(storeType);
    store.setShift(shift);
    store.setAddress(address != null && !address.isBlank() ? address.trim() : null);
    store.setCity(city);
    store.setBrand(brand);
    LocalDate scheduledDate =
        mapping.scheduledDateCol != -1
            ? parseLocalDate(row.getCell(mapping.scheduledDateCol), "Scheduled date", rowNum)
            : null;

    LocalTime fromTime =
        mapping.fromTimeCol != -1
            ? parseOptionalLocalTime(row.getCell(mapping.fromTimeCol), "From time", rowNum)
            : null;
    LocalTime toTime =
        mapping.toTimeCol != -1
            ? parseOptionalLocalTime(row.getCell(mapping.toTimeCol), "To time", rowNum)
            : null;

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
    if (fromTime != null && toTime != null && toTime.equals(fromTime)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Departure time cannot be the same as arrival time at row " + (rowNum + 1) + ".");
    }

    List<InternalAuditor> internalAuditors = new ArrayList<>();
    if (mapping.internalTeamCol != -1) {
      String internalTeamStr = getString(row.getCell(mapping.internalTeamCol));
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
                      + (rowNum + 1) + ": "
                      + firstNameMatches.stream().map(InternalAuditor::getName).collect(Collectors.joining(", "))
                      + ". Please specify the full name.");
            } else {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST,
                  "Internal auditor '" + trimmed + "' at row " + (rowNum + 1) + " does not exist in the database.");
            }
          }
          if (seenIds.add(auditor.getId())) {
            internalAuditors.add(auditor);
          }
        }
      }
    }

    if (!internalAuditors.isEmpty() && scheduledDate == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Scheduled date is required when internal team auditors are assigned at row " + (rowNum + 1) + ".");
    }

    return new ParsedAuditRow(store, soh, stockValue, scheduledDate, fromTime, toTime, internalAuditors);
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
        LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
        validateScheduledDateFuture(date, rowNum);
        return date;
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
        LocalDate date = LocalDate.parse(str, formatter);
        validateScheduledDateFuture(date, rowNum);
        return date;
      } catch (DateTimeParseException ignored) {
      }
    }
    try {
      LocalDate date = LocalDateTime.parse(str, DateTimeFormatter.ISO_DATE_TIME).toLocalDate();
      validateScheduledDateFuture(date, rowNum);
      return date;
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

  private void validateScheduledDateFuture(LocalDate date, int rowNum) {
    if (date != null && !date.isAfter(LocalDate.now())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Scheduled date must be after the current date at row " + (rowNum + 1) + ".");
    }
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

  private Client resolveClient(
      Sheet sheet, Long clientId, String clientName, String regionalBizMgr, String rbmNum) {
    if (clientId != null) {
      Client client =
          clientRepo
              .findById(clientId)
              .orElseThrow(
                  () ->
                      new ResponseStatusException(
                          HttpStatus.BAD_REQUEST, "Client not found for id: " + clientId));
      updateClientRbmIfMissing(client, regionalBizMgr, rbmNum);
      return client;
    }

    if (clientName != null && !clientName.isBlank()) {
      String trimmedName = clientName.trim();
      Optional<Client> optClient = clientRepo.findByName(trimmedName);
      if (optClient.isPresent()) {
        Client client = optClient.get();
        updateClientRbmIfMissing(client, regionalBizMgr, rbmNum);
        return client;
      } else {
        Client newClient =
            new Client(
                null,
                trimmedName,
                regionalBizMgr != null ? regionalBizMgr.trim() : "",
                rbmNum != null ? rbmNum.trim() : "");
        return clientRepo.save(newClient);
      }
    }

    if (sheet.getLastRowNum() >= 1
        && sheet.getRow(1) != null
        && sheet.getRow(1).getCell(12) != null
        && !getString(sheet.getRow(1).getCell(12)).isBlank()) {
      return getValidatedClient(sheet);
    }

    return clientRepo.findAll().stream()
        .findFirst()
        .orElseThrow(
            () ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client must be specified"));
  }

  private void updateClientRbmIfMissing(Client client, String rbm, String rbmNum) {
    boolean changed = false;
    if (rbm != null
        && !rbm.isBlank()
        && (client.getRegionalBizMgr() == null || client.getRegionalBizMgr().isBlank())) {
      client.setRegionalBizMgr(rbm.trim());
      changed = true;
    }
    if (rbmNum != null
        && !rbmNum.isBlank()
        && (client.getRbmNum() == null || client.getRbmNum().isBlank())) {
      client.setRbmNum(rbmNum.trim());
      changed = true;
    }
    if (changed) {
      clientRepo.save(client);
    }
  }

  private ProformaInvoice saveProforma(
      String number,
      Integer amount,
      MultipartFile invoiceDocument,
      MultipartFile purchaseOrderDocument)
      throws IOException {
    ProformaInvoice proforma = new ProformaInvoice();
    proforma.setNumber(normalizeInvoiceNumber(number));
    proforma.setAmount(amount);
    proforma.setGst(amount != null ? (int) Math.round(amount * 0.18) : 0);
    proforma.setCreationDate(LocalDate.now());

    if (SecurityUtils.isCurrentUserPm()) {
      SecurityUtils.getCurrentUserEmail()
          .flatMap(projectMgrRepo::findByEmailIgnoreCase)
          .ifPresent(proforma::setProjectManager);
    }

    if (invoiceDocument != null && !invoiceDocument.isEmpty()) {
      String url = storageService.upload(invoiceDocument, "invoices");
      proforma.setInvoiceDocumentUrl(url);
    }

    if (purchaseOrderDocument != null && !purchaseOrderDocument.isEmpty()) {
      String poUrl = storageService.upload(purchaseOrderDocument, "purchase-orders");
      proforma.setPurchaseOrderDocumentUrl(poUrl);
    }

    return repo.save(proforma);
  }

  public ResponseEntity<byte[]> getInvoiceDocument(Long id) {
    Optional<ProformaInvoice> optPi = repo.findById(id);
    if (optPi.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    ProformaInvoice pi = optPi.get();
    if (pi.getInvoiceDocumentUrl() == null || pi.getInvoiceDocumentUrl().isBlank()) {
      return ResponseEntity.notFound().build();
    }
    byte[] data = storageService.download(pi.getInvoiceDocumentUrl());
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .body(data);
  }

  public ResponseEntity<byte[]> getPurchaseOrderDocument(Long id) {
    Optional<ProformaInvoice> optPi = repo.findById(id);
    if (optPi.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    ProformaInvoice pi = optPi.get();
    if (pi.getPurchaseOrderDocumentUrl() == null || pi.getPurchaseOrderDocumentUrl().isBlank()) {
      return ResponseEntity.notFound().build();
    }
    byte[] data = storageService.download(pi.getPurchaseOrderDocumentUrl());
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .body(data);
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
    Optional<City> optCity =
        cityRepo
            .findByName(trimmedCity)
            .or(
                () ->
                    cityRepo.findAll().stream()
                        .filter(c -> c.getName().equalsIgnoreCase(trimmedCity))
                        .findFirst());
    if (optCity.isEmpty()) {
      List<String> suggestions = cityFuzzySearchService.suggestCities(trimmedCity);
      String msg = cityFuzzySearchService.formatInvalidCityMessage(trimmedCity, suggestions);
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

  private Client getValidatedClient(Sheet sheet) {
    String firstClientName = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(12));
    String firstClientRbm = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(8));
    String firstClientRbmNum = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(9));

    Optional<Client> optClient = clientRepo.findByName(firstClientName);
    Client client;
    if (optClient.isEmpty()) {
      client =
          new Client(
              null,
              firstClientName,
              firstClientRbm != null ? firstClientRbm : "",
              firstClientRbmNum != null ? firstClientRbmNum : "");
      client = clientRepo.save(client);
    } else {
      client = optClient.get();
      if (!firstClientRbm.equals(client.getRegionalBizMgr())) {
        if (client.getRegionalBizMgr() == null || client.getRegionalBizMgr().isBlank()) {
          client.setRegionalBizMgr(firstClientRbm != null ? firstClientRbm : "");
          client = clientRepo.save(client);
        } else {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Regional Business Manager (RBM) '"
                  + firstClientRbm
                  + "' at row 2 column 9 does not match RBM '"
                  + client.getRegionalBizMgr()
                  + "' for the client '"
                  + client.getName()
                  + "' from the database.");
        }
      }
      if (!firstClientRbmNum.equals(client.getRbmNum())) {
        if (client.getRbmNum() == null || client.getRbmNum().isBlank()) {
          client.setRbmNum(firstClientRbmNum != null ? firstClientRbmNum : "");
          client = clientRepo.save(client);
        } else {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "RBM phone no. '"
                  + firstClientRbmNum
                  + "' at row 2 column 10 does not match the phone no. '"
                  + client.getRbmNum()
                  + "' for the client '"
                  + client.getName()
                  + "' from the database.");
        }
      }
    }

    for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
      Row row = sheet.getRow(rowNum);
      if (row == null) {
        continue;
      }

      String clientName = ssDataFormatter.formatCellValue(row.getCell(12));
      if (clientName == null || clientName.isBlank()) {
        continue;
      }
      String clientRbm = ssDataFormatter.formatCellValue(row.getCell(8));
      String clientRbmNum = ssDataFormatter.formatCellValue(row.getCell(9));

      if (!clientName.equals(firstClientName)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Client '"
                + clientName
                + "' at row "
                + (rowNum + 1)
                + " column does not match the client '"
                + firstClientName
                + "' from row 2.");
      } else if (!clientRbm.equals(firstClientRbm)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Regional Business Manager (RBM) '"
                + clientRbm
                + "' at row "
                + (rowNum + 1)
                + " column 9 does not match the RBM '"
                + firstClientRbm
                + "' from row 2.");
      } else if (!clientRbmNum.equals(firstClientRbmNum)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "RBM phone no. '"
                + clientRbmNum
                + "' at row "
                + (rowNum + 1)
                + " column 10 does not match the phone no. '"
                + firstClientRbmNum
                + "' from row 2.");
      }
    }

    return client;
  }

  private String getString(Cell cell) {
    if (cell == null) {
      return null;
    }
    String val = ssDataFormatter.formatCellValue(cell);
    return val != null ? val.trim() : null;
  }

  private record ParsedAuditRow(
      Store store,
      Integer stockQty,
      Integer stockValue,
      LocalDate scheduledDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      List<InternalAuditor> internalAuditors) {}

  private static class ColumnMapping {
    boolean isLegacy = false;
    int clientCol = -1;
    int rbmCol = -1;
    int rbmNumCol = -1;
    int proformaNumCol = -1;
    int proformaAmountCol = -1;
    int storeCol = -1;
    int storeCodeCol = -1;
    int phoneCol = -1;
    int emailCol = -1;
    int stockistTypeCol = -1;
    int storeTypeCol = -1;
    int shiftCol = -1;
    int addressCol = -1;
    int cityCol = -1;
    int brandCol = -1;
    int sohCol = -1;
    int stockValueCol = -1;
    int scheduledDateCol = -1;
    int fromTimeCol = -1;
    int toTimeCol = -1;
    int internalTeamCol = -1;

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
          case "storecode":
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
          case "typewarehousestore":
          case "storetype":
          case "type":
          case "warehousestore":
            if (mapping.storeTypeCol == -1) mapping.storeTypeCol = i;
            break;
          case "supersubstockistwarehouse":
          case "supersubstockist":
          case "stockisttype":
          case "stockist":
            if (mapping.stockistTypeCol == -1) mapping.stockistTypeCol = i;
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
            if (mapping.scheduledDateCol == -1) mapping.scheduledDateCol = i;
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
          default:
            if (mapping.storeTypeCol == -1 && (val.startsWith("typewarehouse") || val.contains("warehousestore"))) {
              mapping.storeTypeCol = i;
            } else if (mapping.stockistTypeCol == -1 && (val.contains("stockist") || val.contains("substockist") || val.contains("superstockist"))) {
              mapping.stockistTypeCol = i;
            } else if (mapping.proformaNumCol == -1 && (val.contains("proforma") && (val.contains("no") || val.contains("num")))) {
              mapping.proformaNumCol = i;
            } else if (mapping.proformaAmountCol == -1 && (val.contains("proforma") && (val.contains("amt") || val.contains("amount")))) {
              mapping.proformaAmountCol = i;
            } else if (mapping.rbmNumCol == -1 && ((val.contains("rbm") || val.contains("rmb")) && (val.contains("no") || val.contains("num") || val.contains("phone")))) {
              mapping.rbmNumCol = i;
            } else if (mapping.clientCol == -1 && val.contains("client")) {
              mapping.clientCol = i;
            }
            break;
        }
      }

      if (mapping.storeTypeCol == -1 && mapping.brandCol == -1 && mapping.shiftCol == -1) {
        mapping.isLegacy = true;
      }

      return mapping;
    }
  }

  public List<ProformaInvoice> getProformasForFilter(String query) {
    Specification<ProformaInvoice> spec = ProformaSpecifications.scopeToCurrentUser();
    if (query != null && !query.isBlank()) {
      spec = spec.and(ProformaSpecifications.hasNumberLike(query));
    }
    return repo.findAll(spec);
  }

  public Page<ProformaShow> getProformasForClient(
      Long clientId, ProformaFilters filters, Pageable pageable) {
    Specification<ProformaInvoice> spec =
        ProformaSpecifications.scopeToCurrentUser()
            .and(ProformaSpecifications.hasClientId(clientId))
            .and(ProformaSpecifications.hasNumberLike(filters != null ? filters.q() : null))
            .and(
                ProformaSpecifications.hasPiAmtBetween(
                    filters != null ? filters.piAmtRange() : null))
            .and(ProformaSpecifications.hasBrandId(filters != null ? filters.brandId() : null))
            .and(
                ProformaSpecifications.hasStoreType(filters != null ? filters.storeTypeId() : null))
            .and(ProformaSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                ProformaSpecifications.hasCreationDateBetween(
                    filters != null ? filters.creationRange() : null));
    Page<ProformaInvoice> proformasPage = repo.findAll(spec, pageable);
    List<ProformaInvoice> proformas = proformasPage.getContent();
    List<Audit> audits = auditRepo.findByProformaIn(proformas);
    Map<Long, List<Audit>> auditsByProformas =
        audits.stream().collect(Collectors.groupingBy(aud -> aud.getProforma().getId()));
    return new PageImpl<>(
        proformas.stream()
            .map(
                pro -> {
                  List<Audit> proAudits = auditsByProformas.getOrDefault(pro.getId(), List.of());
                  Client client =
                      proAudits.isEmpty()
                          ? null
                          : proAudits.get(0).getStore().getBrand().getClient();
                  String clientName = client != null ? client.getName() : null;
                  Long proClientId = client != null ? client.getId() : null;
                  long auditsCnt = proAudits.size();
                  return new ProformaShow(
                      pro.getId(),
                      pro.getNumber(),
                      pro.getAmount(),
                      proAudits.stream()
                          .map(aud -> aud.getStore().getBrand().getName())
                          .distinct()
                          .sorted()
                          .toList(),
                      proAudits.stream()
                          .map(aud -> aud.getStore().getStoreType().getName())
                          .distinct()
                          .sorted()
                          .toList(),
                      pro.getGst(),
                      pro.getCreationDate(),
                      clientName,
                      proClientId,
                      auditsCnt);
                })
            .toList(),
        proformasPage.getPageable(),
        proformasPage.getTotalElements());
  }

  public Page<ProformaShow> getAllProformas(ProformaFilters filters, Pageable pageable) {
    Long clientId = filters != null ? filters.clientId() : null;
    return getProformasForClient(clientId, filters, pageable);
  }

  public Page<PiAuditResponse> getProformaAudits(
      Long id, PiAuditFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.hasProformaId(id)
            .and(AuditSpecifications.hasStoreNameLike(filters != null ? filters.q() : null))
            .and(AuditSpecifications.hasCityId(filters != null ? filters.cityId() : null))
            .and(
                AuditSpecifications.hasScheduledDateBetween(
                    filters != null ? filters.effectiveScheduledRange() : null))
            .and(AuditSpecifications.hasStatus(filters != null ? filters.status() : null));

    Page<Audit> auditsPage = auditRepo.findAll(spec, pageable);
    List<Audit> audits = auditsPage.getContent();
    if (audits.isEmpty()) {
      return new PageImpl<>(List.of(), auditsPage.getPageable(), auditsPage.getTotalElements());
    }

    List<AssignedEmployee> assignedEmployees = assignedEmpRepo.findByAuditIn(audits);
    Set<Long> auditsWithAssignedEmps =
        assignedEmployees.stream().map(ae -> ae.getAudit().getId()).collect(Collectors.toSet());

    return new PageImpl<>(
        audits.stream()
            .map(
                audit -> {
                  String status;
                  if (audit.getCancelled() != null) {
                    status = "cancelled";
                  } else if (audit.getCompleted() != null) {
                    status = "completed";
                  } else if (audit.getVendor() != null
                      || auditsWithAssignedEmps.contains(audit.getId())) {
                    status = "assigned";
                  } else if (audit.getScheduledDate() == null) {
                    status = "pending";
                  } else {
                    status = "scheduled";
                  }

                  return new PiAuditResponse(
                      audit.getId(),
                      audit.getStore(),
                      audit.getStockQty(),
                      audit.getScheduledDate(),
                      status);
                })
            .toList(),
        auditsPage.getPageable(),
        auditsPage.getTotalElements());
  }

  public PiShow getPi(Long id) {
    return repo.findProjectedById(id);
  }

  @Transactional(rollbackFor = Exception.class)
  public ProformaInvoice cancelProforma(Long proformaId, String reason) {
    ProformaInvoice pi =
        repo.findById(proformaId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Proforma invoice with ID " + proformaId + " not found"));

    List<Audit> audits = auditRepo.findByProforma(pi);
    boolean hasCompleted = audits.stream().anyMatch(a -> a.getCompleted() != null);
    if (hasCompleted) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Cannot cancel proforma invoice containing completed audits");
    }

    String cancelReason =
        reason != null && !reason.isBlank()
            ? reason.trim()
            : "Cancelled proforma invoice #" + (pi.getNumber() != null ? pi.getNumber() : pi.getId());

    for (Audit audit : audits) {
      if (audit.getCancelled() == null) {
        auditService.cancelAudit(audit.getId(), cancelReason);
      }
    }

    return pi;
  }

  @Transactional(rollbackFor = Exception.class)
  public List<ProformaInvoice> cancelProformasBulk(List<Long> proformaIds, String reason) {
    if (proformaIds == null || proformaIds.isEmpty()) {
      return List.of();
    }
    List<ProformaInvoice> result = new ArrayList<>();
    for (Long id : proformaIds) {
      result.add(cancelProforma(id, reason));
    }
    return result;
  }
}
