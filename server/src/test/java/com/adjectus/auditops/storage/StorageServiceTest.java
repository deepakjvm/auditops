package com.adjectus.auditops.storage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("dev")
class StorageServiceTest {

  @Autowired private StorageService storageService;

  @Test
  void testUploadAndDownload() throws Exception {
    byte[] content = "test invoice image content".getBytes();
    MockMultipartFile file =
        new MockMultipartFile("invoiceDocument", "test-invoice.png", "image/png", content);

    String url = storageService.upload(file, "invoices");
    assertThat(url).isNotNull();
    assertThat(url).contains("proforma-invoices/invoices/");

    byte[] downloaded = storageService.download(url);
    assertThat(downloaded).isEqualTo(content);
  }

  @Test
  void testPurchaseOrderUploadAndDownloadNonImage() throws Exception {
    byte[] pdfContent = "%PDF-1.4 sample purchase order document content".getBytes();
    MockMultipartFile file =
        new MockMultipartFile(
            "purchaseOrderDocument", "purchase-order.pdf", "application/pdf", pdfContent);

    String url = storageService.upload(file, "purchase-orders");
    assertThat(url).isNotNull();
    assertThat(url).contains("proforma-invoices/purchase-orders/");

    byte[] downloaded = storageService.download(url);
    assertThat(downloaded).isEqualTo(pdfContent);
  }

  @Test
  void testExtractKeyVariousUrlFormats() {
    // S3 virtual hosted URL
    String s3Url = "https://audit-ops-storage-123456789012.s3.ap-south-1.amazonaws.com/selfies/123-photo.jpg";
    assertThat(storageService.extractKey(s3Url)).isEqualTo("selfies/123-photo.jpg");

    // MinIO / path-style URL with bucket
    String minioUrl = "http://127.0.0.1:9000/proforma-invoices/selfies/123-photo.jpg";
    assertThat(storageService.extractKey(minioUrl)).isEqualTo("selfies/123-photo.jpg");

    // Local in-memory URL
    String localUrl = "http://localhost:8081/proforma-invoices/selfies/123-photo.jpg";
    assertThat(storageService.extractKey(localUrl)).isEqualTo("selfies/123-photo.jpg");

    // Raw key
    String rawKey = "selfies/123-photo.jpg";
    assertThat(storageService.extractKey(rawKey)).isEqualTo("selfies/123-photo.jpg");

    // Null or blank
    assertThat(storageService.extractKey(null)).isNull();
    assertThat(storageService.extractKey("")).isNull();
  }
}
