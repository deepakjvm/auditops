package com.adjectus.auditops.config.seed;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.ObjectMapper;

/**
 * Loads employee seed definitions from a gitignored JSON file ({@code data/seed-employees.json} or
 * {@code SEED_EMPLOYEES_PATH}), returning empty defaults when absent so CI/public clones still
 * boot and pass tests cleanly.
 */
@Slf4j
final class SeedEmployeesLoader {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String CLASSPATH_LOCATION = "data/seed-employees.json";

  private SeedEmployeesLoader() {}

  static SeedEmployeesData load() {
    String overridePath = System.getenv("SEED_EMPLOYEES_PATH");
    if (overridePath != null && !overridePath.isBlank()) {
      Path p = Path.of(overridePath.trim());
      if (Files.isRegularFile(p)) {
        try (InputStream is = Files.newInputStream(p)) {
          return normalize(MAPPER.readValue(is, SeedEmployeesData.class));
        } catch (IOException e) {
          throw new IllegalStateException("Failed to read SEED_EMPLOYEES_PATH: " + p, e);
        }
      }
    }

    ClassPathResource resource = new ClassPathResource(CLASSPATH_LOCATION);
    if (resource.exists()) {
      try (InputStream is = resource.getInputStream()) {
        return normalize(MAPPER.readValue(is, SeedEmployeesData.class));
      } catch (IOException e) {
        throw new IllegalStateException("Failed to read classpath:" + CLASSPATH_LOCATION, e);
      }
    }

    for (Path fallback :
        List.of(
            Path.of("src/main/resources/data/seed-employees.json"),
            Path.of("server/src/main/resources/data/seed-employees.json"))) {
      if (Files.isRegularFile(fallback)) {
        try (InputStream is = Files.newInputStream(fallback)) {
          return normalize(MAPPER.readValue(is, SeedEmployeesData.class));
        } catch (IOException e) {
          throw new IllegalStateException("Failed to read " + fallback, e);
        }
      }
    }

    log.info("No seed-employees.json found; skipping real employee seed entries.");
    return SeedEmployeesData.empty();
  }

  private static SeedEmployeesData normalize(SeedEmployeesData data) {
    if (data == null) {
      return SeedEmployeesData.empty();
    }
    return new SeedEmployeesData(
        data.businessHeads() != null ? data.businessHeads() : List.of(),
        data.projectManagers() != null ? data.projectManagers() : List.of(),
        data.internalAuditors() != null ? data.internalAuditors() : List.of(),
        data.vendorCreator() != null ? data.vendorCreator() : CreatorRef.fallback(),
        data.freelancerCreator() != null
            ? data.freelancerCreator()
            : CreatorRef.fallback());
  }

  record BusinessHeadEntry(String name, String employeeCode, String phoneNum, String email) {}

  record ProjectManagerEntry(
      String name, String employeeCode, String phoneNum, String email, boolean isOyo) {}

  record InternalAuditorEntry(
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String location,
      boolean isOyo) {}

  record CreatorRef(String name, String email) {
    static CreatorRef fallback() {
      return new CreatorRef("System Admin", "admin@example.com");
    }
  }

  record SeedEmployeesData(
      List<BusinessHeadEntry> businessHeads,
      List<ProjectManagerEntry> projectManagers,
      List<InternalAuditorEntry> internalAuditors,
      CreatorRef vendorCreator,
      CreatorRef freelancerCreator) {
    static SeedEmployeesData empty() {
      return new SeedEmployeesData(
          List.of(),
          List.of(),
          List.of(),
          CreatorRef.fallback(),
          CreatorRef.fallback());
    }
  }
}
