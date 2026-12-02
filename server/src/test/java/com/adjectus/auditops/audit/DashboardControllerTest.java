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
public class DashboardControllerTest {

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
  void testPmDashboardStatsAndAggregates() throws Exception {
    String token = getPmToken();

    // 1. Dashboard stats
    mockMvc
        .perform(
            get("/api/dashboard/stats")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber())
        .andExpect(jsonPath("$.completedCount").isNumber());

    // 2. Dashboard stats with date filter
    mockMvc
        .perform(
            get("/api/dashboard/stats")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{\"dateRange\":{\"from\":\"2026-01-01\",\"to\":\"2026-12-31\"}}")
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber());

    // 3. Dashboard stats and KPI counts for PM
    mockMvc
        .perform(get("/api/audits/kpis").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber())
        .andExpect(jsonPath("$.unscheduledCount").isNumber())
        .andExpect(jsonPath("$.unassignedCount").isNumber())
        .andExpect(jsonPath("$.todayCount").isNumber())
        .andExpect(jsonPath("$.tomorrowCount").isNumber())
        .andExpect(jsonPath("$.completedCount").isNumber());

    mockMvc
        .perform(
            get("/api/audits/kpis")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{\"dateRange\":{\"from\":\"2026-01-01\",\"to\":\"2026-12-31\"}}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber())
        .andExpect(jsonPath("$.unassignedCount").isNumber());
  }

  @Test
  void testBusinessHeadDashboardAndKpis() throws Exception {
    String pmToken = getPmToken();
    String bhToken = getBhToken();

    // 1. PM cannot access Business Head dashboard
    mockMvc
        .perform(get("/api/business-head/dashboard").header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isForbidden());

    // 2. Business Head fetches overview successfully
    mockMvc
        .perform(get("/api/business-head/dashboard").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.audits.totalAudits").isNumber())
        .andExpect(jsonPath("$.financials.totalAmount").isNumber())
        .andExpect(jsonPath("$.projectManagers").isArray());

    // 3. KPI counts and tables
    mockMvc
        .perform(get("/api/audits/unscheduled/count").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/unassignedWithin2Days").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    mockMvc
        .perform(get("/api/audits/completed/count").header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isNumber());

    // Filtered by dateRange and pmId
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
            get("/api/internal-auditors/workload")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", fullFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    mockMvc
        .perform(
            get("/api/audits/kpis")
                .header("Authorization", "Bearer " + bhToken)
                .param("filter", fullFilter))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber())
        .andExpect(jsonPath("$.unscheduledCount").isNumber())
        .andExpect(jsonPath("$.unassignedCount").isNumber())
        .andExpect(jsonPath("$.todayCount").isNumber())
        .andExpect(jsonPath("$.tomorrowCount").isNumber())
        .andExpect(jsonPath("$.completedCount").isNumber());
  }
}
