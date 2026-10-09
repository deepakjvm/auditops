package com.adjectus.auditops.employee;

import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class EmployeeControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private CityRepository cityRepo;
  @Autowired private EmployeeRepository employeeRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    employeeRepo
        .findByEmailIgnoreCase("test.nonnested.emp@adjectus.com")
        .ifPresent(employeeRepo::delete);
  }

  @AfterEach
  void tearDown() {
    employeeRepo
        .findByEmailIgnoreCase("test.nonnested.emp@adjectus.com")
        .ifPresent(employeeRepo::delete);
  }

  private String getAdminToken() throws Exception {
    Map<String, String> request = Map.of("email", "admin@adjectus.com", "password", "password");
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  void testGetEmployeesReturnsNonNestedAddressAndCity() throws Exception {
    String token = getAdminToken();

    mockMvc
        .perform(get("/api/employees").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").exists())
        .andExpect(jsonPath("$[0].detailedAddress").exists())
        .andExpect(jsonPath("$[0].city").exists())
        .andExpect(jsonPath("$[0].city.id").exists())
        .andExpect(jsonPath("$[0].city.name").exists())
        .andExpect(jsonPath("$[0].address").doesNotExist());
  }

  @Test
  void testCreateAndUpdateEmployeeWithNonNestedAddressAndCity() throws Exception {
    String token = getAdminToken();
    City city = cityRepo.findAll().get(0);

    String createJson =
        """
        {
          "name": "Test NonNested Emp",
          "phoneNum": "9998887776",
          "email": "test.nonnested.emp@adjectus.com",
          "designation": "L1",
          "vehicle": "Bike",
          "detailedAddress": "Flat 101, Sunshine Heights",
          "city": { "id": %d }
        }
        """
            .formatted(city.getId());

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/employees")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(createJson)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Test NonNested Emp"))
            .andExpect(jsonPath("$.detailedAddress").value("Flat 101, Sunshine Heights"))
            .andExpect(jsonPath("$.city.id").value(city.getId()))
            .andExpect(jsonPath("$.city.name").value(city.getName()))
            .andExpect(jsonPath("$.address").doesNotExist())
            .andReturn();

    long employeeId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Update with city reference
    City city2 = cityRepo.findAll().get(1);
    String updateJson =
        """
        {
          "name": "Test NonNested Emp Updated",
          "phoneNum": "9998887776",
          "email": "test.nonnested.emp@adjectus.com",
          "designation": "L2",
          "vehicle": "Car",
          "detailedAddress": "Flat 202, Moonshine Towers",
          "city": { "id": %d }
        }
        """
            .formatted(city2.getId());

    mockMvc
        .perform(
            put("/api/employees/" + employeeId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Test NonNested Emp Updated"))
        .andExpect(jsonPath("$.detailedAddress").value("Flat 202, Moonshine Towers"))
        .andExpect(jsonPath("$.city.id").value(city2.getId()))
        .andExpect(jsonPath("$.city.name").value(city2.getName()))
        .andExpect(jsonPath("$.address").doesNotExist());
  }
}
