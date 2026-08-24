package com.adjectus.silver.config.seed;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.AuditRepository;

import net.datafaker.Faker;

@Component
public class AuditSeeder {
  private final AuditRepository auditRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(0));

  public AuditSeeder(AuditRepository auditRepository) {
    this.auditRepo = auditRepository;
  }

  public List<Audit> seed(int count, List<Completed> completeds, List<Cancelled> cancelleds, List<Vendor> vendors,
      List<City> cities, List<Client> clients, List<Store> stores) {
    List<Audit> audits = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Audit audit = new Audit();

      audit.setStore(stores.get(i));
      audit.setClient(clients.get(i % clients.size()));
      audit.setCity(cities.get(i % cities.size()));
      if (i < 375) {
        audit.setVendor(vendors.get(i % vendors.size()));
      }
      if (i < 125) {
        audit.setCompleted(completeds.get(i));
      }
      if (i >= 247 && i <= 249) {
        audit.setCancelled(cancelleds.get(i - 247));
      } else if (i >= 371 && i <= 374) {
        audit.setCancelled(cancelleds.get(i + 3 - 371));
      } else if (i >= 496 && i <= 499) {
        audit.setCancelled(cancelleds.get(i + 6 - 496));
      }

      Instant from1;
      Instant to1;
      from1 = LocalDate.of(2026, 7, 11).atStartOfDay(ZoneOffset.UTC).toInstant();
      to1 = LocalDate.of(2026, 7, 20).atStartOfDay(ZoneOffset.UTC).toInstant();
      audit.setRequestDate(faker.timeAndDate()
          .between(from1, to1)
          .atZone(ZoneId.of("UTC"))
          .toLocalDate());

      audit.setStockQty(faker.number().numberBetween(10, 50) * 10);
      audit.setStockValue(faker.number().numberBetween(20, 200) * 10);

      if (i < 375) {
        Instant from2;
        Instant to2;
        if (i < 250) {
          from2 = LocalDate.of(2026, 8, 1).atStartOfDay(ZoneOffset.UTC).toInstant();
          to2 = LocalDate.of(2026, 8, 10).atStartOfDay(ZoneOffset.UTC).toInstant();
        } else {
          from2 = LocalDate.of(2026, 10, 1).atStartOfDay(ZoneOffset.UTC).toInstant();
          to2 = LocalDate.of(2026, 10, 10).atStartOfDay(ZoneOffset.UTC).toInstant();
        }
        audit.setScheduledDate(faker.timeAndDate()
            .between(from2, to2)
            .atZone(ZoneId.of("UTC"))
            .toLocalDate());
      }

        audits.add(audit);
    }

    return auditRepo.saveAll(audits);
  }
}
