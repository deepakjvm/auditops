package com.adjectus.auditops.city;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CityFuzzySearchServiceTest {
  private CityRepository cityRepository;
  private CityFuzzySearchService fuzzySearchService;

  private final List<String> sampleCities =
      List.of(
          "Mumbai",
          "Navi Mumbai",
          "Pune",
          "Kolkata",
          "Chennai",
          "Hyderabad",
          "New Delhi",
          "North Delhi",
          "East Delhi",
          "South Delhi",
          "Bengaluru",
          "Ahmadabad",
          "Jaipur",
          "Bhubaneswar",
          "Vadodara",
          "Kochi",
          "Visakhapatnam",
          "Lucknow",
          "Kanpur",
          "Nagpur",
          "Indore",
          "Agra",
          "Surat",
          "Gurugram",
          "Prayagraj",
          "Varanasi");

  @BeforeEach
  void setUp() {
    cityRepository = mock(CityRepository.class);
    fuzzySearchService = new CityFuzzySearchService(cityRepository);
  }

@Test
  void testSuggestCitiesForTypoSpelling() {
    // 1. "Mumbay" -> should suggest "Mumbai"
    List<String> mumbaiSuggestions = fuzzySearchService.suggestCities("Mumbay", sampleCities);
    assertThat(mumbaiSuggestions).isNotEmpty();
    assertThat(mumbaiSuggestions.get(0)).isEqualTo("Mumbai");

    // 2. "Kolkatta" -> should suggest "Kolkata"
    List<String> kolkataSuggestions = fuzzySearchService.suggestCities("Kolkatta", sampleCities);
    assertThat(kolkataSuggestions).isNotEmpty();
    assertThat(kolkataSuggestions.get(0)).isEqualTo("Kolkata");

    // 3. "Hydrabad" -> should suggest "Hyderabad"
    List<String> hyderabadSuggestions = fuzzySearchService.suggestCities("Hydrabad", sampleCities);
    assertThat(hyderabadSuggestions).isNotEmpty();
    assertThat(hyderabadSuggestions.get(0)).isEqualTo("Hyderabad");

    // 4. "Chenai" -> should suggest "Chennai"
    List<String> chennaiSuggestions = fuzzySearchService.suggestCities("Chenai", sampleCities);
    assertThat(chennaiSuggestions).isNotEmpty();
    assertThat(chennaiSuggestions.get(0)).isEqualTo("Chennai");

    // 5. "Jaipoor" -> should suggest "Jaipur"
    List<String> jaipurSuggestions = fuzzySearchService.suggestCities("Jaipoor", sampleCities);
    assertThat(jaipurSuggestions).isNotEmpty();
    assertThat(jaipurSuggestions.get(0)).isEqualTo("Jaipur");

    // 6. "Bhubaneshwar" -> should suggest "Bhubaneswar"
    List<String> bhubaneswarSuggestions = fuzzySearchService.suggestCities("Bhubaneshwar", sampleCities);
    assertThat(bhubaneswarSuggestions).isNotEmpty();
    assertThat(bhubaneswarSuggestions.get(0)).isEqualTo("Bhubaneswar");

    // 7. "Ahmedabad" (when DB has Ahmadabad) -> should suggest "Ahmadabad"
    List<String> ahmedabadSuggestions = fuzzySearchService.suggestCities("Ahmedabad", sampleCities);
    assertThat(ahmedabadSuggestions).isNotEmpty();
    assertThat(ahmedabadSuggestions.get(0)).isEqualTo("Ahmadabad");
  }

@Test
  void testResolveHistoricalNames() {
    assertThat(CityFuzzySearchService.resolveHistoricalName("Mahabalipuram")).isEqualTo("Mamallapuram");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Cuttack")).isEqualTo("Kataka");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Daltonganj")).isEqualTo("Medinigar");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Medininagar")).isEqualTo("Medinigar");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Anklesvar")).isEqualTo("Ankleshwar");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Ahmedabad")).isEqualTo("Ahmadabad");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Bangalore")).isEqualTo("Bengaluru");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Calicut")).isEqualTo("Kozhikode");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Gurgaon")).isEqualTo("Gurugram");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Mysore")).isEqualTo("Mysuru");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Ooty")).isEqualTo("Udhagamandalam");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Trivandrum")).isEqualTo("Thiruvananthapuram");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Mohali")).isEqualTo("S.A.S Nagar");
    assertThat(CityFuzzySearchService.resolveHistoricalName("SAS Nagar")).isEqualTo("S.A.S Nagar");
    assertThat(CityFuzzySearchService.resolveHistoricalName("S.A.S. Nagar")).isEqualTo("S.A.S Nagar");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Murwara")).isEqualTo("Katni");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Barahat")).isEqualTo("Uttarkashi");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Bechar")).isEqualTo("Becharaji");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Bombay")).isEqualTo("Mumbai");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Calcutta")).isEqualTo("Kolkata");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Madras")).isEqualTo("Chennai");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Baroda")).isEqualTo("Vadodara");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Cochin")).isEqualTo("Kochi");
    assertThat(CityFuzzySearchService.resolveHistoricalName("Poona")).isEqualTo("Pune");
    assertThat(CityFuzzySearchService.resolveHistoricalName("UnknownCity")).isNull();
  }
}
