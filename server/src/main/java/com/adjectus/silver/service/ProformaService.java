package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.PiAuditFilters;
import com.adjectus.silver.dto.filter.ProformaFilters;
import com.adjectus.silver.dto.response.PiAuditLi;
import com.adjectus.silver.dto.response.PiAuditResponse;
import com.adjectus.silver.dto.response.PiShow;
import com.adjectus.silver.dto.response.ProformaClientLi;
import com.adjectus.silver.dto.response.ProformaCreateResponse;
import com.adjectus.silver.dto.response.ProformaShow;
import com.adjectus.silver.dto.response.ProformaSummaryResponse;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.ProformaInvoice;
import com.adjectus.silver.entity.StockistType;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.StoreType;
import com.adjectus.silver.exception.ProformaException;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.BrandRepository;
import com.adjectus.silver.repository.CityRepository;
import com.adjectus.silver.repository.ClientRepository;
import com.adjectus.silver.repository.ProformaRepository;
import com.adjectus.silver.repository.StoreRepository;
import com.adjectus.silver.repository.StoreTypeRepository;
import com.adjectus.silver.util.AuditSpecifications;
import com.adjectus.silver.util.ProformaSpecifications;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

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

  public ProformaService(
      AuditRepository auditRepository,
      AssignedEmpRepository assignedEmpRepository,
      ProformaRepository proformaRepository,
      CityRepository cityRepository,
      ClientRepository clientRepository,
      StoreRepository storeRepository,
      BrandRepository brandRepository,
      StoreTypeRepository storeTypeRepository,
      StorageService storageService) {
    this.repo = proformaRepository;
    this.auditRepo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
    this.cityRepo = cityRepository;
    this.clientRepo = clientRepository;
    this.storeRepo = storeRepository;
    this.brandRepo = brandRepository;
    this.storeTypeRepo = storeTypeRepository;
    this.storageService = storageService;
  }

  public Page<ProformaClientLi> getProformaLis(String clientQry, Pageable pageable) {
    return auditRepo.getProformaLis(clientQry != null ? clientQry : "", pageable);
  }

  public ProformaSummaryResponse getAggregates(String clientQry) {
    String q = clientQry != null ? clientQry.trim() : "";
    long clientsCount = auditRepo.countProformaClients(q);
    long auditsCount = auditRepo.countProformaAudits(q);
    long totalAmount = auditRepo.sumProformaAmount(q);
    return new ProformaSummaryResponse(clientsCount, auditsCount, totalAmount);
  }

  @Transactional
  public ProformaCreateResponse createProforma(
      String number, Integer amount, MultipartFile auditsFile) throws IOException {
    return createProforma(number, amount, auditsFile, null, null);
  }

  @Transactional
  public ProformaCreateResponse createProforma(
      String number, Integer amount, MultipartFile auditsFile, MultipartFile invoiceDocument)
      throws IOException {
    return createProforma(number, amount, auditsFile, invoiceDocument, null);
  }

  @Transactional
  public ProformaCreateResponse createProforma(
      String number,
      Integer amount,
      MultipartFile auditsFile,
      MultipartFile invoiceDocument,
      MultipartFile purchaseOrderDocument)
      throws IOException {
    Workbook workbook = WorkbookFactory.create(auditsFile.getInputStream());
    Sheet sheet = workbook.getSheetAt(0);

    Client client = getValidatedClient(sheet);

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

    List<Store> stores = new ArrayList<>();
    for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
      Row row = sheet.getRow(rowNum);
      if (row == null) {
        continue;
      }
      processRow(row, stores, defaultStoreType, defaultBrand);
    }
    storeRepo.saveAll(stores);

    final ProformaInvoice proforma =
        saveProforma(number, amount, invoiceDocument, purchaseOrderDocument);

    List<Audit> audits =
        stores.stream()
            .map(
                (sto) -> {
                  Audit audit = new Audit();
                  audit.setStore(sto);
                  audit.setProforma(proforma);
                  return audit;
                })
            .toList();

    return new ProformaCreateResponse(
        proforma.getId(),
        proforma.getNumber(),
        proforma.getAmount(),
        proforma.getGst(),
        proforma.getCreationDate(),
        auditRepo.saveAll(audits),
        proforma.getInvoiceDocumentUrl(),
        proforma.getPurchaseOrderDocumentUrl());
  }

  private ProformaInvoice saveProforma(
      String number,
      Integer amount,
      MultipartFile invoiceDocument,
      MultipartFile purchaseOrderDocument)
      throws IOException {
    ProformaInvoice proforma = new ProformaInvoice();
    proforma.setNumber(number);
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
    ProformaInvoice pi =
        repo.findById(id)
            .orElseThrow(() -> new ProformaException("Proforma invoice not found for id: " + id));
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
    ProformaInvoice pi =
        repo.findById(id)
            .orElseThrow(() -> new ProformaException("Proforma invoice not found for id: " + id));
    if (pi.getPurchaseOrderDocumentUrl() == null || pi.getPurchaseOrderDocumentUrl().isBlank()) {
      return ResponseEntity.notFound().build();
    }
    byte[] data = storageService.download(pi.getPurchaseOrderDocumentUrl());
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .body(data);
  }

  private void processRow(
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
      throw new ProformaException(
          "City '" + city + "' at row " + (row.getRowNum() + 1) + " column 6 does not exist in the database.");
    }

    Store store = new Store();

    store.setName(name);
    String code = getString(row.getCell(1));
    store.setCode(code != null && !code.isBlank() ? code : "STORE-" + System.currentTimeMillis() + "-" + row.getRowNum());
    store.setPhoneNum(getString(row.getCell(2)));
    store.setEmail(getString(row.getCell(3)));
    String stockistTypeStr = getString(row.getCell(4));
    StockistType stockistType;
    if ("Super stockist".equalsIgnoreCase(stockistTypeStr)) {
      stockistType = StockistType.SUPER_STOCKIST;
    } else if ("Sub stockist".equalsIgnoreCase(stockistTypeStr)) {
      stockistType = StockistType.SUB_STOCKIST;
    } else {
      throw new ProformaException("Stockist type should be one of super stockist or sub stockist.");
    }
    store.setStockistType(stockistType);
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
    if (optClient.isEmpty()) {
      throw new ProformaException(
          "Client '" + firstClientName + "' at row 2 column 13 does not exist in the database.");
    }
    Client client = optClient.get();
    if (!firstClientRbm.equals(client.getRegionalBizMgr())) {
      throw new ProformaException(
          "Regional Business Manager (RBM) '"
              + firstClientRbm
              + "' at row 2 column 9 does not match RBM '"
              + client.getRegionalBizMgr()
              + "' for the client '"
              + client.getName()
              + "' from the database.");
    }
    if (!firstClientRbmNum.equals(client.getRbmNum())) {
      throw new ProformaException(
          "RBM phone no. '"
              + firstClientRbmNum
              + "' at row 2 column 10 does not match the phone no. '"
              + client.getRbmNum()
              + "' for the client '"
              + client.getName()
              + "' from the database.");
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
        throw new ProformaException(
            "Client '"
                + clientName
                + "' at row "
                + (rowNum + 1)
                + " column does not match the client '"
                + firstClientName
                + "' from row 2.");
      } else if (!clientRbm.equals(firstClientRbm)) {
        throw new ProformaException(
            "Regional Business Manager (RBM) '"
                + clientRbm
                + "' at row "
                + (rowNum + 1)
                + " column 9 does not match the RBM '"
                + firstClientRbm
                + "' from row 2.");
      } else if (!clientRbmNum.equals(firstClientRbmNum)) {
        throw new ProformaException(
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
    return ssDataFormatter.formatCellValue(cell);
  }

  public List<ProformaInvoice> getProformasForFilter(String query) {
    return repo.findByNumberContainingIgnoreCase(query != null ? query : "");
  }

  public Page<ProformaShow> getProformasForClient(
      Long clientId, ProformaFilters filters, Pageable pageable) {
    Specification<ProformaInvoice> spec =
        ProformaSpecifications.hasClientId(clientId)
            .and(ProformaSpecifications.hasNumberLike(filters.q()))
            .and(ProformaSpecifications.hasPiAmtBetween(filters.piAmtRange()))
            .and(ProformaSpecifications.hasBrandId(filters.brandId()))
            .and(ProformaSpecifications.hasStoreType(filters.storeTypeId()))
            .and(ProformaSpecifications.hasCityId(filters.cityId()))
            .and(ProformaSpecifications.hasCreationDateBetween(filters.creationRange()));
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
                      pro.getCreationDate());
                })
            .toList(),
        proformasPage.getPageable(),
        proformasPage.getTotalElements());
  }

  public Page<PiAuditResponse> getProformaAudits(Long id, PiAuditFilters filters, Pageable pageable) {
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
}
