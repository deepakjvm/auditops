package com.adjectus.auditops.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.audit.AuditService;

@SpringBootTest
@ActiveProfiles("dev")
public class ClientAndBrandControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditService auditService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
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

  private String getOyoPmToken() throws Exception {
    Map<String, String> request =
        Map.of("email", "amit.p@adjectus.com", "password", "password");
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
  void testClientAndBrandCrudAndScoping() throws Exception {
    String bhToken = getBusinessHeadToken();
    String pmToken = getPmToken();

    // 1. PM validation failures when creating client
    Map<String, Object> reqNoRbm = Map.of("name", "Test Client No RBM", "rbmNum", "9876543210");
    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqNoRbm))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    Map<String, Object> reqBadPhone =
        Map.of("name", "Test Client Bad Phone", "regionalBizMgr", "RBM Person", "rbmNum", "12345");
    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqBadPhone))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 2. Business Head creates client with initial brands
    Map<String, Object> clientReq =
        Map.of(
            "name", "Acme Corporation",
            "regionalBizMgr", "Alice Smith",
            "rbmNum", "+91 9998887776",
            "brands", List.of("Acme Roadrunner", "Acme Coyote"));

    MvcResult createResult =
        mockMvc
            .perform(
                post("/api/clients")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(clientReq))
                    .header("Authorization", "Bearer " + bhToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Acme Corporation"))
            .andExpect(jsonPath("$.brands").isArray())
            .andReturn();

    long clientId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // 3. Get client by ID and verify
    mockMvc
        .perform(get("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Acme Corporation"))
        .andExpect(jsonPath("$.regionalBizMgr").value("Alice Smith"));

    // 4. PM creates a scoped client
    Map<String, Object> pmClientReq =
        Map.of(
            "name", "Unique PM Scoped Client",
            "regionalBizMgr", "Jane RBM",
            "rbmNum", "9876543210");

    // Verify Oyo PM cannot create a client
    String oyoToken = getOyoPmToken();
    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pmClientReq))
                .header("Authorization", "Bearer " + oyoToken))
        .andExpect(status().isForbidden());

    MvcResult pmRes =
        mockMvc
            .perform(
                post("/api/clients")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(pmClientReq))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.createdByPm.email").value("deepak.pm@adjectus.com"))
            .andReturn();
    long pmClientId = objectMapper.readTree(pmRes.getResponse().getContentAsString()).get("id").asLong();

    // PM lists clients
    mockMvc
        .perform(
            get("/api/clients")
                .param("filter", "{\"managedByMe\":true}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    // Cleanup
    mockMvc.perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
    mockMvc.perform(delete("/api/clients/" + pmClientId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
  }

  @Test
  void testBrandCommercialAgreementsRenewalsAndTemplate() throws Exception {
    String pmToken = getPmToken();
    String bhToken = getBusinessHeadToken();

    // 1. Create client
    String clientJson =
        mockMvc
            .perform(
                post("/api/clients")
                    .header("Authorization", "Bearer " + pmToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "Renew Test Client " + System.currentTimeMillis(),
                                "regionalBizMgr", "RBM Person",
                                "rbmNum", "9876543210"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long clientId = objectMapper.readTree(clientJson).get("id").asLong();

    // 2. Create brand with fixed commercial
    String brandJson =
        mockMvc
            .perform(
                post("/api/brands")
                    .header("Authorization", "Bearer " + pmToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "Commercial Brand",
                                "clientId", clientId,
                                "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/v1.pdf",
                                "commercialNo", "COMM-V1",
                                "commercialType", "fixed",
                                "fixedPrice", 5000.0))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.currentCommercial.commercialCreatedByEmail").value("deepak.pm@adjectus.com"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long brandId = objectMapper.readTree(brandJson).get("id").asLong();

    // 3. Renew commercial to per-piece
    mockMvc
        .perform(
            post("/api/brands/" + brandId + "/renew-commercial")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/v2.pdf",
                            "commercialNo", "COMM-V2",
                            "commercialType", "per-piece",
                            "perPieceMetro", 4.5,
                            "perPieceNonMetro", 3.5))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.currentCommercial.commercialNo").value("COMM-V2"))
        .andExpect(jsonPath("$.currentCommercial.commercialType").value("per-piece"));

    // 4. Fetch commercial history
    mockMvc
        .perform(
            get("/api/brands/" + brandId + "/commercial-history")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
        .andExpect(jsonPath("$[0].commercialNo").value("COMM-V1"));

    // 5. Verify audit import template contains expected headers
    byte[] templateBytes = auditService.generateAuditsTemplate();
    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(templateBytes))) {
      Sheet sheet = wb.getSheetAt(0);
      Row headerRow = sheet.getRow(0);
      List<String> headerNames = new ArrayList<>();
      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell c = headerRow.getCell(i);
        if (c != null) headerNames.add(c.getStringCellValue().trim());
      }
      assertThat(headerNames).doesNotContain("Client*");
      assertThat(headerNames).contains("PI No.*", "Brand*", "City*", "Shift*");
    }

    // Cleanup
    mockMvc.perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
  }
}
