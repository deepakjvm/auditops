package com.adjectus.silver.controller;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest
@ActiveProfiles("dev")
public class AggregatesControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .apply(springSecurity())
            .build();
  }

  private String getPmToken() throws Exception {
    Map<String, String> request = Map.of("email", "pm@adjectus.com", "password", "password");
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

    mockMvc
        .perform(get("/api/audits/pending/aggregates"))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/api/audits/pending/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testScheduledAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/audits/scheduled/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testAssignedAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/audits/assigned/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testCompletedAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/audits/completed/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber());
  }

  @Test
  void testProformaAggregates() throws Exception {
    String token = getPmToken();

    mockMvc
        .perform(
            get("/api/proformas/aggregates")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clientsCount").isNumber())
        .andExpect(jsonPath("$.auditsCount").isNumber())
        .andExpect(jsonPath("$.totalAmount").isNumber());
  }
}
