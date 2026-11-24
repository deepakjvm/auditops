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
        new MockMultipartFile("invoiceDocument", "test-invoice.pdf", "application/pdf", content);

    String url = storageService.upload(file, "invoices");
    assertThat(url).isNotNull();
    assertThat(url).contains("proforma-invoices/invoices/");

    byte[] downloaded = storageService.download(url);
    assertThat(downloaded).isEqualTo(content);
  }
}
