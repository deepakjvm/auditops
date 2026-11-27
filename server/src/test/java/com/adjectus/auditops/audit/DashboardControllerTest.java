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

  @Test
  void testGetDashboardStats() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/dashboard/stats")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber())
        .andExpect(jsonPath("$.unscheduledCount").isNumber())
        .andExpect(jsonPath("$.unassignedCount").isNumber())
        .andExpect(jsonPath("$.todayCount").isNumber())
        .andExpect(jsonPath("$.tomorrowCount").isNumber())
        .andExpect(jsonPath("$.completedCount").isNumber())
        .andExpect(jsonPath("$.rescheduledCount").isNumber())
        .andExpect(jsonPath("$.unassignedWithin2Days").isNumber())
        .andExpect(jsonPath("$.unscheduledFor7Days").isNumber());
  }

  @Test
  void testGetDashboardStatsWithDateFilter() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/dashboard/stats")
                .header("Authorization", "Bearer " + token)
                .param("filter", "{\"dateRange\":{\"from\":\"2026-01-01\",\"to\":\"2026-12-31\"}}")
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pendingCount").isNumber())
        .andExpect(jsonPath("$.completedCount").isNumber());
  }
}
