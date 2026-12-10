///usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS net.datafaker:datafaker:2.7.0
//DEPS tools.jackson.core:jackson-databind:3.1.7
//DEPS org.springframework.security:spring-security-crypto:7.1.2
//DEPS commons-logging:commons-logging:1.3.6
//JAVA 25

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.datafaker.Faker;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Generates fake resume data in {@code server/src/main/resources/data/seed-data.json}
 * from {@code orig-data.json}, preserving IDs, row counts, and schema invariants
 * while replacing S3 URLs with demo placeholder objects.
 * Existing non-empty top-level arrays in {@code seed-data.json} are preserved.
 */
class GenerateSeedData {
  private static final ObjectMapper MAPPER =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
  private static final TypeReference<LinkedHashMap<String, List<Map<String, Object>>>> PAYLOAD_TYPE =
      new TypeReference<>() {};
  private static final Faker FAKER = new Faker(Locale.of("en", "IN"), new Random(42));
  private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
  private static final LocalDate EXPORT_DATE = LocalDate.of(2026, 12, 3);
  private static final long DAY_SHIFT = ChronoUnit.DAYS.between(EXPORT_DATE, LocalDate.now());
  private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b");
  private static final String DEMO_S3_BASE_URL =
      resolveDemoBaseUrl(
          System.getenv("DEMO_S3_BASE_URL"),
          "https://auditops-storage-83920417.s3.ap-south-1.amazonaws.com");
  private static final String DEMO_PDF_URL = DEMO_S3_BASE_URL + "/demo/demo-document.pdf";
  private static final String DEMO_IMAGE_URL = DEMO_S3_BASE_URL + "/demo/demo-image.png";
  private static final String DEMO_EXCEL_URL = DEMO_S3_BASE_URL + "/demo/demo-report.xlsx";
  private static final String DEMO_VIDEO_URL = DEMO_S3_BASE_URL + "/demo/demo-video.mp4";

  public static void main(String... args) throws Exception {
    Path rootDir = findRootDir();
    Path dataDir = rootDir.resolve("server").resolve("src").resolve("main").resolve("resources").resolve("data");
    Path origFile = dataDir.resolve("orig-data.json");
    Path seedFile = dataDir.resolve("seed-data.json");

    if (!Files.exists(origFile)) {
      throw new IllegalStateException("Missing orig-data.json at: " + origFile);
    }

    Map<String, List<Map<String, Object>>> orig =
        MAPPER.readValue(origFile.toFile(), PAYLOAD_TYPE);
    Map<String, List<Map<String, Object>>> seed = loadOrInitSeed(seedFile, orig);
    UniqueRegistry unique = UniqueRegistry.fromSeed(seed);

    seedCities(orig, seed);
    seedBusinessHeads(orig, seed, unique);
    seedProjectManagers(orig, seed, unique);
    seedInternalAuditors(orig, seed, unique);
    seedVendors(orig, seed, unique);
    seedVariables(orig, seed, unique);
    seedFreelancers(orig, seed, unique);
    seedClients(orig, seed, unique);
    seedBrands(orig, seed, unique);
    seedCommercials(orig, seed);
    seedProformaInvoices(orig, seed, unique);
    seedInvitationTokens(orig, seed, unique);
    seedAddresses(orig, seed);
    seedHotels(orig, seed, unique);
    seedStores(orig, seed, unique);
    seedCompleteds(orig, seed, unique);
    seedCancelleds(orig, seed);
    seedAudits(orig, seed, unique);
    seedAssignedEmployees(orig, seed);
    seedAssignedAgents(orig, seed);
    seedAssignedFreelancers(orig, seed);
    seedAuditReschedulings(orig, seed);
    seedAuditPostCompletionChanges(orig, seed);
    seedAuditUnassignedAuditors(orig, seed);
    seedAuditQcMedia(orig, seed);
    seedAuditSelfies(orig, seed);

    MAPPER.writeValue(seedFile.toFile(), seed);
    System.out.println("Wrote " + seedFile);
  }

  private static void seedCities(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "cities",
        "copied from orig-data.json",
        () -> {
          List<Map<String, Object>> copied = new ArrayList<>();
          for (Map<String, Object> row : orig.get("cities")) {
            copied.add(new LinkedHashMap<>(row));
          }
          return copied;
        });
  }

  private static void seedBusinessHeads(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "businessHeads",
        "generated via Datafaker",
        () -> {
          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("businessHeads")) {
            rows.add(baseEmployeeRow(origRow, unique, "adjectus.com"));
          }
          return rows;
        });
  }

  private static void seedProjectManagers(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "projectManagers",
        "generated via Datafaker",
        () -> {
          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("projectManagers")) {
            LinkedHashMap<String, Object> row = baseEmployeeRow(origRow, unique, "adjectus.com");
            row.put("active", origRow.get("active"));
            row.put("isOyo", origRow.get("isOyo"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedInternalAuditors(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "internalAuditors",
        "generated via Datafaker",
        () -> {
          Map<String, Object> origPmIdByEmail = new HashMap<>();
          for (Map<String, Object> origPm : orig.get("projectManagers")) {
            if (origPm.get("email") instanceof String email) {
              origPmIdByEmail.put(email.toLowerCase(Locale.ROOT), origPm.get("id"));
            }
          }
          Map<Object, Map<String, Object>> seedPmById = new HashMap<>();
          for (Map<String, Object> seedPm : seed.get("projectManagers")) {
            seedPmById.put(seedPm.get("id"), seedPm);
          }

          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("internalAuditors")) {
            LinkedHashMap<String, Object> row;
            if (Boolean.TRUE.equals(origRow.get("isProjectManager"))) {
              String origEmail = ((String) origRow.get("email")).toLowerCase(Locale.ROOT);
              Object pmId = origPmIdByEmail.get(origEmail);
              Map<String, Object> seedPm = seedPmById.get(pmId);
              if (seedPm == null) {
                throw new IllegalStateException(
                    "Missing generated projectManager for internalAuditor id=" + origRow.get("id"));
              }
              row = new LinkedHashMap<>();
              row.put("id", origRow.get("id"));
              row.put("name", seedPm.get("name"));
              row.put("employeeCode", seedPm.get("employeeCode"));
              row.put("phoneNum", seedPm.get("phoneNum"));
              row.put("email", seedPm.get("email"));
              row.put("password", origRow.get("password") == null ? null : seedPm.get("password"));
              row.put("avatar", demoMediaUrl(origRow.get("avatar"), "IMAGE"));
            } else {
              row = baseEmployeeRow(origRow, unique, "adjectus.com");
            }
            row.put("location", origRow.get("location"));
            row.put("vehicle", origRow.get("vehicle"));
            row.put("active", origRow.get("active"));
            row.put("isOyo", origRow.get("isOyo"));
            row.put("isProjectManager", origRow.get("isProjectManager"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedVendors(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "vendors",
        "generated via Datafaker",
        () -> {
          Map<String, Map<String, Object>> seedUsersByOrigEmail =
              buildSeedUserByOrigEmail(orig, seed, List.of("projectManagers", "businessHeads", "internalAuditors"));
          Set<String> vendorNames = new HashSet<>();

          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("vendors")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("name", unique.uniqueFrom(vendorNames, () -> FAKER.company().name(), true));
            row.put("phoneNum", origRow.get("phoneNum") == null ? null : unique.phoneNum());
            row.put("agreementUrl", demoMediaUrl(origRow.get("agreementUrl"), "PDF"));
            row.put("commercialUrl", demoMediaUrl(origRow.get("commercialUrl"), "PDF"));
            row.put("createdAt", shiftDateTime(origRow.get("createdAt")));
            applyCreatorUser(origRow, row, seedUsersByOrigEmail);
            row.put("active", origRow.get("active"));
            row.put("fee", origRow.get("fee"));
            row.put("dayFee", origRow.get("dayFee"));
            row.put("nightFee", origRow.get("nightFee"));
            row.put("isOyo", origRow.get("isOyo"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedVariables(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "variables",
        "generated via Datafaker",
        () -> {
          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("variables")) {
            String firstName = cleanWord(FAKER.name().firstName());
            String lastName = cleanWord(FAKER.name().lastName());

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("vendorId", origRow.get("vendorId"));
            row.put("name", firstName + " " + lastName);
            row.put("phoneNum", hasText(origRow.get("phoneNum")) ? unique.phoneNum() : origRow.get("phoneNum"));
            row.put(
                "email",
                hasText(origRow.get("email"))
                    ? unique.email(firstName + "." + lastName, "gmail.com")
                    : origRow.get("email"));
            row.put("password", origRow.get("password") == null ? null : encodeFirstNamePassword(firstName));
            row.put("avatar", demoMediaUrl(origRow.get("avatar"), "IMAGE"));
            row.put("location", origRow.get("location"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedFreelancers(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "freelancers",
        "generated via Datafaker",
        () -> {
          Map<String, Map<String, Object>> seedUsersByOrigEmail =
              buildSeedUserByOrigEmail(orig, seed, List.of("projectManagers", "businessHeads", "internalAuditors"));
          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("freelancers")) {
            String firstName = cleanWord(FAKER.name().firstName());
            String lastName = cleanWord(FAKER.name().lastName());

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("name", firstName + " " + lastName);
            row.put("phoneNum", hasText(origRow.get("phoneNum")) ? unique.phoneNum() : origRow.get("phoneNum"));
            row.put(
                "email",
                hasText(origRow.get("email"))
                    ? unique.email(firstName + "." + lastName, "gmail.com")
                    : origRow.get("email"));
            row.put("avatar", demoMediaUrl(origRow.get("avatar"), "IMAGE"));
            row.put("location", origRow.get("location"));
            row.put("fee", origRow.get("fee"));
            row.put("createdAt", shiftDateTime(origRow.get("createdAt")));
            applyCreatorUser(origRow, row, seedUsersByOrigEmail);
            row.put("active", origRow.get("active"));
            row.put("isOyo", origRow.get("isOyo"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedClients(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "clients",
        "generated via Datafaker",
        () -> {
          Set<String> clientNames = new HashSet<>();
          clientNames.add("oyo");

          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("clients")) {
            String name = preserveOyoOrUnique((String) origRow.get("name"), clientNames, unique, () -> FAKER.company().name());

            String rbm =
                hasText(origRow.get("regionalBizMgr"))
                    ? cleanWord(FAKER.name().firstName()) + " " + cleanWord(FAKER.name().lastName())
                    : (String) origRow.get("regionalBizMgr");

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("name", name);
            row.put("regionalBizMgr", rbm);
            row.put("rbmNum", hasText(origRow.get("rbmNum")) ? unique.phoneNum() : origRow.get("rbmNum"));
            row.put("active", origRow.get("active"));
            row.put("createdByPmId", origRow.get("createdByPmId"));
            row.put("createdByBhId", origRow.get("createdByBhId"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedBrands(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "brands",
        "generated via Datafaker",
        () -> {
          Set<String> brandNames = new HashSet<>();
          brandNames.add("oyo");

          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("brands")) {
            String name = preserveOyoOrUnique((String) origRow.get("name"), brandNames, unique, () -> FAKER.app().name());

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("clientId", origRow.get("clientId"));
            row.put("name", name);
            row.put("currentCommercialId", origRow.get("currentCommercialId"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedCommercials(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "commercials",
        "copied with shifted dates and demo S3 URLs",
        () -> {
          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get("commercials")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>(origRow);
            row.put(
                "commercialAgreementUrl",
                demoMediaUrl(origRow.get("commercialAgreementUrl"), "PDF"));
            row.put("commercialCreatedAt", shiftDateTime(origRow.get("commercialCreatedAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedProformaInvoices(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "proformaInvoices",
        "generated via Datafaker with shifted dates",
        () -> {
          DateTimeFormatter yyMmFmt = DateTimeFormatter.ofPattern("yyMM");
          Set<String> seenNumbers = new HashSet<>();
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("proformaInvoices")) {
            String shiftedCreationDate = shiftDate(origRow.get("creationDate"));
            String yyMm = LocalDate.parse(shiftedCreationDate).format(yyMmFmt);
            String origNumber = (String) origRow.get("number");
            String number = generateProformaNumber(origNumber, yyMm, seenNumbers, unique);

            int origAmount = ((Number) origRow.get("amount")).intValue();
            int amount = origAmount == 0 ? 0 : FAKER.number().numberBetween(35, 300) * 100;
            int gst = (amount * 18) / 100;

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("projectManagerId", origRow.get("projectManagerId"));
            row.put("number", number);
            row.put("amount", amount);
            row.put("gst", gst);
            row.put("creationDate", shiftedCreationDate);
            row.put(
                "invoiceDocumentUrl",
                demoMediaUrl(origRow.get("invoiceDocumentUrl"), "PDF"));
            row.put(
                "purchaseOrderDocumentUrl",
                demoMediaUrl(origRow.get("purchaseOrderDocumentUrl"), "PDF"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static String generateProformaNumber(
      String origNumber, String yyMm, Set<String> seenNumbers, UniqueRegistry unique) {
    String prefix = origNumber != null && origNumber.startsWith("AD") ? "AD" : "PIAD";
    return unique.uniqueFrom(seenNumbers, () -> prefix + yyMm + FAKER.numerify("####"), true);
  }

  private static void seedInvitationTokens(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "invitationTokens",
        "generated via Datafaker with shifted dates",
        () -> {
          Map<String, Map<String, Object>> bhByEmail =
              buildSeedUserByOrigEmail(orig, seed, List.of("businessHeads"));
          Map<String, Map<String, Object>> pmByEmail =
              buildSeedUserByOrigEmail(orig, seed, List.of("projectManagers"));
          Map<String, Map<String, Object>> auditorByEmail =
              buildSeedUserByOrigEmail(orig, seed, List.of("internalAuditors", "variables"));
          Map<String, Map<String, Object>> anyUserByEmail =
              buildSeedUserByOrigEmail(
                  orig,
                  seed,
                  List.of("projectManagers", "businessHeads", "internalAuditors", "variables"));

          Set<String> seenTokens = new HashSet<>();
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("invitationTokens")) {
            String emailKey = ((String) origRow.get("email")).toLowerCase(Locale.ROOT);
            String role = (String) origRow.get("role");
            Map<String, Object> seedUser =
                switch (role != null ? role : "") {
                  case "ROLE_BUSINESS_HEAD" -> bhByEmail.get(emailKey);
                  case "ROLE_PROJECT_MANAGER" -> pmByEmail.get(emailKey);
                  case "ROLE_AUDITOR" -> auditorByEmail.get(emailKey);
                  default -> null;
                };
            if (seedUser == null) {
              seedUser = anyUserByEmail.get(emailKey);
            }
            if (seedUser == null) {
              throw new IllegalStateException(
                  "No seed user mapped for invitationToken id=" + origRow.get("id"));
            }

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("token", unique.uniqueFrom(seenTokens, () -> FAKER.regexify("[0-9a-f]{64}"), true));
            row.put("email", seedUser.get("email"));
            row.put("role", role);
            row.put("type", origRow.get("type"));
            row.put("expiryDate", shiftDateTime(origRow.get("expiryDate")));
            row.put("used", origRow.get("used"));
            row.put("createdAt", shiftDateTime(origRow.get("createdAt")));
            row.put("usedAt", shiftDateTime(origRow.get("usedAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedAddresses(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "addresses",
        "generated via Datafaker",
        () -> {
          Map<Object, Map<String, Object>> citiesById = indexById(seed.get("cities"));
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("addresses")) {
            Object cityId = origRow.get("cityId");
            Map<String, Object> city = citiesById.get(cityId);
            String cityName = city != null ? (String) city.get("name") : "City";
            String stateName = city != null ? (String) city.get("state") : "India";

            String cluster = (String) origRow.get("cluster");
            String origLandmark = (String) origRow.get("landmark");
            String landmark =
                "0".equals(origLandmark) || ".".equals(origLandmark)
                    ? origLandmark
                    : "Near " + FAKER.address().streetName();

            String pin = FAKER.regexify("[1-8][0-9]{5}");
            StringBuilder fullAddr = new StringBuilder(FAKER.address().streetAddress());
            if (hasText(cluster) && !"0".equals(cluster)) {
              fullAddr.append(", ").append(cluster);
            }
            fullAddr.append(", ").append(cityName).append(", ").append(stateName).append(" - ").append(pin);

            String origMapLink = (String) origRow.get("mapLink");
            String mapLink;
            if (origMapLink == null || "0".equals(origMapLink)) {
              mapLink = origMapLink;
            } else {
              double lat = FAKER.number().randomDouble(6, 9, 32);
              double lng = FAKER.number().randomDouble(6, 70, 94);
              mapLink = String.format(Locale.ROOT, "https://maps.google.com/?q=%.6f,%.6f", lat, lng);
            }

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("cityId", cityId);
            row.put("cluster", cluster);
            row.put("hub", origRow.get("hub"));
            row.put("landmark", landmark);
            row.put("fullAddress", fullAddr.toString());
            row.put("pin", pin);
            row.put("mapLink", mapLink);
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedHotels(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "hotels",
        "generated via Datafaker with shifted dates",
        () -> {
          Map<Object, Map<String, Object>> addressesById = indexById(seed.get("addresses"));
          Map<Object, Map<String, Object>> citiesById = indexById(seed.get("cities"));
          Set<String> seenCodes = new HashSet<>();
          Set<String> seenTokens = new HashSet<>();
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("hotels")) {
            Object addressId = origRow.get("addressId");
            Map<String, Object> address = addressesById.get(addressId);
            Map<String, Object> city =
                address != null ? citiesById.get(address.get("cityId")) : null;
            String cityName = city != null ? (String) city.get("name") : "Hotel";
            String prefix = codePrefix(cityName);

            String code =
                unique.uniqueFrom(seenCodes, () -> prefix + FAKER.numerify("####"), true);
            String style =
                FAKER.options().option("Residency", "Suites", "Inn", "Grand", "Palace", "Stay", "Lodge", "Continental");
            String hotelName = cleanWord(FAKER.name().lastName()) + " " + style;
            String oyoName = formatOyoName((String) origRow.get("oyoName"), hotelName);

            Object operator =
                hasText(origRow.get("operator"))
                    ? cleanWord(FAKER.name().firstName()) + " " + cleanWord(FAKER.name().lastName())
                    : origRow.get("operator");

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("code", code);
            row.put("name", hotelName);
            row.put("operator", operator);
            row.put("roomCnt", origRow.get("roomCnt"));
            row.put("phone", hasText(origRow.get("phone")) ? unique.phoneNum() : origRow.get("phone"));
            row.put("note", origRow.get("note"));
            row.put("createdAt", shiftDate(origRow.get("createdAt")));
            row.put(
                "externalAccessToken",
                unique.uniqueFrom(seenTokens, () -> FAKER.regexify("[0-9a-f]{32}"), true));
            row.put("addressId", addressId);
            row.put("oyoName", oyoName);
            rows.add(row);
          }
          return rows;
        });
  }

  private static String codePrefix(String cityName) {
    String alpha = cityName.replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT);
    if (alpha.length() >= 3) {
      return alpha.substring(0, 3);
    }
    return (alpha + "HTL").substring(0, 3);
  }

  private static String formatOyoName(String origOyoName, String hotelName) {
    if (origOyoName == null || "0".equals(origOyoName)) {
      return origOyoName;
    }
    if (origOyoName.startsWith("Super")) {
      return "Super Hotel O " + hotelName;
    }
    if (origOyoName.startsWith("Collection")) {
      return "Collection O " + hotelName;
    }
    if (origOyoName.startsWith("Townhouse")) {
      return "Townhouse " + hotelName;
    }
    if (origOyoName.startsWith("Palette")) {
      return "Palette " + hotelName;
    }
    if (origOyoName.startsWith("Hotel")) {
      return "Hotel O " + hotelName;
    }
    return "OYO " + hotelName;
  }

  private static void seedStores(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "stores",
        "generated via Datafaker",
        () -> {
          Map<Object, Map<String, Object>> brandsById = indexById(seed.get("brands"));
          Map<Object, Map<String, Object>> citiesById = indexById(seed.get("cities"));
          Set<String> seenCodes = new HashSet<>();
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("stores")) {
            Object brandId = origRow.get("brandId");
            Object cityId = origRow.get("cityId");
            Map<String, Object> brand = brandsById.get(brandId);
            Map<String, Object> city = citiesById.get(cityId);

            String brandName = brand != null ? (String) brand.get("name") : "Brand";
            String cityName = city != null ? (String) city.get("name") : "City";
            String stateName = city != null ? (String) city.get("state") : "India";
            String storeType = (String) origRow.get("storeType");

            String name =
                hasText(origRow.get("name"))
                    ? formatStoreName(brandName, cityName, storeType)
                    : (String) origRow.get("name");

            String codePrefixStr = codePrefix(brandName) + "-" + codePrefix(cityName);
            String code =
                hasText(origRow.get("code"))
                    ? unique.uniqueFrom(seenCodes, () -> codePrefixStr + FAKER.numerify("###"), true)
                    : (String) origRow.get("code");

            String domainSlug = brandName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if (domainSlug.isEmpty()) {
              domainSlug = "retail";
            }
            String email =
                hasText(origRow.get("email"))
                    ? unique.email("store." + cityName, domainSlug + ".in")
                    : (String) origRow.get("email");

            String address =
                hasText(origRow.get("address"))
                    ? FAKER.address().streetAddress()
                        + ", "
                        + cityName
                        + ", "
                        + stateName
                        + " - "
                        + FAKER.regexify("[1-8][0-9]{5}")
                    : (String) origRow.get("address");

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("brandId", brandId);
            row.put("cityId", cityId);
            row.put("name", name);
            row.put("code", code);
            row.put("phoneNum", hasText(origRow.get("phoneNum")) ? unique.phoneNum() : origRow.get("phoneNum"));
            row.put("email", email);
            row.put("stockistType", origRow.get("stockistType"));
            row.put("address", address);
            row.put("shift", origRow.get("shift"));
            row.put("storeType", storeType);
            rows.add(row);
          }
          return rows;
        });
  }

  private static String formatStoreName(String brandName, String cityName, String storeType) {
    if ("WAREHOUSE".equals(storeType)) {
      return brandName + " Warehouse - " + cityName + " (" + cleanWord(FAKER.name().lastName()) + ")";
    }
    if ("DISTRIBUTOR".equals(storeType)) {
      return brandName + " Distributor - " + cityName + " (" + cleanWord(FAKER.name().lastName()) + ")";
    }
    return brandName + " - " + cityName + " (" + FAKER.address().streetName() + ")";
  }

  private static void seedCompleteds(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "completeds",
        "generated via Datafaker with shifted dates",
        () -> {
          Map<Object, Map<String, Object>> pmsById = indexById(seed.get("projectManagers"));
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("completeds")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("date", shiftDate(origRow.get("date")));
            row.put("notes", sanitizeCompletedNote((String) origRow.get("notes"), unique));
            row.put("signOffCopyUrl", demoMediaUrl(origRow.get("signOffCopyUrl"), null));
            row.put("varianceReportUrl", demoMediaUrl(origRow.get("varianceReportUrl"), "EXCEL"));
            row.put("status", origRow.get("status"));
            row.put("submittedAt", shiftDateTime(origRow.get("submittedAt")));
            row.put("approvedAt", shiftDateTime(origRow.get("approvedAt")));
            applyPmActor(origRow, row, pmsById, "approvedById", "approvedByEmail", "approvedByName");
            row.put(
                "rejectionReason",
                hasText(origRow.get("rejectionReason"))
                    ? "QC video missing, please upload and resubmit."
                    : origRow.get("rejectionReason"));
            row.put("rejectedAt", shiftDateTime(origRow.get("rejectedAt")));
            applyPmActor(origRow, row, pmsById, "rejectedById", "rejectedByEmail", "rejectedByName");
            row.put("varianceReportUploadedByAuditor", origRow.get("varianceReportUploadedByAuditor"));
            row.put("signOffCopyUploadedByAuditor", origRow.get("signOffCopyUploadedByAuditor"));
            row.put("varianceReportUploadedAt", shiftDateTime(origRow.get("varianceReportUploadedAt")));
            row.put("signOffCopyUploadedAt", shiftDateTime(origRow.get("signOffCopyUploadedAt")));
            row.put("physicalStockQty", origRow.get("physicalStockQty"));
            row.put("physicalStockValue", origRow.get("physicalStockValue"));
            row.put("storagePurged", origRow.get("storagePurged"));
            row.put("purgedAt", shiftDateTime(origRow.get("purgedAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  private static String sanitizeCompletedNote(String origNote, UniqueRegistry unique) {
    if (origNote == null || !origNote.matches(".*\\d.*")) {
      return origNote;
    }
    String auditorName =
        cleanWord(FAKER.name().firstName()) + " " + cleanWord(FAKER.name().lastName());
    return "Audit Done By " + auditorName + " " + unique.phoneNum();
  }

  private static void applyPmActor(
      Map<String, Object> origRow,
      LinkedHashMap<String, Object> targetRow,
      Map<Object, Map<String, Object>> pmsById,
      String idKey,
      String emailKey,
      String nameKey) {
    Object pmId = origRow.get(idKey);
    targetRow.put(idKey, pmId);
    if (pmId != null && pmsById.get(pmId) instanceof Map<String, Object> pm) {
      targetRow.put(emailKey, pm.get("email"));
      targetRow.put(nameKey, pm.get("name"));
    } else {
      targetRow.put(emailKey, origRow.get(emailKey));
      targetRow.put(nameKey, origRow.get(nameKey));
    }
  }

  private static void seedCancelleds(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedCopiedWithShiftedField(orig, seed, "cancelleds", "date", false);
  }

  private static void seedCopiedWithShiftedField(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      String key,
      String temporalField,
      boolean dateTime) {
    seedIfEmpty(
        seed,
        key,
        "copied with shifted dates from orig-data.json",
        () -> {
          List<Map<String, Object>> rows = new ArrayList<>();
          for (Map<String, Object> origRow : orig.get(key)) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>(origRow);
            Object origTemporal = origRow.get(temporalField);
            row.put(temporalField, dateTime ? shiftDateTime(origTemporal) : shiftDate(origTemporal));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedAudits(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      UniqueRegistry unique) {
    seedIfEmpty(
        seed,
        "audits",
        "generated via Datafaker with shifted dates",
        () -> {
          Set<Object> seenStoreIds = new HashSet<>();
          Set<Object> seenHotelIds = new HashSet<>();
          Set<String> seenTokens = new HashSet<>();
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("audits")) {
            Object storeId = origRow.get("storeId");
            if (storeId != null && !seenStoreIds.add(storeId)) {
              throw new IllegalStateException("Duplicate audit storeId: " + storeId);
            }
            Object hotelId = origRow.get("hotelId");
            if (hotelId != null && !seenHotelIds.add(hotelId)) {
              throw new IllegalStateException("Duplicate audit hotelId: " + hotelId);
            }

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("storeId", storeId);
            row.put("proformaId", origRow.get("proformaId"));
            row.put("completedId", origRow.get("completedId"));
            row.put("cancelledId", origRow.get("cancelledId"));
            row.put("stockQty", origRow.get("stockQty"));
            row.put("stockValue", origRow.get("stockValue"));
            row.put("auditDate", shiftDate(origRow.get("auditDate")));
            row.put("timeFrom", origRow.get("timeFrom"));
            row.put("timeTo", origRow.get("timeTo"));
            row.put("assignedAt", shiftDateTime(origRow.get("assignedAt")));
            row.put(
                "externalAccessToken",
                unique.uniqueFrom(seenTokens, () -> FAKER.regexify("[0-9a-f]{32}"), true));
            row.put("note", origRow.get("note"));
            row.put("createdAt", shiftDate(origRow.get("createdAt")));
            row.put("physicalStockQty", origRow.get("physicalStockQty"));
            row.put("physicalStockValue", origRow.get("physicalStockValue"));
            row.put("hotelId", hotelId);
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedAssignedEmployees(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedAssignedAssignments(orig, seed, "assignedEmployees", "internalAuditorId", true);
  }

  private static void seedAssignedAgents(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedAssignedAssignments(orig, seed, "assignedAgents", "variableId", false);
  }

  private static void seedAssignedFreelancers(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedAssignedAssignments(orig, seed, "assignedFreelancers", "freelancerId", false);
  }

  private static void seedAssignedAssignments(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      String key,
      String memberIdKey,
      boolean enforceUniquePair) {
    seedIfEmpty(
        seed,
        key,
        "copied with shifted timestamps from orig-data.json",
        () -> {
          Set<String> seenPairs = enforceUniquePair ? new HashSet<>() : null;
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get(key)) {
            if (seenPairs != null) {
              String pairKey = origRow.get("auditId") + ":" + origRow.get(memberIdKey);
              if (!seenPairs.add(pairKey)) {
                throw new IllegalStateException("Duplicate " + key + " pair: " + pairKey);
              }
            }

            LinkedHashMap<String, Object> row = new LinkedHashMap<>(origRow);
            row.put("reachedSelfieUrl", demoMediaUrl(origRow.get("reachedSelfieUrl"), "IMAGE"));
            row.put("reachedAt", shiftDateTime(origRow.get("reachedAt")));
            row.put("leavingSelfieUrl", demoMediaUrl(origRow.get("leavingSelfieUrl"), "IMAGE"));
            row.put("leavingAt", shiftDateTime(origRow.get("leavingAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedAuditReschedulings(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "auditReschedulings",
        "generated via Datafaker with shifted dates",
        () -> {
          Map<String, Map<String, Object>> seedUsersByOrigEmail =
              buildSeedUserByOrigEmail(
                  orig, seed, List.of("projectManagers", "businessHeads", "internalAuditors"));
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("auditReschedulings")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("auditId", origRow.get("auditId"));
            row.put("previousDate", shiftDate(origRow.get("previousDate")));
            row.put("newDate", shiftDate(origRow.get("newDate")));
            row.put("reason", hasText(origRow.get("reason")) ? generateRescheduleReason() : origRow.get("reason"));
            applyUserByOrigEmail(
                origRow, row, seedUsersByOrigEmail, "rescheduledByName", "rescheduledByEmail");
            row.put("rescheduledAt", shiftDateTime(origRow.get("rescheduledAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  private static String generateRescheduleReason() {
    return FAKER
        .options()
        .option(
            "Date revised as per client confirmation",
            "Rescheduled date due to auditor availability",
            "Audit date adjusted based on store schedule",
            "Date rescheduled on client request",
            "Store team unavailable on original scheduled date",
            "Distributor manpower unavailable on planned date");
  }

  private static void seedAuditPostCompletionChanges(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "auditPostCompletionChanges",
        "generated via Datafaker with shifted dates",
        () -> {
          Map<String, Map<String, Object>> seedUsersByOrigEmail =
              buildSeedUserByOrigEmail(
                  orig, seed, List.of("projectManagers", "businessHeads", "internalAuditors"));
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("auditPostCompletionChanges")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("auditId", origRow.get("auditId"));
            applyUserByOrigEmail(
                origRow, row, seedUsersByOrigEmail, "updatedByName", "updatedByEmail");
            row.put(
                "updateNote",
                hasText(origRow.get("updateNote"))
                    ? "Updated audit completion date after verification"
                    : origRow.get("updateNote"));
            row.put("changedAt", shiftDateTime(origRow.get("changedAt")));
            row.put("oldValuesJson", shiftEmbeddedDates((String) origRow.get("oldValuesJson")));
            row.put("newValuesJson", shiftEmbeddedDates((String) origRow.get("newValuesJson")));
            row.put("changedFieldsSummary", origRow.get("changedFieldsSummary"));
            rows.add(row);
          }
          return rows;
        });
  }

  private static String shiftEmbeddedDates(String text) {
    if (text == null) {
      return null;
    }
    return ISO_DATE_PATTERN.matcher(text).replaceAll(match -> shiftDate(match.group()));
  }

  private static void seedAuditUnassignedAuditors(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "auditUnassignedAuditors",
        "generated with shifted timestamps and pair guard",
        () -> {
          Map<String, Map<String, Object>> seedUsersByOrigEmail =
              buildSeedUserByOrigEmail(
                  orig, seed, List.of("projectManagers", "businessHeads", "internalAuditors"));
          Set<String> seenPairs = new HashSet<>();
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("auditUnassignedAuditors")) {
            Object auditId = origRow.get("auditId");
            Object auditorId = origRow.get("internalAuditorId");
            String pairKey = auditId + ":" + auditorId;
            if (!seenPairs.add(pairKey)) {
              throw new IllegalStateException("Duplicate auditUnassignedAuditor pair: " + pairKey);
            }

            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("auditId", auditId);
            row.put("internalAuditorId", auditorId);
            row.put("unassignedAt", shiftDateTime(origRow.get("unassignedAt")));
            applyUserByOrigEmail(
                origRow, row, seedUsersByOrigEmail, "unassignedByName", "unassignedByEmail");
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedAuditQcMedia(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "auditQcMedia",
        "generated with resolved uploaders and shifted timestamps",
        () -> {
          UploaderResolver resolver = UploaderResolver.from(orig, seed);
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("auditQcMedia")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("auditId", origRow.get("auditId"));
            row.put("mediaType", origRow.get("mediaType"));
            row.put(
                "mediaUrl",
                demoMediaUrl(origRow.get("mediaUrl"), (String) origRow.get("mediaType")));
            row.put("originalFilename", shiftEmbeddedDates((String) origRow.get("originalFilename")));
            row.put("fileSizeBytes", origRow.get("fileSizeBytes"));
            row.put("durationSeconds", origRow.get("durationSeconds"));
            resolver.apply(origRow, row);
            row.put("createdAt", shiftDateTime(origRow.get("createdAt")));
            row.put("storagePurged", origRow.get("storagePurged"));
            row.put("purgedAt", shiftDateTime(origRow.get("purgedAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  private static void seedAuditSelfies(
      Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
    seedIfEmpty(
        seed,
        "auditSelfies",
        "generated with resolved uploaders and shifted timestamps",
        () -> {
          UploaderResolver resolver = UploaderResolver.from(orig, seed);
          List<Map<String, Object>> rows = new ArrayList<>();

          for (Map<String, Object> origRow : orig.get("auditSelfies")) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<>();
            row.put("id", origRow.get("id"));
            row.put("auditId", origRow.get("auditId"));
            row.put("type", origRow.get("type"));
            row.put("selfieUrl", demoMediaUrl(origRow.get("selfieUrl"), "IMAGE"));
            resolver.apply(origRow, row);
            row.put("createdAt", shiftDateTime(origRow.get("createdAt")));
            row.put("storagePurged", origRow.get("storagePurged"));
            row.put("purgedAt", shiftDateTime(origRow.get("purgedAt")));
            rows.add(row);
          }
          return rows;
        });
  }

  /** Resolves uploader metadata across internal auditors, PMs, variables, and external tokens. */
  private record UploaderResolver(
      Map<Object, Map<String, Object>> auditsById,
      Map<Object, Map<String, Object>> seedVarsById,
      Map<String, Map<String, Object>> seedUsersByOrigEmail) {

    static UploaderResolver from(
        Map<String, List<Map<String, Object>>> orig, Map<String, List<Map<String, Object>>> seed) {
      return new UploaderResolver(
          indexById(seed.get("audits")),
          indexById(seed.get("variables")),
          buildSeedUserByOrigEmail(
              orig,
              seed,
              List.of("internalAuditors", "projectManagers", "businessHeads", "variables")));
    }

    void apply(Map<String, Object> origRow, LinkedHashMap<String, Object> targetRow) {
      String uploaderType = (String) origRow.get("uploaderType");
      Object uploaderId = origRow.get("uploaderId");
      targetRow.put("uploaderType", uploaderType);
      targetRow.put("uploaderId", uploaderId);

      if ("EXTERNAL".equalsIgnoreCase(uploaderType)) {
        Map<String, Object> audit = auditsById.get(origRow.get("auditId"));
        String token = audit != null ? (String) audit.get("externalAccessToken") : null;
        String prefix = token != null && token.length() >= 8 ? token.substring(0, 8) : "external";
        targetRow.put("uploaderName", origRow.get("uploaderName"));
        targetRow.put("uploaderEmail", "external@" + prefix);
        return;
      }

      if ("VARIABLE".equalsIgnoreCase(uploaderType) && uploaderId != null) {
        Map<String, Object> var = seedVarsById.get(uploaderId);
        if (var != null) {
          targetRow.put("uploaderName", var.get("name"));
          targetRow.put(
              "uploaderEmail",
              var.get("email") != null ? var.get("email") : origRow.get("uploaderEmail"));
          return;
        }
      }

      applyUserByOrigEmail(origRow, targetRow, seedUsersByOrigEmail, "uploaderName", "uploaderEmail");
    }
  }

  private static Map<Object, Map<String, Object>> indexById(List<Map<String, Object>> rows) {
    Map<Object, Map<String, Object>> byId = new HashMap<>();
    for (Map<String, Object> row : rows) {
      byId.put(row.get("id"), row);
    }
    return byId;
  }

  private static String preserveOyoOrUnique(
      String origName, Set<String> seen, UniqueRegistry unique, Supplier<String> generator) {
    if (origName != null && origName.trim().equalsIgnoreCase("OYO")) {
      return origName;
    }
    return unique.uniqueFrom(seen, generator, true);
  }

  private static Map<String, Map<String, Object>> buildSeedUserByOrigEmail(
      Map<String, List<Map<String, Object>>> orig,
      Map<String, List<Map<String, Object>>> seed,
      List<String> sections) {
    Map<String, Map<String, Object>> mapped = new HashMap<>();
    for (String section : sections) {
      Map<Object, Map<String, Object>> seedById = new HashMap<>();
      for (Map<String, Object> seedRow : seed.get(section)) {
        seedById.put(seedRow.get("id"), seedRow);
      }
      for (Map<String, Object> origRow : orig.get(section)) {
        if (origRow.get("email") instanceof String email) {
          Map<String, Object> seedRow = seedById.get(origRow.get("id"));
          if (seedRow != null) {
            mapped.putIfAbsent(email.toLowerCase(Locale.ROOT), seedRow);
          }
        }
      }
    }
    return mapped;
  }

  private static void applyCreatorUser(
      Map<String, Object> origRow,
      LinkedHashMap<String, Object> targetRow,
      Map<String, Map<String, Object>> seedUsersByOrigEmail) {
    applyUserByOrigEmail(origRow, targetRow, seedUsersByOrigEmail, "createdByName", "createdByEmail");
  }

  private static void applyUserByOrigEmail(
      Map<String, Object> origRow,
      LinkedHashMap<String, Object> targetRow,
      Map<String, Map<String, Object>> seedUsersByOrigEmail,
      String nameKey,
      String emailKey) {
    Object origEmail = origRow.get(emailKey);
    if (origEmail instanceof String emailStr) {
      Map<String, Object> user = seedUsersByOrigEmail.get(emailStr.toLowerCase(Locale.ROOT));
      if (user != null) {
        targetRow.put(nameKey, user.get("name"));
        targetRow.put(emailKey, user.get("email"));
        return;
      }
    }
    targetRow.put(nameKey, origRow.get(nameKey));
    targetRow.put(emailKey, origEmail);
  }

  private static LinkedHashMap<String, Object> baseEmployeeRow(
      Map<String, Object> origRow, UniqueRegistry unique, String emailDomain) {
    String firstName = cleanWord(FAKER.name().firstName());
    String lastName = cleanWord(FAKER.name().lastName());

    LinkedHashMap<String, Object> row = new LinkedHashMap<>();
    row.put("id", origRow.get("id"));
    row.put("name", firstName + " " + lastName);
    row.put("employeeCode", unique.employeeCode());
    row.put("phoneNum", unique.phoneNum());
    row.put("email", unique.email(firstName + "." + lastName, emailDomain));
    row.put("password", origRow.get("password") == null ? null : encodeFirstNamePassword(firstName));
    row.put("avatar", demoMediaUrl(origRow.get("avatar"), "IMAGE"));
    return row;
  }

  private static void seedIfEmpty(
      Map<String, List<Map<String, Object>>> seed,
      String key,
      String detail,
      Supplier<List<Map<String, Object>>> generator) {
    if (!seed.get(key).isEmpty()) {
      System.out.printf("Skipping '%s' (already has %d rows)%n", key, seed.get(key).size());
      return;
    }
    List<Map<String, Object>> rows = generator.get();
    seed.put(key, rows);
    System.out.printf("Populated '%s' with %d rows (%s)%n", key, rows.size(), detail);
  }

  private static boolean hasText(Object value) {
    return value instanceof String s && !s.isBlank();
  }

  private static String cleanWord(String value) {
    String stripped = value.replaceAll("[^A-Za-z]", "");
    if (stripped.isEmpty()) {
      return "User";
    }
    return Character.toUpperCase(stripped.charAt(0)) + stripped.substring(1).toLowerCase(Locale.ROOT);
  }

  private static String encodeFirstNamePassword(String firstName) {
    String raw = cleanWord(firstName) + "@12345";
    return PASSWORD_ENCODER.encode(raw);
  }

  private static String shiftDate(Object value) {
    if (value instanceof String s && !s.isBlank()) {
      return LocalDate.parse(s).plusDays(DAY_SHIFT).toString();
    }
    return null;
  }

  private static String shiftDateTime(Object value) {
    if (value instanceof String s && !s.isBlank()) {
      return LocalDateTime.parse(s).plusDays(DAY_SHIFT).toString();
    }
    return null;
  }

  private static String resolveDemoBaseUrl(String envVal, String fallback) {
    String base = envVal != null && !envVal.isBlank() ? envVal.trim() : fallback;
    while (base.endsWith("/")) {
      base = base.substring(0, base.length() - 1);
    }
    return base;
  }

  private static String demoMediaUrl(Object origUrl, String mediaTypeHint) {
    if (!hasText(origUrl)) {
      return (String) origUrl;
    }
    String raw = ((String) origUrl).trim();
    int queryIdx = raw.indexOf('?');
    String cleanPath = (queryIdx >= 0 ? raw.substring(0, queryIdx) : raw).toLowerCase(Locale.ROOT);

    if ("VIDEO".equalsIgnoreCase(mediaTypeHint)
        || cleanPath.endsWith(".mp4")
        || cleanPath.endsWith(".mov")
        || cleanPath.endsWith(".webm")
        || cleanPath.endsWith(".mkv")) {
      return DEMO_VIDEO_URL;
    }
    if ("EXCEL".equalsIgnoreCase(mediaTypeHint)
        || cleanPath.endsWith(".xlsx")
        || cleanPath.endsWith(".xlsb")
        || cleanPath.endsWith(".xls")
        || cleanPath.endsWith(".csv")) {
      return DEMO_EXCEL_URL;
    }
    if ("PDF".equalsIgnoreCase(mediaTypeHint) || cleanPath.endsWith(".pdf")) {
      return DEMO_PDF_URL;
    }
    return DEMO_IMAGE_URL;
  }

  /** Tracks unique business keys across all already-populated and newly generated sections. */
  private static final class UniqueRegistry {
    private final Set<String> emails = new HashSet<>();
    private final Set<String> phoneNums = new HashSet<>();
    private final Set<String> employeeCodes = new HashSet<>();

    static UniqueRegistry fromSeed(Map<String, List<Map<String, Object>>> seed) {
      UniqueRegistry registry = new UniqueRegistry();
      for (List<Map<String, Object>> rows : seed.values()) {
        for (Map<String, Object> row : rows) {
          addIfText(registry.emails, row.get("email"), true);
          addIfText(registry.phoneNums, row.get("phoneNum"), false);
          addIfText(registry.phoneNums, row.get("rbmNum"), false);
          addIfText(registry.employeeCodes, row.get("employeeCode"), true);
        }
      }
      return registry;
    }

    private static void addIfText(Set<String> target, Object val, boolean lower) {
      if (val instanceof String s && !s.isBlank()) {
        target.add(lower ? s.toLowerCase(Locale.ROOT) : s);
      }
    }

    String phoneNum() {
      return uniqueFrom(phoneNums, () -> FAKER.regexify("[6-9][0-9]{9}"), false);
    }

    String employeeCode() {
      return uniqueFrom(employeeCodes, () -> FAKER.numerify("ADJ0###"), true);
    }

    String uniqueFrom(Set<String> seen, Supplier<String> generator, boolean caseInsensitive) {
      while (true) {
        String candidate = generator.get();
        String key = caseInsensitive ? candidate.toLowerCase(Locale.ROOT) : candidate;
        if (seen.add(key)) {
          return candidate;
        }
      }
    }

    String email(String rawLocal, String domain) {
      String base =
          rawLocal
              .toLowerCase(Locale.ROOT)
              .replaceAll("[^a-z0-9.]+", ".")
              .replaceAll("^\\.+|\\.+$", "");
      if (base.isEmpty()) {
        base = "user";
      }
      String cleanDomain = domain.toLowerCase(Locale.ROOT);
      int suffix = 0;
      while (true) {
        String local = suffix == 0 ? base : base + suffix;
        String candidate = local + "@" + cleanDomain;
        if (emails.add(candidate)) {
          return candidate;
        }
        suffix++;
      }
    }
  }

  private static Map<String, List<Map<String, Object>>> loadOrInitSeed(
      Path seedFile, Map<String, List<Map<String, Object>>> orig) {
    if (Files.exists(seedFile)) {
      return MAPPER.readValue(seedFile.toFile(), PAYLOAD_TYPE);
    }

    LinkedHashMap<String, List<Map<String, Object>>> initialized = new LinkedHashMap<>();
    for (String topKey : orig.keySet()) {
      initialized.put(topKey, new ArrayList<>());
    }
    return initialized;
  }

  private static Path findRootDir() {
    Path cwd = Path.of("").toAbsolutePath().normalize();
    while (cwd != null) {
      if (Files.exists(cwd.resolve("server").resolve("src").resolve("main").resolve("resources").resolve("data"))) {
        return cwd;
      }
      cwd = cwd.getParent();
    }
    throw new IllegalStateException("Could not locate project root containing server/src/main/resources/data");
  }
}
