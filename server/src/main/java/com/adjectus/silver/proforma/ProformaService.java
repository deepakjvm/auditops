package com.adjectus.silver.proforma;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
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
import com.adjectus.silver.audit.AssignedEmpRepository;
import com.adjectus.silver.audit.AssignedEmployee;
import com.adjectus.silver.audit.Audit;
import com.adjectus.silver.audit.AuditRepository;
import com.adjectus.silver.audit.AuditService;
import com.adjectus.silver.audit.AuditSpecifications;
import com.adjectus.silver.brand.Brand;
import com.adjectus.silver.brand.BrandRepository;
import com.adjectus.silver.city.City;
import com.adjectus.silver.city.CityRepository;
import com.adjectus.silver.client.Client;
import com.adjectus.silver.client.ClientRepository;
import com.adjectus.silver.proforma.dto.PiAuditFilters;
import com.adjectus.silver.proforma.dto.PiAuditResponse;
import com.adjectus.silver.proforma.dto.PiShow;
import com.adjectus.silver.proforma.dto.ProformaClientLi;
import com.adjectus.silver.proforma.dto.ProformaCreateResponse;
import com.adjectus.silver.proforma.dto.ProformaFilters;
import com.adjectus.silver.proforma.dto.ProformaShow;
import com.adjectus.silver.proforma.dto.ProformaSummaryResponse;
import com.adjectus.silver.storage.StorageService;
import com.adjectus.silver.store.Shift;
import com.adjectus.silver.store.StockistType;
import com.adjectus.silver.store.Store;
import com.adjectus.silver.store.StoreRepository;
import com.adjectus.silver.store.StoreType;
import com.adjectus.silver.store.StoreTypeRepository;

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
      AuditService auditService) {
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
  }

  public Page<ProformaClientLi> getProformaLis(String clientQry, Pageable pageable) {
    return auditRepo.getProformaLis(clientQry != null ? clientQry : "", pageable);
  }

  public ProformaSummaryResponse getAggregates(String clientQry) {
    String q = clientQry != null ? clientQry.trim() : "";
    long clientsCount = auditRepo.countProformaClients(q);
    long proformasCount = auditRepo.countProformas(q);
    long auditsCount = auditRepo.countProformaAudits(q);
    long totalAmount = auditRepo.sumProformaAmount(q);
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
        parsedRows.add(new ParsedAuditRow(s, null, null, null));
      }
    } else {
      validateRequiredHeaders(mapping);

      for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
        Row row = sheet.getRow(rowNum);
        if (row == null || isRowEmpty(row)) {
          continue;
        }
        ParsedAuditRow parsedRow = processStandardRow(row, mapping, client);
        parsedRows.add(parsedRow);
      }
    }

    List<Store> storesToSave = parsedRows.stream().map(ParsedAuditRow::store).toList();
    storeRepo.saveAll(storesToSave);

    final ProformaInvoice proforma =
        saveProforma(number, amount, invoiceDocument, purchaseOrderDocument);

    List<Audit> audits =
        parsedRows.stream()
            .map(
                (p) -> {
                  Audit audit = new Audit();
                  audit.setStore(p.store());
                  audit.setProforma(proforma);
                  audit.setStockQty(p.stockQty());
                  audit.setStockValue(p.stockValue());
                  if (p.scheduledDate() != null) {
                    audit.setScheduledDate(p.scheduledDate());
                    audit.setScheduledAt(LocalDateTime.now());
                  }
                  return audit;
                })
            .toList();

    List<Audit> savedAudits = auditRepo.saveAll(audits);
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
    if (mapping.storeCol == -1) missingCols.add("Store*");
    if (mapping.storeCodeCol == -1) missingCols.add("Store Code*");
    if (mapping.phoneCol == -1) missingCols.add("Phone*");
    if (mapping.stockistTypeCol == -1) missingCols.add("Stockist Type*");
    if (mapping.storeTypeCol == -1) missingCols.add("Store Type*");
    if (mapping.shiftCol == -1) missingCols.add("Shift*");
    if (mapping.addressCol == -1) missingCols.add("Address*");
    if (mapping.cityCol == -1) missingCols.add("City*");
    if (mapping.brandCol == -1) missingCols.add("Brand*");
    if (mapping.sohCol == -1) missingCols.add("SOH*");
    if (mapping.stockValueCol == -1) missingCols.add("Stock Value*");

    if (!missingCols.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Missing required column(s) in audits file: " + String.join(", ", missingCols));
    }
  }

  private ParsedAuditRow processStandardRow(Row row, ColumnMapping mapping, Client client) {
    int rowNum = row.getRowNum();

    String storeName = getString(row.getCell(mapping.storeCol));
    if (storeName == null || storeName.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Store name is required at row " + (rowNum + 1));
    }

    String storeCode = getString(row.getCell(mapping.storeCodeCol));
    if (storeCode == null || storeCode.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Store code is required at row " + (rowNum + 1));
    }

    String phone = getString(row.getCell(mapping.phoneCol));
    if (phone == null || phone.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Phone is required at row " + (rowNum + 1));
    }

    String email = mapping.emailCol != -1 ? getString(row.getCell(mapping.emailCol)) : null;

    String stockistTypeStr = getString(row.getCell(mapping.stockistTypeCol));
    if (stockistTypeStr == null || stockistTypeStr.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Stockist type is required at row " + (rowNum + 1));
    }
    StockistType stockistType;
    if ("Super stockist".equalsIgnoreCase(stockistTypeStr)
        || "SUPER_STOCKIST".equalsIgnoreCase(stockistTypeStr)) {
      stockistType = StockistType.SUPER_STOCKIST;
    } else if ("Sub stockist".equalsIgnoreCase(stockistTypeStr)
        || "SUB_STOCKIST".equalsIgnoreCase(stockistTypeStr)) {
      stockistType = StockistType.SUB_STOCKIST;
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Stockist type should be one of super stockist or sub stockist at row " + (rowNum + 1));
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

    String address = getString(row.getCell(mapping.addressCol));
    if (address == null || address.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Address is required at row " + (rowNum + 1));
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
                    cityRepo.findAll().stream()
                        .filter(c -> c.getName().equalsIgnoreCase(trimmedCity))
                        .findFirst())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "City '"
                            + cityName
                            + "' at row "
                            + (rowNum + 1)
                            + " does not exist in the database."));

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

    Integer soh = parseInteger(row.getCell(mapping.sohCol), "SOH", rowNum);
    Integer stockValue = parseInteger(row.getCell(mapping.stockValueCol), "Stock value", rowNum);

    Store store = new Store();
    store.setName(storeName.trim());
    store.setCode(storeCode.trim());
    store.setPhoneNum(phone.trim());
    store.setEmail(email != null && !email.isBlank() ? email.trim() : null);
    store.setStockistType(stockistType);
    store.setStoreType(storeType);
    store.setShift(shift);
    store.setAddress(address.trim());
    store.setCity(city);
    store.setBrand(brand);
    LocalDate scheduledDate =
        mapping.scheduledDateCol != -1
            ? parseLocalDate(row.getCell(mapping.scheduledDateCol), "Scheduled date", rowNum)
            : null;

    return new ParsedAuditRow(store, soh, stockValue, scheduledDate);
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
    Optional<City> optCity = cityRepo.findByName(city);
    if (optCity.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "City '"
              + city
              + "' at row "
              + (row.getRowNum() + 1)
              + " column 6 does not exist in the database.");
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
    StockistType stockistType;
    if ("Super stockist".equalsIgnoreCase(stockistTypeStr)) {
      stockistType = StockistType.SUPER_STOCKIST;
    } else if ("Sub stockist".equalsIgnoreCase(stockistTypeStr)) {
      stockistType = StockistType.SUB_STOCKIST;
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Stockist type should be one of super stockist or sub stockist.");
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
      Store store, Integer stockQty, Integer stockValue, LocalDate scheduledDate) {}

  private static class ColumnMapping {
    boolean isLegacy = false;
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
          case "stockisttype":
          case "stockist":
            if (mapping.stockistTypeCol == -1) mapping.stockistTypeCol = i;
            break;
          case "storetype":
          case "type":
            if (mapping.storeTypeCol == -1) mapping.storeTypeCol = i;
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
          default:
            break;
        }
      }

      if (mapping.storeCol == -1 || mapping.cityCol == -1 || mapping.storeCodeCol == -1) {
        mapping.isLegacy = true;
      }

      return mapping;
    }
  }

  public List<ProformaInvoice> getProformasForFilter(String query) {
    if (query == null || query.isBlank()) {
      return repo.findByNumberContainingIgnoreCase("");
    }
    String clean = query.trim();
    String normalized = normalizeInvoiceNumber(clean);
    if (normalized != null && !normalized.isEmpty() && !normalized.equalsIgnoreCase(clean)) {
      List<ProformaInvoice> byNorm = repo.findByNumberContainingIgnoreCase(normalized);
      if (!byNorm.isEmpty()) {
        return byNorm;
      }
    }
    return repo.findByNumberContainingIgnoreCase(clean);
  }

  public Page<ProformaShow> getProformasForClient(
      Long clientId, ProformaFilters filters, Pageable pageable) {
    Specification<ProformaInvoice> spec =
        ProformaSpecifications.hasClientId(clientId)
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
                  } else if (audit.getScheduledDate() == null) {
                    status = "pending";
                  } else if (audit.getVendor() != null
                      || auditsWithAssignedEmps.contains(audit.getId())) {
                    status = "assigned";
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
