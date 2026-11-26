package com.adjectus.auditops.internalauditor;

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

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class InternalAuditorControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private InternalAuditorRepository internalAuditorRepo;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    internalAuditorRepo
        .findByEmailIgnoreCase("test.internal.auditor@adjectus.com")
        .ifPresent(internalAuditorRepo::delete);
  }

  @AfterEach
  void tearDown() {
    internalAuditorRepo
        .findByEmailIgnoreCase("test.internal.auditor@adjectus.com")
        .ifPresent(internalAuditorRepo::delete);
  }

  private String getBusinessHeadToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "deepak.bh@adjectus.com", "password", "password");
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
  void testGetInternalAuditorsReturnsCodeAndLocation() throws Exception {
    String token = getBusinessHeadToken();

    mockMvc
        .perform(get("/api/internal-auditors").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").exists())
        .andExpect(jsonPath("$[0].employeeCode").exists())
        .andExpect(jsonPath("$[0].location").exists())
        .andExpect(jsonPath("$[0].detailedAddress").doesNotExist())
        .andExpect(jsonPath("$[0].city").doesNotExist());
  }

@Test
  void testCreateUpdateAndDeleteInternalAuditor() throws Exception {
    String token = getBusinessHeadToken();

    String createJson =
        """
        {
          "name": "Test Internal Auditor",
          "employeeCode": "ADJ9990",
          "phoneNum": "9998887775",
          "email": "test.internal.auditor@adjectus.com",
          "location": "Delhi NCR",
          "vehicle": "Bike"
        }
        """;

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/internal-auditors")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(createJson)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Test Internal Auditor"))
            .andExpect(jsonPath("$.employeeCode").value("ADJ9990"))
            .andExpect(jsonPath("$.location").value("Delhi NCR"))
            .andExpect(jsonPath("$.vehicle").value("Bike"))
            .andExpect(jsonPath("$.detailedAddress").doesNotExist())
            .andExpect(jsonPath("$.city").doesNotExist())
            .andReturn();

    long id =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    String updateJson =
        """
        {
          "name": "Test Internal Auditor Updated",
          "employeeCode": "ADJ9991",
          "phoneNum": "9998887775",
          "email": "test.internal.auditor@adjectus.com",
          "location": "Mumbai",
          "vehicle": "Car"
        }
        """;

    mockMvc
        .perform(
            put("/api/internal-auditors/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateJson)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Test Internal Auditor Updated"))
        .andExpect(jsonPath("$.employeeCode").value("ADJ9991"))
        .andExpect(jsonPath("$.location").value("Mumbai"))
        .andExpect(jsonPath("$.vehicle").value("Car"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.detailedAddress").doesNotExist())
        .andExpect(jsonPath("$.city").doesNotExist());

    // Test marking inactive
    mockMvc
        .perform(
            put("/api/internal-auditors/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": false}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(false));

    // Test marking active back
    mockMvc
        .perform(
            put("/api/internal-auditors/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": true}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(true));

    mockMvc
        .perform(
            delete("/api/internal-auditors/" + id)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/internal-auditors/" + id)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());
  }

  @Test
  void testGanttEndpoints() throws Exception {
    String token = getBusinessHeadToken();

    // Test Retail Gantt data and ordering
    var result = mockMvc
        .perform(
            get("/api/internal-auditors/gantt")
                .param("startDate", "2026-11-01")
                .param("endDate", "2026-11-30")
                .param("isOyo", "false")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray())
        .andReturn();

    com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
    boolean seenPm = false;
    for (com.fasterxml.jackson.databind.JsonNode node : root) {
      boolean isPm = node.has("isProjectManager") && node.get("isProjectManager").asBoolean();
      if (seenPm) {
        // Once we have seen a PM row, all subsequent rows must also be PM rows (PMs appear at the last)
        org.assertj.core.api.Assertions.assertThat(isPm).isTrue();
      }
      if (isPm) {
        seenPm = true;
      }
    }

    // Test Oyo Gantt data
    mockMvc
        .perform(
            get("/api/internal-auditors/gantt")
                .param("startDate", "2026-11-01")
                .param("endDate", "2026-11-30")
                .param("isOyo", "true")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());
  }
}
