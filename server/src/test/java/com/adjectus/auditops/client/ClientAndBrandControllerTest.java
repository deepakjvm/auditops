package com.adjectus.auditops.client;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.proforma.ProformaService;
import java.io.ByteArrayInputStream;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.mock.web.MockMultipartFile;

@SpringBootTest
@ActiveProfiles("dev")
public class ClientAndBrandControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ProformaService proformaService;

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

@Test
  void testBusinessHeadCanCreateClientWithInitialBrandsAndListThem() throws Exception {
    String token = getBusinessHeadToken();

    // Create client with 2 initial brands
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
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Acme Corporation"))
            .andExpect(jsonPath("$.brands").isArray())
            .andReturn();

    long clientId =
        objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

    // Get the client by ID
    mockMvc
        .perform(get("/api/clients/" + clientId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Acme Corporation"))
        .andExpect(jsonPath("$.regionalBizMgr").value("Alice Smith"))
        .andExpect(jsonPath("$.brands").isArray());

    // List clients and verify Acme is found
    mockMvc
        .perform(
            get("/api/clients")
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"DESC\"]")
                .param("filter", "{\"q\":\"Acme\"}")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"))
        .andExpect(jsonPath("$").isArray());

    // List brands filtered by clientId
    MvcResult brandsResult =
        mockMvc
            .perform(
                get("/api/brands")
                    .param("range", "[0,24]")
                    .param("sort", "[\"id\",\"ASC\"]")
                    .param("filter", "{\"clientId\":" + clientId + "}")
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Range"))
            .andExpect(jsonPath("$").isArray())
            .andReturn();

    // Add another brand directly via /api/brands
    Map<String, Object> newBrandReq = Map.of("name", "Acme Anvil", "clientId", clientId);

    MvcResult brandCreateResult =
        mockMvc
            .perform(
                post("/api/brands")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(newBrandReq))
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Acme Anvil"))
            .andExpect(jsonPath("$.client.id").value(clientId))
            .andReturn();

    long brandId =
        objectMapper
            .readTree(brandCreateResult.getResponse().getContentAsString())
            .get("id")
            .asLong();

    // Update the brand
    Map<String, Object> updateBrandReq = Map.of("name", "Acme Giant Anvil", "clientId", clientId);

    mockMvc
        .perform(
            put("/api/brands/" + brandId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateBrandReq))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Acme Giant Anvil"));

    // Delete the brand
    mockMvc
        .perform(delete("/api/brands/" + brandId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    // Delete client
    mockMvc
        .perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void testPmOnlySeesClientsWithAuditsTheyManage() throws Exception {
    String bhToken = getBusinessHeadToken();
    String pmToken = getPmToken();

    // 1. BH listing clients without managedByMe sees clients
    mockMvc
        .perform(
            get("/api/clients")
                .header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    // 2. PM listing clients without params succeeds and returns array
    mockMvc
        .perform(
            get("/api/clients")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());

    // 3. PM listing clients with managedByMe=true succeeds and returns array
    mockMvc
        .perform(
            get("/api/clients")
                .param("filter", "{\"managedByMe\":true}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());
  }

  @Test
  void testPmClientCreationValidationAndScoping() throws Exception {
    String pmToken = getPmToken();
    String bhToken = getBusinessHeadToken();

    // 1. Missing RBM -> 400 Bad Request
    Map<String, Object> reqNoRbm =
        Map.of("name", "Test Client No RBM", "rbmNum", "9876543210");
    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqNoRbm))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 2. Missing RBM Number -> 400 Bad Request
    Map<String, Object> reqNoPhone =
        Map.of("name", "Test Client No Phone", "regionalBizMgr", "RBM Person");
    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqNoPhone))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 3. Invalid RBM Number (< 10 digits) -> 400 Bad Request
    Map<String, Object> reqBadPhone =
        Map.of("name", "Test Client Bad Phone", "regionalBizMgr", "RBM Person", "rbmNum", "12345");
    mockMvc
        .perform(
            post("/api/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqBadPhone))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 4. Valid creation by PM -> 201 Created and sets createdByEmail
    Map<String, Object> validReq =
        Map.of(
            "name", "Unique PM Scoped Client",
            "regionalBizMgr", "Jane RBM",
            "rbmNum", "9876543210");

    MvcResult res =
        mockMvc
            .perform(
                post("/api/clients")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(validReq))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Unique PM Scoped Client"))
            .andExpect(jsonPath("$.regionalBizMgr").value("Jane RBM"))
            .andExpect(jsonPath("$.rbmNum").value("9876543210"))
            .andExpect(jsonPath("$.createdByEmail").value("deepak.pm@adjectus.com"))
            .andReturn();

    long clientId =
        objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

    // 5. PM queries clients -> sees this client
    mockMvc
        .perform(
            get("/api/clients")
                .param("filter", "{\"q\":\"Unique PM Scoped Client\"}")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("Unique PM Scoped Client"));

    // Cleanup
    mockMvc
        .perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk());
  }

  @Test
  void testPmBrandCommercialAgreementAndTypes() throws Exception {
    String pmToken = getPmToken();
    String bhToken = getBusinessHeadToken();

    // 1. Create client for PM
    Map<String, Object> clientReq =
        Map.of(
            "name", "Brand Test Client",
            "regionalBizMgr", "RBM Manager",
            "rbmNum", "9876501234");
    MvcResult clientRes =
        mockMvc
            .perform(
                post("/api/clients")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(clientReq))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andReturn();
    long clientId =
        objectMapper.readTree(clientRes.getResponse().getContentAsString()).get("id").asLong();

    // 2. Upload commercial agreement document
    MockMultipartFile agreementFile =
        new MockMultipartFile(
            "file", "agreement.pdf", "application/pdf", "%PDF-1.4 dummy content".getBytes());
    MvcResult uploadRes =
        mockMvc
            .perform(
                multipart("/api/brands/upload")
                    .file(agreementFile)
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.url").isNotEmpty())
            .andReturn();

    String agreementUrl =
        objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("url").asText();

    // 3. Brand creation fails without commercial agreement document
    Map<String, Object> noDocReq =
        Map.of(
            "name", "Brand No Doc",
            "clientId", clientId,
            "commercialNo", "COMM-001",
            "commercialType", "fixed",
            "fixedPrice", 12000.0);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noDocReq))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 4. Brand creation fails without commercial no
    Map<String, Object> noCommNoReq =
        Map.of(
            "name", "Brand No CommNo",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialType", "fixed",
            "fixedPrice", 12000.0);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noCommNoReq))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 5. Commercial type 'fixed' without fixedPrice fails
    Map<String, Object> fixedNoPrice =
        Map.of(
            "name", "Brand Fixed Missing Price",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-FIXED-BAD",
            "commercialType", "fixed");
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(fixedNoPrice))
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isBadRequest());

    // 6. Commercial type 'fixed' succeeds with fixedPrice
    Map<String, Object> fixedGood =
        Map.of(
            "name", "Brand Fixed Good",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-FIXED-01",
            "commercialType", "fixed",
            "fixedPrice", 15000.0);
    MvcResult fixedRes =
        mockMvc
            .perform(
                post("/api/brands")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(fixedGood))
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Brand Fixed Good"))
            .andExpect(jsonPath("$.fixedPrice").value(15000.0))
            .andReturn();
    long fixedBrandId =
        objectMapper.readTree(fixedRes.getResponse().getContentAsString()).get("id").asLong();

    // 7. Verify brand details returns presigned S3 URL for commercial agreement
    mockMvc
        .perform(
            get("/api/brands/" + fixedBrandId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.commercialAgreementUrl").value(org.hamcrest.Matchers.containsString("brand-agreements")));

    // 8. Commercial type 'per-piece' succeeds with metro and non-metro
    Map<String, Object> perPieceGood =
        Map.of(
            "name", "Brand Per Piece Good",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-PP-01",
            "commercialType", "per-piece",
            "perPieceMetro", 2.50,
            "perPieceNonMetro", 2.00);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(perPieceGood))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.commercialType").value("per-piece"))
            .andExpect(jsonPath("$.perPieceMetro").value(2.50))
            .andExpect(jsonPath("$.perPieceNonMetro").value(2.00));

    // 9. Commercial type 'fixed+per-piece' is removed and fails -> 400 Bad Request
    Map<String, Object> hybridGood =
        Map.of(
            "name", "Brand Hybrid Removed",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-HYBRID-01",
            "commercialType", "fixed+per-piece",
            "fixedPrice", 10000.0,
            "stockThreshold", 5000,
            "perPieceMetro", 2.00,
            "perPieceNonMetro", 1.50);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(hybridGood))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isBadRequest());

    // 10. Commercial type 'mandays' without perAuditorPrice -> 400 Bad Request
    Map<String, Object> mandaysMissingPrice =
        Map.of(
            "name", "Brand Mandays Bad",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-MD-BAD",
            "commercialType", "mandays");
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(mandaysMissingPrice))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isBadRequest());

    // 11. Commercial type 'mandays' with perAuditorPrice -> 201 Created
    Map<String, Object> mandaysGood =
        Map.of(
            "name", "Brand Mandays Good",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-MD-01",
            "commercialType", "mandays",
            "perAuditorPrice", 1500.0);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(mandaysGood))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.commercialType").value("mandays"))
            .andExpect(jsonPath("$.perAuditorPrice").value(1500.0));

    // 12. Commercial type 'slab' without commercialSlabs fails -> 400 Bad Request
    Map<String, Object> slabMissingSlabs =
        Map.of(
            "name", "Brand Slab Bad",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-SLAB-BAD",
            "commercialType", "slab");
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(slabMissingSlabs))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isBadRequest());

    // 13. Commercial type 'slab' with valid slabs (user's context example) -> 201 Created
    List<Map<String, Object>> exampleSlabs =
        List.of(
            Map.of("minQty", 0, "maxQty", 1000, "slabType", "fixed", "fixedPrice", 5000.0),
            Map.of("minQty", 1001, "maxQty", 10000, "slabType", "fixed", "fixedPrice", 10000.0),
            Map.of("minQty", 10001, "slabType", "per-piece", "perPieceMetro", 80.0, "perPieceNonMetro", 100.0));

    Map<String, Object> slabGood =
        Map.of(
            "name", "Brand Slab Good",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-SLAB-01",
            "commercialType", "slab",
            "commercialSlabs", exampleSlabs);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(slabGood))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.commercialType").value("slab"))
            .andExpect(jsonPath("$.commercialSlabs").isNotEmpty())
            .andExpect(jsonPath("$.commercialSlabs").value(org.hamcrest.Matchers.containsString("5000")))
            .andExpect(jsonPath("$.commercialSlabs").value(org.hamcrest.Matchers.containsString("10000")))
            .andExpect(jsonPath("$.commercialSlabs").value(org.hamcrest.Matchers.containsString("80.0")));

    // 14. Commercial type 'slab' with intersecting ranges fails -> 400 Bad Request
    List<Map<String, Object>> intersectingSlabs =
        List.of(
            Map.of("minQty", 0, "maxQty", 1000, "slabType", "fixed", "fixedPrice", 5000.0),
            Map.of("minQty", 500, "maxQty", 2000, "slabType", "fixed", "fixedPrice", 8000.0));
    Map<String, Object> slabIntersecting =
        Map.of(
            "name", "Brand Slab Intersecting",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-SLAB-INTERSECT",
            "commercialType", "slab",
            "commercialSlabs", intersectingSlabs);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(slabIntersecting))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isBadRequest());

    // 15. Commercial type 'slab' overlapping with unbounded slab fails -> 400 Bad Request
    List<Map<String, Object>> unboundedIntersectingSlabs =
        List.of(
            Map.of("minQty", 0, "maxQty", 1000, "slabType", "fixed", "fixedPrice", 5000.0),
            Map.of("minQty", 1000, "slabType", "per-piece", "perPieceMetro", 80.0, "perPieceNonMetro", 100.0));
    Map<String, Object> slabUnboundedIntersecting =
        Map.of(
            "name", "Brand Slab Unbounded Intersecting",
            "clientId", clientId,
            "commercialAgreementUrl", agreementUrl,
            "commercialNo", "COMM-SLAB-UNBOUNDED-INTERSECT",
            "commercialType", "slab",
            "commercialSlabs", unboundedIntersectingSlabs);
    mockMvc
        .perform(
            post("/api/brands")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(slabUnboundedIntersecting))
                .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isBadRequest());

    // Cleanup
    mockMvc
        .perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk());
  }

  @Test
  void testRenewCommercialAndHistory() throws Exception {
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

    // 2. Create brand with initial commercial
    String brandJson =
        mockMvc
            .perform(
                post("/api/brands")
                    .header("Authorization", "Bearer " + pmToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "Initial Brand",
                                "clientId", clientId,
                                "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/v1.pdf",
                                "commercialNo", "COMM-V1",
                                "commercialType", "fixed",
                                "fixedPrice", 5000.0))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.commercialCreatedByEmail").value("deepak.pm@adjectus.com"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long brandId = objectMapper.readTree(brandJson).get("id").asLong();

    // 3. Renew commercial with new data (per-piece)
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
        .andExpect(jsonPath("$.commercialNo").value("COMM-V2"))
        .andExpect(jsonPath("$.commercialType").value("per-piece"))
        .andExpect(jsonPath("$.perPieceMetro").value(4.5))
        .andExpect(jsonPath("$.commercialCreatedByEmail").value("deepak.pm@adjectus.com"));

    // 4. Fetch commercial history after first renewal
    mockMvc
        .perform(
            get("/api/brands/" + brandId + "/commercial-history")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
        .andExpect(jsonPath("$[0].commercialNo").value("COMM-V1"))
        .andExpect(jsonPath("$[0].commercialType").value("fixed"))
        .andExpect(jsonPath("$[0].fixedPrice").value(5000.0))
        .andExpect(jsonPath("$[0].commercialCreatedByEmail").value("deepak.pm@adjectus.com"));

    // 5. Renew commercial again with mandays & perAuditorPrice
    mockMvc
        .perform(
            post("/api/brands/" + brandId + "/renew-commercial")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/v3.pdf",
                            "commercialNo", "COMM-V3",
                            "commercialType", "mandays",
                            "perAuditorPrice", 1800.0))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.commercialNo").value("COMM-V3"))
        .andExpect(jsonPath("$.commercialType").value("mandays"))
        .andExpect(jsonPath("$.perAuditorPrice").value(1800.0))
        .andExpect(jsonPath("$.commercialCreatedByEmail").value("deepak.pm@adjectus.com"));

    // 6. Fetch commercial history and assert both archived versions exist with creator details
    mockMvc
        .perform(
            get("/api/brands/" + brandId + "/commercial-history")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)))
        .andExpect(jsonPath("$[0].commercialNo").value("COMM-V2"))
        .andExpect(jsonPath("$[0].commercialType").value("per-piece"))
        .andExpect(jsonPath("$[0].perPieceMetro").value(4.5))
        .andExpect(jsonPath("$[0].commercialCreatedByEmail").value("deepak.pm@adjectus.com"))
        .andExpect(jsonPath("$[1].commercialNo").value("COMM-V1"))
        .andExpect(jsonPath("$[1].commercialType").value("fixed"))
        .andExpect(jsonPath("$[1].commercialCreatedByEmail").value("deepak.pm@adjectus.com"));

    // 7. Renew commercial again with slab pricing
    List<Map<String, Object>> renewSlabs =
        List.of(
            Map.of("minQty", 0, "maxQty", 500, "slabType", "fixed", "fixedPrice", 3000.0),
            Map.of("minQty", 501, "slabType", "per-piece", "perPieceMetro", 50.0, "perPieceNonMetro", 70.0));
    mockMvc
        .perform(
            post("/api/brands/" + brandId + "/renew-commercial")
                .header("Authorization", "Bearer " + pmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/v4.pdf",
                            "commercialNo", "COMM-V4",
                            "commercialType", "slab",
                            "commercialSlabs", renewSlabs))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.commercialNo").value("COMM-V4"))
        .andExpect(jsonPath("$.commercialType").value("slab"))
        .andExpect(jsonPath("$.commercialSlabs").value(org.hamcrest.Matchers.containsString("3000")))
        .andExpect(jsonPath("$.commercialCreatedByEmail").value("deepak.pm@adjectus.com"));

    // 8. Commercial history now has 3 archived versions, with COMM-V3 having mandays
    mockMvc
        .perform(
            get("/api/brands/" + brandId + "/commercial-history")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(3)))
        .andExpect(jsonPath("$[0].commercialNo").value("COMM-V3"))
        .andExpect(jsonPath("$[0].commercialType").value("mandays"))
        .andExpect(jsonPath("$[0].perAuditorPrice").value(1800.0));

    // Cleanup
    mockMvc
        .perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk());
  }

  @Test
  void testAuditImportTemplateRemovesClientAndCommercialHeaders() throws Exception {
    byte[] templateBytes = proformaService.generateAuditsTemplate();
    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(templateBytes))) {
      Sheet sheet = wb.getSheetAt(0);
      Row headerRow = sheet.getRow(0);
      List<String> headerNames = new java.util.ArrayList<>();
      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell c = headerRow.getCell(i);
        if (c != null) headerNames.add(c.getStringCellValue().trim());
      }

      // Assert removed headers
      assertThat(headerNames).doesNotContain("Client*");
      assertThat(headerNames).doesNotContain("Client");
      assertThat(headerNames).doesNotContain("RBM");
      assertThat(headerNames).doesNotContain("RBM No.");
      assertThat(headerNames).doesNotContain("Commercial*");
      assertThat(headerNames).doesNotContain("Commercial");

      // Assert retained headers
      assertThat(headerNames).contains("PI No.*", "Brand*", "City*", "Shift*", "Type (Warehouse, Store, ...)*", "From Date*", "To Date*", "From Time*", "To Time*");
    }
  }
}
