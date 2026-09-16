package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.ProformaInvoice;
import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.repository.ProformaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;

@Component
class ProformaSeeder {
  private final Faker faker = new Faker(new Random(6));
  private final ProformaRepository proformaRepo;

  public ProformaSeeder(ProformaRepository proformaRepository) {
    this.proformaRepo = proformaRepository;
  }

  public List<ProformaInvoice> seed(List<ProjectManager> projectManagers) {
    List<ProformaInvoice> proformas = new ArrayList<>();
    List<ProjectManager> pmsOnly =
        projectManagers.stream()
            .filter(pm -> !"ROLE_ADMIN".equals(pm.getRole()))
            .toList();
    if (pmsOnly.isEmpty()) {
      pmsOnly = projectManagers;
    }
    for (int i = 0; i < 251; i++) {
      ProformaInvoice proforma = new ProformaInvoice();
      proforma.setNumber(
          String.valueOf(faker.number().numberBetween(1_000_000_000L, 9_999_999_999L + 1)));
      int amount = faker.number().numberBetween(1_00_000, 10_00_00_000 + 1);
      proforma.setAmount(amount);
      proforma.setGst((int) (amount * (18f / 100)));
      proforma.setProjectManager(pmsOnly.get(i % pmsOnly.size()));

      Instant from;
      Instant to;
      if (i < 179) {
        from = LocalDate.of(2026, 7, 21).atStartOfDay(ZoneOffset.UTC).toInstant();
        to = LocalDate.of(2026, 8, 30 + 1).atStartOfDay(ZoneOffset.UTC).toInstant();
      } else {
        from = LocalDate.of(2026, 8, 1).atStartOfDay(ZoneOffset.UTC).toInstant();
        to = LocalDate.of(2026, 8, 10 + 1).atStartOfDay(ZoneOffset.UTC).toInstant();
      }
      LocalDate creationDate =
          faker.timeAndDate().between(from, to).atZone(ZoneId.of("UTC")).toLocalDate();
      proforma.setCreationDate(creationDate);

      proformas.add(proforma);
    }
    return proformaRepo.saveAll(proformas);
  }
}
