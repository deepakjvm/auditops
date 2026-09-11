package com.adjectus.silver.service;

import com.adjectus.silver.dto.filter.PiAuditFilters;
import com.adjectus.silver.dto.filter.ProformaFilters;
import com.adjectus.silver.dto.response.PiAuditLi;
import com.adjectus.silver.dto.response.PiShow;
import com.adjectus.silver.dto.response.ProformaClientLi;
import com.adjectus.silver.dto.response.ProformaCreateResponse;
import com.adjectus.silver.dto.response.ProformaShow;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.ProformaInvoice;
import com.adjectus.silver.entity.StockistType;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.exception.ProformaException;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.repository.CityRepository;
import com.adjectus.silver.repository.ClientRepository;
import com.adjectus.silver.repository.ProformaRepository;
import com.adjectus.silver.repository.StoreRepository;
import com.adjectus.silver.util.AuditSpecifications;
import com.adjectus.silver.util.ProformaSpecifications;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProformaService {
  private final ProformaRepository repo;
  private final AuditRepository auditRepo;
  private final DataFormatter ssDataFormatter = new DataFormatter();
  private final CityRepository cityRepo;
  private final ClientRepository clientRepo;
  private final StoreRepository storeRepo;

  public ProformaService(
      AuditRepository auditRepository,
      ProformaRepository proformaRepository,
      CityRepository cityRepository,
      ClientRepository clientRepository,
      StoreRepository storeRepository) {
    this.repo = proformaRepository;
    this.auditRepo = auditRepository;
    this.cityRepo = cityRepository;
    this.clientRepo = clientRepository;
    this.storeRepo = storeRepository;
  }

  public Page<ProformaClientLi> getProformaLis(Pageable pageable) {
    return auditRepo.getProformaLis(pageable);
  }

  @Transactional
  public ProformaCreateResponse createProforma(
      String number, Integer amount, MultipartFile auditsFile) throws IOException {
    Workbook workbook = WorkbookFactory.create(auditsFile.getInputStream());
    Sheet sheet = workbook.getSheetAt(0);

    Client client = getValidatedClient(sheet);

    List<Store> stores = new ArrayList<>();
    for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
      Row row = sheet.getRow(rowNum);
      processRow(row, stores);
    }

    stores.forEach(
        (sto) -> {
          Brand brand = new Brand();
          brand.setName("Not specified");
          brand.setClient(client);
          sto.setBrand(brand);
        });
    storeRepo.saveAll(stores);

    final ProformaInvoice proforma = saveProforma(number, amount);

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
        auditRepo.saveAll(audits));
  }

  private ProformaInvoice saveProforma(String number, Integer amount) {
    ProformaInvoice proforma = new ProformaInvoice();
    proforma.setNumber(number);
    proforma.setAmount(amount);
    proforma.setCreationDate(LocalDate.now());
    return repo.save(proforma);
  }

  private void processRow(Row row, List<Store> stores) {
    String city = ssDataFormatter.formatCellValue(row.getCell(5));
    Optional<City> optCity = cityRepo.findByName(city);
    if (optCity.isEmpty()) {
      throw new ProformaException(
          "City '" + city + "' at row 2 column 7 does not exist in the database.");
    }

    Store store = new Store();

    store.setName(getString(row.getCell(0)));
    store.setPhoneNum(getString(row.getCell(2)));
    store.setEmail(getString(row.getCell(3)));
    StockistType stockistType;
    if (getString(row.getCell(4)) == "Super stockist") {
      stockistType = StockistType.SUPER_STOCKIST;
    } else if (getString(row.getCell(4)) == "Sub stockist") {
      stockistType = StockistType.SUB_STOCKIST;
    } else {
      throw new ProformaException("Stockist type should be one of super stockist or sub stockist.");
    }
    store.setStockistType(stockistType);
    store.setAddress(getString(row.getCell(13)));

    store.setCity(optCity.get());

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

      String clientName = ssDataFormatter.formatCellValue(row.getCell(12));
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

  public Page<PiAuditLi> getProformaAudits(Long id, PiAuditFilters filters, Pageable pageable) {
    Specification<Audit> spec =
        AuditSpecifications.hasProformaId(id)
            .and(AuditSpecifications.hasStoreNameLike(filters.q()))
            .and(AuditSpecifications.hasCityId(filters.cityId()))
            .and(AuditSpecifications.hasScheduledDateBetween(filters.scheduledRange()))
            .and(AuditSpecifications.hasStatus(filters.status()));
    return auditRepo.findBy(spec, pageable);
  }

  public PiShow getPi(Long id) {
    return repo.findProjectedById(id);
  }
}
