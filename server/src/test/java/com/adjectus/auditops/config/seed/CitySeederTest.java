package com.adjectus.auditops.config.seed;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;

public class CitySeederTest {

  @Test
  void testSeedLoadsAllCitiesFromJson() {
    CityRepository cityRepo = mock(CityRepository.class);
    when(cityRepo.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

    CitySeeder citySeeder = new CitySeeder(cityRepo);
    List<City> seeded = citySeeder.seed();

    assertNotNull(seeded);
    assertEquals(5093, seeded.size());

    // Verify first and last entries
    City first = seeded.get(0);
    assertEquals("Port Blair", first.getName());
    assertEquals("Andaman And Nicobar Islands", first.getState());
    assertEquals("South", first.getZone());
    assertEquals(false, first.getIsMetro());

    City last = seeded.get(seeded.size() - 1);
    assertEquals("Uttarpara Kotrung", last.getName());
    assertEquals("West Bengal", last.getState());

    // Verify metro count
    long metroCount = seeded.stream().filter(c -> Boolean.TRUE.equals(c.getIsMetro())).count();
    assertEquals(15, metroCount);

    // Verify added and separated cities
    assertTrue(seeded.stream().anyMatch(c -> "Goa".equals(c.getName()) && "Goa".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Kovalam".equals(c.getName()) && "Kerala".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Munnar".equals(c.getName()) && "Kerala".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Nainital".equals(c.getName()) && "Uttarakhand".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Mathura".equals(c.getName()) && "Uttar Pradesh".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Vrindavan".equals(c.getName()) && "Uttar Pradesh".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Navsari".equals(c.getName()) && "Gujarat".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "Vijalpor".equals(c.getName()) && "Gujarat".equals(c.getState())));
    assertTrue(seeded.stream().anyMatch(c -> "S.A.S Nagar".equals(c.getName()) && "Punjab".equals(c.getState())));
    assertFalse(seeded.stream().anyMatch(c -> c.getName() != null && c.getName().contains("-")));

    verify(cityRepo, times(1)).saveAll(anyList());
  }
}
