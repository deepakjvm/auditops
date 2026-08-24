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

import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.repository.CancelledRepository;

import net.datafaker.Faker;

@Component
public class CancelledSeeder {
  private final CancelledRepository cancelledRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(0));

  public CancelledSeeder(CancelledRepository cancelledRepository) {
    this.cancelledRepo = cancelledRepository;
  }

  public List<Cancelled> seed(int count) {
    List<Cancelled> cancelleds = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Cancelled cancelled = new Cancelled();

      Instant from = LocalDate.of(2026, 8, 11)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant();
      Instant to = LocalDate.of(2026, 8, 20)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant();
      cancelled.setDate(faker.timeAndDate()
        .between(from, to)
        .atZone(ZoneId.of("UTC"))
        .toLocalDate());

      cancelled.setReason(faker.lorem().characters());

      cancelleds.add(cancelled);
    }

    return cancelledRepo.saveAll(cancelleds);
  }
}
