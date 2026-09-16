package com.adjectus.silver.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;

import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("dev")
class StorageServiceTest {

  @Autowired
  private StorageService storageService;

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
            "purchaseOrderDocument",
            "purchase-order.pdf",
            "application/pdf",
            pdfContent);

    String url = storageService.upload(file, "purchase-orders");
    assertThat(url).isNotNull();
    assertThat(url).contains("proforma-invoices/purchase-orders/");

    byte[] downloaded = storageService.download(url);
    assertThat(downloaded).isEqualTo(pdfContent);
  }
}
