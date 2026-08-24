package com.adjectus.silver.service;

import java.util.Optional;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.adjectus.silver.dto.PendingClientLi;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AuditRepository;

@Service
public class PendingAuditService {
  private final AuditRepository repo;
  private final DataFormatter ssDataFormatter = new DataFormatter();

  public PendingAuditService(AuditRepository auditRepository) {
    this.repo = auditRepository;
  }

  public Page<PendingClientLi> getPendingClientsLi(Pageable pageable) {
    return repo.getPendingClientsLi(pageable);
  }

  // public List<Audit> createFromExcel(MultipartFile excel) throws IOException {
  //   Workbook workbook = WorkbookFactory.create(excel.getInputStream());
  //   Sheet sheet = workbook.getSheetAt(0);

  //   String city = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(5));
  //   String firstClientName = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(12));
  //   String firstClientRbm = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(8));
  //   String firstClientRbmNum = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(9));

  //   Optional<City> optionalCity = cityRepo.findByName(city);

  //   Optional<Client> optionalClient = clientRepo.findByName(firstClientName);
  //   if (optionalClient.isEmpty()) {
  //     throw new PendingAuditBadRequest("Client '" + firstClientName + "' at row 2 column 13 does not exist in the database. If this is a new client please ask the administrator to add them to the database first.");
  //   }
  //   Client client = optionalClient.get();
  //   if (!firstClientRbm.equals(client.getRegionalBizMgr())) {
  //     throw new PendingAuditBadRequest("Regional Business Manager (RBM) '" + firstClientRbm + "' at row 2 column 9 does not match RBM '" + client.getRegionalBizMgr() + "' for the client '" + client.getName() + "' from the database. If the RBM needs to be updated, please contact the administrator.");
  //   }
  //   if (!firstClientRbmNum.equals(client.getRbmNum())) {
  //     throw new PendingAuditBadRequest("RBM phone no. '" + firstClientRbmNum + "' at row 2 column 10 does not match the phone no. '" + client.getRbmNum() + "' for the client '" + client.getName() + "' from the database. If the phone no. needs to be updated, please contact the administrator.");
  //   }

  //   List<Store> stores = new ArrayList<>();
  //   for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
  //     Row row = sheet.getRow(rowNum);

  //     String clientName = ssDataFormatter.formatCellValue(row.getCell(12));
  //     String clientRbm = ssDataFormatter.formatCellValue(row.getCell(8));
  //     String clientRbmNum = ssDataFormatter.formatCellValue(row.getCell(9));

  //     if (!clientName.equals(firstClientName)) {
  //       throw new PendingAuditBadRequest("Client '" + clientName + "' at row " + (rowNum + 1) + " column does not match the client '" + firstClientName + "' from row 2. Audits can be accepted from only one client at a time." );
  //     } else if (!clientRbm.equals(firstClientRbm)) {
  //       throw new PendingAuditBadRequest("Regional Business Manager (RBM)  '" + clientRbm + "' at row " + (rowNum + 1) + " column 9 does not match the RBM '" + firstClientRbm + "' from row 2." );
  //     } else if (!clientRbmNum.equals(clientRbmNum)) {
  //       throw new PendingAuditBadRequest("RBM phone no.  '" + clientRbmNum + "' at row " + (rowNum + 1) + " column 10 does not match the phone no. '" + firstClientRbmNum + "' from row 2." );
  //     }

  //     Store store = new Store();

  //     store.setName(getString(row.getCell(0)));
  //     store.setPhoneNum(getString(row.getCell(2)));
  //     store.setEmail(getString(row.getCell(3)));
  //     store.setStockistType(getString(row.getCell(4)));
  //     store.setAddress(getString(row.getCell(13)));

  //     store.setPhoneNum(getString(row.getCell(2)));
  //     store.setPhoneNum(getString(row.getCell(2)));
  //     store.setPhoneNum(getString(row.getCell(2)));

  //     stores.add(store);
  //   }

  //   storeRepo.saveAll(stores);

  //   return repo.saveAll(audits);
  // }

  private String getString(Cell cell) {
    if (cell == null) {
      return null;
    }
    return ssDataFormatter.formatCellValue(cell);
  }

  public Page<Audit> findPendingByClientId(Long clientId, String query, Long cityId, Pageable pageable) {
    Specification<Audit> spec = Specification.where(isUnscheduled())
        .and(hasClientId(clientId))
        .and(hasStoreNameLike(query))
        .and(hasCityId(cityId));
    return repo.findAll(spec, pageable);
  }

  private Specification<Audit> isUnscheduled() {
    return (root, query, cb) -> cb.isNull(root.get("scheduledDate"));
  }

  private Specification<Audit> hasClientId(Long clientId) {
    return (root, query, cb) -> cb.equal(root.get("client").get("id"), clientId);
  }

  private Specification<Audit> hasStoreNameLike(String search) {
    return (root, query, cb) -> {
      if (search == null) {
        return null;
      }
      return cb.like(cb.lower(root.get("store").get("name")), "%" + search.toLowerCase() + "%");
    };
  }

  private Specification<Audit> hasCityId(Long cityId) {
    return (root, query, cb) -> {
      if (cityId == null) {
        return null;
      }
      return cb.equal(root.get("store").get("city").get("id"), cityId);
    };
  }

  public Optional<Audit> getOne(long id) {
    return repo.findById(id);
  }

  public Audit update(Audit audit) {
    return repo.save(audit);
  }
}
