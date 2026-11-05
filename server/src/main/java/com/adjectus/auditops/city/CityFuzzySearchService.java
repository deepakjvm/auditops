package com.adjectus.auditops.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import me.xdrop.fuzzywuzzy.FuzzySearch;
import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import org.apache.commons.text.similarity.LevenshteinDistance;
import org.springframework.stereotype.Service;

@Service
public class CityFuzzySearchService {
  private final CityRepository cityRepository;
  private final LevenshteinDistance levenshteinDistance;
  private final JaroWinklerSimilarity jaroWinklerSimilarity;
  private static final Map<String, List<String>> KNOWN_ALIASES = new HashMap<>();
  private static final Map<String, String> HISTORICAL_NAME_TO_CURRENT = new HashMap<>();
  private static final Map<String, String> CANONICAL_STATES = new HashMap<>();

  static {
    // Explicit user requested examples
    addHistoricalName("mahabalipuram", "Mamallapuram");
    addHistoricalName("cuttack", "Kataka");
    addHistoricalName("daltonganj", "Medinigar");
    addHistoricalName("medininagar", "Medinigar");
    addHistoricalName("dod ballapur", "Doddaballapura");
    addHistoricalName("anklesvar", "Ankleshwar");
    addHistoricalName("ernakulam", "Ernakulum");
    addHistoricalName("santiniketan", "Shantiniketan");
    addHistoricalName("ahmedabad", "Ahmadabad");
    addHistoricalName("bangalore", "Bengaluru");
    addHistoricalName("bengalooru", "Bengaluru");
    addHistoricalName("calicut", "Kozhikode");
    addHistoricalName("gurgaon", "Gurugram");
    addHistoricalName("mysore", "Mysuru");
    addHistoricalName("ooty", "Udhagamandalam");
    addHistoricalName("ootacamund", "Udhagamandalam");
    addHistoricalName("trivandrum", "Thiruvananthapuram");
    addHistoricalName("mohali", "S.A.S Nagar");
    addHistoricalName("sas nagar", "S.A.S Nagar");
    addHistoricalName("s.a.s. nagar", "S.A.S Nagar");
    addHistoricalName("s.a.s nagar", "S.A.S Nagar");
    addHistoricalName("sahibzada ajit singh nagar", "S.A.S Nagar");

    // Hyphenated pairs where one side was old name
    addHistoricalName("murwara", "Katni");
    addHistoricalName("barahat", "Uttarkashi");
    addHistoricalName("bechar", "Becharaji");

    // Additional historical Indian city names mapping to current names
    addHistoricalName("bombay", "Mumbai");
    addHistoricalName("calcutta", "Kolkata");
    addHistoricalName("madras", "Chennai");
    addHistoricalName("baroda", "Vadodara");
    addHistoricalName("cochin", "Kochi");
    addHistoricalName("poona", "Pune");
    addHistoricalName("puna", "Pune");
    addHistoricalName("puducherry", "Pondicherry");
    addHistoricalName("allahabad", "Prayagraj");
    addHistoricalName("prayag", "Prayagraj");
    addHistoricalName("benares", "Varanasi");
    addHistoricalName("banaras", "Varanasi");
    addHistoricalName("kashi", "Varanasi");
    addHistoricalName("faizabad", "Ayodhya");
    addHistoricalName("saket", "Ayodhya");
    addHistoricalName("vizag", "Visakhapatnam");
    addHistoricalName("waltair", "Visakhapatnam");
    addHistoricalName("vizagapatam", "Visakhapatnam");
    addHistoricalName("belgaum", "Belagavi");
    addHistoricalName("mangalore", "Mangaluru");
    addHistoricalName("hubli", "Hubballi");
    addHistoricalName("bellary", "Ballari");
    addHistoricalName("simla", "Shimla");
    addHistoricalName("cannanore", "Kannur");
    addHistoricalName("cannanor", "Kannur");
    addHistoricalName("palghat", "Palakkad");
    addHistoricalName("alleppey", "Alappuzha");
    addHistoricalName("quilon", "Kollam");
    addHistoricalName("trichur", "Thrissur");
    addHistoricalName("trichy", "Tiruchirappalli");
    addHistoricalName("tiruchirapalli", "Tiruchirappalli");
    addHistoricalName("tanjore", "Thanjavur");
    addHistoricalName("tuticorin", "Thoothukudi");
    addHistoricalName("gauhati", "Guwahati");
    addHistoricalName("pragjyotishpur", "Guwahati");
    addHistoricalName("panjim", "Panaji");
    addHistoricalName("bezwada", "Vijayawada");
    addHistoricalName("cawnpore", "Kanpur");
    addHistoricalName("jubbulpore", "Jabalpur");
    addHistoricalName("gulbarga", "Kalaburagi");
    addHistoricalName("bijapur", "Vijayapura");
    addHistoricalName("chikmagalur", "Chikkamagaluru");
    addHistoricalName("shimoga", "Shivamogga");
    addHistoricalName("tumkur", "Tumakuru");
    addHistoricalName("hospet", "Hosapete");
    addHistoricalName("sholapur", "Solapur");
    addHistoricalName("nasik", "Nashik");
    addHistoricalName("bulsar", "Valsad");
    addHistoricalName("cambay", "Khambhat");
    addHistoricalName("broach", "Bharuch");
    addHistoricalName("nowgong", "Nagaon");
    addHistoricalName("sivasagar", "Sibsagar");
    addHistoricalName("bardhaman", "Burdwan");
    addHistoricalName("medinipur", "Midnapore");
    addHistoricalName("tinnevelly", "Tirunelveli");
    addHistoricalName("conjeeveram", "Kancheepuram");
    addHistoricalName("kanchipuram", "Kancheepuram");
    addHistoricalName("cape comorin", "Kanniyakumari");
    addHistoricalName("kanyakumari", "Kanniyakumari");
    addHistoricalName("tellicherry", "Thalassery");
    addHistoricalName("badagara", "Vatakara");
    addHistoricalName("alwaye", "Aluva");
    addHistoricalName("hoshangabad", "Narmadapuram");
    addHistoricalName("dharashiv", "Osmanabad");
    addHistoricalName("ahmednagar", "Ahmadnagar");
    addHistoricalName("pataliputra", "Patna");
    addHistoricalName("avanti", "Ujjain");
    addHistoricalName("ujjaini", "Ujjain");

    // Aliases that provide suggestions for both directions or state names
    addAlias("bombay", "Mumbai", "Greater Mumbai", "Navi Mumbai");
    addAlias("gurugram", "Gurgaon", "Gurugram");
    addAlias("prayagraj", "Allahabad");
    addAlias("orissa", "Odisha");
    addAlias("odisha", "Orissa");

    // Canonical Indian State and UT names
    registerState("Andhra Pradesh");
    registerState("Arunachal Pradesh");
    registerState("Assam");
    registerState("Bihar");
    registerState("Chhattisgarh");
    registerState("Goa");
    registerState("Gujarat");
    registerState("Haryana");
    registerState("Himachal Pradesh");
    registerState("Jharkhand");
    registerState("Karnataka");
    registerState("Kerala");
    registerState("Madhya Pradesh");
    registerState("Maharashtra");
    registerState("Manipur");
    registerState("Meghalaya");
    registerState("Mizoram");
    registerState("Nagaland");
    registerState("Odisha");
    addStateAlias("orissa", "Odisha");
    registerState("Punjab");
    registerState("Rajasthan");
    registerState("Sikkim");
    registerState("Tamil Nadu");
    registerState("Telangana");
    registerState("Tripura");
    registerState("Uttar Pradesh");
    registerState("Uttarakhand");
    registerState("West Bengal");
    registerState("Delhi");
    addStateAlias("nct of delhi", "Delhi");
    addStateAlias("national capital territory of delhi", "Delhi");
    registerState("Andaman and Nicobar Islands");
    addStateAlias("andaman and nicobar", "Andaman and Nicobar Islands");
    registerState("Chandigarh");
    registerState("Dadra and Nagar Haveli and Daman and Diu");
    addStateAlias("daman and diu", "Dadra and Nagar Haveli and Daman and Diu");
    addStateAlias("dadra and nagar haveli", "Dadra and Nagar Haveli and Daman and Diu");
    registerState("Jammu and Kashmir");
    addStateAlias("jammu & kashmir", "Jammu and Kashmir");
    registerState("Ladakh");
    registerState("Lakshadweep");
    registerState("Puducherry");
    addStateAlias("pondicherry", "Puducherry");
  }

  private static void registerState(String stateName) {
    CANONICAL_STATES.put(stateName.toLowerCase(Locale.ROOT).trim(), stateName);
  }

  private static void addStateAlias(String alias, String canonicalState) {
    CANONICAL_STATES.put(alias.toLowerCase(Locale.ROOT).trim(), canonicalState);
  }

  public static String resolveStateName(String name) {
    if (name == null || name.isBlank()) {
      return null;
    }
    String normalized = name.trim().toLowerCase(Locale.ROOT);
    String direct = CANONICAL_STATES.get(normalized);
    if (direct != null) {
      return direct;
    }
    String collapsed = normalized.replaceAll("\\s+", " ").trim();
    String matchCollapsed = CANONICAL_STATES.get(collapsed);
    if (matchCollapsed != null) {
      return matchCollapsed;
    }
    // Fuzzy match against Indian states (similarity >= 85)
    for (Map.Entry<String, String> entry : CANONICAL_STATES.entrySet()) {
      if (FuzzySearch.ratio(collapsed, entry.getKey()) >= 85) {
        return entry.getValue();
      }
    }
    return null;
  }

  public static boolean isStateName(String name) {
    return resolveStateName(name) != null;
  }

  private static void addHistoricalName(String from, String to) {
    String normalized = from.toLowerCase(Locale.ROOT).trim();
    HISTORICAL_NAME_TO_CURRENT.put(normalized, to);
    addAlias(normalized, to);
  }

  private static void addAlias(String from, String... to) {
    KNOWN_ALIASES.put(from.toLowerCase(Locale.ROOT).trim(), Arrays.asList(to));
  }

  public static String resolveHistoricalName(String cityName) {
    if (cityName == null || cityName.isBlank()) {
      return null;
    }
    String normalized = cityName.trim().toLowerCase(Locale.ROOT);
    String direct = HISTORICAL_NAME_TO_CURRENT.get(normalized);
    if (direct != null) {
      return direct;
    }
    // Try stripping periods (e.g. "s.a.s. nagar" -> "sas nagar")
    String noDots = normalized.replace(".", "").replaceAll("\\s+", " ").trim();
    String matchNoDots = HISTORICAL_NAME_TO_CURRENT.get(noDots);
    if (matchNoDots != null) {
      return matchNoDots;
    }
    // Try collapsed whitespace
    String collapsed = normalized.replaceAll("\\s+", " ").trim();
    String matchCollapsed = HISTORICAL_NAME_TO_CURRENT.get(collapsed);
    if (matchCollapsed != null) {
      return matchCollapsed;
    }
    // Check if the input is an Indian state name
    return resolveStateName(collapsed);
  }

  public static boolean isHistoricalName(String cityName) {
    return resolveHistoricalName(cityName) != null;
  }

  public CityFuzzySearchService(CityRepository cityRepository) {
    this.cityRepository = cityRepository;
    this.levenshteinDistance = LevenshteinDistance.getDefaultInstance();
    this.jaroWinklerSimilarity = new JaroWinklerSimilarity();
  }

  public List<String> getAllCityNames() {
    return cityRepository.findAll().stream()
        .map(City::getName)
        .filter(Objects::nonNull)
        .map(String::trim)
        .filter(s -> !s.isBlank())
        .distinct()
        .toList();
  }

  public List<String> suggestCities(String query) {
    return suggestCities(query, getAllCityNames(), 3);
  }

  public List<String> suggestCities(String query, Collection<String> candidateCities) {
    return suggestCities(query, candidateCities, 3);
  }

  public List<String> suggestCities(String query, Collection<String> candidateCities, int maxSuggestions) {
    if (query == null || query.isBlank() || candidateCities == null || candidateCities.isEmpty()) {
      return Collections.emptyList();
    }

    String qTrim = query.trim();
    String qLower = qTrim.toLowerCase(Locale.ROOT);
    String qSqueezed = squeeze(qLower);
    Set<String> suggestions = new LinkedHashSet<>();

    // 1. Check known historical / colloquial aliases
    String historicalCanonical = resolveHistoricalName(qTrim);
    if (historicalCanonical != null) {
      for (String c : candidateCities) {
        if (c.equalsIgnoreCase(historicalCanonical)) {
          suggestions.add(c.trim());
          if (suggestions.size() >= maxSuggestions) {
            return new ArrayList<>(suggestions);
          }
          break;
        }
      }
    }

    List<String> aliasTargets = KNOWN_ALIASES.get(qLower);
    if (aliasTargets != null) {
      for (String target : aliasTargets) {
        String targetLower = target.toLowerCase(Locale.ROOT);
        for (String c : candidateCities) {
          if (c.equalsIgnoreCase(target) || c.toLowerCase(Locale.ROOT).contains(targetLower)) {
            suggestions.add(c.trim());
            if (suggestions.size() >= maxSuggestions) {
              return new ArrayList<>(suggestions);
            }
          }
        }
      }
    }

    // 2. Score candidates using fuzzy string metrics
    List<CandidateScore> scoredList = new ArrayList<>();
    String[] qTokens = qLower.split("\\s+");

    for (String candidate : candidateCities) {
      if (candidate == null || candidate.isBlank()) {
        continue;
      }
      String cTrim = candidate.trim();
      String cLower = cTrim.toLowerCase(Locale.ROOT);

      // Skip exact match (case-insensitive) as it is already the city
      if (cLower.equals(qLower)) {
        continue;
      }
      if (suggestions.contains(cTrim)) {
        continue;
      }

      String cSqueezed = squeeze(cLower);
      double score = 0.0;

      // Check if squashed consecutive repeated characters match (e.g. Chenai vs Chennai, Kolkatta vs Kolkata)
      if (qSqueezed.equals(cSqueezed)) {
        score = Math.max(score, 0.98);
      }

      int dist = levenshteinDistance.apply(qLower, cLower);
      int maxLen = Math.max(qLower.length(), cLower.length());
      double levSim = 1.0 - ((double) dist / maxLen);
      double jwSim = jaroWinklerSimilarity.apply(qLower, cLower);
      int fwRatio = FuzzySearch.ratio(qLower, cLower);
      double fwRatioNorm = fwRatio / 100.0;

      double combined = Math.max(Math.max(jwSim, levSim), fwRatioNorm);
      score = Math.max(score, combined);

      // Edit distance bonuses for close typos
      if (dist == 1) {
        score = Math.max(score, 0.95);
      } else if (dist == 2 && qLower.length() >= 5) {
        score = Math.max(score, 0.88);
      }

      // Check tokens in multi-word cities (e.g. "Delhi" or "Delhy" vs "New Delhi")
      String[] cTokens = cLower.split("\\s+");
      for (String qt : qTokens) {
        if (qt.length() < 3) continue;
        for (String ct : cTokens) {
          if (qt.equals(ct)) {
            score = Math.max(score, 0.90);
          } else if (qt.length() >= 4) {
            int tokenDist = levenshteinDistance.apply(qt, ct);
            if (tokenDist == 1) {
              score = Math.max(score, 0.89);
            }
          }
        }
      }

      // Include candidates meeting minimum quality threshold
      if (score >= 0.78) {
        scoredList.add(new CandidateScore(cTrim, score));
      }
    }

    scoredList.sort((a, b) -> Double.compare(b.score, a.score));

    for (CandidateScore cs : scoredList) {
      suggestions.add(cs.cityName);
      if (suggestions.size() >= maxSuggestions) {
        break;
      }
    }

    return new ArrayList<>(suggestions);
  }

  public String formatInvalidCityMessage(String inputCity, List<String> suggestions) {
    String cityDisplay = inputCity != null ? inputCity.trim() : "";
    if (suggestions != null && !suggestions.isEmpty()) {
      return "City '" + cityDisplay + "' does not exist in the database. Did you mean: "
          + String.join(", ", suggestions) + "?";
    }
    return "City '" + cityDisplay + "' does not exist in the database";
  }

  public Optional<City> findCloseCityMatch(String inputCity, Collection<City> candidateCities) {
    if (inputCity == null || inputCity.isBlank() || candidateCities == null || candidateCities.isEmpty()) {
      return Optional.empty();
    }
    String qTrim = inputCity.trim();
    String qLower = qTrim.toLowerCase(Locale.ROOT);
    String qSqueezed = squeeze(qLower);

    // 1. Exact match (case-insensitive)
    for (City c : candidateCities) {
      if (c != null && c.getName() != null && c.getName().trim().equalsIgnoreCase(qLower)) {
        return Optional.of(c);
      }
    }

    // 2. Direct historical substitution
    String historicalCanonical = resolveHistoricalName(qTrim);
    if (historicalCanonical != null) {
      for (City c : candidateCities) {
        if (c != null && c.getName() != null && c.getName().trim().equalsIgnoreCase(historicalCanonical)) {
          return Optional.of(c);
        }
      }
    }

    // 3. Known historical / colloquial aliases (e.g. Bangalore -> Bengaluru, Bombay -> Mumbai)
    List<String> aliasTargets = KNOWN_ALIASES.get(qLower);
    if (aliasTargets != null) {
      for (String target : aliasTargets) {
        for (City c : candidateCities) {
          if (c != null && c.getName() != null && c.getName().trim().equalsIgnoreCase(target)) {
            return Optional.of(c);
          }
        }
      }
    }

    // 3. Find candidates with very close Levenshtein distance
    int bestDist = Integer.MAX_VALUE;
    List<City> bestMatches = new ArrayList<>();

    for (City candidate : candidateCities) {
      if (candidate == null || candidate.getName() == null || candidate.getName().isBlank()) {
        continue;
      }
      String cLower = candidate.getName().trim().toLowerCase(Locale.ROOT);
      String cSqueezed = squeeze(cLower);

      int dist = levenshteinDistance.apply(qLower, cLower);
      int minLen = Math.min(qLower.length(), cLower.length());
      int maxLen = Math.max(qLower.length(), cLower.length());

      boolean isVeryClose = false;

      // Squashed repeated characters match with minimal edit distance (e.g. Kolkatta vs Kolkata)
      if (qSqueezed.equals(cSqueezed) && dist <= 2) {
        isVeryClose = true;
      }
      // Distance 1: for strings of 3+ letters, 1 typo/insertion/deletion is very close
      else if (dist == 1 && minLen >= 3) {
        isVeryClose = true;
      }
      // Distance 2: for strings of 5+ letters where edits are at most 40% of word length
      else if (dist == 2 && minLen >= 5 && ((double) dist / maxLen) <= 0.40) {
        isVeryClose = true;
      }

      if (isVeryClose) {
        if (dist < bestDist) {
          bestDist = dist;
          bestMatches.clear();
          bestMatches.add(candidate);
        } else if (dist == bestDist) {
          bestMatches.add(candidate);
        }
      }
    }

    // Only accept if there is an unambiguous, single distinct city match
    List<String> distinctNames =
        bestMatches.stream()
            .map(City::getName)
            .filter(Objects::nonNull)
            .map(String::trim)
            .distinct()
            .toList();

    if (distinctNames.size() == 1) {
      return Optional.of(bestMatches.get(0));
    }

    return Optional.empty();
  }

  private static String squeeze(String s) {
    if (s == null || s.isEmpty()) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    char prev = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c != prev) {
        sb.append(c);
        prev = c;
      }
    }
    return sb.toString();
  }

  private record CandidateScore(String cityName, double score) {}
}
