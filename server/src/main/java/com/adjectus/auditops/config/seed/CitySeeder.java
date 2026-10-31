package com.adjectus.auditops.config.seed;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;

@Component
public class CitySeeder {
  private static final ObjectMapper mapper = new ObjectMapper();
  private final CityRepository cityRepo;

  public CitySeeder(CityRepository cityRepository) {
    this.cityRepo = cityRepository;
  }

  public List<City> seed() {
    try (InputStream inputStream =
        new ClassPathResource("data/cities.json").getInputStream()) {
      List<City> cities =
          mapper.readValue(inputStream, new TypeReference<List<City>>() {});

      List<City> existing = cityRepo.findAll();
      if (existing == null || existing.isEmpty()) {
        return cityRepo.saveAll(cities);
      }

      Set<String> existingKeys =
          existing.stream()
              .map(c -> (c.getName() + "|" + c.getState()).toLowerCase().trim())
              .collect(Collectors.toSet());

      List<City> toSave =
          cities.stream()
              .filter(
                  c ->
                      !existingKeys.contains(
                          (c.getName() + "|" + c.getState()).toLowerCase().trim()))
              .toList();

      if (!toSave.isEmpty()) {
        cityRepo.saveAll(toSave);
      }
      return cityRepo.findAll();
    } catch (IOException e) {
      throw new RuntimeException("Failed to seed cities from data/cities.json", e);
    }
  }
}
