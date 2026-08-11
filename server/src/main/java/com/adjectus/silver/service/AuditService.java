package com.adjectus.silver.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.adjectus.silver.dto.PendingClientLi;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.repository.AuditRepository;

@RestController
public class AuditService {
  private final AuditRepository repo;
  private final ClientService clientSvc;
  private final DataFormatter ssDataFormatter = new DataFormatter();

  public AuditService(AuditRepository auditRepository, ClientService clientService) {
    this.repo = auditRepository;
    this.clientSvc = clientService;
  }

  public Page<Audit> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<Audit> getAllWithFilter(Pageable pageable, String filterProp, Object filterVal) {
    Specification<Audit> spec = (root, query, cb) -> cb.equal(root.get(filterProp), filterVal);
    return repo.findAll(spec, pageable);
  }

  public Optional<Audit> getOne(long id) {
    return repo.findById(id);
  }

  public List<Audit> getMany(List<Long> ids) {
    return repo.findAllById(ids);
  }

  public Audit create(Audit auditor) {
    return repo.save(auditor);
  }

  public Audit update(Audit auditor) {
    return repo.save(auditor);
  }

  public void delete(Audit auditor) {
    repo.delete(auditor);
  }

  public List<Audit> createFromExcel(MultipartFile excel) throws IOException {
    Workbook workbook = WorkbookFactory.create(excel.getInputStream());
    Sheet sheet = workbook.getSheetAt(0);

    String clientName = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(12));
    String clientRbm = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(8));
    String clientRbmNum = ssDataFormatter.formatCellValue(sheet.getRow(1).getCell(9));
    Optional<Client> optional = clientSvc.findByName(clientName);
    Client client;
    if (optional.isPresent()) {
      client = optional.get();
    } else {
      client = clientSvc.create(new Client(
          null,
          clientName,
          clientRbm,
          clientRbmNum));
    }

    // TODO: handle all div values not being the same if I have confirmed that the
    // client name will be given in this

    List<Audit> audits = new ArrayList<>();
    for (int rowNum = 1; rowNum <= sheet.getLastRowNum(); rowNum++) {
      Row row = sheet.getRow(rowNum);

      Audit audit = new Audit();
      audit.setPartyName(getString(row.getCell(0)));
      audit.setDistributorId(getString(row.getCell(1)));
      audit.setContactNum(getString(row.getCell(2)));
      audit.setEmail(getString(row.getCell(3)));
      audit.setType(getString(row.getCell(4)));
      audit.setState(getString(row.getCell(5)));
      audit.setCity(getString(row.getCell(6)));
      audit.setZone(getString(row.getCell(7)));
      audit.setAddress(getString(row.getCell(13)));
      audit.setIsPending(true);
      audit.setClient(client);

      audits.add(audit);
    }

    return repo.saveAll(audits);
  }

  private String getString(Cell cell) {
    if (cell == null) {
      return null;
    }
    return ssDataFormatter.formatCellValue(cell);
  }

  public Page<PendingClientLi> getPendingClientsLi(Pageable pageable) {
    return repo.getPendingClientsLi(pageable);
  }

  public List<Audit> findByClientId(Long id) {
    return repo.findByClientId(id);
  }
  public Page<Audit> findByClientId(Pageable pageable, Long id) {
    return repo.findByClientId(pageable, id);
  }
}
