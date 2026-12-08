package com.adjectus.auditops.config.seed;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.concurrent.ThreadLocalRandom;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.vendor.Vendor;

@Component
public class AuditSeeder {
  private final AuditRepository auditRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(10));

  public AuditSeeder(AuditRepository auditRepository) {
    this.auditRepo = auditRepository;
  }

  public List<Audit> seed(
      List<Completed> completeds,
      List<Cancelled> cancelleds,
      List<Vendor> vendors,
      List<ProformaInvoice> proformas,
      List<Store> stores) {
    List<Audit> audits = new ArrayList<>();

    // completed
    for (int i = 0; i < completeds.size(); i++) {
      Audit audit = new Audit();

      Completed c = completeds.get(i);
      audit.setCompleted(c);
      audit.setScheduledDate(
          c.getSubmittedAt() != null ? c.getSubmittedAt().toLocalDate() : LocalDate.of(2026, 8, 21));
      audit.setTimeFrom(java.time.LocalTime.of(10, 0));
      audit.setTimeTo(java.time.LocalTime.of(18, 0));

      audits.add(audit);
    }

    // auditors assigned but scheduled date has not arrived
    for (int i = 0; i < 500; i++) {
      Audit audit = new Audit();

      audit.setTimeFrom(java.time.LocalTime.of(9, 30));
      audit.setTimeTo(java.time.LocalTime.of(17, 30));

      if (i < 50) {
        audit.setScheduledDate(LocalDate.now());
      } else if (i < 150) {
        audit.setScheduledDate(LocalDate.now().plusDays((i % 7) + 1));
      } else {
        Instant from = LocalDate.now().plusDays(8).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant to = LocalDate.now().plusDays(35).atStartOfDay(ZoneOffset.UTC).toInstant();
        audit.setScheduledDate(
            faker.timeAndDate().between(from, to).atZone(ZoneId.of("UTC")).toLocalDate());
      }

      audits.add(audit);
    }
    audits.get(audits.size() - 1).setCancelled(cancelleds.get(0));
    audits.get(audits.size() - 2).setCancelled(cancelleds.get(1));
    audits.get(audits.size() - 3).setCancelled(cancelleds.get(2));

    // audit has been scheduled but auditors have not been assigned (future dates)
    for (int i = 0; i < 500; i++) {
      Audit audit = new Audit();

      Instant from = LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.now().plusDays(30).atStartOfDay(ZoneOffset.UTC).toInstant();
      audit.setScheduledDate(
          faker.timeAndDate().between(from, to).atZone(ZoneId.of("UTC")).toLocalDate());

      audits.add(audit);
    }
    audits.get(audits.size() - 1).setCancelled(cancelleds.get(3));
    audits.get(audits.size() - 2).setCancelled(cancelleds.get(4));
    audits.get(audits.size() - 3).setCancelled(cancelleds.get(5));

    // missed scheduled audits (scheduled date has arrived or passed, no auditors assigned)
    for (int i = 0; i < 40; i++) {
      Audit audit = new Audit();

      Instant from = LocalDate.now().minusDays(30).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.now().minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
      audit.setScheduledDate(
          faker.timeAndDate().between(from, to).atZone(ZoneId.of("UTC")).toLocalDate());

      audits.add(audit);
    }

    // audit is pending to be scheduled
    for (int i = 0; i < 500; i++) {
      audits.add(new Audit());
    }
    audits.get(audits.size() - 1).setCancelled(cancelleds.get(6));
    audits.get(audits.size() - 2).setCancelled(cancelleds.get(7));
    audits.get(audits.size() - 3).setCancelled(cancelleds.get(8));

    List<Store> assignedStores = new ArrayList<>(stores);
    Map<Long, List<ProformaInvoice>> proformasByPmId =
        proformas.stream()
            .filter(p -> p.getProjectManager() != null && p.getProjectManager().getId() != null)
            .collect(Collectors.groupingBy(p -> p.getProjectManager().getId()));
    Map<Long, Integer> pmAuditCounters = new HashMap<>();

    ProformaInvoice janeDoeProforma =
        proformas.stream()
            .filter(
                p ->
                    p.getProjectManager() != null
                        && "Jane Doe".equals(p.getProjectManager().getName()))
            .findFirst()
            .orElse(proformas.get(0));
    Long janeDoeId =
        janeDoeProforma != null && janeDoeProforma.getProjectManager() != null
            ? janeDoeProforma.getProjectManager().getId()
            : null;

    if (janeDoeId != null && audits.size() > 2003 && assignedStores.size() > 2003) {
      int[] targetIndices = {2000, 2001, 2002, 2003};
      int searchFrom = 0;
      for (int targetIdx : targetIndices) {
        Store current = assignedStores.get(targetIdx);
        boolean matchesJane =
            current != null
                && current.getBrand() != null
                && current.getBrand().getClient() != null
                && current.getBrand().getClient().getCreatedByPm() != null
                && janeDoeId.equals(current.getBrand().getClient().getCreatedByPm().getId());
        if (!matchesJane) {
          for (int k = searchFrom; k < assignedStores.size(); k++) {
            if (k >= 2000 && k <= 2003) continue;
            Store candidate = assignedStores.get(k);
            if (candidate != null
                && candidate.getBrand() != null
                && candidate.getBrand().getClient() != null
                && candidate.getBrand().getClient().getCreatedByPm() != null
                && janeDoeId.equals(candidate.getBrand().getClient().getCreatedByPm().getId())) {
              java.util.Collections.swap(assignedStores, targetIdx, k);
              searchFrom = k + 1;
              break;
            }
          }
        }
      }
    }

    for (int i = 0; i < audits.size(); i++) {
      Store store = assignedStores.get(i);
      audits.get(i).setStore(store);
      Long pmId =
          store != null
                  && store.getBrand() != null
                  && store.getBrand().getClient() != null
                  && store.getBrand().getClient().getCreatedByPm() != null
              ? store.getBrand().getClient().getCreatedByPm().getId()
              : null;
      ProformaInvoice pi;
      List<ProformaInvoice> pmPis = pmId != null ? proformasByPmId.get(pmId) : null;
      if (pmPis != null && !pmPis.isEmpty()) {
        int idx = pmAuditCounters.getOrDefault(pmId, 0);
        pmAuditCounters.put(pmId, idx + 1);
        pi = pmPis.get((idx / 14) % pmPis.size());
      } else {
        pi = proformas.get((i / 14) % proformas.size());
      }
      audits.get(i).setProforma(pi);
      if (audits.get(i).getCreatedAt() == null) {
        audits.get(i).setCreatedAt(pi != null && pi.getCreationDate() != null ? pi.getCreationDate() : LocalDate.now().minusDays(i % 30));
      }
    }

    if (audits.size() > 2002 && stores.size() >= 3 && !proformas.isEmpty()) {
      audits.get(2000).setProforma(janeDoeProforma);
      audits.get(2000).setScheduledDate(LocalDate.now());

      audits.get(2001).setProforma(janeDoeProforma);
      audits.get(2001).setScheduledDate(LocalDate.now().minusDays(2));

      audits.get(2002).setProforma(janeDoeProforma);
      audits.get(2002).setScheduledDate(LocalDate.now().minusDays(5));

      if (audits.size() > 2003) {
        audits.get(2003).setProforma(janeDoeProforma);
        audits.get(2003).setScheduledDate(LocalDate.now());
      }
    }

    audits.stream()
        .forEach(
            aud -> {
              aud.setStockQty(faker.number().numberBetween(4, 20 + 1) * 25);
              aud.setStockValue(faker.number().numberBetween(8, 80 + 1) * 25);
            });

    return auditRepo.saveAll(audits);
  }
}
