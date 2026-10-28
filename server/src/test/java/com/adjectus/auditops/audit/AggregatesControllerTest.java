package com.adjectus.auditops.audit;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class AggregatesControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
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
  void testPendingAggregates() throws Exception {
    String token = getPmToken();

    mockMvc.perform(get("/api/audits/pending/aggregates")).andExpect(status().isUnauthorized());

    mockMvc
        .perform(get("/api/audits/pending/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testScheduledAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(get("/api/audits/scheduled/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testAssignedAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(get("/api/audits/assigned/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testCompletedAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(get("/api/audits/completed/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testProformaAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(get("/api/proformas/aggregates").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.totalAmount").isNumber());
  }

  @Test
  void testFilteredCounts() throws Exception {
    String token = getPmToken();

    String filter = "{\"dateRange\":{\"from\":\"2025-01-01\",\"to\":\"2027-12-31\"}}";

    mockMvc
        .perform(
            get("/api/audits/pending/count")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/scheduled/count")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/assigned/count")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/completed/count")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());
  }

  @Test
  void testDashboardFilteredTables() throws Exception {
    String token = getPmToken();

    String filter = "{\"dateRange\":{\"from\":\"2025-01-01\",\"to\":\"2027-12-31\"}}";

    mockMvc
        .perform(
            get("/api/audits/byCity")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/audits/byClient")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/internal-auditors/workload")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/vendors/workload")
                .header("Authorization", "Bearer " + token)
                .param("filter", filter))
        .andExpect(status().isOk());
  }

  @Test
  void testVendorWorkloadEndpoints() throws Exception {
    String token = getPmToken();

    // Test unfiltered vendor workload
    MvcResult resultUnfiltered =
        mockMvc
            .perform(get("/api/vendors/workload").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode unfilteredNode =
        objectMapper.readTree(resultUnfiltered.getResponse().getContentAsString());
    org.assertj.core.api.Assertions.assertThat(unfilteredNode.isArray()).isTrue();
    if (unfilteredNode.size() > 0) {
      com.fasterxml.jackson.databind.JsonNode first = unfilteredNode.get(0);
      org.assertj.core.api.Assertions.assertThat(first.has("id")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("name")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("assigned")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("variables")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("today")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("completed")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("total")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.get("total").asLong())
          .isGreaterThanOrEqualTo(first.get("completed").asLong());
    }

    // Test filtered vendor workload
    String filter = "{\"dateRange\":{\"from\":\"2025-01-01\",\"to\":\"2027-12-31\"}}";
    MvcResult resultFiltered =
        mockMvc
            .perform(
                get("/api/vendors/workload")
                    .header("Authorization", "Bearer " + token)
                    .param("filter", filter))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andReturn();

    com.fasterxml.jackson.databind.JsonNode filteredNode =
        objectMapper.readTree(resultFiltered.getResponse().getContentAsString());
    org.assertj.core.api.Assertions.assertThat(filteredNode.isArray()).isTrue();
    if (filteredNode.size() > 0) {
      com.fasterxml.jackson.databind.JsonNode first = filteredNode.get(0);
      org.assertj.core.api.Assertions.assertThat(first.has("id")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("name")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("assigned")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("variables")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("today")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("completed")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.has("total")).isTrue();
      org.assertj.core.api.Assertions.assertThat(first.get("total").asLong())
          .isGreaterThanOrEqualTo(first.get("completed").asLong());
    }
  }

  @Test
  void testTodayAndTomorrowCounts() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(get("/api/audits/todayCount").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/tomorrowCount").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());
  }

  private String getBhToken() throws Exception {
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
  void testBusinessHeadKpiCountsAndTables() throws Exception {
    String bhToken = getBhToken();

    // 1. KPI count endpoints for Business Head across all PMs
    mockMvc
        .perform(get("/api/audits/unscheduled/count").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/unassigned/count").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/assigned/count").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/completed/count").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/todayCount").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/tomorrowCount").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/unassigned/within2Days").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/unscheduled/for7Days").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    // 2. Business Head filtered by pmId (e.g. pmId = 1)
    String pmFilter = "{\"pmId\":1}";
    mockMvc
        .perform(
            get("/api/audits/unscheduled/count")
                .header("Authorization", "Bearer " + bhToken)
                .param("pmId", "1")
                .param("filter", pmFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(
            get("/api/audits/unassigned/count")
                .header("Authorization", "Bearer " + bhToken)
                .param("pmId", "1")
                .param("filter", pmFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(
            get("/api/audits/assigned/count")
                .header("Authorization", "Bearer " + bhToken)
                .param("pmId", "1")
                .param("filter", pmFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(
            get("/api/audits/completed/count")
                .header("Authorization", "Bearer " + bhToken)
                .param("pmId", "1")
                .param("filter", pmFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(
            get("/api/audits/todayCount")
                .header("Authorization", "Bearer " + bhToken)
                .param("pmId", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(
            get("/api/audits/tomorrowCount")
                .header("Authorization", "Bearer " + bhToken)
                .param("pmId", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    // 3. Tables after Upcoming audits for Business Head with date range & pmId
    String fullFilter = "{\"dateRange\":{\"from\":\"2025-01-01\",\"to\":\"2027-12-31\"},\"pmId\":1}";
    mockMvc
        .perform(
            get("/api/audits/byCity")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", fullFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    mockMvc
        .perform(
            get("/api/audits/byClient")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", fullFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    mockMvc
        .perform(
            get("/api/internal-auditors/workload")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", fullFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    mockMvc
        .perform(
            get("/api/vendors/workload")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", fullFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    // 4. Test /api/audits endpoint supports deep filtering by status and date
    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", "{\"status\":\"scheduled\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", "{\"status\":\"today\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    mockMvc
        .perform(
            get("/api/audits")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", "{\"status\":\"tomorrow\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());
  }
}

