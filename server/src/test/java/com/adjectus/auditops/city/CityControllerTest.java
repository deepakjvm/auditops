package com.adjectus.auditops.city;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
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
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class CityControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getBusinessHeadToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.chauhan@adjectus.com", "password", "password");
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

  private String getPmToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.pm@adjectus.com", "password", "password");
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
  void testUnauthenticatedAccessReturns401() throws Exception {
    mockMvc.perform(get("/api/cities")).andExpect(status().isUnauthorized());
  }

  @Test
  void testBusinessHeadCanListAndSearchCities() throws Exception {
    String token = getBusinessHeadToken();

    mockMvc
        .perform(
            get("/api/cities")
                .param("range", "[0,9]")
                .param("sort", "[\"name\",\"ASC\"]")
                .param("filter", "{}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$").isArray());

    // Search query
    mockMvc
        .perform(
            get("/api/cities")
                .param("range", "[0,9]")
                .param("sort", "[\"name\",\"ASC\"]")
                .param("filter", "{\"q\":\"Delhi\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());
  }

  @Test
  void testBusinessHeadCanPerformCityCrud() throws Exception {
    String token = getBusinessHeadToken();

    // Create city
    Map<String, Object> createReq =
        Map.of("name", "TestCityBusinessHead", "state", "TestState", "zone", "North", "isMetro", true);

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/cities")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(createReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("TestCityBusinessHead"))
            .andExpect(jsonPath("$.state").value("TestState"))
            .andExpect(jsonPath("$.isMetro").value(true))
            .andReturn();

    long cityId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Get city by ID
    mockMvc
        .perform(get("/api/cities/" + cityId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(cityId))
        .andExpect(jsonPath("$.name").value("TestCityBusinessHead"));

    // Update city
    Map<String, Object> updateReq =
        Map.of(
            "name",
            "TestCityBusinessHeadUpdated",
            "state",
            "UpdatedState",
            "zone",
            "South",
            "isMetro",
            false);

    mockMvc
        .perform(
            put("/api/cities/" + cityId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateReq))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("TestCityBusinessHeadUpdated"))
        .andExpect(jsonPath("$.isMetro").value(false));

    // Delete city
    mockMvc
        .perform(delete("/api/cities/" + cityId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Verify deleted
    mockMvc
        .perform(get("/api/cities/" + cityId).header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());
  }

  @Test
  void testProjectManagerCanReadCitiesButCannotCreate() throws Exception {
    String pmToken = getPmToken();

    // PM CAN read cities
    mockMvc
        .perform(
            get("/api/cities").param("range", "[0,5]").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk());

    // PM CANNOT create cities
    Map<String, Object> createReq =
        Map.of("name", "PmCity", "state", "PmState", "zone", "East", "isMetro", false);

    mockMvc
        .perform(
            post("/api/cities")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createReq))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());
  }
}
