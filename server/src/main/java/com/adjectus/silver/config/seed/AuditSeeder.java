package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.ProformaInvoice;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.AuditRepository;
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
      if (auditorType == 1) {
        audit.setVendor(faker.options().nextElement(vendors));
      }

      audit.setCompleted(completeds.get(i));

      Instant from = LocalDate.of(2026, 8, 1).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.of(2026, 8, 10 + 1).atStartOfDay(ZoneOffset.UTC).toInstant();

      audit.setScheduledDate(
          faker.timeAndDate().between(from, to).atZone(ZoneId.of("UTC")).toLocalDate());

      audits.add(audit);
    }

    // auditors assigned but scheduled date has not arrived
    for (int i = 0; i < 500; i++) {
      Audit audit = new Audit();

      // around half the employees have variables assigned
      int auditorType = ThreadLocalRandom.current().nextInt(1, 2 + 1);
      if (auditorType == 1) {
        audit.setVendor(faker.options().nextElement(vendors));
      }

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

      Instant from = LocalDate.of(2026, 10, 1).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.of(2026, 10, 30 + 1).atStartOfDay(ZoneOffset.UTC).toInstant();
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

      Instant from = LocalDate.of(2026, 8, 15).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.of(2026, 9, 15).atStartOfDay(ZoneOffset.UTC).toInstant();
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
      audits.get(i).setProforma(proformas.get((i / 14) % proformas.size()));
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
