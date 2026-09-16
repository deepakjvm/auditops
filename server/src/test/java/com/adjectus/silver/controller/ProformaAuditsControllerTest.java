package com.adjectus.silver.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.repository.CityRepository;
import com.adjectus.silver.repository.ClientRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

@SpringBootTest
@ActiveProfiles("dev")
public class ProformaAuditsControllerTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private ClientRepository clientRepository;
  @Autowired private CityRepository cityRepository;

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
  void testGetProformaAuditsWithStatus() throws Exception {
    String pmToken = getPmToken();

    // Query audits for proforma 1 without filter
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Query audits with status filter "pending"
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"pending\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));

    // Query audits with status filter "all" or empty string
    mockMvc
        .perform(
            get("/api/proformas/1/audits")
                .header("Authorization", "Bearer " + pmToken)
                .param("range", "[0,24]")
                .param("sort", "[\"id\",\"ASC\"]")
                .param("filter", "{\"status\":\"\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("Content-Range"));
  }

  @Test
  void testCreateProformaWithPurchaseOrderDocumentAndDownload() throws Exception {
    String pmToken = getPmToken();

    Client client = clientRepository.findAll().get(0);
    City city = cityRepository.findAll().get(0);

    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (Workbook wb = new XSSFWorkbook()) {
      Sheet sheet = wb.createSheet();
      Row header = sheet.createRow(0);
      for (int i = 0; i <= 13; i++) {
        header.createCell(i).setCellValue("Header " + i);
      }
      String uniqueStoreCode = "STORE-PO-" + System.currentTimeMillis();
      Row row = sheet.createRow(1);
      row.createCell(0).setCellValue("Store Alpha");
      row.createCell(1).setCellValue(uniqueStoreCode);
      row.createCell(2).setCellValue("9876543210");
      row.createCell(3).setCellValue("store@test.com");
      row.createCell(4).setCellValue("Super stockist");
      row.createCell(5).setCellValue(city.getName());
      row.createCell(8).setCellValue(client.getRegionalBizMgr());
      row.createCell(9).setCellValue(client.getRbmNum());
      row.createCell(12).setCellValue(client.getName());
      row.createCell(13).setCellValue("123 Test Street");
      wb.write(baos);
    }

    byte[] excelBytes = baos.toByteArray();
    MockMultipartFile auditsFile =
        new MockMultipartFile(
            "auditsFile",
            "audits.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            excelBytes);

    byte[] poBytes = "%PDF-1.4 sample purchase order document content".getBytes();
    MockMultipartFile poFile =
        new MockMultipartFile(
            "purchaseOrderDocument",
            "po-document.pdf",
            "application/pdf",
            poBytes);

    String uniquePiNumber = "PI-PO-" + System.currentTimeMillis();
    MvcResult createResult =
        mockMvc
            .perform(
                multipart("/api/proformas")
                    .file(auditsFile)
                    .file(poFile)
                    .param("number", uniquePiNumber)
                    .param("amount", "250000")
                    .header("Authorization", "Bearer " + pmToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.number").value(uniquePiNumber))
            .andExpect(jsonPath("$.purchaseOrderDocumentUrl").isNotEmpty())
            .andReturn();

    JsonNode jsonNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
    long createdId = jsonNode.get("id").asLong();
    String poUrl = jsonNode.get("purchaseOrderDocumentUrl").asText();
    assertThat(poUrl).contains("proforma-invoices/purchase-orders/");

    // Verify GET /api/proformas/{id} includes purchaseOrderDocumentUrl
    mockMvc
        .perform(
            get("/api/proformas/" + createdId)
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.purchaseOrderDocumentUrl").value(poUrl));

    // Verify GET /api/proformas/{id}/purchase-order-document returns binary content
    mockMvc
        .perform(
            get("/api/proformas/" + createdId + "/purchase-order-document")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(poBytes));

    // Also verify alias /api/proformas/{id}/purchase-order
    mockMvc
        .perform(
            get("/api/proformas/" + createdId + "/purchase-order")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isOk())
        .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(poBytes));
  }

  @Test
  void testProformaDocumentNotFoundWhenEmpty() throws Exception {
    String pmToken = getPmToken();

    // Proforma 1 has no documents attached by default
    mockMvc
        .perform(
            get("/api/proformas/1/purchase-order-document")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            get("/api/proformas/1/invoice-document")
                .header("Authorization", "Bearer " + pmToken))
        .andExpect(status().isNotFound());
  }
}
