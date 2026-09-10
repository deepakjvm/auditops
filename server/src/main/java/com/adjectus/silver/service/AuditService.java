package com.adjectus.silver.service;

import com.adjectus.silver.dto.response.CityCount;
import com.adjectus.silver.dto.response.Upcoming;
import com.adjectus.silver.entity.AssignedEmployee;
import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.repository.AssignedEmpRepository;
import com.adjectus.silver.repository.AuditRepository;
import com.adjectus.silver.util.AuditSpecifications;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
  private final AuditRepository repo;
  private final AssignedEmpRepository assignedEmpRepo;

  public AuditService(
      AuditRepository auditRepository, AssignedEmpRepository assignedEmpRepository) {
    this.repo = auditRepository;
    this.assignedEmpRepo = assignedEmpRepository;
  }

  public List<Upcoming> getUpcoming() {
    Pageable pageable = PageRequest.of(0, 20, Sort.by("scheduledDate").ascending());
    List<Audit> audits = repo.findAll(AuditSpecifications.isUpcoming(), pageable).getContent();
    List<AssignedEmployee> assignedEmps = assignedEmpRepo.findByAuditIn(audits);

    List<Upcoming> upcoming =
        audits.stream()
            .map(
                (aud) ->
                    new Upcoming(
                        aud.getId(),
                        aud.getScheduledDate(),
                        aud.getStore().getName(),
                        aud.getStore().getCity().getName(),
                        aud.getStore().getBrand().getClient().getName(),
                        assignedEmps.stream()
                            .filter((ae) -> ae.getAudit().getId().equals(aud.getId()))
                            .map((ae) -> ae.getEmployee().getName())
                            .toList(),
                        aud.getVendor() != null ? aud.getVendor().getName() : null))
            .toList();
    return upcoming;
  }

  public Long getTodayCount() {
    return repo.count(AuditSpecifications.isScheduledToday());
  }

  public List<CityCount> getAuditsByCity() {
    Pageable pageable = PageRequest.of(0, 20);
    return repo.getAuditsByCity(pageable);
  }
}
