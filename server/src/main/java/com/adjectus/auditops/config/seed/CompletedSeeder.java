package com.adjectus.auditops.config.seed;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.audit.CompletedRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;

@Component
public class CompletedSeeder {
  private final CompletedRepository completedRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(0));

  public CompletedSeeder(CompletedRepository completedRepository) {
    this.completedRepo = completedRepository;
  }

  public List<Completed> seed(int count) {
    return seed(count, null);
  }

  public List<Completed> seed(int count, List<InternalAuditor> employees) {
    List<Completed> completeds = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Completed completed = new Completed();

      Instant from = LocalDate.of(2026, 8, 21).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.of(2026, 8, 30 + 1).atStartOfDay(ZoneOffset.UTC).toInstant();
      completed.setDate(
          faker.timeAndDate().between(from, to).atZone(ZoneId.of("UTC")).toLocalDate());

      completed.setVarianceReportUrl(
          "http://127.0.0.1:9000/proforma-invoices/variance-reports/sample-variance-report-"
              + ((i % 10) + 1)
              + ".xlsx");
      completed.setNotes(
          faker
              .options()
              .option(
                  "Physical inventory count verified with store manager.",
                  "100% item-level count completed. Discrepancies reconciled.",
                  "Store audit complete. Stock verified against ERP report.",
                  "Complete physical stock verification done. Signed copy obtained."));
      completed.setSignOffCopyUrl(
          "http://127.0.0.1:9000/proforma-invoices/sign-offs/sample-sign-off-"
              + ((i % 10) + 1)
              + ".pdf");

      if (employees != null && !employees.isEmpty()) {
        completed.setEmployee(employees.get(faker.number().numberBetween(0, employees.size())));
      }

      completed.setStatus("APPROVED");
      completed.setSubmittedAt(
          LocalDate.of(2026, 8, 20).atStartOfDay().plusHours(18));
      completed.setApprovedAt(
          LocalDate.of(2026, 8, 22).atStartOfDay().plusHours(10));
      completed.setApprovedByEmail("deepak.pm@adjectus.com");
      completed.setApprovedByName("Deepak PM");

      completeds.add(completed);
    }

    return completedRepo.saveAll(completeds);
  }
}
