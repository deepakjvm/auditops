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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.auditops.audit.AuditService;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.storage.StorageService;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
@ActiveProfiles("dev")
public class ClientAndBrandControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private AuditService auditService;
  @Autowired private StorageService storageService;
  @Autowired private ProjectMgrRepository projectMgrRepository;
  @Autowired private PasswordEncoder passwordEncoder;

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
            .andExpect(jsonPath("$.currentCommercial.createdByPm.email").value("deepak.pm@adjectus.com"))
            .andExpect(jsonPath("$.currentCommercial.createdByBh").isEmpty())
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
        .andExpect(jsonPath("$.currentCommercial.commercialType").value("per-piece"))
        .andExpect(jsonPath("$.currentCommercial.createdByPm.email").value("deepak.pm@adjectus.com"))
        .andExpect(jsonPath("$.currentCommercial.createdByBh").isEmpty());

    // 4. Fetch commercial history
    mockMvc
        .perform(
            get("/api/brands/" + brandId + "/commercial-history")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
        .andExpect(jsonPath("$[0].commercialNo").value("COMM-V1"))
        .andExpect(jsonPath("$[0].createdByPm.email").value("deepak.pm@adjectus.com"));

    // 4b. Renew commercial as Business Head -> createdByBh populated, createdByPm null
    mockMvc
        .perform(
            post("/api/brands/" + brandId + "/renew-commercial")
                .header("Authorization", "Bearer " + bhToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/v3.pdf",
                            "commercialNo", "COMM-V3",
                            "commercialType", "fixed",
                            "fixedPrice", 7000.0))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.currentCommercial.commercialNo").value("COMM-V3"))
        .andExpect(jsonPath("$.currentCommercial.createdByBh.email").value("deepak.bh@adjectus.com"))
        .andExpect(jsonPath("$.currentCommercial.createdByPm").isEmpty());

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
      assertThat(headerNames).contains("PI No.*", "Brand*", "City*", "Metro/Non-Metro*", "Shift*");
    }

    // Cleanup
    mockMvc.perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
  }

  private byte[] createMinimalPdfBytes() throws Exception {
    try (var doc = new org.apache.pdfbox.pdmodel.PDDocument();
        var out = new java.io.ByteArrayOutputStream()) {
      doc.addPage(new org.apache.pdfbox.pdmodel.PDPage());
      doc.save(out);
      return out.toByteArray();
    }
  }

  @Test
  void testBrandMultipartUploadOnSubmitAndStorageCleanup() throws Exception {
    String bhToken = getBusinessHeadToken();
    String pmToken = getPmToken();
    byte[] pdfBytes = createMinimalPdfBytes();

    String clientJson =
        mockMvc
            .perform(
                post("/api/clients")
                    .header("Authorization", "Bearer " + pmToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "Multipart Brand Client " + System.currentTimeMillis(),
                                "regionalBizMgr", "RBM Person",
                                "rbmNum", "9876543210"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long clientId = objectMapper.readTree(clientJson).get("id").asLong();

    // 1. Create brand via multipart/form-data (uploads only on submit)
    MockMultipartFile fileV1 =
        new MockMultipartFile("agreementFile", "comm-v1.pdf", "application/pdf", pdfBytes);
    MockMultipartFile dataV1 =
        new MockMultipartFile(
            "data",
            "",
            MediaType.APPLICATION_JSON_VALUE,
            objectMapper.writeValueAsBytes(
                Map.of(
                    "name", "Multipart Brand",
                    "clientId", clientId,
                    "commercialNo", "COMM-MP-1",
                    "commercialType", "fixed",
                    "fixedPrice", 4000.0)));

    String createdJson =
        mockMvc
            .perform(
                multipart("/api/brands")
                    .file(fileV1)
                    .file(dataV1)
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long brandId = objectMapper.readTree(createdJson).get("id").asLong();
    String urlV1 =
        objectMapper.readTree(createdJson).path("currentCommercial").path("commercialAgreementUrl").asText();
    assertThat(urlV1).contains("brand-agreements/");
    assertThat(urlV1).doesNotContain("X-Amz-");
    assertThat(storageService.download(urlV1)).isNotEmpty();

    // 2. Edit brand without uploading a new file -> preserves v1 document in storage
    MockMultipartFile dataEditKeep =
        new MockMultipartFile(
            "data",
            "",
            MediaType.APPLICATION_JSON_VALUE,
            objectMapper.writeValueAsBytes(
                Map.of(
                    "name", "Multipart Brand Renamed",
                    "clientId", clientId,
                    "commercialNo", "COMM-MP-1",
                    "commercialType", "fixed",
                    "fixedPrice", 4500.0)));

    mockMvc
        .perform(
            multipart("/api/brands/" + brandId)
                .file(dataEditKeep)
                .with(
                    req -> {
                      req.setMethod("PUT");
                      return req;
                    })
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Multipart Brand Renamed"))
        .andExpect(jsonPath("$.currentCommercial.commercialAgreementUrl").value(urlV1));
    assertThat(storageService.download(urlV1)).isNotEmpty();

    // 3. Edit brand with a new file -> uploads v2 and deletes v1 from storage
    MockMultipartFile fileV2 =
        new MockMultipartFile("agreementFile", "comm-v2.pdf", "application/pdf", pdfBytes);
    MockMultipartFile dataEditReplace =
        new MockMultipartFile(
            "data",
            "",
            MediaType.APPLICATION_JSON_VALUE,
            objectMapper.writeValueAsBytes(
                Map.of(
                    "name", "Multipart Brand Renamed",
                    "clientId", clientId,
                    "commercialNo", "COMM-MP-1",
                    "commercialType", "fixed",
                    "fixedPrice", 4500.0)));

    String replacedJson =
        mockMvc
            .perform(
                multipart("/api/brands/" + brandId)
                    .file(fileV2)
                    .file(dataEditReplace)
                    .with(
                        req -> {
                          req.setMethod("PUT");
                          return req;
                        })
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String urlV2 =
        objectMapper.readTree(replacedJson).path("currentCommercial").path("commercialAgreementUrl").asText();
    assertThat(urlV2).isNotEqualTo(urlV1);
    assertThat(storageService.download(urlV2)).isNotEmpty();
    assertThatThrownBy(() -> storageService.download(urlV1)).isInstanceOf(RuntimeException.class);

    // 4. Renew commercial via multipart -> archives v2 and uploads v3
    MockMultipartFile fileV3 =
        new MockMultipartFile("agreementFile", "comm-v3.pdf", "application/pdf", pdfBytes);
    MockMultipartFile dataRenew =
        new MockMultipartFile(
            "data",
            "",
            MediaType.APPLICATION_JSON_VALUE,
            objectMapper.writeValueAsBytes(
                Map.of(
                    "commercialNo", "COMM-MP-2",
                    "commercialType", "fixed",
                    "fixedPrice", 6000.0)));

    String renewedJson =
        mockMvc
            .perform(
                multipart("/api/brands/" + brandId + "/renew-commercial")
                    .file(fileV3)
                    .file(dataRenew)
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String urlV3 =
        objectMapper.readTree(renewedJson).path("currentCommercial").path("commercialAgreementUrl").asText();
    assertThat(urlV3).isNotEqualTo(urlV2);
    assertThat(storageService.download(urlV2)).isNotEmpty();
    assertThat(storageService.download(urlV3)).isNotEmpty();

    // 5. Delete brand -> deletes both v2 and v3 agreement documents from storage
    mockMvc
        .perform(delete("/api/brands/" + brandId).header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk());
    assertThatThrownBy(() -> storageService.download(urlV2)).isInstanceOf(RuntimeException.class);
    assertThatThrownBy(() -> storageService.download(urlV3)).isInstanceOf(RuntimeException.class);

    mockMvc
        .perform(delete("/api/clients/" + clientId).header("Authorization", "Bearer " + bhToken))
        .andExpect(status().isOk());
  }

  @Test
  void testPmCannotCreateDuplicateBrandNameAcrossOwnClients() throws Exception {
    String pm1Token = getPmToken();
    String bhToken = getBusinessHeadToken();

    ProjectManager pm2 =
        projectMgrRepository
            .findByEmailIgnoreCase("brand.uniq.pm2@adjectus.com")
            .orElseGet(
                () -> {
                  ProjectManager pm = new ProjectManager();
                  pm.setName("Brand Uniq PM2");
                  pm.setEmail("brand.uniq.pm2@adjectus.com");
                  pm.setPhoneNum("9811002201");
                  return pm;
                });
    pm2.setPassword(passwordEncoder.encode("password"));
    pm2.setIsOyo(false);
    projectMgrRepository.save(pm2);

    MvcResult pm2LoginRes =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("email", "brand.uniq.pm2@adjectus.com", "password", "password"))))
            .andExpect(status().isOk())
            .andReturn();
    String pm2Token =
        objectMapper.readTree(pm2LoginRes.getResponse().getContentAsString()).get("token").asText();

    long ts = System.currentTimeMillis();
    String sharedBrandName = "UniqueBrand_" + ts;

    // 1. PM1 creates Client A and Client B
    String clientAJson =
        mockMvc
            .perform(
                post("/api/clients")
                    .header("Authorization", "Bearer " + pm1Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "PM1 Client A " + ts,
                                "regionalBizMgr", "RBM A",
                                "rbmNum", "9876543210"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long clientAId = objectMapper.readTree(clientAJson).get("id").asLong();

    String clientBJson =
        mockMvc
            .perform(
                post("/api/clients")
                    .header("Authorization", "Bearer " + pm1Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "PM1 Client B " + ts,
                                "regionalBizMgr", "RBM B",
                                "rbmNum", "9876543211"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long clientBId = objectMapper.readTree(clientBJson).get("id").asLong();

    // 2. PM1 creates sharedBrandName under Client A -> 201
    String brandAJson =
        mockMvc
            .perform(
                post("/api/brands")
                    .header("Authorization", "Bearer " + pm1Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", sharedBrandName,
                                "clientId", clientAId,
                                "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/a.pdf",
                                "commercialNo", "COMM-A",
                                "commercialType", "fixed",
                                "fixedPrice", 5000.0))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long brandAId = objectMapper.readTree(brandAJson).get("id").asLong();

    // 3. PM1 tries to create the same brand (case-insensitive) under Client B -> 400 Bad Request
    mockMvc
        .perform(
            post("/api/brands")
                .header("Authorization", "Bearer " + pm1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "name", " " + sharedBrandName.toLowerCase() + " ",
                            "clientId", clientBId,
                            "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/b.pdf",
                            "commercialNo", "COMM-B",
                            "commercialType", "fixed",
                            "fixedPrice", 5000.0))))
        .andExpect(status().isBadRequest());

    // 4. PM1 creates a differently named brand under Client B, then tries renaming it to sharedBrandName -> 400
    String brandBJson =
        mockMvc
            .perform(
                post("/api/brands")
                    .header("Authorization", "Bearer " + pm1Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "OtherBrand_" + ts,
                                "clientId", clientBId,
                                "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/b2.pdf",
                                "commercialNo", "COMM-B2",
                                "commercialType", "fixed",
                                "fixedPrice", 5000.0))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long brandBId = objectMapper.readTree(brandBJson).get("id").asLong();

    mockMvc
        .perform(
            put("/api/brands/" + brandBId)
                .header("Authorization", "Bearer " + pm1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", sharedBrandName.toUpperCase()))))
        .andExpect(status().isBadRequest());

    // 5. PM2 creates his own Client C and CAN create a brand with sharedBrandName -> 201
    String clientCJson =
        mockMvc
            .perform(
                post("/api/clients")
                    .header("Authorization", "Bearer " + pm2Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", "PM2 Client C " + ts,
                                "regionalBizMgr", "RBM C",
                                "rbmNum", "9876543212"))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long clientCId = objectMapper.readTree(clientCJson).get("id").asLong();

    String brandCJson =
        mockMvc
            .perform(
                post("/api/brands")
                    .header("Authorization", "Bearer " + pm2Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "name", sharedBrandName,
                                "clientId", clientCId,
                                "commercialAgreementUrl", "https://s3.amazonaws.com/brand-agreements/c.pdf",
                                "commercialNo", "COMM-C",
                                "commercialType", "fixed",
                                "fixedPrice", 5000.0))))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    Long brandCId = objectMapper.readTree(brandCJson).get("id").asLong();

    // Cleanup
    mockMvc.perform(delete("/api/brands/" + brandAId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
    mockMvc.perform(delete("/api/brands/" + brandBId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
    mockMvc.perform(delete("/api/brands/" + brandCId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
    mockMvc.perform(delete("/api/clients/" + clientAId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
    mockMvc.perform(delete("/api/clients/" + clientBId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
    mockMvc.perform(delete("/api/clients/" + clientCId).header("Authorization", "Bearer " + bhToken)).andExpect(status().isOk());
  }
}
