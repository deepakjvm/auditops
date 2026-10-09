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

  static {
    addAlias("bangalore", "Bengaluru", "Bangalore");
    addAlias("bengaluru", "Bangalore", "Bengaluru");
    addAlias("bombay", "Mumbai", "Greater Mumbai", "Navi Mumbai");
    addAlias("calcutta", "Kolkata");
    addAlias("madras", "Chennai");
    addAlias("baroda", "Vadodara");
    addAlias("trivandrum", "Thiruvananthapuram");
    addAlias("cochin", "Kochi");
    addAlias("poona", "Pune");
    addAlias("puna", "Pune");
    addAlias("pondicherry", "Puducherry");
    addAlias("gurgaon", "Gurugram", "Gurgaon");
    addAlias("gurugram", "Gurgaon", "Gurugram");
    addAlias("allahabad", "Prayagraj");
    addAlias("prayagraj", "Allahabad");
    addAlias("benares", "Varanasi");
    addAlias("banaras", "Varanasi");
    addAlias("vizag", "Visakhapatnam");
    addAlias("waltair", "Visakhapatnam");
    addAlias("belgaum", "Belagavi");
    addAlias("mysore", "Mysuru");
    addAlias("mangalore", "Mangaluru");
    addAlias("hubli", "Hubballi");
    addAlias("bellary", "Ballari");
    addAlias("simla", "Shimla");
    addAlias("calicut", "Kozhikode");
    addAlias("cannanore", "Kannur");
    addAlias("cannanor", "Kannur");
    addAlias("palghat", "Palakkad");
    addAlias("alleppey", "Alappuzha");
    addAlias("quilon", "Kollam");
    addAlias("trichur", "Thrissur");
    addAlias("trichy", "Tiruchirappalli");
    addAlias("tanjore", "Thanjavur");
    addAlias("tuticorin", "Thoothukudi");
    addAlias("gauhati", "Guwahati");
    addAlias("panjim", "Panaji");
    addAlias("orissa", "Odisha");
    addAlias("odisha", "Orissa");
  }

  private static void addAlias(String from, String... to) {
    KNOWN_ALIASES.put(from.toLowerCase(Locale.ROOT).trim(), Arrays.asList(to));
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
