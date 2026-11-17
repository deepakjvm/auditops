package com.adjectus.auditops.config.seed;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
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

      // around half the employees have variables assigned
      int auditorType = ThreadLocalRandom.current().nextInt(1, 2 + 1);
      if (auditorType == 1 && vendors != null && !vendors.isEmpty()) {
        audit.setVendor(faker.options().nextElement(vendors));
      }

      audit.setCompleted(completeds.get(i));
      audit.setScheduledDate(completeds.get(i).getDate());
      audit.setTimeFrom(java.time.LocalTime.of(10, 0));
      audit.setTimeTo(java.time.LocalTime.of(18, 0));

      audits.add(audit);
    }

    // auditors assigned but scheduled date has not arrived
    for (int i = 0; i < 500; i++) {
      Audit audit = new Audit();

      // around half the assigned audits have vendor assigned
      int auditorType = ThreadLocalRandom.current().nextInt(1, 2 + 1);
      if (auditorType == 1 && vendors != null && !vendors.isEmpty()) {
        audit.setVendor(faker.options().nextElement(vendors));
      }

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

    for (int i = 0; i < audits.size(); i++) {
      audits.get(i).setStore(faker.options().nextElement(stores));
      ProformaInvoice pi = proformas.get((i / 14) % proformas.size());
      audits.get(i).setProforma(pi);
      if (audits.get(i).getCreatedAt() == null) {
        audits.get(i).setCreatedAt(pi != null && pi.getCreationDate() != null ? pi.getCreationDate() : LocalDate.now().minusDays(i % 30));
      }
    }

    if (audits.size() > 2002 && stores.size() >= 3 && !proformas.isEmpty()) {
      ProformaInvoice janeDoeProforma =
          proformas.stream()
              .filter(
                  p ->
                      p.getProjectManager() != null
                          && "Jane Doe".equals(p.getProjectManager().getName()))
              .findFirst()
              .orElse(proformas.get(0));

      audits.get(2000).setStore(stores.get(0));
      audits.get(2000).setProforma(janeDoeProforma);
      audits.get(2000).setScheduledDate(LocalDate.now());
      audits.get(2000).setVendor(null);

      audits.get(2001).setStore(stores.get(1));
      audits.get(2001).setProforma(janeDoeProforma);
      audits.get(2001).setScheduledDate(LocalDate.now().minusDays(2));
      audits.get(2001).setVendor(null);

      audits.get(2002).setStore(stores.get(2));
      audits.get(2002).setProforma(janeDoeProforma);
      audits.get(2002).setScheduledDate(LocalDate.now().minusDays(5));
      if (vendors != null && !vendors.isEmpty()) {
        audits.get(2002).setVendor(vendors.get(0));
      }

      if (audits.size() > 2003 && vendors != null && !vendors.isEmpty()) {
        audits.get(2003).setStore(stores.size() > 3 ? stores.get(3) : stores.get(0));
        audits.get(2003).setProforma(janeDoeProforma);
        audits.get(2003).setScheduledDate(LocalDate.now());
        audits.get(2003).setVendor(vendors.get(0));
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
