package com.adjectus.auditops.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class AuditControllerUpcomingTest {

  @Autowired private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getPmToken() throws Exception {
    return getPmToken("deepak.pm@adjectus.com");
  }

  private String getPmToken(String email) throws Exception {
    Map<String, String> request = Map.of("email", email, "password", "password");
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
  void testUpcomingAuditsDefaultWithoutDateRange() throws Exception {
    String token = getPmToken();

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/upcoming")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();

    JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(array.isArray()).isTrue();
    LocalDate today = LocalDate.now();

    for (JsonNode item : array) {
      assertThat(item.has("scheduledDate")).isTrue();
      LocalDate scheduledDate = LocalDate.parse(item.get("scheduledDate").asText());
      assertThat(scheduledDate).isAfterOrEqualTo(today);
      assertThat(item.has("status")).isTrue();
      // Without date range, completed audits should not be present
      assertThat(item.get("status").asText()).isNotEqualTo("completed");
    }
  }

  @Test
  void testUpcomingAuditsWithFutureDateRange() throws Exception {
    String token = getPmToken();
    String filter = "{\"dateRange\":{\"from\":\"2026-10-15\",\"to\":\"2026-10-25\"}}";

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/upcoming")
                    .param("filter", filter)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();

    JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(array.isArray()).isTrue();

    for (JsonNode item : array) {
      LocalDate scheduledDate = LocalDate.parse(item.get("scheduledDate").asText());
      assertThat(scheduledDate).isAfterOrEqualTo(LocalDate.parse("2026-10-15"));
      assertThat(scheduledDate).isBeforeOrEqualTo(LocalDate.parse("2026-10-25"));
    }
  }

  @Test
  void testAuditsWithPreviousDateRangeIncludingCompleted() throws Exception {
    String token = getPmToken("deepak.pm@adjectus.com");
    String filter = "{\"dateRange\":{\"from\":\"2026-08-20\",\"to\":\"2026-08-30\"}}";

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/upcoming")
                    .param("filter", filter)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andReturn();

    JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(array.isArray()).isTrue();
    assertThat(array.size()).isGreaterThan(0);

    boolean hasCompleted = false;
    for (JsonNode item : array) {
      LocalDate scheduledDate = LocalDate.parse(item.get("scheduledDate").asText());
      assertThat(scheduledDate).isAfterOrEqualTo(LocalDate.parse("2026-08-20"));
      assertThat(scheduledDate).isBeforeOrEqualTo(LocalDate.parse("2026-08-30"));
      if ("completed".equalsIgnoreCase(item.get("status").asText())) {
        hasCompleted = true;
      }
    }
    assertThat(hasCompleted).isTrue();
  }
}
