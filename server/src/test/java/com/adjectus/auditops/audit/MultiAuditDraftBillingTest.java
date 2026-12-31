package com.adjectus.auditops.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
class MultiAuditDraftBillingTest {

  @Autowired private WebApplicationContext webApplicationContext;
  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
  }

  private String getAuditorToken() throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("email", "deepak.emp@adjectus.com", "password", "password"))))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  void createSaveAndDiscardDraftBilling() throws Exception {
    String token = getAuditorToken();

    // Find an eligible billing audit assigned to deepak.emp
    MvcResult listRes =
        mockMvc
            .perform(
                get("/api/auditor/billing")
                    .param("range", "[0,49]")
                    .param("filter", "{\"billingStatus\":\"NON_IN_REVIEW\"}")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();

    JsonNode list = objectMapper.readTree(listRes.getResponse().getContentAsString());
    Long eligibleAuditId = null;
    for (JsonNode item : list) {
      JsonNode billing = item.get("billing");
      if (billing == null || billing.isNull() || "NOT_SUBMITTED".equals(billing.path("status").asText())) {
        eligibleAuditId = item.get("id").asLong();
        break;
      }
    }
    assertThat(eligibleAuditId).isNotNull();

    // 1. Create draft
    MvcResult createRes =
        mockMvc
            .perform(
                post("/api/auditor/billing/draft")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("auditIds", List.of(eligibleAuditId)))))
            .andExpect(status().isOk())
            .andReturn();
    long billingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

    // 2. Empty save should fail with 400
    mockMvc
        .perform(
            put("/api/auditor/billing/requests/" + billingId + "/draft")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "   ", "items", List.of()))))
        .andExpect(status().isBadRequest());

    // 3. Non-empty save should succeed
    mockMvc
        .perform(
            put("/api/auditor/billing/requests/" + billingId + "/draft")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("notes", "Hotel receipt pending", "items", List.of()))))
        .andExpect(status().isOk());

    // 4. Discard draft should succeed with 204
    MvcResult delRes =
        mockMvc
            .perform(
                delete("/api/auditor/billing/requests/" + billingId)
                    .header("Authorization", "Bearer " + token))
            .andReturn();
    assertThat(delRes.getResponse().getStatus())
        .as("DELETE body: %s", delRes.getResponse().getContentAsString())
        .isEqualTo(204);

    // 5. Verify draft no longer exists
    mockMvc
        .perform(
            get("/api/auditor/billing/requests/" + billingId)
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());

    // 6. Verify in-review-billing endpoint returns billing request list
    MvcResult inReviewRes =
        mockMvc
            .perform(
                get("/api/auditor/in-review-billing")
                    .param("range", "[0,24]")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(inReviewRes.getResponse().getContentAsString()).isArray())
        .isTrue();
  }
}
