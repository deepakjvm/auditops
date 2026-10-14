package com.adjectus.auditops.billing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
public class PmBillingSortingTest {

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
  void testBillingOverviewIsSortedByReceivedDateDescByDefault() throws Exception {
    String token = getPmToken();

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/billing")
                    .queryParam("filter", "{\"billingStatus\":\"PENDING_APPROVAL\"}")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(list.isArray()).isTrue();

    List<LocalDateTime> receivedDates = new ArrayList<>();
    for (JsonNode item : list) {
      JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull() && !billing.path("submittedAt").isNull() && !billing.path("submittedAt").asText().isBlank()) {
        receivedDates.add(LocalDateTime.parse(billing.path("submittedAt").asText()));
      }
    }

    // Verify received dates are sorted descending
    for (int i = 1; i < receivedDates.size(); i++) {
      assertThat(receivedDates.get(i - 1))
          .as("Item at index %d should have received date >= item at index %d", i - 1, i)
          .isAfterOrEqualTo(receivedDates.get(i));
    }
  }

  @Test
  void testBillingDisputedIsSortedByLastInteractionDateDescByDefault() throws Exception {
    String token = getPmToken();

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/billing/disputed")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(list.isArray()).isTrue();

    List<LocalDateTime> interactionDates = new ArrayList<>();
    for (JsonNode item : list) {
      JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull()) {
        String dt = null;
        if (!billing.path("lastInteractionAt").isNull() && !billing.path("lastInteractionAt").asText().isBlank()) {
          dt = billing.path("lastInteractionAt").asText();
        } else if (!billing.path("disputedAt").isNull() && !billing.path("disputedAt").asText().isBlank()) {
          dt = billing.path("disputedAt").asText();
        }
        if (dt != null) {
          interactionDates.add(LocalDateTime.parse(dt));
        }
      }
    }

    for (int i = 1; i < interactionDates.size(); i++) {
      assertThat(interactionDates.get(i - 1))
          .as("Disputed item at index %d should have interaction date >= item at index %d", i - 1, i)
          .isAfterOrEqualTo(interactionDates.get(i));
    }
  }

  @Test
  void testBillingDisputedViaStatusFilterIsSortedByLastInteractionDateDesc() throws Exception {
    String token = getPmToken();

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/billing")
                    .queryParam("filter", "{\"billingStatus\":\"DISPUTED\"}")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(list.isArray()).isTrue();

    List<LocalDateTime> interactionDates = new ArrayList<>();
    for (JsonNode item : list) {
      JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull() && !billing.path("lastInteractionAt").isNull() && !billing.path("lastInteractionAt").asText().isBlank()) {
        interactionDates.add(LocalDateTime.parse(billing.path("lastInteractionAt").asText()));
      }
    }

    for (int i = 1; i < interactionDates.size(); i++) {
      assertThat(interactionDates.get(i - 1))
          .isAfterOrEqualTo(interactionDates.get(i));
    }
  }

  @Test
  void testCompletedBillingIsSortedByApprovalDateDescByDefault() throws Exception {
    String token = getPmToken();

    MvcResult result =
        mockMvc
            .perform(
                get("/api/audits/completed-billing")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(list.isArray()).isTrue();

    List<LocalDateTime> approvedDates = new ArrayList<>();
    for (JsonNode item : list) {
      JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull() && !billing.path("approvedAt").isNull() && !billing.path("approvedAt").asText().isBlank()) {
        approvedDates.add(LocalDateTime.parse(billing.path("approvedAt").asText()));
      }
    }

    for (int i = 1; i < approvedDates.size(); i++) {
      assertThat(approvedDates.get(i - 1))
          .as("Completed billing at index %d should have approved date >= item at index %d", i - 1, i)
          .isAfterOrEqualTo(approvedDates.get(i));
    }
  }

  @Test
  void testCustomSortAliases() throws Exception {
    String token = getPmToken();

    // Test sort by billing.submittedAt ASC
    MvcResult res1 =
        mockMvc
            .perform(
                get("/api/audits/billing")
                    .queryParam("filter", "{\"billingStatus\":\"PENDING_APPROVAL\"}")
                    .queryParam("sort", "[\"billing.submittedAt\",\"ASC\"]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list1 = objectMapper.readTree(res1.getResponse().getContentAsString());
    assertThat(list1.isArray()).isTrue();
    List<LocalDateTime> ascDates = new ArrayList<>();
    for (JsonNode item : list1) {
      JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull() && !billing.path("submittedAt").isNull() && !billing.path("submittedAt").asText().isBlank()) {
        ascDates.add(LocalDateTime.parse(billing.path("submittedAt").asText()));
      }
    }
    for (int i = 1; i < ascDates.size(); i++) {
      assertThat(ascDates.get(i - 1)).isBeforeOrEqualTo(ascDates.get(i));
    }

    // Test sort by billing.approvedAt ASC
    MvcResult res2 =
        mockMvc
            .perform(
                get("/api/audits/completed-billing")
                    .queryParam("sort", "[\"billing.approvedAt\",\"ASC\"]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list2 = objectMapper.readTree(res2.getResponse().getContentAsString());
    assertThat(list2.isArray()).isTrue();
    List<LocalDateTime> ascAppDates = new ArrayList<>();
    for (JsonNode item : list2) {
      JsonNode billing = item.path("billing");
      if (!billing.isMissingNode() && !billing.isNull() && !billing.path("approvedAt").isNull() && !billing.path("approvedAt").asText().isBlank()) {
        ascAppDates.add(LocalDateTime.parse(billing.path("approvedAt").asText()));
      }
    }
    for (int i = 1; i < ascAppDates.size(); i++) {
      assertThat(ascAppDates.get(i - 1)).isBeforeOrEqualTo(ascAppDates.get(i));
    }
  }
}
