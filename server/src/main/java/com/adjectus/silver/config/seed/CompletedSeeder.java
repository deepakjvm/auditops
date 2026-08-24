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

import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.repository.CompletedRepository;

import net.datafaker.Faker;

@Component
public class CompletedSeeder {
  private final CompletedRepository completedRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(0));

  public CompletedSeeder(CompletedRepository completedRepository) {
    this.completedRepo = completedRepository;
  }

  public List<Completed> seed(int count) {
    List<Completed> completeds = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Completed completed = new Completed();

      Instant from = LocalDate.of(2026, 8, 11).atStartOfDay(ZoneOffset.UTC).toInstant();
      Instant to = LocalDate.of(2026, 8, 20).atStartOfDay(ZoneOffset.UTC).toInstant();
      completed.setDate(faker.timeAndDate()
        .between(from, to)
        .atZone(ZoneId.of("UTC"))
        .toLocalDate());

      completed.setStockQty(faker.number().numberBetween(10, 50) * 10);
      completed.setStockValue(faker.number().numberBetween(20, 200) * 10);

      completeds.add(completed);
    }

    return completedRepo.saveAll(completeds);
  }
}
